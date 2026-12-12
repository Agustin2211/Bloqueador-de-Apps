package app.bloqueador;

import android.animation.ObjectAnimator;
import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Teclado numérico grande y de alto contraste, pensado para personas mayores. */
public abstract class PinPadActivity extends Activity {
    static final int BG = 0xFF0B2540;
    static final int KEY = 0xFF1E4D7B;
    static final int KEY_PRESSED = 0xFF4A8AD4;
    static final int INFO = 0xFFFFE082;
    static final int ERROR = 0xFFFF8A80;

    private static final String DEL = "DEL";
    private static final String LEFT = "LEFT";

    protected ImageView iconView;
    protected TextView titleView;
    protected TextView messageView;
    private LinearLayout dotsView;
    private final View[] dots = new View[Prefs.PIN_LENGTH];

    private final StringBuilder entered = new StringBuilder();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean inputBlocked;

    /** Se llama cuando se completaron los 4 números. */
    protected abstract void onPinEntered(String pin);

    /** Texto del botón de abajo a la izquierda, o null para no mostrarlo. */
    protected abstract String leftKeyLabel();

    protected abstract void onLeftKey();

    /** Mensaje que se muestra normalmente debajo del título. */
    protected String defaultMessage() {
        return "";
    }

    /** Si los intentos fallidos cuentan para la espera de 30 segundos. */
    protected boolean usesLockout() {
        return true;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        setContentView(buildUi());
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (usesLockout() && Prefs.lockoutRemainingMs(this) > 0) startLockoutCountdown();
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(countdown);
    }

    // ---------------- Interfaz ----------------

    private View buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setPadding(dp(16), dp(20), dp(16), dp(16));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.VERTICAL);
        top.setGravity(Gravity.CENTER);
        root.addView(top, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 4f));

        iconView = new ImageView(this);
        iconView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(dp(64), dp(64));
        iconLp.gravity = Gravity.CENTER_HORIZONTAL;
        top.addView(iconView, iconLp);

        titleView = text(24, true);
        titleView.setPadding(0, dp(10), 0, dp(6));
        top.addView(titleView, wrap());

        messageView = text(20, false);
        messageView.setTextColor(INFO);
        messageView.setMinLines(2);
        top.addView(messageView, wrap());

        dotsView = new LinearLayout(this);
        dotsView.setOrientation(LinearLayout.HORIZONTAL);
        dotsView.setGravity(Gravity.CENTER);
        for (int i = 0; i < dots.length; i++) {
            View dot = new View(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(24), dp(24));
            lp.setMargins(dp(10), 0, dp(10), 0);
            dotsView.addView(dot, lp);
            dots[i] = dot;
        }
        LinearLayout.LayoutParams dotsLp = wrap();
        dotsLp.topMargin = dp(10);
        top.addView(dotsView, dotsLp);
        updateDots();

        LinearLayout pad = new LinearLayout(this);
        pad.setOrientation(LinearLayout.VERTICAL);
        root.addView(pad, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 6f));

        String[][] keys = {
                {"1", "2", "3"},
                {"4", "5", "6"},
                {"7", "8", "9"},
                {LEFT, "0", DEL},
        };
        for (String[] rowKeys : keys) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            pad.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
            for (String key : rowKeys) {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
                lp.setMargins(dp(6), dp(6), dp(6), dp(6));
                row.addView(makeKey(key), lp);
            }
        }
        return root;
    }

    private View makeKey(final String key) {
        if (LEFT.equals(key) && leftKeyLabel() == null) return new View(this);

        TextView k = text(34, true);
        k.setBackground(keyBackground());
        k.setClickable(true);
        k.setFocusable(true);
        k.setTextColor(Color.WHITE);
        if (DEL.equals(key)) {
            k.setText("Borrar");
            k.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
            k.setOnClickListener(v -> onDelete());
        } else if (LEFT.equals(key)) {
            k.setText(leftKeyLabel());
            k.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
            k.setOnClickListener(v -> onLeftKey());
        } else {
            k.setText(key);
            k.setOnClickListener(v -> onDigit(key));
        }
        return k;
    }

    private StateListDrawable keyBackground() {
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_pressed}, rounded(KEY_PRESSED));
        states.addState(new int[]{}, rounded(KEY));
        return states;
    }

    private GradientDrawable rounded(int color) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(18));
        return d;
    }

    private void updateDots() {
        for (int i = 0; i < dots.length; i++) {
            GradientDrawable d = new GradientDrawable();
            d.setShape(GradientDrawable.OVAL);
            d.setStroke(dp(3), Color.WHITE);
            d.setColor(i < entered.length() ? Color.WHITE : Color.TRANSPARENT);
            dots[i].setBackground(d);
        }
    }

    // ---------------- Entrada ----------------

    private void onDigit(String digit) {
        if (inputBlocked) return;
        if (usesLockout() && Prefs.lockoutRemainingMs(this) > 0) {
            startLockoutCountdown();
            return;
        }
        if (entered.length() >= Prefs.PIN_LENGTH) return;
        entered.append(digit);
        updateDots();
        if (entered.length() == Prefs.PIN_LENGTH) {
            inputBlocked = true;
            final String pin = entered.toString();
            // Pequeña pausa para que se vea el cuarto puntito lleno.
            handler.postDelayed(() -> {
                inputBlocked = false;
                entered.setLength(0);
                updateDots();
                onPinEntered(pin);
            }, 150);
        }
    }

    private void onDelete() {
        if (inputBlocked || entered.length() == 0) return;
        entered.setLength(entered.length() - 1);
        updateDots();
    }

    /** Verifica el PIN y lleva la cuenta de errores. */
    protected boolean checkPinWithLockout(String pin) {
        if (Prefs.checkPin(this, pin)) {
            Prefs.resetFailures(this);
            return true;
        }
        if (Prefs.registerFailure(this)) {
            vibrate();
            shake();
            startLockoutCountdown();
        } else {
            showError("PIN incorrecto.\nProbá de nuevo.");
        }
        return false;
    }

    private final Runnable countdown = new Runnable() {
        @Override
        public void run() {
            long ms = Prefs.lockoutRemainingMs(PinPadActivity.this);
            if (ms <= 0) {
                showInfo(defaultMessage());
                return;
            }
            long seconds = (ms + 999) / 1000;
            messageView.setTextColor(ERROR);
            messageView.setText("Demasiados intentos.\nEsperá " + seconds + " segundos.");
            handler.postDelayed(this, 1000);
        }
    };

    private void startLockoutCountdown() {
        handler.removeCallbacks(countdown);
        countdown.run();
    }

    // ---------------- Mensajes ----------------

    protected void showInfo(String msg) {
        messageView.setTextColor(INFO);
        messageView.setText(msg);
    }

    protected void showError(String msg) {
        messageView.setTextColor(ERROR);
        messageView.setText(msg);
        vibrate();
        shake();
    }

    private void shake() {
        ObjectAnimator.ofFloat(dotsView, "translationX", 0, 28, -28, 20, -20, 10, -10, 0)
                .setDuration(450)
                .start();
    }

    private void vibrate() {
        Vibrator v = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        if (v != null && v.hasVibrator()) {
            v.vibrate(VibrationEffect.createOneShot(250, VibrationEffect.DEFAULT_AMPLITUDE));
        }
    }

    // ---------------- Utilidades ----------------

    protected TextView text(float sp, boolean bold) {
        TextView t = new TextView(this);
        t.setTextColor(Color.WHITE);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setGravity(Gravity.CENTER);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private LinearLayout.LayoutParams wrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    protected int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
