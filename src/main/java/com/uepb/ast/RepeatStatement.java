package com.uepb.ast;

public record RepeatStatement(Expression count, Block body, int line, int column) implements Statement {
}
