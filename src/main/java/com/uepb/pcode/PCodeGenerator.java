package com.uepb.pcode;

import java.math.BigDecimal;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

import com.uepb.ast.*;
import com.uepb.exceptions.SemanticException;
import com.uepb.semantic.ValueType;

/**
 * Translates a semantically valid AST into P-code for the course's P-Code Machine (pcode.jar).
 *
 * The machine is stack based: operands are pushed, instructions consume the top of the stack,
 * and variables live in memory addresses ($N) read with lod and written with sto.
 * The robot state is kept in fixed addresses: $0 = x, $1 = y, $2 = heading (0 north, 1 east,
 * 2 south, 3 west). The generated program prints exactly what the Interpreter prints.
 */
public class PCodeGenerator {

    private static final int X = 0;
    private static final int Y = 1;
    private static final int HEADING = 2;
    private static final int GRID_MAX = 9;
    private static final String[] HEADING_NAMES = {"north", "east", "south", "west"};

    private record Variable(int address, ValueType type) {
    }

    private final StringBuilder code = new StringBuilder();
    private final Deque<Map<String, Variable>> scopes = new ArrayDeque<>();
    private final AddressAllocator addresses = new AddressAllocator(HEADING + 1);
    private int labelCount = 0;

    public String generate(Program program) {
        scopes.push(new HashMap<>());
        for (int address : new int[] {X, Y, HEADING}) {
            store(address, () -> emit("push 0"));
        }
        for (Statement statement : program.statements()) {
            statement(statement);
        }
        text("[robot] final position ");
        position();
        text(" facing ");
        headingName();
        newline();
        emit("hlt");
        return code.toString();
    }

    // Statements

    private void statement(Statement statement) {
        switch (statement) {
            case VarDeclaration d -> declaration(d);
            case Assignment a -> {
                Variable target = lookup(a.name());
                assign(target, a.value());
            }
            case IfStatement i -> ifStatement(i);
            case WhileStatement w -> {
                String start = newLabel();
                String end = newLabel();
                label(start);
                expression(w.condition());
                emit("fjp " + end);
                statement(w.body());
                emit("ujp " + start);
                label(end);
            }
            case RepeatStatement r -> repeat(r);
            case MoveStatement m -> move(m);
            case TurnStatement t -> {
                // heading = (heading + 1) % 4 to the right, (heading + 3) % 4 to the left
                int delta = t.direction() == Direction.RIGHT ? 1 : 3;
                store(HEADING, () -> {
                    load(HEADING);
                    emit("push " + delta);
                    emit("add");
                    emit("push 4");
                    emit("mod");
                });
                text("[robot] turned " + t.direction().name().toLowerCase() + ", now facing ");
                headingName();
                newline();
            }
            case PrintStatement p -> {
                expression(p.value());
                emit("out");
                newline();
            }
            case Block b -> {
                int marker = addresses.marker();
                scopes.push(new HashMap<>());
                for (Statement inner : b.statements()) {
                    statement(inner);
                }
                scopes.pop();
                addresses.restore(marker);
            }
        }
    }

    private void declaration(VarDeclaration d) {
        var variable = new Variable(addresses.allocate(), ValueType.of(d.type()));
        if (d.initializer().isPresent()) {
            // Generated before the name is registered, so "int x = x;" refers to an outer x.
            assign(variable, d.initializer().get());
        } else {
            store(variable.address(), () -> emit(switch (d.type()) {
                case INT -> "push 0";
                case FLOAT -> "push 0.0";
                case STRING -> "push \"\"";
            }));
        }
        scopes.peek().put(d.name(), variable);
    }

    private void assign(Variable target, Expression value) {
        store(target.address(), () -> {
            ValueType type = expression(value);
            if (target.type() == ValueType.FLOAT && type == ValueType.INT) {
                emit("to float");
            }
        });
    }

    private void ifStatement(IfStatement i) {
        String elseLabel = newLabel();
        String end = newLabel();
        expression(i.condition());
        emit("fjp " + elseLabel);
        statement(i.thenBlock());
        emit("ujp " + end);
        label(elseLabel);
        i.elseBranch().ifPresent(this::statement);
        label(end);
    }

