package com.osintscope.app.modules;

import com.osintscope.app.core.Finding;
import com.osintscope.app.core.Http;
import com.osintscope.app.core.OsintModule;
import com.osintscope.app.core.QueryType;
import com.osintscope.app.core.ScanContext;
import com.osintscope.app.core.Sink;
import com.osintscope.app.core.U;

import org.json.JSONArray;
import org.json.JSONObject;

/** Internet Archive captures for a domain or URL. */
public final class WaybackModule extends OsintModule {
    @Override
    public String name() {
        return "Internet Archive (Wayback)";
    }

    @Override
    public boolean supports(QueryType t, boolean deep) {
        return t == QueryType.DOMAIN || t == QueryType.URL;
    }

    @Override
    public void run(ScanContext ctx, Sink sink) throws Exception {
        Http.Resp r = Http.get("https://archive.org/wayback/available?url=" + U.enc(ctx.query));
        if (r.ok()) {
            JSONObject snaps = new JSONObject(r.body).optJSONObject("archived_snapshots");
            JSONObject closest = snaps == null ? null : snaps.optJSONObject("closest");
            if (closest != null) {
                sink.add(new Finding("Archive", "Latest archived capture",
                        "Captured: " + U.js(closest, "timestamp") + " · HTTP " + U.js(closest, "status"),
                        U.js(closest, "url"), "archive.org"));
            }
        }
        if (!ctx.deep || ctx.cancelled()) return;
        String host = ctx.host();
        Http.Resp c = Http.get("https://web.archive.org/cdx/search/cdx?output=json&limit=25&collapse=urlkey"
                + "&fl=timestamp,original,statuscode&url=" + U.enc(host + "/*"));
        if (!c.ok()) return;
        JSONArray rows = new JSONArray(c.body);
        for (int i = 1; i < rows.length(); i++) {
            JSONArray row = rows.optJSONArray(i);
            if (row == null || row.length() < 3) continue;
            String ts = row.optString(0), orig = row.optString(1);
            sink.add(new Finding("Archive", orig, "Captured " + ts + " · HTTP " + row.optString(2),
                    "https://web.archive.org/web/" + ts + "/" + orig, "archive.org CDX"));
        }
    }
}
