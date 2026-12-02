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

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** GitHub account search by public email, login or full name. */
public final class GitHubModule extends OsintModule {
    private static final String[] H = {"Accept", "application/vnd.github+json", "X-GitHub-Api-Version", "2022-11-28"};

    @Override
    public String name() {
        return "GitHub accounts";
    }

    @Override
    public boolean supports(QueryType t, boolean deep) {
        return t == QueryType.EMAIL || t == QueryType.USERNAME || t == QueryType.NAME;
    }

    @Override
    public void run(ScanContext ctx, Sink sink) throws Exception {
        String q = ctx.query.replaceFirst("^@", "");
        String scope = ctx.type == QueryType.EMAIL ? "in:email" : ctx.type == QueryType.USERNAME ? "in:login" : "in:fullname";
        Http.Resp r = Http.get("https://api.github.com/search/users?per_page=" + (ctx.deep ? 10 : 5)
                + "&q=" + U.enc(q + " " + scope), H);
        if (r.code == 403 || r.code == 429) throw new IOException("GitHub API rate limit reached (60 requests/hour without a token)");
        if (!r.ok()) throw new IOException("HTTP " + r.code);
        JSONArray items = new JSONObject(r.body).optJSONArray("items");
        if (items == null) return;
        List<String> logins = new ArrayList<>();
        for (int i = 0; i < items.length(); i++) {
            JSONObject o = items.optJSONObject(i);
            if (o == null) continue;
            String login = U.js(o, "login");
            logins.add(login);
            sink.add(new Finding("Profiles", "GitHub · " + login, "Account type: " + U.js(o, "type"),
                    U.js(o, "html_url"), "GitHub search"));
        }
        if (!ctx.deep) return;
        for (int i = 0; i < Math.min(3, logins.size()) && !ctx.cancelled(); i++) {
            Http.Resp d = Http.get("https://api.github.com/users/" + U.encPath(logins.get(i)), H);
            if (!d.ok()) break;
            JSONObject u = new JSONObject(d.body);
            StringBuilder sb = new StringBuilder();
            String[][] f = {{"Name", "name"}, {"Company", "company"}, {"Location", "location"}, {"Bio", "bio"},
                    {"Blog", "blog"}, {"Public email", "email"}, {"Twitter", "twitter_username"},
                    {"Created", "created_at"}, {"Repos", "public_repos"}, {"Followers", "followers"}};
            for (String[] p : f) {
                String v = U.js(u, p[1]);
                if (!v.isEmpty()) sb.append(p[0]).append(": ").append(v).append('\n');
            }
            sink.add(new Finding("Profiles", "GitHub profile details · " + logins.get(i), sb.toString().trim(),
                    U.js(u, "html_url"), "GitHub API"));
        }
    }
}
