package com.osintscope.app.modules;

import com.osintscope.app.core.Finding;
import com.osintscope.app.core.Http;
import com.osintscope.app.core.OsintModule;
import com.osintscope.app.core.QueryClassifier;
import com.osintscope.app.core.QueryType;
import com.osintscope.app.core.ScanContext;
import com.osintscope.app.core.Sink;
import com.osintscope.app.core.SkipException;
import com.osintscope.app.core.U;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Locale;

/** Public Gravatar profile and linked accounts for an email address. */
public final class GravatarModule extends OsintModule {
    @Override
    public String name() {
        return "Gravatar profile";
    }

    @Override
    public boolean supports(QueryType t, boolean deep) {
        return t == QueryType.EMAIL;
    }

    @Override
    public void run(ScanContext ctx, Sink sink) throws Exception {
        if (!QueryClassifier.isEmail(ctx.query)) throw new SkipException("Not a valid email address");
        String email = ctx.query.trim().toLowerCase(Locale.ROOT);
        String sha = U.sha256(email);
        String md5 = U.md5(email);

        Http.Resp av = Http.getLimited("https://gravatar.com/avatar/" + sha + "?d=404&s=256", 50_000);
        if (av.code == 200) {
            sink.add(new Finding("Email", "Gravatar avatar exists",
                    "This email is registered with Gravatar (public avatar).",
                    "https://gravatar.com/avatar/" + sha + "?s=512", "Gravatar"));
        }
        String[] hashes = {sha, md5};
        for (String h : hashes) {
            if (ctx.cancelled()) return;
            Http.Resp r = Http.get("https://gravatar.com/" + h + ".json");
            if (!r.ok()) continue;
            JSONArray entry = new JSONObject(r.body).optJSONArray("entry");
            JSONObject e = entry == null ? null : entry.optJSONObject(0);
            if (e == null) continue;
            StringBuilder sb = new StringBuilder();
            String[][] f = {{"Display name", "displayName"}, {"Username", "preferredUsername"},
                    {"Location", "currentLocation"}, {"About", "aboutMe"}};
            for (String[] p : f) {
                String v = U.js(e, p[1]);
                if (!v.isEmpty()) sb.append(p[0]).append(": ").append(v).append('\n');
            }
            JSONArray accounts = e.optJSONArray("accounts");
            if (accounts != null) {
                for (int i = 0; i < accounts.length(); i++) {
                    JSONObject a = accounts.optJSONObject(i);
                    if (a != null) sb.append("Linked ").append(U.js(a, "shortname")).append(": ").append(U.js(a, "url")).append('\n');
                }
            }
            JSONArray urls = e.optJSONArray("urls");
            if (urls != null) {
                for (int i = 0; i < urls.length(); i++) {
                    JSONObject a = urls.optJSONObject(i);
                    if (a != null) sb.append("Website: ").append(U.js(a, "value")).append('\n');
                }
            }
            sink.add(new Finding("Email", "Gravatar public profile", sb.toString().trim(),
                    U.js(e, "profileUrl"), "Gravatar"));
            return;
        }
    }
}
