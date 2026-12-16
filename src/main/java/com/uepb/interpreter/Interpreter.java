package com.uepb.interpreter;

import java.io.PrintStream;

import com.uepb.ast.*;
import com.uepb.exceptions.RoboLangRuntimeException;

/**
 * Executes a Program that already passed the semantic analysis, so types are known
 * to be correct. Only errors that depend on run-time values are checked here.
 * Values: Integer (int), Double (float), String (string) and Boolean (internal bool).
 */
public class Interpreter {

    private final PrintStream out;
    private Environment environment;
    private Robot robot;

    public Interpreter(PrintStream out) {
        this.out = out;
    }

    public void run(Program program) {
        environment = new Environment();
        robot = new Robot();
        for (Statement statement : program.statements()) {
            execute(statement);
        }
        out.printf("[robot] final position %s facing %s%n", robot.position(), robot.heading());
    }

    public Robot robot() {
        return robot;
    }

    // Statements

    private void execute(Statement statement) {
        switch (statement) {
            case VarDeclaration d -> environment.declare(d.name(), d.type(),
                d.initializer().map(this::evaluate).orElseGet(() -> Environment.defaultValue(d.type())));
            case Assignment a -> environment.assign(a.name(), evaluate(a.value()));
            case IfStatement i -> {
                if (isTrue(i.condition())) {
                    execute(i.thenBlock());
                } else {
                    i.elseBranch().ifPresent(this::execute);
                }
            }
            case WhileStatement w -> {
                while (isTrue(w.condition())) {
                    execute(w.body());
                }
            }
            case RepeatStatement r -> {
                // The count is evaluated once, before the first iteration.
                int count = (Integer) evaluate(r.count());
                for (int i = 0; i < count; i++) {
                    execute(r.body());
                }
            }
            case MoveStatement m -> move(m);
            case TurnStatement t -> {
                robot.turn(t.direction());
                out.printf("[robot] turned %s, now facing %s%n",
                    t.direction().name().toLowerCase(), robot.heading());
            }
            case PrintStatement p -> out.println(format(evaluate(p.value())));
            case Block b -> {
                environment.enterScope();
                try {
                    for (Statement inner : b.statements()) {
                        execute(inner);
                    }
                } finally {
                    environment.exitScope();
                }
            }
        }
    }

    private void move(MoveStatement m) {
        int steps = (Integer) evaluate(m.steps());
        if (steps < 0) {
            throw new RoboLangRuntimeException(
                "move steps must not be negative, got %d".formatted(steps), m.line(), m.column());
        }
        if (!robot.move(steps)) {
            throw new RoboLangRuntimeException("robot hit the wall at %s facing %s"
                .formatted(robot.position(), robot.heading()), m.line(), m.column());
        }
        out.printf("[robot] moved to %s facing %s%n", robot.position(), robot.heading());
    }

    private boolean isTrue(Expression condition) {
        return (Boolean) evaluate(condition);
    }

    /** int as 3, float in Java's format (1.5, 2.0), string without quotes, bool as true/false. */
    private static String format(Object value) {
        return String.valueOf(value);
    }

    // Expressions

    private Object evaluate(Expression expression) {
        return switch (expression) {
            case IntLiteral i -> i.value();
            case FloatLiteral f -> f.value();
            case StringLiteral s -> s.value();
            case VariableReference v -> environment.get(v.name());
            case UnaryExpression u -> unary(u);
            case BinaryExpression b -> binary(b);
        };
    }

    private Object unary(UnaryExpression u) {
        Object operand = evaluate(u.operand());
        return switch (u.operator()) {
            case NOT -> !(Boolean) operand;
            case NEGATE -> operand instanceof Integer i ? (Object) (-i) : (Object) (-(Double) operand);
        };
    }

    private Object binary(BinaryExpression b) {
        // and/or short-circuit: the right side runs only when it can change the result.
        if (b.operator() == BinaryOperator.AND) {
            return (Boolean) evaluate(b.left()) && (Boolean) evaluate(b.right());
        }
        if (b.operator() == BinaryOperator.OR) {
            return (Boolean) evaluate(b.left()) || (Boolean) evaluate(b.right());
        }

        Object left = evaluate(b.left());
        Object right = evaluate(b.right());

        if (left instanceof String l && right instanceof String r) {
            return switch (b.operator()) {
                case ADD -> l + r;
                case EQUAL -> l.equals(r);
                case NOT_EQUAL -> !l.equals(r);
                default -> throw new IllegalStateException("invalid string operator: " + b.operator());
            };
        }

        if (left instanceof Integer l && right instanceof Integer r) {
            return switch (b.operator()) {
                case ADD -> l + r;
                case SUBTRACT -> l - r;
                case MULTIPLY -> l * r;
                case DIVIDE -> l / nonZero(r, b);
                case MODULO -> l % nonZero(r, b);
                default -> compare(Integer.compare(l, r), b.operator());
            };
        }

        double l = ((Number) left).doubleValue();
        double r = ((Number) right).doubleValue();
        return switch (b.operator()) {
            case ADD -> l + r;
            case SUBTRACT -> l - r;
            case MULTIPLY -> l * r;
            case DIVIDE -> l / nonZero(r, b);
            default -> compare(Double.compare(l, r), b.operator());
        };
    }

    private static boolean compare(int order, BinaryOperator operator) {
        return switch (operator) {
            case EQUAL -> order == 0;
            case NOT_EQUAL -> order != 0;
            case LESS -> order < 0;
            case LESS_EQUAL -> order <= 0;
            case GREATER -> order > 0;
            case GREATER_EQUAL -> order >= 0;
            default -> throw new IllegalStateException("not a comparison: " + operator);
        };
    }

    private static int nonZero(int divisor, BinaryExpression b) {
        if (divisor == 0) {
            throw divisionByZero(b);
        }
        return divisor;
    }

    private static double nonZero(double divisor, BinaryExpression b) {
        if (divisor == 0.0) {
            throw divisionByZero(b);
        }
        return divisor;
    }

    private static RoboLangRuntimeException divisionByZero(BinaryExpression b) {
        String what = b.operator() == BinaryOperator.MODULO ? "modulo by zero" : "division by zero";
        return new RoboLangRuntimeException(what, b.line(), b.column());
    }
}
