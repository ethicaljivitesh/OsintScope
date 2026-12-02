package com.osintscope.app;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.osintscope.app.core.Finding;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

public final class ResultAdapter extends RecyclerView.Adapter<ResultAdapter.VH> {
    final List<Finding> all = new ArrayList<>();
    private final List<Finding> shown = new ArrayList<>();
    private String filter = "All";

    private boolean matches(Finding f) {
        return "All".equals(filter) || filter.equals(f.category);
    }

    void add(Finding f) {
        all.add(f);
        if (matches(f)) {
            shown.add(f);
            notifyItemInserted(shown.size() - 1);
        }
    }

    void setFilter(String f) {
        filter = f;
        rebuild();
    }

    void sort(Comparator<Finding> c) {
        Collections.sort(all, c);
        rebuild();
    }

    int shownCount() {
        return shown.size();
    }

    private void rebuild() {
        shown.clear();
        for (Finding f : all) if (matches(f)) shown.add(f);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup p, int viewType) {
        return new VH(LayoutInflater.from(p.getContext()).inflate(R.layout.item_result, p, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int pos) {
        Finding f = shown.get(pos);
        h.cat.setText(f.category);
        h.title.setText(f.title);
        h.detail.setText(f.detail);
        h.detail.setVisibility(f.detail.isEmpty() ? View.GONE : View.VISIBLE);
        h.url.setText(f.alts.isEmpty() ? f.url : "Tap to choose a search engine");
        h.url.setVisibility(f.url == null ? View.GONE : View.VISIBLE);
        h.source.setText(f.source);
    }

    @Override
    public int getItemCount() {
        return shown.size();
    }

    final class VH extends RecyclerView.ViewHolder {
        final TextView cat, title, detail, url, source;

        VH(@NonNull View v) {
            super(v);
            cat = v.findViewById(R.id.tvCat);
            title = v.findViewById(R.id.tvTitle);
            detail = v.findViewById(R.id.tvDetail);
            url = v.findViewById(R.id.tvUrl);
            source = v.findViewById(R.id.tvSource);
            v.setOnClickListener(x -> {
                int p = getBindingAdapterPosition();
                if (p == RecyclerView.NO_POSITION) return;
                click(x.getContext(), shown.get(p));
            });
            v.setOnLongClickListener(x -> {
                int p = getBindingAdapterPosition();
                if (p == RecyclerView.NO_POSITION) return true;
                Finding f = shown.get(p);
                Ui.copy(x.getContext(), f.title, f.title + "\n" + f.detail + (f.url != null ? "\n" + f.url : ""));
                return true;
            });
        }
    }

    private static void click(Context c, Finding f) {
        if (!f.alts.isEmpty()) {
            final List<String> names = new ArrayList<>();
            final List<String> urls = new ArrayList<>();
            for (Map.Entry<String, String> e : f.alts.entrySet()) {
                names.add(e.getKey());
                urls.add(e.getValue());
            }
            new MaterialAlertDialogBuilder(c)
                    .setTitle(R.string.open_with)
                    .setItems(names.toArray(new String[0]), (d, i) -> Ui.open(c, urls.get(i)))
                    .show();
        } else if (f.url != null) {
            Ui.open(c, f.url);
        } else {
            Ui.copy(c, f.title, f.title + "\n" + f.detail);
        }
    }
}
