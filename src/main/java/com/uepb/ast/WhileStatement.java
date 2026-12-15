package com.uepb.ast;

public record WhileStatement(Expression condition, Block body, int line, int column) implements Statement {
}
