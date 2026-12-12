package app.bloqueador;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** Guarda el PIN (nunca en texto plano), la lista de apps protegidas y los intentos fallidos. */
final class Prefs {
    static final int PIN_LENGTH = 4;
    static final int MAX_ATTEMPTS = 5;
    static final long LOCKOUT_MS = 30_000;

    private static final String FILE = "bloqueador";
    private static final String KEY_HASH = "pin_hash";
    private static final String KEY_SALT = "pin_salt";
    private static final String KEY_LOCKED = "locked_apps";
    private static final String KEY_FAILS = "fails";
    private static final String KEY_LOCKOUT_UNTIL = "lockout_until";

    private Prefs() {}

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    // ---- PIN ----

    static boolean hasPin(Context c) {
        return sp(c).contains(KEY_HASH);
    }

    static void setPin(Context c, String pin) {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        sp(c).edit()
                .putString(KEY_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
                .putString(KEY_HASH, Base64.encodeToString(hash(pin, salt), Base64.NO_WRAP))
                .apply();
    }

    static boolean checkPin(Context c, String pin) {
        String salt = sp(c).getString(KEY_SALT, null);
        String stored = sp(c).getString(KEY_HASH, null);
        if (salt == null || stored == null) return false;
        byte[] expected = Base64.decode(stored, Base64.NO_WRAP);
        byte[] actual = hash(pin, Base64.decode(salt, Base64.NO_WRAP));
        return MessageDigest.isEqual(expected, actual);
    }

    private static byte[] hash(String pin, byte[] salt) {
        try {
            PBEKeySpec spec = new PBEKeySpec(pin.toCharArray(), salt, 10_000, 256);
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(spec).getEncoded();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    // ---- Apps protegidas ----

    static Set<String> getLocked(Context c) {
        return new HashSet<>(sp(c).getStringSet(KEY_LOCKED, Collections.<String>emptySet()));
    }

    static boolean isLocked(Context c, String pkg) {
        return sp(c).getStringSet(KEY_LOCKED, Collections.<String>emptySet()).contains(pkg);
    }

    static void setLocked(Context c, String pkg, boolean locked) {
        Set<String> set = getLocked(c);
        if (locked) set.add(pkg); else set.remove(pkg);
        sp(c).edit().putStringSet(KEY_LOCKED, set).apply();
    }

    // ---- Intentos fallidos ----

    static long lockoutRemainingMs(Context c) {
        long until = sp(c).getLong(KEY_LOCKOUT_UNTIL, 0);
        long now = System.currentTimeMillis();
        // Si alguien atrasa el reloj, el bloqueo no queda para siempre.
        if (until - now > LOCKOUT_MS) return LOCKOUT_MS;
        return Math.max(0, until - now);
    }

    /** Devuelve true si con este error se llegó al máximo y hay que esperar. */
    static boolean registerFailure(Context c) {
        int fails = sp(c).getInt(KEY_FAILS, 0) + 1;
        if (fails >= MAX_ATTEMPTS) {
            sp(c).edit()
                    .putInt(KEY_FAILS, 0)
                    .putLong(KEY_LOCKOUT_UNTIL, System.currentTimeMillis() + LOCKOUT_MS)
                    .apply();
            return true;
        }
        sp(c).edit().putInt(KEY_FAILS, fails).apply();
        return false;
    }

    static void resetFailures(Context c) {
        sp(c).edit().putInt(KEY_FAILS, 0).putLong(KEY_LOCKOUT_UNTIL, 0).apply();
    }
}
