package com.uepb.exceptions;

public class LexicalException extends RuntimeException {

    private final int line;
    private final int column;

    /**
     * @param line   1-based line where the problem starts
     * @param column 1-based column where the problem starts
     */
    public LexicalException(String message, int line, int column) {
        super("Lexical error [line %d, column %d]: %s".formatted(line, column, message));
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
