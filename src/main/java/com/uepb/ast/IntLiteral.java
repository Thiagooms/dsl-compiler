package com.uepb.ast;

public record IntLiteral(int value, int line, int column) implements Expression {
}
