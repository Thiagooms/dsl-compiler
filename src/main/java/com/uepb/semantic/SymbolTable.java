package com.uepb.semantic;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Stack of scopes. The bottom scope holds the top-level declarations; every block
 * pushes a new scope and pops it at its closing brace. Lookups go from the innermost
 * scope outwards, which is what makes shadowing work.
 */
public class SymbolTable {

    private final Deque<Map<String, Symbol>> scopes = new ArrayDeque<>();

    public SymbolTable() {
        enterScope();
    }

    public void enterScope() {
        scopes.push(new HashMap<>());
    }

    public void exitScope() {
        scopes.pop();
    }

    /** Symbol with this name in the current (innermost) scope only. */
    public Optional<Symbol> lookupInCurrentScope(String name) {
        return Optional.ofNullable(scopes.peek().get(name));
    }

    /** Nearest visible symbol with this name, searching from the innermost scope outwards. */
    public Optional<Symbol> lookup(String name) {
        for (Map<String, Symbol> scope : scopes) {
            Symbol symbol = scope.get(name);
            if (symbol != null) {
                return Optional.of(symbol);
            }
        }
        return Optional.empty();
    }

    public void declare(Symbol symbol) {
        scopes.peek().put(symbol.name(), symbol);
    }

    public int depth() {
        return scopes.size();
    }
}
