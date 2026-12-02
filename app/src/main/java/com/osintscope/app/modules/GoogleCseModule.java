package com.osintscope.app.modules;

import com.osintscope.app.core.Finding;
import com.osintscope.app.core.Http;
import com.osintscope.app.core.OsintModule;
import com.osintscope.app.core.Prefs;
import com.osintscope.app.core.QueryType;
import com.osintscope.app.core.ScanContext;
import com.osintscope.app.core.Sink;
import com.osintscope.app.core.SkipException;
import com.osintscope.app.core.U;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.util.List;

/** Official Google results via the Custom Search JSON API (your own key + engine id). */
public final class GoogleCseModule extends OsintModule {
    @Override
    public String name() {
        return "Google results (Custom Search API)";
    }

    @Override
    public boolean supports(QueryType t, boolean deep) {
        return true;
    }

    @Override
    public void run(ScanContext ctx, Sink sink) throws Exception {
        String key = Prefs.str(ctx.app, Prefs.GOOGLE_KEY, "");
        String cx = Prefs.str(ctx.app, Prefs.GOOGLE_CX, "");
        if (key.isEmpty() || cx.isEmpty()) {
            throw new SkipException("Add a Google API key and search engine ID in Settings to enable in-app Google results");
        }
        List<String> dorks = Dorks.build(ctx);
        int dn = ctx.deep ? Math.min(3, dorks.size()) : 1;
        int pages = ctx.deep ? 3 : 1;
        for (int i = 0; i < dn && !ctx.cancelled(); i++) {
            for (int p = 0; p < pages && !ctx.cancelled(); p++) {
                String url = "https://www.googleapis.com/customsearch/v1?key=" + U.enc(key) + "&cx=" + U.enc(cx)
                        + "&num=10&start=" + (p * 10 + 1) + "&q=" + U.enc(dorks.get(i));
                Http.Resp r = Http.get(url);
                if (r.code == 403 || r.code == 429) throw new IOException("Google API quota or permission error (" + r.code + ")");
                if (!r.ok()) throw new IOException("HTTP " + r.code);
                JSONArray items = new JSONObject(r.body).optJSONArray("items");
                if (items == null) break;
                for (int k = 0; k < items.length(); k++) {
                    JSONObject o = items.optJSONObject(k);
                    if (o == null) continue;
                    sink.add(new Finding("Google", U.js(o, "title"), U.js(o, "snippet"), U.js(o, "link"),
                            "Google · " + dorks.get(i)));
                }
            }
        }
    }
}
