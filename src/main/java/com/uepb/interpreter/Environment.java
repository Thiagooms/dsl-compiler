package com.uepb.interpreter;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

import com.uepb.ast.Type;

/**
 * Variable values at run time, as a stack of scopes that mirrors the blocks of the program.
 * Values are Integer, Double or String; a float variable always holds a Double.
 */
public class Environment {

    private record Slot(Type type, Object value) {
    }

    private final Deque<Map<String, Slot>> scopes = new ArrayDeque<>();

    public Environment() {
        enterScope();
    }

    public void enterScope() {
        scopes.push(new HashMap<>());
    }

    public void exitScope() {
        scopes.pop();
    }

    public void declare(String name, Type type, Object value) {
        scopes.peek().put(name, new Slot(type, coerce(type, value)));
    }

    /** Updates the nearest visible variable with this name. */
    public void assign(String name, Object value) {
        for (Map<String, Slot> scope : scopes) {
            Slot slot = scope.get(name);
            if (slot != null) {
                scope.put(name, new Slot(slot.type(), coerce(slot.type(), value)));
                return;
            }
        }
        throw new IllegalStateException("variable not declared: " + name);
    }

    public Object get(String name) {
        for (Map<String, Slot> scope : scopes) {
            Slot slot = scope.get(name);
            if (slot != null) {
                return slot.value();
            }
        }
        throw new IllegalStateException("variable not declared: " + name);
    }

    public static Object defaultValue(Type type) {
        return switch (type) {
            case INT -> 0;
            case FLOAT -> 0.0;
            case STRING -> "";
        };
    }

    /** The only implicit conversion: an int stored in a float variable becomes a Double. */
    private static Object coerce(Type type, Object value) {
        if (type == Type.FLOAT && value instanceof Integer i) {
            return i.doubleValue();
        }
        return value;
    }
}
