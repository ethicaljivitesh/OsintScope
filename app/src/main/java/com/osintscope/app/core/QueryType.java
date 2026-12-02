package com.osintscope.app.core;

public enum QueryType {
    EMAIL("Email address"),
    PHONE("Phone number"),
    IP("IP address"),
    DOMAIN("Domain"),
    URL("URL"),
    USERNAME("Username / handle"),
    NAME("Person name"),
    KEYWORD("Keyword");

    public final String label;

    QueryType(String label) {
        this.label = label;
    }
}
