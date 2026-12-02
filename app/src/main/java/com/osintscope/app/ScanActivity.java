package com.osintscope.app;

import android.content.ClipData;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.FileProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.osintscope.app.core.Finding;
import com.osintscope.app.core.HistoryDb;
import com.osintscope.app.core.Prefs;
import com.osintscope.app.core.QueryType;
import com.osintscope.app.core.ReportExporter;
import com.osintscope.app.core.ScanEngine;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class ScanActivity extends BaseActivity implements ScanEngine.Listener {
    public static final String EXTRA_QUERY = "q";
    public static final String EXTRA_TYPE = "t";
    public static final String EXTRA_DEEP = "d";

    private static final List<String> ORDER = Arrays.asList("Profiles", "Google", "Web", "Email", "Phone",
            "Domain", "Network", "Reference", "Archive", "Social", "Links", "Dorks");

    private ScanEngine engine;
    private ResultAdapter adapter;
    private LinearProgressIndicator progress;
    private TextView tvStatus, tvEmpty;
    private ChipGroup chipGroup;
    private final Map<String, Chip> chips = new HashMap<>();
    private final Map<String, Integer> counts = new LinkedHashMap<>();
    private final Map<String, String> moduleStatus = new LinkedHashMap<>();
    private String query;
    private QueryType type;
    private boolean deep;
    private int total, done;
    private boolean finished, stopped;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_scan);

        String q = getIntent().getStringExtra(EXTRA_QUERY);
        query = q == null ? "" : q;
        try {
            type = QueryType.valueOf(String.valueOf(getIntent().getStringExtra(EXTRA_TYPE)));
        } catch (IllegalArgumentException e) {
            type = QueryType.KEYWORD;
        }
        deep = getIntent().getBooleanExtra(EXTRA_DEEP, false);
        if (query.isEmpty() || query.length() > 200) {
            finish();
            return;
        }

        ((TextView) findViewById(R.id.tvTitle)).setText(query);
        ((TextView) findViewById(R.id.tvSub)).setText(type.label + " · " + (deep ? "Deep scan" : "Quick scan"));
        progress = findViewById(R.id.progress);
        tvStatus = findViewById(R.id.tvStatus);
        tvEmpty = findViewById(R.id.tvEmpty);
        chipGroup = findViewById(R.id.filterChips);

        RecyclerView rv = findViewById(R.id.list);
        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ResultAdapter();
        rv.setAdapter(adapter);

        addChip("All");
        chipGroup.setOnCheckedStateChangeListener((g, ids) -> {
            if (ids.isEmpty()) return;
            Chip c = g.findViewById(ids.get(0));
            if (c == null) return;
            adapter.setFilter((String) c.getTag());
            updateEmpty();
        });

        findViewById(R.id.btnStop).setOnClickListener(v -> {
            if (!finished) {
                engine.cancel();
                stopped = true;
                finished = true;
                progress.setVisibility(View.GONE);
                refreshStatus();
            }
        });
        findViewById(R.id.btnModules).setOnClickListener(v -> showModules());
        findViewById(R.id.btnExport).setOnClickListener(v -> export());

        engine = new ScanEngine();
        engine.start(this, query, type, deep, this);
        refreshStatus();
    }

    @Override
    protected void onDestroy() {
        if (engine != null) engine.cancel();
        super.onDestroy();
    }

    private void addChip(String key) {
        Chip c = (Chip) getLayoutInflater().inflate(R.layout.chip_filter, chipGroup, false);
        c.setId(View.generateViewId());
        c.setTag(key);
        c.setText(key);
        chipGroup.addView(c);
        chips.put(key, c);
        if (key.equals("All")) c.setChecked(true);
    }

    private void updateChipTexts() {
        Chip all = chips.get("All");
        if (all != null) all.setText("All " + adapter.all.size());
        for (Map.Entry<String, Integer> e : counts.entrySet()) {
            Chip c = chips.get(e.getKey());
            if (c != null) c.setText(e.getKey() + " " + e.getValue());
        }
    }

    private void updateEmpty() {
        tvEmpty.setVisibility(adapter.shownCount() == 0 ? View.VISIBLE : View.GONE);
    }

    private void refreshStatus() {
        if (stopped) {
            tvStatus.setText(getString(R.string.status_stopped, adapter.all.size()));
        } else if (finished) {
            tvStatus.setText(getString(R.string.status_done, adapter.all.size(), total));
        } else {
            tvStatus.setText(getString(R.string.status_running, done, total, adapter.all.size()));
        }
        progress.setMax(Math.max(total, 1));
        progress.setProgressCompat(done, true);
    }

    @Override
    public void onPlan(int totalModules) {
        total = totalModules;
        refreshStatus();
    }

    @Override
    public void onModuleState(String module, int state, String message) {
        String icon;
        switch (state) {
            case ScanEngine.RUNNING: icon = "⏳ "; break;
            case ScanEngine.OK: icon = "✔ "; break;
            case ScanEngine.SKIPPED: icon = "➖ "; break;
            default: icon = "✖ "; break;
        }
        moduleStatus.put(module, icon + module + (message != null ? "\n    " + message : ""));
        if (state != ScanEngine.RUNNING) done++;
        refreshStatus();
    }

    @Override
    public void onFinding(Finding f) {
        adapter.add(f);
        Integer n = counts.get(f.category);
        counts.put(f.category, n == null ? 1 : n + 1);
        if (!chips.containsKey(f.category)) addChip(f.category);
        updateChipTexts();
        updateEmpty();
        refreshStatus();
    }

    @Override
    public void onDone() {
        finished = true;
        progress.setVisibility(View.GONE);
        adapter.sort((a, b) -> {
            int ia = ORDER.indexOf(a.category), ib = ORDER.indexOf(b.category);
            return Integer.compare(ia < 0 ? 99 : ia, ib < 0 ? 99 : ib);
        });
        refreshStatus();
        updateEmpty();
        if (Prefs.bool(this, Prefs.HISTORY, true)) {
            new HistoryDb(this).add(query, type.name(), adapter.all.size());
        }
    }

    private void showModules() {
        StringBuilder sb = new StringBuilder();
        for (String s : moduleStatus.values()) sb.append(s).append("\n\n");
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.module_status)
                .setMessage(sb.toString().trim())
                .setPositiveButton(R.string.close, null)
                .show();
    }

    private void export() {
        if (adapter.all.isEmpty()) {
            Toast.makeText(this, R.string.nothing_export, Toast.LENGTH_SHORT).show();
            return;
        }
        final List<Finding> snapshot = new ArrayList<>(adapter.all);
        new Thread(() -> {
            try {
                File f = ReportExporter.write(getApplicationContext(), query, type, deep, snapshot);
                Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", f);
                runOnUiThread(() -> {
                    Intent send = new Intent(Intent.ACTION_SEND)
                            .setType("text/html")
                            .putExtra(Intent.EXTRA_STREAM, uri)
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    send.setClipData(ClipData.newRawUri("report", uri));
                    startActivity(Intent.createChooser(send, getString(R.string.share_report)));
                });
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this, R.string.export_failed, Toast.LENGTH_LONG).show());
            }
        }, "osint-export").start();
    }
}
