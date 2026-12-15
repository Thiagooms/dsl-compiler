package com.uepb.ast;

public sealed interface Expression extends Node
    permits IntLiteral, FloatLiteral, StringLiteral, VariableReference,
            BinaryExpression, UnaryExpression {
}
