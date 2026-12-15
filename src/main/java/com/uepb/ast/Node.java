package com.uepb.ast;

/** Every AST node remembers where it starts in the source (1-based line and column). */
public interface Node {
    int line();
    int column();
}
