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

/** Public reference data: Wikipedia articles and Wikidata entities. */
public final class WikipediaModule extends OsintModule {
    @Override
    public String name() {
        return "Wikipedia & Wikidata";
    }

    @Override
    public boolean supports(QueryType t, boolean deep) {
        return t == QueryType.NAME || t == QueryType.KEYWORD;
    }

    @Override
    public void run(ScanContext ctx, Sink sink) throws Exception {
        String q = U.enc(ctx.query);
        Http.Resp w = Http.get("https://en.wikipedia.org/w/api.php?action=query&list=search&format=json&utf8=1&srlimit="
                + (ctx.deep ? 10 : 5) + "&srsearch=" + q);
        if (w.ok()) {
            JSONObject query = new JSONObject(w.body).optJSONObject("query");
            JSONArray arr = query == null ? null : query.optJSONArray("search");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null) continue;
                    String title = U.js(o, "title");
                    sink.add(new Finding("Reference", "Wikipedia · " + title, U.strip(U.js(o, "snippet")),
                            "https://en.wikipedia.org/wiki/" + U.encPath(title.replace(' ', '_')), "Wikipedia"));
                }
            }
        }
        if (ctx.cancelled()) return;
        Http.Resp d = Http.get("https://www.wikidata.org/w/api.php?action=wbsearchentities&format=json&language=en&limit=5&search=" + q);
        if (d.ok()) {
            JSONArray arr = new JSONObject(d.body).optJSONArray("search");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null) continue;
                    sink.add(new Finding("Reference", "Wikidata · " + U.js(o, "label"), U.js(o, "description"),
                            U.js(o, "concepturi"), "Wikidata"));
                }
            }
        }
    }
}
