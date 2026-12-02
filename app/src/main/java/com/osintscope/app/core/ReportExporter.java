package com.osintscope.app.core;

import android.content.Context;
import android.text.TextUtils;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ArrayList;

/** Writes a self-contained HTML investigation report with an integrity hash. */
public final class ReportExporter {
    private ReportExporter() {
    }

    private static String e(String s) {
        return TextUtils.htmlEncode(s == null ? "" : s);
    }

    public static File write(Context c, String query, QueryType type, boolean deep, List<Finding> findings)
            throws IOException {
        File dir = new File(c.getCacheDir(), "reports");
        if (!dir.exists() && !dir.mkdirs()) throw new IOException("Cannot create report folder");
        File[] old = dir.listFiles();
        if (old != null) for (File f : old) //noinspection ResultOfMethodCallIgnored
            f.delete();

        Date now = new Date();
        String stamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(now);
        File out = new File(dir, "osint_report_" + stamp + ".html");

        StringBuilder canon = new StringBuilder();
        Map<String, List<Finding>> groups = new LinkedHashMap<>();
        for (Finding f : findings) {
            canon.append(f.category).append('|').append(f.title).append('|').append(f.detail).append('|')
                    .append(f.url).append('\n');
            List<Finding> g = groups.get(f.category);
            if (g == null) {
                g = new ArrayList<>();
                groups.put(f.category, g);
            }
            g.add(f);
        }

        StringBuilder h = new StringBuilder(8192);
        h.append("<!DOCTYPE html><html><head><meta charset=\"utf-8\">")
                .append("<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">")
                .append("<title>OSINT report</title><style>")
                .append("body{font-family:system-ui,sans-serif;background:#0b1220;color:#e6edf7;margin:0;padding:20px}")
                .append("h1{color:#00e5c3;margin:0 0 6px}h2{color:#00e5c3;border-bottom:1px solid #243452;padding-bottom:4px;margin-top:28px}")
                .append(".meta{color:#8fa3bf;font-size:13px;line-height:1.6}.card{background:#121c2e;border:1px solid #243452;")
                .append("border-radius:10px;padding:10px 14px;margin:10px 0}.t{font-weight:700}")
                .append("pre{white-space:pre-wrap;word-break:break-word;color:#8fa3bf;margin:6px 0;font-family:inherit;font-size:13px}")
                .append("a{color:#00e5c3;word-break:break-all}.s{color:#8fa3bf;font-size:11px}")
                .append("</style></head><body><h1>OSINT Scope report</h1><div class=\"meta\">")
                .append("Target: <b>").append(e(query)).append("</b><br>")
                .append("Type: ").append(e(type.label)).append(" · Mode: ").append(deep ? "Deep" : "Quick").append("<br>")
                .append("Generated: ").append(e(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(now))).append("<br>")
                .append("Findings: ").append(findings.size()).append("<br>")
                .append("SHA-256 of findings: ").append(U.sha256(canon.toString())).append("<br>")
                .append("Automated collection of public information. Results are leads, not proof; verify manually.")
                .append("</div>");

        for (Map.Entry<String, List<Finding>> en : groups.entrySet()) {
            h.append("<h2>").append(e(en.getKey())).append(" (").append(en.getValue().size()).append(")</h2>");
            for (Finding f : en.getValue()) {
                h.append("<div class=\"card\"><div class=\"t\">").append(e(f.title)).append("</div>");
                if (!f.detail.isEmpty()) h.append("<pre>").append(e(f.detail)).append("</pre>");
                if (f.url != null && (f.url.startsWith("https://") || f.url.startsWith("http://"))) {
                    h.append("<a href=\"").append(e(f.url)).append("\" rel=\"noreferrer noopener\">").append(e(f.url)).append("</a>");
                }
                h.append("<div class=\"s\">").append(e(f.source)).append("</div></div>");
            }
        }
        h.append("</body></html>");

        try (FileOutputStream fo = new FileOutputStream(out)) {
            fo.write(h.toString().getBytes(StandardCharsets.UTF_8));
        }
        return out;
    }
}
