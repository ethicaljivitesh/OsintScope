package com.osintscope.app.core;

import android.content.Context;

import java.net.URL;
import java.util.Locale;

public final class ScanContext {
    public final Context app;
    public final String query;
    public final QueryType type;
    public final boolean deep;
    private final ScanEngine engine;

    ScanContext(Context app, String query, QueryType type, boolean deep, ScanEngine engine) {
        this.app = app;
        this.query = query;
        this.type = type;
        this.deep = deep;
        this.engine = engine;
    }

    public boolean cancelled() {
        return engine.isCancelled();
    }

    /** Host name for DOMAIN / URL queries. */
    public String host() {
        String q = query.trim();
        if (type == QueryType.URL) {
            try {
                String h = new URL(q).getHost();
                if (h != null && !h.isEmpty()) return h.toLowerCase(Locale.ROOT);
            } catch (Exception ignored) {
                // fall through
            }
        }
        return q.toLowerCase(Locale.ROOT);
    }
}
