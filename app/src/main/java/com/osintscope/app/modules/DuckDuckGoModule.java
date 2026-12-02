package com.osintscope.app.modules;

import com.osintscope.app.core.Finding;
import com.osintscope.app.core.Http;
import com.osintscope.app.core.OsintModule;
import com.osintscope.app.core.QueryType;
import com.osintscope.app.core.ScanContext;
import com.osintscope.app.core.Sink;
import com.osintscope.app.core.U;

import java.io.IOException;
import java.net.URLDecoder;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Fetches real web results in the background from DuckDuckGo's HTML endpoint. */
public final class DuckDuckGoModule extends OsintModule {
    private static final Pattern LINK = Pattern.compile(
            "class=\"result__a\"[^>]*href=\"([^\"]+)\"[^>]*>(.*?)</a>", Pattern.DOTALL);
    private static final Pattern SNIP = Pattern.compile(
            "class=\"result__snippet\"[^>]*>(.*?)</a>", Pattern.DOTALL);

    @Override
    public String name() {
        return "DuckDuckGo web results";
    }

    @Override
    public boolean supports(QueryType t, boolean deep) {
        return true;
    }

    private static String unwrap(String href) throws Exception {
        href = href.replace("&amp;", "&");
        int i = href.indexOf("uddg=");
        if (i >= 0) {
            int s = i + 5;
            int e = href.indexOf('&', s);
            return URLDecoder.decode(e < 0 ? href.substring(s) : href.substring(s, e), "UTF-8");
        }
        if (href.startsWith("//")) return "https:" + href;
        return href;
    }

    @Override
    public void run(ScanContext ctx, Sink sink) throws Exception {
        List<String> dorks = Dorks.build(ctx);
        int n = ctx.deep ? Math.min(6, dorks.size()) : 1;
        for (int i = 0; i < n && !ctx.cancelled(); i++) {
            if (i > 0) Thread.sleep(1500);
            String d = dorks.get(i);
            Http.Resp r = Http.get("https://html.duckduckgo.com/html/?q=" + U.enc(d));
            if (r.code == 202 || r.body.contains("anomaly")) {
                throw new IOException("DuckDuckGo is rate-limiting this connection; retry later");
            }
            if (!r.ok()) throw new IOException("HTTP " + r.code);
            String[] blocks = r.body.split("class=\"result results_links");
            int added = 0;
            for (int b = 1; b < blocks.length && added < 10; b++) {
                Matcher m = LINK.matcher(blocks[b]);
                if (!m.find()) continue;
                String href = unwrap(m.group(1));
                if (!href.startsWith("http") || href.contains("duckduckgo.com/y.js")) continue;
                Matcher s = SNIP.matcher(blocks[b]);
                String snippet = s.find() ? U.strip(s.group(1)) : "";
                sink.add(new Finding("Web", U.strip(m.group(2)), snippet, href, "DuckDuckGo · " + d));
                added++;
            }
        }
    }
}
