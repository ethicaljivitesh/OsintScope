package com.osintscope.app;

import android.app.KeyguardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.SystemClock;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.osintscope.app.core.HistoryDb;
import com.osintscope.app.core.Prefs;
import com.osintscope.app.core.QueryClassifier;
import com.osintscope.app.core.QueryType;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

public class MainActivity extends BaseActivity {
    private static final long RELOCK_MS = 60_000;
    private static long unlockedAt = 0;

    private boolean lockInProgress;
    private ActivityResultLauncher<Intent> lockLauncher;
    private View rootView;
    private TextInputEditText input;
    private TextInputLayout inputLayout;
    private Chip chipType;
    private ChipGroup modeGroup;
    private TextView tvEmpty;
    private final List<HistoryDb.Item> items = new ArrayList<>();
    private HistoryAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        rootView = findViewById(R.id.root);
        input = findViewById(R.id.input);
        inputLayout = findViewById(R.id.inputLayout);
        chipType = findViewById(R.id.chipType);
        modeGroup = findViewById(R.id.modeGroup);
        tvEmpty = findViewById(R.id.tvEmptyHistory);

        RecyclerView rv = findViewById(R.id.history);
        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter = new HistoryAdapter();
        rv.setAdapter(adapter);

        findViewById(R.id.btnSettings).setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
        findViewById(R.id.btnScan).setOnClickListener(v -> startScan());
        input.setOnEditorActionListener((v, actionId, e) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                startScan();
                return true;
            }
            return false;
        });
        input.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                inputLayout.setError(null);
                QueryClassifier.Parsed p = QueryClassifier.parse(s.toString());
                chipType.setText(p.query.isEmpty() ? getString(R.string.detected_none)
                        : getString(R.string.detected_prefix, p.type.label));
            }
        });

        lockLauncher = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), r -> {
            lockInProgress = false;
            if (r.getResultCode() == RESULT_OK) {
                unlockedAt = SystemClock.elapsedRealtime();
                rootView.setVisibility(View.VISIBLE);
            } else {
                finish();
            }
        });

        if (!Prefs.bool(this, Prefs.ACK, false)) {
            new MaterialAlertDialogBuilder(this)
                    .setTitle(R.string.disclaimer_title)
                    .setMessage(R.string.disclaimer_msg)
                    .setCancelable(false)
                    .setPositiveButton(R.string.disclaimer_ok,
                            (d, w) -> Prefs.get(this).edit().putBoolean(Prefs.ACK, true).apply())
                    .show();
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        checkLock();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshHistory();
    }

    private void checkLock() {
        if (lockInProgress) return;
        if (!Prefs.bool(this, Prefs.LOCK, false)) {
            rootView.setVisibility(View.VISIBLE);
            return;
        }
        boolean recent = unlockedAt != 0 && SystemClock.elapsedRealtime() - unlockedAt < RELOCK_MS;
        KeyguardManager km = (KeyguardManager) getSystemService(Context.KEYGUARD_SERVICE);
        if (recent || km == null || !km.isDeviceSecure()) {
            rootView.setVisibility(View.VISIBLE);
            return;
        }
        Intent i = km.createConfirmDeviceCredentialIntent(getString(R.string.lock_title), getString(R.string.lock_desc));
        if (i == null) {
            rootView.setVisibility(View.VISIBLE);
            return;
        }
        rootView.setVisibility(View.INVISIBLE);
        lockInProgress = true;
        lockLauncher.launch(i);
    }

    private void refreshHistory() {
        items.clear();
        if (Prefs.bool(this, Prefs.HISTORY, true)) {
            HistoryDb db = new HistoryDb(this);
            items.addAll(db.list());
        }
        adapter.notifyDataSetChanged();
        tvEmpty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void startScan() {
        String raw = input.getText() == null ? "" : input.getText().toString();
        QueryClassifier.Parsed p = QueryClassifier.parse(raw);
        if (p.query.isEmpty()) {
            inputLayout.setError(getString(R.string.err_empty));
            return;
        }
        if (p.query.length() > 200) {
            inputLayout.setError(getString(R.string.err_long));
            return;
        }
        launch(p.query, p.type, modeGroup.getCheckedChipId() == R.id.chipDeep);
    }

    private void launch(String query, QueryType type, boolean deep) {
        startActivity(new Intent(this, ScanActivity.class)
                .putExtra(ScanActivity.EXTRA_QUERY, query)
                .putExtra(ScanActivity.EXTRA_TYPE, type.name())
                .putExtra(ScanActivity.EXTRA_DEEP, deep));
    }

    private final class HistoryAdapter extends RecyclerView.Adapter<HistoryAdapter.VH> {
        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup p, int t) {
            return new VH(LayoutInflater.from(p.getContext()).inflate(R.layout.item_history, p, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int pos) {
            HistoryDb.Item it = items.get(pos);
            String label = it.type;
            try {
                label = QueryType.valueOf(it.type).label;
            } catch (IllegalArgumentException ignored) {
                // keep raw
            }
            h.q.setText(it.query);
            h.meta.setText(label + " · " + it.count + " findings · "
                    + DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(new Date(it.ts)));
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        final class VH extends RecyclerView.ViewHolder {
            final TextView q, meta;

            VH(@NonNull View v) {
                super(v);
                q = v.findViewById(R.id.tvQuery);
                meta = v.findViewById(R.id.tvMeta);
                v.setOnClickListener(x -> {
                    int p = getBindingAdapterPosition();
                    if (p == RecyclerView.NO_POSITION) return;
                    HistoryDb.Item it = items.get(p);
                    try {
                        launch(it.query, QueryType.valueOf(it.type), modeGroup.getCheckedChipId() == R.id.chipDeep);
                    } catch (IllegalArgumentException e) {
                        Toast.makeText(MainActivity.this, R.string.err_empty, Toast.LENGTH_SHORT).show();
                    }
                });
            }
        }
    }
}
