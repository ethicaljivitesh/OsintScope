package com.osintscope.app.modules;

import com.osintscope.app.core.Finding;
import com.osintscope.app.core.OsintModule;
import com.osintscope.app.core.QueryClassifier;
import com.osintscope.app.core.QueryType;
import com.osintscope.app.core.ScanContext;
import com.osintscope.app.core.Sink;
import com.osintscope.app.core.U;

/** Direct social-network, image, news, archive and leak-index lookups. */
public final class SocialLinksModule extends OsintModule {
    @Override
    public String name() {
        return "Social & archive links";
    }

    @Override
    public boolean supports(QueryType t, boolean deep) {
        return true;
    }

    private static void add(Sink s, String cat, String title, String detail, String url) {
        s.add(new Finding(cat, title, detail, url, "Direct link"));
    }

    @Override
    public void run(ScanContext ctx, Sink sink) {
        String q = ctx.query;
        String e = U.enc(q);

        if (ctx.type == QueryType.USERNAME) {
            String u = U.encPath(q.replaceFirst("^@", ""));
            add(sink, "Social", "Instagram profile", "Open @" + q.replaceFirst("^@", ""), "https://www.instagram.com/" + u + "/");
            add(sink, "Social", "X / Twitter profile", "Open profile page", "https://x.com/" + u);
            add(sink, "Social", "Telegram profile", "Open t.me page", "https://t.me/" + u);
            add(sink, "Social", "TikTok profile", "Open profile page", "https://www.tiktok.com/@" + u);
            add(sink, "Social", "Snapchat profile", "Open profile page", "https://www.snapchat.com/add/" + u);
            add(sink, "Social", "Facebook profile", "Open profile page", "https://www.facebook.com/" + u);
            add(sink, "Social", "YouTube channel", "Open handle page", "https://www.youtube.com/@" + u);
        }
        add(sink, "Social", "Facebook people search", "Search for \"" + q + "\"", "https://www.facebook.com/search/people/?q=" + e);
        add(sink, "Social", "LinkedIn people search", "Search for \"" + q + "\"", "https://www.linkedin.com/search/results/people/?keywords=" + e);
        add(sink, "Social", "X / Twitter user search", "Search for \"" + q + "\"", "https://x.com/search?q=" + e + "&f=user");
        add(sink, "Social", "TikTok user search", "Search for \"" + q + "\"", "https://www.tiktok.com/search/user?q=" + e);
        add(sink, "Social", "YouTube search", "Search for \"" + q + "\"", "https://www.youtube.com/results?search_query=" + e);
        add(sink, "Social", "Reddit search", "Search for \"" + q + "\"", "https://www.reddit.com/search/?q=" + e);
        add(sink, "Social", "Pinterest user search", "Search for \"" + q + "\"", "https://www.pinterest.com/search/users/?q=" + e);
        add(sink, "Social", "Quora search", "Search for \"" + q + "\"", "https://www.quora.com/search?q=" + e);

        add(sink, "Links", "Google Images", "Image results for the selector", "https://www.google.com/search?tbm=isch&q=" + e);
        add(sink, "Links", "Yandex Images", "Image results (strong for faces and places)", "https://yandex.com/images/search?text=" + e);
        add(sink, "Links", "Bing Images", "Image results for the selector", "https://www.bing.com/images/search?q=" + e);
        add(sink, "Links", "Google News", "News mentions", "https://news.google.com/search?q=" + e);
        add(sink, "Links", "Google Scholar", "Academic mentions", "https://scholar.google.com/scholar?q=" + e);
        add(sink, "Links", "Intelligence X", "Public leak and dark-web index (free tier)", "https://intelx.io/?s=" + e);
        add(sink, "Links", "GitHub code search", "Code mentioning the selector", "https://github.com/search?q=" + e + "&type=code");

        if (ctx.type == QueryType.EMAIL && QueryClassifier.isEmail(q)) {
            add(sink, "Links", "Have I Been Pwned", "Check known breaches for this address", "https://haveibeenpwned.com/account/" + U.encPath(q));
            add(sink, "Links", "Epieos", "Account footprint for the email", "https://epieos.com/?q=" + e + "&t=email");
        }
        if (ctx.type == QueryType.DOMAIN || ctx.type == QueryType.URL) {
            String h = ctx.host();
            add(sink, "Archive", "Wayback Machine (all captures)", "Browse archived copies", "https://web.archive.org/web/*/" + h);
            add(sink, "Archive", "archive.today", "Saved snapshots", "https://archive.ph/" + U.encPath(h));
            add(sink, "Links", "URLScan.io", "Public scans of this site", "https://urlscan.io/search/#" + e);
            add(sink, "Links", "VirusTotal", "Reputation of this domain", "https://www.virustotal.com/gui/domain/" + U.encPath(h));
        }
    }
}
