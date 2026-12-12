package app.bloqueador;

import android.os.Bundle;
import android.widget.Toast;

/** Elegir un PIN nuevo (se pide dos veces para confirmar). */
public class SetupPinActivity extends PinPadActivity {
    private String first;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        iconView.setImageDrawable(getPackageManager().getApplicationIcon(getApplicationInfo()));
        askFirst();
        showInfo(defaultMessage());
    }

    private void askFirst() {
        first = null;
        titleView.setText("Elegí un PIN\nde " + Prefs.PIN_LENGTH + " números");
    }

    @Override
    protected String defaultMessage() {
        return "Anotalo en un lugar seguro";
    }

    @Override
    protected boolean usesLockout() {
        return false;
    }

    @Override
    protected void onPinEntered(String pin) {
        if (first == null) {
            first = pin;
            titleView.setText("Repetí el mismo PIN\npara confirmar");
            showInfo("");
        } else if (first.equals(pin)) {
            Prefs.setPin(this, pin);
            Prefs.resetFailures(this);
            Toast.makeText(this, "PIN guardado", Toast.LENGTH_LONG).show();
            setResult(RESULT_OK);
            finish();
        } else {
            askFirst();
            showError("Los PIN no coinciden.\nEmpezá de nuevo.");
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
