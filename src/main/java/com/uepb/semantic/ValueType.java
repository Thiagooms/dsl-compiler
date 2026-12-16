package com.uepb.semantic;

import com.uepb.ast.Type;

/**
 * Types the semantic analysis works with. BOOL is internal: it is the result of
 * comparisons and of and/or/not, and a variable cannot be declared with it.
 */
public enum ValueType {
    INT("int"), FLOAT("float"), STRING("string"), BOOL("bool");

    private final String label;

    ValueType(String label) {
        this.label = label;
    }

    public boolean isNumeric() {
        return this == INT || this == FLOAT;
    }

    public static ValueType of(Type declared) {
        return switch (declared) {
            case INT -> INT;
            case FLOAT -> FLOAT;
            case STRING -> STRING;
        };
    }

    @Override
    public String toString() {
        return label;
    }
}
