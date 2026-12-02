package com.osintscope.app.modules;

import com.osintscope.app.core.OsintModule;
import com.osintscope.app.core.QueryType;

import java.util.ArrayList;
import java.util.List;

public final class Modules {
    private Modules() {
    }

    public static List<OsintModule> select(QueryType t, boolean deep) {
        OsintModule[] all = {
                new SearchLinksModule(),
                new SocialLinksModule(),
                new DuckDuckGoModule(),
                new GoogleCseModule(),
                new WikipediaModule(),
                new GitHubModule(),
                new UsernameModule(),
                new GravatarModule(),
                new EmailIntelModule(),
                new DomainIntelModule(),
                new IpIntelModule(),
                new PhoneIntelModule(),
                new WaybackModule()
        };
        List<OsintModule> out = new ArrayList<>();
        for (OsintModule m : all) if (m.supports(t, deep)) out.add(m);
        return out;
    }
}
