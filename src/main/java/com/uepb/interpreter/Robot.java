package com.uepb.interpreter;

import com.uepb.ast.Direction;

/**
 * The simulated robot on a 10 x 10 grid. It starts at (0, 0) facing north;
 * x grows to the right and y grows upwards.
 */
public class Robot {

    public static final int GRID_SIZE = 10;

    private int x = 0;
    private int y = 0;
    private Heading heading = Heading.NORTH;

    /**
     * Moves one cell at a time. Returns false, leaving the robot on the last valid cell,
     * if a step would leave the grid.
     */
    public boolean move(int steps) {
        for (int i = 0; i < steps; i++) {
            int nextX = x + heading.dx();
            int nextY = y + heading.dy();
            if (nextX < 0 || nextX >= GRID_SIZE || nextY < 0 || nextY >= GRID_SIZE) {
                return false;
            }
            x = nextX;
            y = nextY;
        }
        return true;
    }

    public void turn(Direction direction) {
        heading = direction == Direction.LEFT ? heading.turnLeft() : heading.turnRight();
    }

    public int x() {
        return x;
    }

    public int y() {
        return y;
    }

    public Heading heading() {
        return heading;
    }

    /** "(x, y)" */
    public String position() {
        return "(%d, %d)".formatted(x, y);
    }
}
