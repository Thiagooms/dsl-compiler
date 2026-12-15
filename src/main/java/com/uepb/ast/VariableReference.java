package com.uepb.ast;

public record VariableReference(String name, int line, int column) implements Expression {
}
