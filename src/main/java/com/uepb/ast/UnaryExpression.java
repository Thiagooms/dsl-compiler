package com.uepb.ast;

public record UnaryExpression(UnaryOperator operator, Expression operand, int line, int column)
    implements Expression {
}
