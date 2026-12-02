package com.osintscope.app.core;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.List;
import java.util.Map;

/** Minimal HTTPS-only client with timeouts and a response size cap. */
public final class Http {
    public static final String UA =
            "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36";

    public static final class Resp {
        public final int code;
        public final String body;
        private final Map<String, List<String>> headers;

        Resp(int code, String body, Map<String, List<String>> headers) {
            this.code = code;
            this.body = body;
            this.headers = headers;
        }

        public boolean ok() {
            return code >= 200 && code < 300;
        }

        public String header(String name) {
            if (headers == null) return null;
            for (Map.Entry<String, List<String>> e : headers.entrySet()) {
                if (e.getKey() != null && e.getKey().equalsIgnoreCase(name) && !e.getValue().isEmpty()) {
                    return e.getValue().get(0);
                }
            }
            return null;
        }
    }

    private Http() {
    }

    public static Resp get(String url, String... headerKv) throws IOException {
        return getLimited(url, 1_500_000, headerKv);
    }

    public static Resp getLimited(String url, int maxBytes, String... headerKv) throws IOException {
        URL u = new URL(url);
        if (!"https".equalsIgnoreCase(u.getProtocol())) throw new IOException("HTTPS only");
        HttpURLConnection c = (HttpURLConnection) u.openConnection();
        try {
            c.setConnectTimeout(10_000);
            c.setReadTimeout(20_000);
            c.setInstanceFollowRedirects(true);
            c.setRequestProperty("User-Agent", UA);
            c.setRequestProperty("Accept-Language", "en");
            for (int i = 0; i + 1 < headerKv.length; i += 2) c.setRequestProperty(headerKv[i], headerKv[i + 1]);
            int code = c.getResponseCode();
            InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
            String body = in == null ? "" : read(in, maxBytes);
            return new Resp(code, body, c.getHeaderFields());
        } finally {
            c.disconnect();
        }
    }

    private static String read(InputStream in, int max) throws IOException {
        try (InputStream is = in) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) > 0) {
                bo.write(buf, 0, n);
                if (bo.size() >= max) break;
            }
            return bo.toString("UTF-8");
        }
    }
}
