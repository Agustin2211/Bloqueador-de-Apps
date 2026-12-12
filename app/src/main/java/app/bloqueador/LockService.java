package app.bloqueador;

import android.accessibilityservice.AccessibilityService;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Build;
import android.view.accessibility.AccessibilityEvent;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Se entera de qué app pasa a estar en pantalla y, si es una app protegida,
 * muestra el teclado del PIN encima.
 */
public class LockService extends AccessibilityService {

    /** Para cada paquete: true si es una app "de verdad" (con ícono) o la pantalla de inicio. */
    private final Map<String, Boolean> appCache = new HashMap<>();
    private final Set<String> homePackages = new HashSet<>();
    private final Set<String> keyboardPackages = new HashSet<>();

    private final BroadcastReceiver screenOffReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String unlocked = LockState.unlockedPackage;
            LockState.unlockedPackage = null;
            appCache.clear();
            refreshSystemPackages();
            // La app protegida quedó abierta: ponemos el PIN encima ya mismo,
            // así al prender la pantalla no se ve lo que había.
            if (unlocked != null && Prefs.hasPin(context) && Prefs.isLocked(context, unlocked)) {
                showLock(unlocked);
            }
        }
    };

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        refreshSystemPackages();
        IntentFilter filter = new IntentFilter(Intent.ACTION_SCREEN_OFF);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(screenOffReceiver, filter, Context.RECEIVER_EXPORTED);
        } else {
            registerReceiver(screenOffReceiver, filter);
        }
    }

    @Override
    public void onDestroy() {
        try {
            unregisterReceiver(screenOffReceiver);
        } catch (IllegalArgumentException ignored) {
            // No estaba registrado.
        }
        super.onDestroy();
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null || event.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return;
        CharSequence cs = event.getPackageName();
        if (cs == null) return;
        String pkg = cs.toString();

        // Ignoramos nuestra propia pantalla, la barra de notificaciones y el teclado.
        if (pkg.equals(getPackageName()) || pkg.equals("com.android.systemui")
                || keyboardPackages.contains(pkg)) {
            return;
        }
        // Ventanitas del sistema (permisos, Google Play Services, etc.) no cuentan como cambiar de app.
        if (!isRealApp(pkg)) return;

        if (pkg.equals(LockState.unlockedPackage)) return; // ya puso el PIN y sigue en esa app

        // Cambió de app: la que estaba desbloqueada se vuelve a bloquear.
        LockState.unlockedPackage = null;

        if (Prefs.hasPin(this) && Prefs.isLocked(this, pkg) && !pkg.equals(LockState.lockShowingFor)) {
            showLock(pkg);
        }
    }

    private void showLock(String pkg) {
        Intent intent = new Intent(this, LockActivity.class);
        intent.putExtra(LockActivity.EXTRA_PACKAGE, pkg);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
                | Intent.FLAG_ACTIVITY_NO_ANIMATION);
        startActivity(intent);
    }

    private boolean isRealApp(String pkg) {
        if (homePackages.contains(pkg)) return true;
        Boolean cached = appCache.get(pkg);
        if (cached == null) {
            cached = getPackageManager().getLaunchIntentForPackage(pkg) != null;
            appCache.put(pkg, cached);
        }
        return cached;
    }

    private void refreshSystemPackages() {
        PackageManager pm = getPackageManager();
        homePackages.clear();
        Intent home = new Intent(Intent.ACTION_MAIN);
        home.addCategory(Intent.CATEGORY_HOME);
        for (ResolveInfo ri : pm.queryIntentActivities(home, 0)) {
            homePackages.add(ri.activityInfo.packageName);
        }
        keyboardPackages.clear();
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null) {
            for (InputMethodInfo info : imm.getInputMethodList()) {
                keyboardPackages.add(info.getPackageName());
            }
        }
    }

    @Override
    public void onInterrupt() {
        // Nada que hacer.
    }
}
