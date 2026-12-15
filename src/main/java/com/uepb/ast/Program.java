package com.uepb.ast;

import java.util.List;

public record Program(List<Statement> statements, int line, int column) implements Node {
}
