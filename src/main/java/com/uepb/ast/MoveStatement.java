package com.uepb.ast;

public record MoveStatement(Expression steps, int line, int column) implements Statement {
}
