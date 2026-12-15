package com.uepb.ast;

import java.util.Optional;

/** The else branch is either a Block or another IfStatement (else if). */
public record IfStatement(Expression condition, Block thenBlock, Optional<Statement> elseBranch, int line, int column)
    implements Statement {
}
