package com.osintscope.app.modules;

import com.osintscope.app.core.Dns;
import com.osintscope.app.core.Finding;
import com.osintscope.app.core.Http;
import com.osintscope.app.core.OsintModule;
import com.osintscope.app.core.QueryType;
import com.osintscope.app.core.ScanContext;
import com.osintscope.app.core.Sink;
import com.osintscope.app.core.U;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.List;
import java.util.Locale;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** DNS, RDAP registration data, certificate-transparency subdomains and a website fingerprint. */
public final class DomainIntelModule extends OsintModule {
    private static final Pattern TITLE = Pattern.compile("<title[^>]*>(.*?)</title>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);

    @Override
    public String name() {
        return "Domain intelligence";
    }

    @Override
    public boolean supports(QueryType t, boolean deep) {
        return t == QueryType.DOMAIN || t == QueryType.URL;
    }

    private static String vcardFn(JSONObject ent) {
        JSONArray vc = ent.optJSONArray("vcardArray");
        JSONArray props = vc == null || vc.length() < 2 ? null : vc.optJSONArray(1);
        if (props == null) return null;
        for (int i = 0; i < props.length(); i++) {
            JSONArray p = props.optJSONArray(i);
            if (p != null && p.length() > 3 && "fn".equals(p.optString(0))) return p.optString(3);
        }
        return null;
    }

    @Override
    public void run(ScanContext ctx, Sink sink) throws Exception {
        String h = ctx.host().toLowerCase(Locale.ROOT);

        StringBuilder dns = new StringBuilder();
        for (String t : new String[]{"A", "AAAA", "MX", "NS", "TXT"}) {
            if (ctx.cancelled()) return;
            List<String> r = Dns.query(h, t);
            if (r.isEmpty()) continue;
            dns.append(t).append(":\n");
            for (String s : r) dns.append("  ").append(s).append('\n');
        }
        if (dns.length() > 0) sink.add(new Finding("Domain", "DNS records · " + h, dns.toString().trim(), null, "dns.google"));

        try {
            Http.Resp r = Http.get("https://rdap.org/domain/" + U.encPath(h), "Accept", "application/rdap+json");
            if (r.ok()) {
                JSONObject j = new JSONObject(r.body);
                StringBuilder sb = new StringBuilder();
                JSONArray ev = j.optJSONArray("events");
                if (ev != null) {
                    for (int i = 0; i < ev.length(); i++) {
                        JSONObject o = ev.optJSONObject(i);
                        if (o != null) sb.append(U.js(o, "eventAction")).append(": ").append(U.js(o, "eventDate")).append('\n');
                    }
                }
                JSONArray st = j.optJSONArray("status");
                if (st != null) {
                    sb.append("Status: ");
                    for (int i = 0; i < st.length(); i++) sb.append(i > 0 ? ", " : "").append(st.optString(i));
                    sb.append('\n');
                }
                JSONArray ns = j.optJSONArray("nameservers");
                if (ns != null) {
                    for (int i = 0; i < ns.length(); i++) {
                        JSONObject o = ns.optJSONObject(i);
                        if (o != null) sb.append("Nameserver: ").append(U.js(o, "ldhName")).append('\n');
                    }
                }
                JSONArray en = j.optJSONArray("entities");
                if (en != null) {
                    for (int i = 0; i < en.length(); i++) {
                        JSONObject o = en.optJSONObject(i);
                        JSONArray roles = o == null ? null : o.optJSONArray("roles");
                        if (roles == null) continue;
                        for (int k = 0; k < roles.length(); k++) {
                            String fn = vcardFn(o);
                            if (fn != null && !fn.isEmpty()) sb.append(roles.optString(k)).append(": ").append(fn).append('\n');
                        }
                    }
                }
                sink.add(new Finding("Domain", "Registration (RDAP) · " + h, sb.toString().trim(),
                        "https://rdap.org/domain/" + U.encPath(h), "RDAP"));
            }
        } catch (Exception e) {
            sink.add(new Finding("Domain", "RDAP lookup unavailable", String.valueOf(e.getMessage()), null, "RDAP"));
        }

        if (!ctx.deep || ctx.cancelled()) return;

        try {
            Http.Resp r = Http.get("https://crt.sh/?output=json&q=" + U.enc("%." + h));
            if (r.ok()) {
                JSONArray arr = new JSONArray(r.body);
                TreeSet<String> subs = new TreeSet<>();
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null) continue;
                    for (String n : U.js(o, "name_value").split("\n")) {
                        String s = n.trim().toLowerCase(Locale.ROOT).replaceFirst("^\\*\\.", "");
                        if (!s.isEmpty()) subs.add(s);
                    }
                }
                StringBuilder sb = new StringBuilder();
                int c = 0;
                for (String s : subs) {
                    if (c++ >= 80) {
                        sb.append("… and ").append(subs.size() - 80).append(" more");
                        break;
                    }
                    sb.append(s).append('\n');
                }
                if (!subs.isEmpty()) {
                    sink.add(new Finding("Domain", "Subdomains from certificates (" + subs.size() + ")", sb.toString().trim(),
                            "https://crt.sh/?q=" + U.enc("%." + h), "crt.sh"));
                }
            }
        } catch (Exception e) {
            sink.add(new Finding("Domain", "Certificate search unavailable", String.valueOf(e.getMessage()), null, "crt.sh"));
        }

        if (ctx.cancelled()) return;
        try {
            Http.Resp r = Http.getLimited("https://" + h + "/", 300_000);
            StringBuilder sb = new StringBuilder("HTTP " + r.code + '\n');
            String[] hdr = {"Server", "X-Powered-By", "Via", "Content-Type"};
            for (String k : hdr) {
                String v = r.header(k);
                if (v != null) sb.append(k).append(": ").append(v).append('\n');
            }
            Matcher m = TITLE.matcher(r.body);
            if (m.find()) sb.append("Title: ").append(U.strip(m.group(1))).append('\n');
            String[] sec = {"Strict-Transport-Security", "Content-Security-Policy", "X-Frame-Options",
                    "X-Content-Type-Options", "Referrer-Policy"};
            for (String k : sec) sb.append(r.header(k) != null ? "✔ " : "✖ ").append(k).append('\n');
            sink.add(new Finding("Domain", "Website fingerprint (direct request)", sb.toString().trim(),
                    "https://" + h + "/", "Deep scan contacts the site once"));
        } catch (Exception e) {
            sink.add(new Finding("Domain", "Website not reachable over HTTPS", String.valueOf(e.getMessage()), null, "Direct request"));
        }
    }
}
