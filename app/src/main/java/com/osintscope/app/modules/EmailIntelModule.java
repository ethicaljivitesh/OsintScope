package com.osintscope.app.modules;

import com.osintscope.app.core.Dns;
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

import java.util.Arrays;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Email validity, mail-server (MX) checks, provider type and public reputation. */
public final class EmailIntelModule extends OsintModule {
    private static final Set<String> DISPOSABLE = new HashSet<>(Arrays.asList(
            "mailinator.com", "guerrillamail.com", "10minutemail.com", "tempmail.com", "yopmail.com",
            "trashmail.com", "sharklasers.com", "getnada.com", "temp-mail.org", "throwawaymail.com",
            "maildrop.cc", "dispostable.com"));
    private static final Set<String> FREE = new HashSet<>(Arrays.asList(
            "gmail.com", "yahoo.com", "outlook.com", "hotmail.com", "proton.me", "protonmail.com",
            "icloud.com", "aol.com", "rediffmail.com", "zoho.com", "gmx.com", "yandex.com"));

    @Override
    public String name() {
        return "Email intelligence";
    }

    @Override
    public boolean supports(QueryType t, boolean deep) {
        return t == QueryType.EMAIL;
    }

    @Override
    public void run(ScanContext ctx, Sink sink) throws Exception {
        String email = ctx.query.trim();
        if (!QueryClassifier.isEmail(email)) throw new SkipException("Not a valid email address");
        String domain = email.substring(email.indexOf('@') + 1).toLowerCase(Locale.ROOT);

        StringBuilder sb = new StringBuilder();
        sb.append("Syntax: valid\nDomain: ").append(domain).append('\n');
        sb.append("Provider type: ").append(FREE.contains(domain) ? "free webmail" : "custom / business domain").append('\n');
        sb.append("Disposable service: ").append(DISPOSABLE.contains(domain) ? "YES" : "no").append('\n');
        List<String> mx = Dns.query(domain, "MX");
        sb.append("Mail servers (MX): ").append(mx.isEmpty() ? "NONE found (address cannot receive mail)" : "").append('\n');
        for (String m : mx) sb.append("  ").append(m).append('\n');
        if (ctx.deep && !ctx.cancelled()) {
            for (String t : Dns.query(domain, "TXT")) {
                if (t.toLowerCase(Locale.ROOT).contains("v=spf1")) sb.append("SPF: ").append(t).append('\n');
            }
            for (String t : Dns.query("_dmarc." + domain, "TXT")) sb.append("DMARC: ").append(t).append('\n');
        }
        sink.add(new Finding("Email", "Email checks · " + email, sb.toString().trim(), null, "DNS over HTTPS"));

        if (ctx.cancelled()) return;
        Http.Resp r = Http.get("https://emailrep.io/" + U.encPath(email), "Accept", "application/json");
        if (r.code == 429) throw new SkipException("EmailRep rate limit reached; try again later");
        if (!r.ok()) return;
        JSONObject j = new JSONObject(r.body);
        StringBuilder rep = new StringBuilder();
        rep.append("Reputation: ").append(U.js(j, "reputation")).append('\n');
        rep.append("Suspicious: ").append(U.js(j, "suspicious")).append('\n');
        rep.append("Public references: ").append(U.js(j, "references")).append('\n');
        JSONObject det = j.optJSONObject("details");
        if (det != null) {
            Iterator<String> it = det.keys();
            while (it.hasNext()) {
                String k = it.next();
                if (k.equals("profiles")) continue;
                rep.append(k.replace('_', ' ')).append(": ").append(U.js(det, k)).append('\n');
            }
            JSONArray prof = det.optJSONArray("profiles");
            if (prof != null && prof.length() > 0) {
                rep.append("Seen on: ");
                for (int i = 0; i < prof.length(); i++) rep.append(i > 0 ? ", " : "").append(prof.optString(i));
                rep.append('\n');
            }
        }
        sink.add(new Finding("Email", "EmailRep reputation", rep.toString().trim(),
                "https://emailrep.io/" + U.encPath(email), "emailrep.io"));
    }
}
