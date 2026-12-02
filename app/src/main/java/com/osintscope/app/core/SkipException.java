package com.osintscope.app.core;

/** Thrown by a module that cannot run (missing key, wrong input) - not an error. */
public final class SkipException extends Exception {
    public SkipException(String message) {
        super(message);
    }
}
