package app.bloqueador;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Configuración: activar la protección, elegir apps y cambiar el PIN. Siempre pide el PIN para entrar. */
public class MainActivity extends Activity {
    private static final int REQ_VERIFY = 1;
    private static final int REQ_FIRST_SETUP = 2;
    private static final int REQ_CHANGE_PIN = 3;

    /** Si salís un ratito (por ejemplo, a Ajustes de Accesibilidad) y volvés, no pide el PIN otra vez. */
    private static final long GRACE_MS = 60_000;
    private static long graceUntil = 0;

    private static final int TEXT = 0xFF1A1A1A;
    private static final int GREEN = 0xFF2E7D32;
    private static final int RED = 0xFFC62828;
    private static final int GREEN_BG = 0xFFE8F5E9;

    private boolean authed;
    private boolean authPending;
    private boolean appsLoaded;

    private ListView list;
    private TextView statusText;
    private Button activateButton;
    private TextView loadingText;
    private final List<AppEntry> apps = new ArrayList<>();
    private final AppsAdapter adapter = new AppsAdapter();

    private static final class AppEntry {
        String pkg;
        String label;
        Drawable icon;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        list = new ListView(this);
        list.setBackgroundColor(Color.WHITE);
        list.addHeaderView(buildHeader(), null, false);
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, view, position, id) -> {
            int i = position - list.getHeaderViewsCount();
            if (i >= 0 && i < apps.size()) toggle(apps.get(i));
        });
        list.setVisibility(View.INVISIBLE); // no se muestra nada hasta poner el PIN
        setContentView(list);
    }

    // ---------------- PIN para entrar ----------------

    @Override
    protected void onStart() {
        super.onStart();
        if (authed || SystemClock.elapsedRealtime() < graceUntil) {
            setAuthed();
            return;
        }
        if (authPending) return;
        authPending = true;
        if (Prefs.hasPin(this)) {
            startActivityForResult(new Intent(this, VerifyPinActivity.class), REQ_VERIFY);
        } else {
            startActivityForResult(new Intent(this, SetupPinActivity.class), REQ_FIRST_SETUP);
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (authed && !isChangingConfigurations()) {
            graceUntil = SystemClock.elapsedRealtime() + GRACE_MS;
            authed = false;
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_VERIFY || requestCode == REQ_FIRST_SETUP) {
            authPending = false;
            if (resultCode != RESULT_OK) {
                finish();
                return;
            }
            setAuthed();
            if (requestCode == REQ_FIRST_SETUP && !isServiceEnabled()) showActivationHelp();
        } else if (requestCode == REQ_CHANGE_PIN && resultCode == RESULT_OK) {
            Toast.makeText(this, "El PIN se cambió", Toast.LENGTH_LONG).show();
        }
    }

    private void setAuthed() {
        authed = true;
        list.setVisibility(View.VISIBLE);
        if (!appsLoaded) {
            appsLoaded = true;
            loadApps();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateStatus();
    }

    // ---------------- Interfaz ----------------

    private View buildHeader() {
        LinearLayout h = new LinearLayout(this);
        h.setOrientation(LinearLayout.VERTICAL);
        h.setPadding(dp(16), dp(20), dp(16), dp(8));

        TextView title = text(28, true);
        title.setText("Bloqueador de Apps");
        h.addView(title);

        TextView version = text(15, false);
        version.setTextColor(0xFF777777);
        try {
            version.setText("Versión " + getPackageManager().getPackageInfo(getPackageName(), 0).versionName);
        } catch (PackageManager.NameNotFoundException e) {
            version.setText("");
        }
        h.addView(version);

        statusText = text(21, true);
        statusText.setTextColor(Color.WHITE);
        statusText.setGravity(Gravity.CENTER);
        statusText.setPadding(dp(12), dp(14), dp(12), dp(14));
        LinearLayout.LayoutParams statusLp = matchWrap();
        statusLp.topMargin = dp(16);
        h.addView(statusText, statusLp);

        activateButton = bigButton("Activar protección");
        activateButton.setOnClickListener(v -> showActivationHelp());
        h.addView(activateButton, buttonLp());

        Button changePin = bigButton("Cambiar PIN");
        changePin.setOnClickListener(v ->
                startActivityForResult(new Intent(this, SetupPinActivity.class), REQ_CHANGE_PIN));
        h.addView(changePin, buttonLp());

        TextView section = text(22, true);
        section.setText("Tocá las apps que querés proteger con el PIN:");
        LinearLayout.LayoutParams sectionLp = matchWrap();
        sectionLp.topMargin = dp(24);
        h.addView(section, sectionLp);

        TextView tip = text(17, false);
        tip.setTextColor(0xFF555555);
        tip.setText("Consejo: si también protegés \"Ajustes\", nadie va a poder desactivar el bloqueo sin el PIN.");
        LinearLayout.LayoutParams tipLp = matchWrap();
        tipLp.topMargin = dp(6);
        h.addView(tip, tipLp);

        loadingText = text(18, false);
        loadingText.setText("Cargando apps…");
        loadingText.setPadding(0, dp(16), 0, 0);
        h.addView(loadingText);
        return h;
    }

    private void updateStatus() {
        boolean on = isServiceEnabled();
        statusText.setText(on ? "✅  Protección ACTIVADA" : "⚠️  Protección DESACTIVADA");
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(on ? GREEN : RED);
        bg.setCornerRadius(dp(14));
        statusText.setBackground(bg);
        activateButton.setVisibility(on ? View.GONE : View.VISIBLE);
    }

    private boolean isServiceEnabled() {
        String enabled = Settings.Secure.getString(getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (enabled == null) return false;
        ComponentName me = new ComponentName(this, LockService.class);
        for (String part : enabled.split(":")) {
            if (me.equals(ComponentName.unflattenFromString(part))) return true;
        }
        return false;
    }

    private void showActivationHelp() {
        new AlertDialog.Builder(this)
                .setTitle("Activar protección")
                .setMessage("1. Tocá \"Ir a Accesibilidad\".\n"
                        + "2. Buscá \"Bloqueador de Apps\" (puede estar dentro de \"Apps descargadas\").\n"
                        + "3. Tocalo y prendé el interruptor.\n"
                        + "4. Confirmá con \"Permitir\".\n"
                        + "5. Volvé a esta pantalla.\n\n"
                        + "Si el interruptor está gris o dice \"Configuración restringida\": "
                        + "tocá \"Info de la app\", después los 3 puntitos de arriba a la derecha → "
                        + "\"Permitir configuración restringida\", y volvé a probar.")
                .setPositiveButton("Ir a Accesibilidad", (d, w) ->
                        startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)))
                .setNeutralButton("Info de la app", (d, w) ->
                        startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", getPackageName(), null))))
                .setNegativeButton("Cancelar", null)
                .show();
    }

    // ---------------- Lista de apps ----------------

    private void loadApps() {
        loadingText.setVisibility(View.VISIBLE);
        new Thread(() -> {
            PackageManager pm = getPackageManager();
            Intent launcher = new Intent(Intent.ACTION_MAIN);
            launcher.addCategory(Intent.CATEGORY_LAUNCHER);
            Map<String, AppEntry> byPkg = new LinkedHashMap<>();
            for (ResolveInfo ri : pm.queryIntentActivities(launcher, 0)) {
                ApplicationInfo ai = ri.activityInfo.applicationInfo;
                String pkg = ai.packageName;
                if (pkg.equals(getPackageName()) || byPkg.containsKey(pkg)) continue;
                AppEntry e = new AppEntry();
                e.pkg = pkg;
                e.label = ai.loadLabel(pm).toString();
                e.icon = ai.loadIcon(pm);
                byPkg.put(pkg, e);
            }
            final List<AppEntry> result = new ArrayList<>(byPkg.values());
            final Set<String> locked = Prefs.getLocked(this);
            final Collator collator = Collator.getInstance(Locale.forLanguageTag("es"));
            Collections.sort(result, (a, b) -> {
                boolean la = locked.contains(a.pkg);
                boolean lb = locked.contains(b.pkg);
                if (la != lb) return la ? -1 : 1; // primero las protegidas
                return collator.compare(a.label, b.label);
            });
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                apps.clear();
                apps.addAll(result);
                adapter.notifyDataSetChanged();
                loadingText.setVisibility(View.GONE);
            });
        }).start();
    }

    private void toggle(AppEntry app) {
        boolean nowLocked = !Prefs.isLocked(this, app.pkg);
        Prefs.setLocked(this, app.pkg, nowLocked);
        adapter.notifyDataSetChanged();
        String msg = nowLocked
                ? app.label + " ahora pide el PIN"
                : app.label + " ya no pide el PIN";
        if (nowLocked && !isServiceEnabled()) msg += "\n(falta activar la protección)";
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }

    private final class AppsAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return apps.size();
        }

        @Override
        public Object getItem(int position) {
            return apps.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            Row row = convertView == null ? new Row() : (Row) convertView.getTag();
            AppEntry app = apps.get(position);
            boolean locked = Prefs.isLocked(MainActivity.this, app.pkg);
            row.icon.setImageDrawable(app.icon);
            row.name.setText(app.label);
            row.state.setText(locked ? "🔒 Protegida con PIN" : "Sin proteger");
            row.state.setTextColor(locked ? GREEN : 0xFF777777);
            row.check.setChecked(locked);
            row.root.setBackgroundColor(locked ? GREEN_BG : Color.WHITE);
            return row.root;
        }
    }

    private final class Row {
        final LinearLayout root;
        final ImageView icon;
        final TextView name;
        final TextView state;
        final CheckBox check;

        Row() {
            root = new LinearLayout(MainActivity.this);
            root.setOrientation(LinearLayout.HORIZONTAL);
            root.setGravity(Gravity.CENTER_VERTICAL);
            root.setMinimumHeight(dp(80));
            root.setPadding(dp(16), dp(10), dp(16), dp(10));

            icon = new ImageView(MainActivity.this);
            root.addView(icon, new LinearLayout.LayoutParams(dp(52), dp(52)));

            LinearLayout texts = new LinearLayout(MainActivity.this);
            texts.setOrientation(LinearLayout.VERTICAL);
            texts.setPadding(dp(16), 0, dp(8), 0);
            name = text(21, true);
            state = text(16, false);
            texts.addView(name);
            texts.addView(state);
            root.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            check = new CheckBox(MainActivity.this);
            check.setClickable(false);
            check.setFocusable(false);
            check.setScaleX(1.6f);
            check.setScaleY(1.6f);
            LinearLayout.LayoutParams checkLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            checkLp.rightMargin = dp(8);
            root.addView(check, checkLp);

            root.setTag(this);
        }
    }

    // ---------------- Utilidades ----------------

    private TextView text(float sp, boolean bold) {
        TextView t = new TextView(this);
        t.setTextColor(TEXT);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private Button bigButton(String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        b.setMinHeight(dp(64));
        return b;
    }

    private LinearLayout.LayoutParams buttonLp() {
        LinearLayout.LayoutParams lp = matchWrap();
        lp.topMargin = dp(10);
        return lp;
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
