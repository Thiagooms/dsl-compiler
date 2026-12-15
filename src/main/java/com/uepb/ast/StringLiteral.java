package com.uepb.ast;

/** The value has no surrounding quotes and its escapes are already resolved. */
public record StringLiteral(String value, int line, int column) implements Expression {
}
