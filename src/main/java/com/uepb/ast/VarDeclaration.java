package com.uepb.ast;

import java.util.Optional;

/** "int x;" or "int x = expr;". The initializer is empty when no value is given. */
public record VarDeclaration(Type type, String name, Optional<Expression> initializer, int line, int column)
    implements Statement {
}
