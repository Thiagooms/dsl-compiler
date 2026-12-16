package com.uepb.interpreter;

/** The four directions the robot can face, in clockwise order. */
public enum Heading {
    NORTH(0, 1), EAST(1, 0), SOUTH(0, -1), WEST(-1, 0);

    private final int dx;
    private final int dy;

    Heading(int dx, int dy) {
        this.dx = dx;
        this.dy = dy;
    }

    public int dx() {
        return dx;
    }

    public int dy() {
        return dy;
    }

    public Heading turnRight() {
        return values()[(ordinal() + 1) % 4];
    }

    public Heading turnLeft() {
        return values()[(ordinal() + 3) % 4];
    }

    @Override
    public String toString() {
        return name().toLowerCase();
    }
}
