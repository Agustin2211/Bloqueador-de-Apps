package app.bloqueador;

import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.PowerManager;

/** Aparece encima de una app protegida y pide el PIN. */
public class LockActivity extends PinPadActivity {
    static final String EXTRA_PACKAGE = "app.bloqueador.PACKAGE";

    private String target;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        handleIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntent(intent);
    }

    private void handleIntent(Intent intent) {
        target = intent.getStringExtra(EXTRA_PACKAGE);
        if (target == null) {
            finish();
            return;
        }
        CharSequence label = "esta app";
        PackageManager pm = getPackageManager();
        try {
            ApplicationInfo info = pm.getApplicationInfo(target, 0);
            label = pm.getApplicationLabel(info);
            iconView.setImageDrawable(pm.getApplicationIcon(info));
        } catch (PackageManager.NameNotFoundException e) {
            iconView.setImageDrawable(null);
        }
        titleView.setText("Para abrir " + label + "\ningresá tu PIN");
        showInfo(defaultMessage());
    }

    @Override
    protected String defaultMessage() {
        return "Tocá los números de tu PIN";
    }

    @Override
    protected void onResume() {
        super.onResume();
        LockState.lockShowingFor = target;
    }

    @Override
    protected void onPause() {
        super.onPause();
        LockState.lockShowingFor = null;
    }

    @Override
    protected void onStop() {
        super.onStop();
        // Si la persona se fue a otra app con la pantalla prendida, cerramos el teclado.
        // Si se apagó la pantalla, lo dejamos para que siga tapando la app protegida.
        PowerManager power = (PowerManager) getSystemService(POWER_SERVICE);
        if (!isFinishing() && power != null && power.isInteractive()) finish();
    }

    @Override
    protected void onPinEntered(String pin) {
        if (checkPinWithLockout(pin)) {
            LockState.unlockedPackage = target;
            finish();
            overridePendingTransition(0, 0);
        }
    }

    @Override
    protected String leftKeyLabel() {
        return "Salir";
    }

    @Override
    protected void onLeftKey() {
        goHome();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        goHome();
    }

    private void goHome() {
        Intent home = new Intent(Intent.ACTION_MAIN);
        home.addCategory(Intent.CATEGORY_HOME);
        home.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(home);
        finish();
    }
}
