package com.osintscope.app.core;

public abstract class OsintModule {
    public abstract String name();

    public abstract boolean supports(QueryType type, boolean deep);

    public abstract void run(ScanContext ctx, Sink sink) throws Exception;
}
