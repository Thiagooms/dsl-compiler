package com.uepb.exceptions;

public class SemanticException extends RuntimeException {

    private final int line;
    private final int column;

    /**
     * @param line   1-based line of the AST node that caused the error
     * @param column 1-based column of the AST node that caused the error
     */
    public SemanticException(String message, int line, int column) {
        super("Semantic error [line %d, column %d]: %s".formatted(line, column, message));
        this.line = line;
        this.column = column;
    }

    public int getLine() {
        return line;
    }

    public int getColumn() {
        return column;
    }
}
