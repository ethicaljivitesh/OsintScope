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

import org.json.JSONObject;

import java.net.InetAddress;
import java.util.List;

/** Geolocation, ownership (RDAP), reverse DNS and reputation links for an IP address. */
public final class IpIntelModule extends OsintModule {
    @Override
    public String name() {
        return "IP intelligence";
    }

    @Override
    public boolean supports(QueryType t, boolean deep) {
        return t == QueryType.IP;
    }

    @Override
    public void run(ScanContext ctx, Sink sink) throws Exception {
        String ip = ctx.query.trim();
        if (!QueryClassifier.isIp(ip)) throw new SkipException("Not a valid IP address");
        InetAddress a = InetAddress.getByName(ip);
        if (a.isSiteLocalAddress() || a.isLoopbackAddress() || a.isLinkLocalAddress() || a.isAnyLocalAddress()) {
            throw new SkipException("Private or reserved address: no public data exists");
        }

        Http.Resp g = Http.get("https://ipwho.is/" + U.encPath(ip));
        if (g.ok()) {
            JSONObject j = new JSONObject(g.body);
            if (j.optBoolean("success", false)) {
                StringBuilder sb = new StringBuilder();
                sb.append("Location: ").append(U.js(j, "city")).append(", ").append(U.js(j, "region")).append(", ")
                        .append(U.js(j, "country")).append('\n');
                JSONObject c = j.optJSONObject("connection");
                if (c != null) {
                    sb.append("ASN: ").append(U.js(c, "asn")).append('\n');
                    sb.append("Organisation: ").append(U.js(c, "org")).append('\n');
                    sb.append("ISP: ").append(U.js(c, "isp")).append('\n');
                    sb.append("Domain: ").append(U.js(c, "domain")).append('\n');
                }
                JSONObject tz = j.optJSONObject("timezone");
                if (tz != null) sb.append("Timezone: ").append(U.js(tz, "id")).append(" (UTC").append(U.js(tz, "utc")).append(")\n");
                sb.append("Coordinates (approximate, city level): ").append(U.js(j, "latitude")).append(", ").append(U.js(j, "longitude"));
                sink.add(new Finding("Network", "Geolocation & ISP · " + ip, sb.toString(),
                        "https://www.openstreetmap.org/?mlat=" + U.js(j, "latitude") + "&mlon=" + U.js(j, "longitude") + "&zoom=10",
                        "ipwho.is"));
            }
        }

        if (ctx.cancelled()) return;
        Http.Resp r = Http.get("https://rdap.org/ip/" + U.encPath(ip), "Accept", "application/rdap+json");
        if (r.ok()) {
            JSONObject j = new JSONObject(r.body);
            StringBuilder sb = new StringBuilder();
            String[][] f = {{"Network name", "name"}, {"Handle", "handle"}, {"Country", "country"},
                    {"Type", "type"}, {"From", "startAddress"}, {"To", "endAddress"}};
            for (String[] p : f) {
                String v = U.js(j, p[1]);
                if (!v.isEmpty()) sb.append(p[0]).append(": ").append(v).append('\n');
            }
            sink.add(new Finding("Network", "Network ownership (RDAP)", sb.toString().trim(),
                    "https://rdap.org/ip/" + U.encPath(ip), "RDAP"));
        }

        if (a.getAddress().length == 4 && !ctx.cancelled()) {
            String[] o = ip.split("\\.");
            String arpa = o[3] + "." + o[2] + "." + o[1] + "." + o[0] + ".in-addr.arpa";
            List<String> ptr = Dns.query(arpa, "PTR");
            if (!ptr.isEmpty()) {
                StringBuilder sb = new StringBuilder();
                for (String p : ptr) sb.append(p).append('\n');
                sink.add(new Finding("Network", "Reverse DNS (PTR)", sb.toString().trim(), null, "dns.google"));
            }
        }

        String e = U.encPath(ip);
        sink.add(new Finding("Links", "Shodan", "Open ports and services", "https://www.shodan.io/host/" + e, "Direct link"));
        sink.add(new Finding("Links", "Censys", "Host certificates and services", "https://search.censys.io/hosts/" + e, "Direct link"));
        sink.add(new Finding("Links", "AbuseIPDB", "Abuse reports", "https://www.abuseipdb.com/check/" + e, "Direct link"));
        sink.add(new Finding("Links", "VirusTotal", "Reputation and passive DNS", "https://www.virustotal.com/gui/ip-address/" + e, "Direct link"));
        sink.add(new Finding("Links", "GreyNoise", "Internet background-noise classification", "https://viz.greynoise.io/ip/" + e, "Direct link"));
    }
}
