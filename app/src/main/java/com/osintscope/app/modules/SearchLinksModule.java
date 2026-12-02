package com.osintscope.app.modules;

import com.osintscope.app.core.Finding;
import com.osintscope.app.core.OsintModule;
import com.osintscope.app.core.QueryType;
import com.osintscope.app.core.ScanContext;
import com.osintscope.app.core.Sink;

import java.util.LinkedHashMap;
import java.util.List;

/** One-tap searches on Google, Bing, DuckDuckGo, Yandex, Brave, Yahoo and Baidu. */
public final class SearchLinksModule extends OsintModule {
    @Override
    public String name() {
        return "Search-engine dorks";
    }

    @Override
    public boolean supports(QueryType t, boolean deep) {
        return true;
    }

    @Override
    public void run(ScanContext ctx, Sink sink) {
        List<String> dorks = Dorks.build(ctx);
        int n = ctx.deep ? dorks.size() : Math.min(5, dorks.size());
        for (int i = 0; i < n; i++) {
            String d = dorks.get(i);
            LinkedHashMap<String, String> alts = Engines.links(d);
            Finding f = new Finding("Dorks", d,
                    "Tap to open this search on Google, Bing, DuckDuckGo, Yandex, Brave, Yahoo or Baidu.",
                    alts.get("Google"), "Search engines");
            f.alts.putAll(alts);
            sink.add(f);
        }
    }
}
