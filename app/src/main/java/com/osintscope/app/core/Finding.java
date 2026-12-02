package com.osintscope.app.core;

import java.util.LinkedHashMap;

/** One result line shown to the investigator. */
public final class Finding {
    public final String category;
    public final String title;
    public final String detail;
    public final String url;
    public final String source;
    /** Optional alternative links (e.g. same search on several engines). */
    public final LinkedHashMap<String, String> alts = new LinkedHashMap<>();

    public Finding(String category, String title, String detail, String url, String source) {
        this.category = category;
        this.title = title == null ? "" : title;
        this.detail = detail == null ? "" : detail;
        this.url = url;
        this.source = source == null ? "" : source;
    }
}
