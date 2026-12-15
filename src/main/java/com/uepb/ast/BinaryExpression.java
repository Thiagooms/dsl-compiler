package com.uepb.ast;

public record BinaryExpression(BinaryOperator operator, Expression left, Expression right, int line, int column)
    implements Expression {
}
