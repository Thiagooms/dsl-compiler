package com.uepb.ast;

public record PrintStatement(Expression value, int line, int column) implements Statement {
}
