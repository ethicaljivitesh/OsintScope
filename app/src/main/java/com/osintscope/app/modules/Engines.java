package com.osintscope.app.modules;

import com.osintscope.app.core.U;

import java.util.LinkedHashMap;

public final class Engines {
    private Engines() {
    }

    /** The same search on every major engine. */
    public static LinkedHashMap<String, String> links(String q) {
        String e = U.enc(q);
        LinkedHashMap<String, String> m = new LinkedHashMap<>();
        m.put("Google", "https://www.google.com/search?q=" + e);
        m.put("Bing", "https://www.bing.com/search?q=" + e);
        m.put("DuckDuckGo", "https://duckduckgo.com/?q=" + e);
        m.put("Yandex", "https://yandex.com/search/?text=" + e);
        m.put("Brave", "https://search.brave.com/search?q=" + e);
        m.put("Yahoo", "https://search.yahoo.com/search?p=" + e);
        m.put("Baidu", "https://www.baidu.com/s?wd=" + e);
        return m;
    }
}
