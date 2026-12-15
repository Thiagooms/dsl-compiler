package com.uepb.ast;

public record FloatLiteral(double value, int line, int column) implements Expression {
}
