package com.osintscope.app.core;

import android.text.Html;

import org.json.JSONObject;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

public final class U {
    private U() {
    }

    public static String enc(String s) {
        try {
            return URLEncoder.encode(s, "UTF-8");
        } catch (UnsupportedEncodingException e) {
            return s;
        }
    }

    /** Percent-encode for use inside a URL path. */
    public static String encPath(String s) {
        return enc(s).replace("+", "%20");
    }

    public static String strip(String html) {
        if (html == null) return "";
        return Html.fromHtml(html, Html.FROM_HTML_MODE_LEGACY).toString().replace('\u00a0', ' ').trim();
    }

    /** JSON string that maps JSON null / missing to "". */
    public static String js(JSONObject o, String k) {
        if (o == null || o.isNull(k)) return "";
        return o.optString(k, "");
    }

    public static String hash(String algo, String s) {
        try {
            MessageDigest md = MessageDigest.getInstance(algo);
            byte[] d = md.digest(s.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }

    public static String sha256(String s) {
        return hash("SHA-256", s);
    }

    /** MD5 only for Gravatar identifiers - never for security. */
    public static String md5(String s) {
        return hash("MD5", s);
    }
}
