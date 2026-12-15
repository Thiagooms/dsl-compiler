package com.uepb.ast;

import java.util.List;

public record Block(List<Statement> statements, int line, int column) implements Statement {
}
