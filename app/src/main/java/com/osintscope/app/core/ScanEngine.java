package com.osintscope.app.core;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import com.osintscope.app.modules.Modules;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/** Runs all applicable modules in parallel and reports results on the main thread. */
public final class ScanEngine {
    public static final int RUNNING = 0, OK = 1, SKIPPED = 2, FAILED = 3;

    public interface Listener {
        void onPlan(int totalModules);

        void onModuleState(String module, int state, String message);

        void onFinding(Finding f);

        void onDone();
    }

    private final ExecutorService pool = Executors.newFixedThreadPool(6, r -> {
        Thread t = new Thread(r, "osint-scan");
        t.setDaemon(true);
        return t;
    });
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Set<String> seen = Collections.synchronizedSet(new HashSet<>());
    private volatile boolean cancelled;

    public boolean isCancelled() {
        return cancelled;
    }

    public void cancel() {
        cancelled = true;
        pool.shutdownNow();
    }

    private void post(Runnable r) {
        main.post(() -> {
            if (!cancelled) r.run();
        });
    }

    public void start(Context c, String query, QueryType type, boolean deep, Listener l) {
        ScanContext ctx = new ScanContext(c.getApplicationContext(), query, type, deep, this);
        List<OsintModule> mods = Modules.select(type, deep);
        AtomicInteger left = new AtomicInteger(mods.size());
        post(() -> l.onPlan(mods.size()));
        if (mods.isEmpty()) {
            post(l::onDone);
            return;
        }
        for (OsintModule m : mods) {
            pool.execute(() -> {
                post(() -> l.onModuleState(m.name(), RUNNING, null));
                int state = OK;
                String msg = null;
                try {
                    m.run(ctx, f -> {
                        if (cancelled) return;
                        String key = f.category + "|" + f.title + "|" + f.url;
                        if (seen.add(key)) post(() -> l.onFinding(f));
                    });
                } catch (SkipException e) {
                    state = SKIPPED;
                    msg = e.getMessage();
                } catch (InterruptedException e) {
                    state = FAILED;
                    msg = "cancelled";
                } catch (Exception e) {
                    state = FAILED;
                    msg = e.getClass().getSimpleName() + ": " + e.getMessage();
                }
                final int fs = state;
                final String fm = msg;
                post(() -> l.onModuleState(m.name(), fs, fm));
                if (left.decrementAndGet() == 0) post(l::onDone);
            });
        }
    }
}