    /** The count is stored once in a hidden counter that is decremented on each iteration. */
    private void repeat(RepeatStatement r) {
        int marker = addresses.marker();
        int counter = addresses.allocate();
        String start = newLabel();
        String end = newLabel();
        store(counter, () -> expression(r.count()));
        label(start);
        load(counter);
        emit("push 0");
        emit("grt");
        emit("fjp " + end);
        statement(r.body());
        decrement(counter);
        emit("ujp " + start);
        label(end);
        addresses.restore(marker);
    }

    /** Walks one cell at a time, stopping with an error if the next cell is outside the grid. */
    private void move(MoveStatement m) {
        int marker = addresses.marker();
        int steps = addresses.allocate();
        int nextX = addresses.allocate();
        int nextY = addresses.allocate();
        String valid = newLabel();
        String loop = newLabel();
        String done = newLabel();
        String wall = newLabel();

        store(steps, () -> expression(m.steps()));
        load(steps);
        emit("push 0");
        emit("let");
        emit("fjp " + valid);
        errorPrefix(m);
        text("move steps must not be negative, got ");
        load(steps);
        emit("out");
        newline();
        emit("hlt");
        label(valid);

        label(loop);
        load(steps);
        emit("push 0");
        emit("grt");
        emit("fjp " + done);
        nextCoordinate(nextX, X, 1, 3);   // east adds 1 to x, west subtracts 1
        nextCoordinate(nextY, Y, 0, 2);   // north adds 1 to y, south subtracts 1
        for (int address : new int[] {nextX, nextY}) {
            load(address);
            emit("push 0");
            emit("let");
            emit("tjp " + wall);
            load(address);
            emit("push " + GRID_MAX);
            emit("grt");
            emit("tjp " + wall);
        }
        store(X, () -> load(nextX));
        store(Y, () -> load(nextY));
        decrement(steps);
        emit("ujp " + loop);

        label(wall);
        errorPrefix(m);
        text("robot hit the wall at ");
        position();
        text(" facing ");
        headingName();
        newline();
        emit("hlt");

        label(done);
        text("[robot] moved to ");
        position();
        text(" facing ");
        headingName();
        newline();
        addresses.restore(marker);
    }

    /** target = coordinate + 1 when heading == plusHeading, - 1 when heading == minusHeading. */
    private void nextCoordinate(int target, int coordinate, int plusHeading, int minusHeading) {
        String notPlus = newLabel();
        String end = newLabel();
        store(target, () -> {
            load(coordinate);
            headingIs(plusHeading);
            emit("fjp " + notPlus);
            emit("push 1");
            emit("add");
            emit("ujp " + end);
            label(notPlus);
            headingIs(minusHeading);
            emit("fjp " + end);
            emit("push 1");
            emit("sub");
            label(end);
        });
    }

    // Expressions: each one leaves its value on top of the stack and returns its type.

    private ValueType expression(Expression expression) {
        return switch (expression) {
            case IntLiteral i -> {
                emit("push " + i.value());
                yield ValueType.INT;
            }
            case FloatLiteral f -> {
                emit("push " + BigDecimal.valueOf(f.value()).toPlainString());
                yield ValueType.FLOAT;
            }
            case StringLiteral s -> {
                emit("push " + quote(s.value()));
                yield ValueType.STRING;
            }
            case VariableReference v -> {
                Variable variable = lookup(v.name());
                load(variable.address());
                yield variable.type();
            }
            case UnaryExpression u -> unary(u);
            case BinaryExpression b -> binary(b);
        };
    }

    private ValueType unary(UnaryExpression u) {
        ValueType type = expression(u.operand());
        if (u.operator() == UnaryOperator.NOT) {
            emit("not");
        } else {
            emit("push -1");
            emit("mul");
        }
        return type;
    }

