package com.osintscope.app.core;

import java.util.Locale;
import java.util.regex.Pattern;

/** Cleans raw user input and detects what kind of selector it is. */
public final class QueryClassifier {

    private static final Pattern EMAIL = Pattern.compile("^[A-Za-z0-9._%+'-]{1,64}@[A-Za-z0-9.-]{1,255}\\.[A-Za-z]{2,24}$");
    private static final Pattern IPV4 = Pattern.compile("^((25[0-5]|2[0-4]\\d|1?\\d?\\d)\\.){3}(25[0-5]|2[0-4]\\d|1?\\d?\\d)$");
    private static final Pattern IPV6 = Pattern.compile("^[0-9a-fA-F:]{2,39}$");
    private static final Pattern PHONE = Pattern.compile("^\\+?\\d{7,15}$");
    private static final Pattern DOMAIN = Pattern.compile("^(?!-)([A-Za-z0-9-]{1,63}\\.)+[A-Za-z]{2,24}$");
    private static final Pattern USER = Pattern.compile("^@?[A-Za-z0-9_.-]{3,30}$");
    private static final Pattern NAME = Pattern.compile("^[\\p{L}][\\p{L} .'-]{1,60}$");

    public static final class Parsed {
        public final String query;
        public final QueryType type;

        Parsed(String query, QueryType type) {
            this.query = query;
            this.type = type;
        }
    }

    private QueryClassifier() {
    }

    public static String clean(String raw) {
        if (raw == null) return "";
        return raw.replaceAll("[\\p{Cntrl}]", " ").replaceAll("\\s{2,}", " ").trim();
    }

    public static boolean isEmail(String q) {
        return q != null && EMAIL.matcher(q).matches();
    }

    public static boolean isIp(String q) {
        if (q == null) return false;
        if (IPV4.matcher(q).matches()) return true;
        int colons = 0;
        for (int i = 0; i < q.length(); i++) if (q.charAt(i) == ':') colons++;
        return colons >= 2 && IPV6.matcher(q).matches();
    }

    /** Supports optional prefixes: user: name: domain: phone: email: ip: kw: */
    public static Parsed parse(String raw) {
        String q = clean(raw);
        int i = q.indexOf(':');
        if (i > 0 && i <= 6 && !q.toLowerCase(Locale.ROOT).startsWith("http")) {
            QueryType forced = null;
            switch (q.substring(0, i).toLowerCase(Locale.ROOT)) {
                case "user": forced = QueryType.USERNAME; break;
                case "name": forced = QueryType.NAME; break;
                case "domain": forced = QueryType.DOMAIN; break;
                case "phone": forced = QueryType.PHONE; break;
                case "email": forced = QueryType.EMAIL; break;
                case "ip": forced = QueryType.IP; break;
                case "kw": forced = QueryType.KEYWORD; break;
                default: break;
            }
            if (forced != null) return new Parsed(q.substring(i + 1).trim(), forced);
        }
        if (q.startsWith("@") && q.length() > 1 && q.indexOf(' ') < 0) {
            return new Parsed(q, QueryType.USERNAME);
        }
        return new Parsed(q, classify(q));
    }

    public static QueryType classify(String q) {
        if (q.isEmpty()) return QueryType.KEYWORD;
        if (EMAIL.matcher(q).matches()) return QueryType.EMAIL;
        String lower = q.toLowerCase(Locale.ROOT);
        if (lower.startsWith("http://") || lower.startsWith("https://")) return QueryType.URL;
        if (isIp(q)) return QueryType.IP;
        String digits = q.replaceAll("[\\s().-]", "");
        if (PHONE.matcher(digits).matches()) return QueryType.PHONE;
        if (DOMAIN.matcher(q).matches()) return QueryType.DOMAIN;
        if (q.indexOf(' ') < 0 && USER.matcher(q).matches()) return QueryType.USERNAME;
        if (q.indexOf(' ') > 0 && NAME.matcher(q).matches() && q.split(" ").length <= 4) return QueryType.NAME;
        return QueryType.KEYWORD;
    }
}
