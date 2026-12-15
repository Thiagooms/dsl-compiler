package com.uepb.ast;

public record Assignment(String name, Expression value, int line, int column) implements Statement {
}