    private ValueType binary(BinaryExpression b) {
        if (b.operator() == BinaryOperator.AND || b.operator() == BinaryOperator.OR) {
            return shortCircuit(b);
        }
        ValueType left = expression(b.left());
        ValueType right = expression(b.right());
        if (left == ValueType.STRING && right == ValueType.STRING) {
            if (b.operator() != BinaryOperator.ADD) {
                throw new SemanticException("P-code backend does not support string comparison",
                    b.line(), b.column());
            }
            emit("sct");
            return ValueType.STRING;
        }
        ValueType numeric = left == ValueType.INT && right == ValueType.INT ? ValueType.INT : ValueType.FLOAT;
        switch (b.operator()) {
            case ADD -> emit("add");
            case SUBTRACT -> emit("sub");
            case MULTIPLY -> emit("mul");
            case DIVIDE -> {
                checkNotZero(b, "division by zero");
                emit("div");
                if (numeric == ValueType.INT) {
                    emit("to int");   // the machine divides as decimals; truncate like Java
                }
            }
            case MODULO -> {
                checkNotZero(b, "modulo by zero");
                emit("mod");
            }
            default -> {
                emit(switch (b.operator()) {
                    case LESS -> "let";
                    case LESS_EQUAL -> "lte";
                    case GREATER -> "grt";
                    case GREATER_EQUAL -> "gte";
                    case EQUAL -> "equ";
                    default -> "neq";
                });
                return ValueType.BOOL;
            }
        }
        return numeric;
    }

    /**
     * and: if the left side is false it is the result, without evaluating the right side.
     * or: if the left side is true it is the result. The copy made by dup is what fjp/tjp consume.
     */
    private ValueType shortCircuit(BinaryExpression b) {
        String end = newLabel();
        expression(b.left());
        emit("dup");
        emit((b.operator() == BinaryOperator.AND ? "fjp " : "tjp ") + end);
        emit("pop");
        expression(b.right());
        label(end);
        return ValueType.BOOL;
    }

    /** The divisor is on top of the stack: stop with a runtime error if it is zero. */
    private void checkNotZero(BinaryExpression b, String message) {
        String ok = newLabel();
        emit("dup");
        emit("push 0");
        emit("equ");
        emit("fjp " + ok);
        errorPrefix(b);
        text(message);
        newline();
        emit("hlt");
        label(ok);
    }

    // Output helpers

    private void errorPrefix(Node node) {
        text("Runtime error [line %d, column %d]: ".formatted(node.line(), node.column()));
    }

    private void text(String value) {
        emit("push " + quote(value));
        emit("out");
    }

    private void newline() {
        text("\n");
    }

    /** "(x, y)" */
    private void position() {
        text("(");
        load(X);
        emit("out");
        text(", ");
        load(Y);
        emit("out");
        text(")");
    }

    private void headingName() {
        String end = newLabel();
        for (int heading = 0; heading < HEADING_NAMES.length; heading++) {
            String next = newLabel();
            headingIs(heading);
            emit("fjp " + next);
            text(HEADING_NAMES[heading]);
            emit("ujp " + end);
            label(next);
        }
        label(end);
    }

    // Low-level helpers

    private void headingIs(int heading) {
        load(HEADING);
        emit("push " + heading);
        emit("equ");
    }

    private void load(int address) {
        emit("push $" + address);
        emit("lod");
    }

    /** push $address, the value produced by valueCode, sto */
    private void store(int address, Runnable valueCode) {
        emit("push $" + address);
        valueCode.run();
        emit("sto");
    }

    private void decrement(int address) {
        store(address, () -> {
            load(address);
            emit("push 1");
            emit("sub");
        });
    }

    private Variable lookup(String name) {
        for (Map<String, Variable> scope : scopes) {
            Variable variable = scope.get(name);
            if (variable != null) {
                return variable;
            }
        }
        throw new IllegalStateException("variable not declared: " + name);
    }

    private static String quote(String value) {
        return '"' + value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + '"';
    }

    private String newLabel() {
        return "L" + labelCount++;
    }

    private void label(String name) {
        emit(name + ":");
    }

    private void emit(String instruction) {
        code.append(instruction).append('\n');
    }
}
