package com.osintscope.app;

import android.os.Bundle;
import android.widget.Toast;

import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.osintscope.app.core.HistoryDb;
import com.osintscope.app.core.Prefs;

import java.util.Locale;

public class SettingsActivity extends BaseActivity {
    private TextInputEditText etKey, etCx, etRegion;
    private TextInputLayout regionLayout;
    private MaterialSwitch swSecure, swLock, swHistory;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);
        etKey = findViewById(R.id.etKey);
        etCx = findViewById(R.id.etCx);
        etRegion = findViewById(R.id.etRegion);
        regionLayout = findViewById(R.id.regionLayout);
        swSecure = findViewById(R.id.swSecure);
        swLock = findViewById(R.id.swLock);
        swHistory = findViewById(R.id.swHistory);

        etKey.setText(Prefs.str(this, Prefs.GOOGLE_KEY, ""));
        etCx.setText(Prefs.str(this, Prefs.GOOGLE_CX, ""));
        etRegion.setText(Prefs.str(this, Prefs.REGION, "IN"));
        swSecure.setChecked(Prefs.bool(this, Prefs.SECURE, true));
        swLock.setChecked(Prefs.bool(this, Prefs.LOCK, false));
        swHistory.setChecked(Prefs.bool(this, Prefs.HISTORY, true));

        findViewById(R.id.btnSave).setOnClickListener(v -> save());
        findViewById(R.id.btnClear).setOnClickListener(v -> {
            new HistoryDb(this).clear();
            Toast.makeText(this, R.string.history_cleared, Toast.LENGTH_SHORT).show();
        });
    }

    private static String text(TextInputEditText e) {
        return e.getText() == null ? "" : e.getText().toString().trim();
    }

    private void save() {
        String region = text(etRegion).toUpperCase(Locale.ROOT);
        if (!region.matches("[A-Z]{2}")) {
            regionLayout.setError(getString(R.string.bad_region));
            return;
        }
        regionLayout.setError(null);
        Prefs.get(this).edit()
                .putString(Prefs.GOOGLE_KEY, text(etKey))
                .putString(Prefs.GOOGLE_CX, text(etCx))
                .putString(Prefs.REGION, region)
                .putBoolean(Prefs.SECURE, swSecure.isChecked())
                .putBoolean(Prefs.LOCK, swLock.isChecked())
                .putBoolean(Prefs.HISTORY, swHistory.isChecked())
                .apply();
        Toast.makeText(this, R.string.saved, Toast.LENGTH_SHORT).show();
        finish();
    }
}
