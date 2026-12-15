package com.uepb.ast;

public enum Type {
    INT("int"), FLOAT("float"), STRING("string");

    private final String keyword;

    Type(String keyword) {
        this.keyword = keyword;
    }

    public String keyword() {
        return keyword;
    }
}
