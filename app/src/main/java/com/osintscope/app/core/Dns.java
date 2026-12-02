package com.osintscope.app.core;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** DNS lookups over HTTPS (dns.google JSON API). */
public final class Dns {
    private Dns() {
    }

    public static List<String> query(String name, String type) throws Exception {
        Http.Resp r = Http.get("https://dns.google/resolve?name=" + U.enc(name) + "&type=" + type,
                "Accept", "application/dns-json");
        List<String> out = new ArrayList<>();
        if (!r.ok()) return out;
        JSONArray a = new JSONObject(r.body).optJSONArray("Answer");
        if (a != null) {
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.optJSONObject(i);
                if (o != null) out.add(U.js(o, "data"));
            }
        }
        return out;
    }
}
