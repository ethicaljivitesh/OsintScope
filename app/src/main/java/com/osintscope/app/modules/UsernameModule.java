package com.osintscope.app.modules;

import com.osintscope.app.core.Finding;
import com.osintscope.app.core.Http;
import com.osintscope.app.core.OsintModule;
import com.osintscope.app.core.QueryClassifier;
import com.osintscope.app.core.QueryType;
import com.osintscope.app.core.ScanContext;
import com.osintscope.app.core.Sink;
import com.osintscope.app.core.U;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/** Checks whether a handle exists on ~24 public platforms (HTTP status / body checks). */
public final class UsernameModule extends OsintModule {

    private static final class Site {
        final String name, check, view, exactMiss, containsMiss;

        Site(String name, String check, String view, String exactMiss, String containsMiss) {
            this.name = name;
            this.check = check;
            this.view = view == null ? check : view;
            this.exactMiss = exactMiss;
            this.containsMiss = containsMiss;
        }
    }

    private static final Site[] SITES = {
            new Site("GitHub", "https://github.com/%s", null, null, null),
            new Site("GitLab", "https://gitlab.com/api/v4/users?username=%s", "https://gitlab.com/%s", "[]", null),
            new Site("Reddit", "https://www.reddit.com/user/%s/about.json", "https://www.reddit.com/user/%s", null, null),
            new Site("Hacker News", "https://hacker-news.firebaseio.com/v0/user/%s.json", "https://news.ycombinator.com/user?id=%s", "null", null),
            new Site("Keybase", "https://keybase.io/_/api/1.0/user/lookup.json?usernames=%s", "https://keybase.io/%s", null, "[null]"),
            new Site("DEV Community", "https://dev.to/%s", null, null, null),
            new Site("Medium", "https://medium.com/@%s", null, null, null),
            new Site("Pinterest", "https://www.pinterest.com/%s/", null, null, null),
            new Site("SoundCloud", "https://soundcloud.com/%s", null, null, null),
            new Site("Docker Hub", "https://hub.docker.com/v2/users/%s/", "https://hub.docker.com/u/%s", null, null),
            new Site("PyPI", "https://pypi.org/user/%s/", null, null, null),
            new Site("Chess.com", "https://api.chess.com/pub/player/%s", "https://www.chess.com/member/%s", null, null),
            new Site("Lichess", "https://lichess.org/api/user/%s", "https://lichess.org/@/%s", null, null),
            new Site("CodePen", "https://codepen.io/%s", null, null, null),
            new Site("Replit", "https://replit.com/@%s", null, null, null),
            new Site("Kaggle", "https://www.kaggle.com/%s", null, null, null),
            new Site("Dribbble", "https://dribbble.com/%s", null, null, null),
            new Site("Behance", "https://www.behance.net/%s", null, null, null),
            new Site("Vimeo", "https://vimeo.com/%s", null, null, null),
            new Site("Linktree", "https://linktr.ee/%s", null, null, null),
            new Site("Tumblr", "https://%s.tumblr.com", null, null, null),
            new Site("WordPress", "https://%s.wordpress.com", null, null, null),
            new Site("Gravatar", "https://gravatar.com/%s", null, null, null),
            new Site("Steam", "https://steamcommunity.com/id/%s", null, null, "The specified profile could not be found"),
    };

    @Override
    public String name() {
        return "Username footprint (24 sites)";
    }

    @Override
    public boolean supports(QueryType t, boolean deep) {
        return t == QueryType.USERNAME || t == QueryType.EMAIL || (t == QueryType.NAME && deep);
    }

    private static String sanitize(String s) {
        String c = s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_.-]", "");
        return c.length() >= 3 && c.length() <= 30 ? c : null;
    }

    private static List<String> candidates(ScanContext ctx) {
        Set<String> out = new LinkedHashSet<>();
        String q = ctx.query;
        if (ctx.type == QueryType.USERNAME) {
            String c = sanitize(q.replaceFirst("^@", ""));
            if (c != null) out.add(c);
        } else if (ctx.type == QueryType.EMAIL) {
            if (QueryClassifier.isEmail(q)) {
                String local = q.substring(0, q.indexOf('@'));
                int plus = local.indexOf('+');
                if (plus > 0) local = local.substring(0, plus);
                String c = sanitize(local);
                if (c != null) out.add(c);
            }
        } else {
            String[] parts = q.toLowerCase(Locale.ROOT).split("\\s+");
            if (parts.length >= 2) {
                String a = parts[0], b = parts[parts.length - 1];
                for (String s : new String[]{a + b, a + "_" + b, a + "." + b}) {
                    String c = sanitize(s);
                    if (c != null) out.add(c);
                }
            }
        }
        return new ArrayList<>(out);
    }

    @Override
    public void run(ScanContext ctx, Sink sink) throws Exception {
        List<String> names = candidates(ctx);
        if (names.isEmpty()) return;
        ExecutorService pool = Executors.newFixedThreadPool(8, r -> {
            Thread t = new Thread(r, "osint-user");
            t.setDaemon(true);
            return t;
        });
        try {
            List<Callable<Void>> jobs = new ArrayList<>();
            for (String user : names) {
                for (Site s : SITES) {
                    if (s.check.startsWith("https://%s") && !user.matches("[a-z0-9-]+")) continue;
                    jobs.add(() -> {
                        if (ctx.cancelled()) return null;
                        try {
                            Http.Resp r = Http.getLimited(String.format(s.check, U.encPath(user)), 300_000);
                            boolean found = r.code == 200;
                            if (found && s.exactMiss != null && r.body.trim().equals(s.exactMiss)) found = false;
                            if (found && s.containsMiss != null && r.body.contains(s.containsMiss)) found = false;
                            if (found) {
                                sink.add(new Finding("Profiles", s.name + " · " + user,
                                        "Profile likely exists (HTTP 200). Some sites answer 200 for any name, so verify manually."
                                                + (ctx.type == QueryType.USERNAME ? "" : "\nDerived from the " + ctx.type.label.toLowerCase(Locale.ROOT) + ", not typed by you."),
                                        String.format(s.view, U.encPath(user)), "Username check"));
                            }
                        } catch (Exception ignored) {
                            // one site failing must not stop the others
                        }
                        return null;
                    });
                }
            }
            pool.invokeAll(jobs, 90, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }
    }
}
