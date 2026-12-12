package app.bloqueador;

import android.os.Bundle;

/** Pide el PIN antes de entrar a la configuración del bloqueador. */
public class VerifyPinActivity extends PinPadActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        iconView.setImageDrawable(getPackageManager().getApplicationIcon(getApplicationInfo()));
        titleView.setText("Configuración protegida");
        showInfo(defaultMessage());
    }

    @Override
    protected String defaultMessage() {
        return "Ingresá el PIN para entrar";
    }

    @Override
    protected void onPinEntered(String pin) {
        if (checkPinWithLockout(pin)) {
            setResult(RESULT_OK);
            finish();
        }
    }

    @Override
    protected String leftKeyLabel() {
        return "Cancelar";
    }

    @Override
    protected void onLeftKey() {
        setResult(RESULT_CANCELED);
        finish();
    }
}
