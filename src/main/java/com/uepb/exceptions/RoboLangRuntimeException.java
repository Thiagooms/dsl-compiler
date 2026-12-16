package com.uepb.exceptions;

/** Error found while executing the program, such as division by zero or the robot hitting a wall. */
public class RoboLangRuntimeException extends RuntimeException {

    private final int line;
    private final int column;

    /**
     * @param line   1-based line of the AST node being executed
     * @param column 1-based column of the AST node being executed
     */
    public RoboLangRuntimeException(String message, int line, int column) {
        super("Runtime error [line %d, column %d]: %s".formatted(line, column, message));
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
