package com.osintscope.app.core;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.security.crypto.EncryptedSharedPreferences;
import androidx.security.crypto.MasterKey;

import java.io.IOException;
import java.security.GeneralSecurityException;

/** Encrypted preferences (AES-256, Android Keystore master key). */
public final class Prefs {
    public static final String GOOGLE_KEY = "google_api_key";
    public static final String GOOGLE_CX = "google_cx";
    public static final String REGION = "phone_region";
    public static final String SECURE = "secure_screen";
    public static final String LOCK = "app_lock";
    public static final String HISTORY = "save_history";
    public static final String ACK = "disclaimer_ack";

    private static volatile SharedPreferences sp;

    private Prefs() {
    }

    public static SharedPreferences get(Context c) {
        if (sp == null) {
            synchronized (Prefs.class) {
                if (sp == null) {
                    Context a = c.getApplicationContext();
                    try {
                        MasterKey key = new MasterKey.Builder(a)
                                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                                .build();
                        sp = EncryptedSharedPreferences.create(a, "osint_secure_prefs", key,
                                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM);
                    } catch (GeneralSecurityException | IOException e) {
                        // Keystore unavailable/corrupt: fall back to private (non-backup) prefs.
                        sp = a.getSharedPreferences("osint_prefs_fallback", Context.MODE_PRIVATE);
                    }
                }
            }
        }
        return sp;
    }

    public static String str(Context c, String k, String d) {
        return get(c).getString(k, d);
    }

    public static boolean bool(Context c, String k, boolean d) {
        return get(c).getBoolean(k, d);
    }
}
