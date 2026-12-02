package com.osintscope.app.modules;

import com.osintscope.app.core.QueryClassifier;
import com.osintscope.app.core.ScanContext;

import java.util.ArrayList;
import java.util.List;

/** Builds investigator search queries ("dorks") for each kind of selector. */
public final class Dorks {
    private Dorks() {
    }

    private static String quote(String s) {
        return "\"" + s.replace("\"", "") + "\"";
    }

    public static List<String> build(ScanContext c) {
        String q = c.query.replace("\"", "");
        String Q = quote(q);
        List<String> d = new ArrayList<>();
        switch (c.type) {
            case EMAIL: {
                d.add(Q);
                d.add("intext:" + Q);
                d.add(Q + " (profile OR contact OR resume OR cv)");
                d.add(Q + " filetype:pdf");
                d.add(Q + " site:linkedin.com");
                d.add(Q + " site:github.com");
                d.add(Q + " (pastebin OR breach OR leaked)");
                if (QueryClassifier.isEmail(q)) {
                    String local = q.substring(0, q.indexOf('@'));
                    d.add(quote(local));
                    d.add(quote(local) + " (site:twitter.com OR site:instagram.com OR site:facebook.com)");
                }
                break;
            }
            case PHONE: {
                List<String> v = PhoneIntelModule.variants(c.app, q);
                StringBuilder or = new StringBuilder();
                for (int i = 0; i < v.size(); i++) {
                    if (i > 0) or.append(" OR ");
                    or.append(quote(v.get(i)));
                }
                d.add(or.toString());
                for (int i = 0; i < Math.min(3, v.size()); i++) d.add(quote(v.get(i)));
                d.add(or + " (whatsapp OR telegram OR contact)");
                d.add(or + " site:facebook.com");
                d.add(or + " filetype:pdf");
                d.add(or + " (scam OR fraud OR spam)");
                break;
            }
            case NAME: {
                d.add(Q);
                d.add(Q + " site:linkedin.com/in");
                d.add(Q + " site:facebook.com");
                d.add(Q + " site:instagram.com");
                d.add(Q + " (site:twitter.com OR site:x.com)");
                d.add(Q + " filetype:pdf (resume OR cv)");
                d.add(Q + " (profile OR contact OR address)");
                d.add(Q + " site:youtube.com");
                break;
            }
            case USERNAME: {
                String u = q.replaceFirst("^@", "");
                d.add(quote(u));
                d.add(quote("@" + u));
                d.add(quote(u) + " (profile OR account OR user)");
                d.add("site:github.com " + quote(u));
                d.add("(site:twitter.com OR site:x.com) " + quote(u));
                d.add("site:instagram.com " + quote(u));
                d.add("site:reddit.com/user/" + u);
                d.add("site:t.me " + quote(u));
                d.add(quote(u) + " (email OR contact)");
                break;
            }
            case DOMAIN:
            case URL: {
                String h = c.host();
                d.add("site:" + h);
                d.add(quote(h) + " -site:" + h);
                d.add("site:" + h + " (filetype:pdf OR filetype:doc OR filetype:docx OR filetype:xls OR filetype:xlsx)");
                d.add("site:" + h + " (inurl:login OR inurl:admin OR inurl:portal)");
                d.add("site:" + h + " intitle:\"index of\"");
                d.add("site:*." + h + " -www");
                d.add(quote("@" + h));
                d.add(quote(h) + " (whois OR registrar OR contact)");
                break;
            }
            case IP: {
                d.add(Q);
                d.add(Q + " (abuse OR malware OR spam OR blacklist)");
                d.add(Q + " (hosting OR server OR vps)");
                break;
            }
            default: {
                d.add(Q);
                d.add(q);
                d.add(q + " filetype:pdf");
                d.add(q + " (news OR report OR case)");
                d.add(q + " site:reddit.com");
                d.add(q + " site:linkedin.com");
                d.add(q + " (contact OR address OR phone)");
                break;
            }
        }
        return d;
    }
}
