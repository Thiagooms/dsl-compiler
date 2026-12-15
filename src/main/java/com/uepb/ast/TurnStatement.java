package com.uepb.ast;

public record TurnStatement(Direction direction, int line, int column) implements Statement {
}
