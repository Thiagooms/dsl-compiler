package com.uepb.semantic;

/** One entry of the symbol table: a declared variable, its type and where it was declared. */
public record Symbol(String name, ValueType type, int line, int column) {
}
