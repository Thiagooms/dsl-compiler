package com.uepb.semantic;

import static com.uepb.semantic.ValueType.BOOL;
import static com.uepb.semantic.ValueType.FLOAT;
import static com.uepb.semantic.ValueType.INT;
import static com.uepb.semantic.ValueType.STRING;

import com.uepb.ast.*;
import com.uepb.exceptions.SemanticException;

/**
 * Walks the AST checking declarations, scopes and types. The first problem found
 * stops the compilation with a SemanticException that points at the AST node.
 */
public class SemanticAnalyzer {

    private SymbolTable symbols;

    public void analyze(Program program) {
        symbols = new SymbolTable();
        for (Statement statement : program.statements()) {
            statement(statement);
        }
    }

    // Statements

    private void statement(Statement statement) {
        switch (statement) {
            case VarDeclaration d -> declaration(d);
            case Assignment a -> {
                Symbol target = resolve(a.name(), a);
                checkAssignable(target, a.value());
            }
            case IfStatement i -> {
                expectType(i.condition(), BOOL, "condition of 'if'");
                statement(i.thenBlock());
                i.elseBranch().ifPresent(this::statement);
            }
            case WhileStatement w -> {
                expectType(w.condition(), BOOL, "condition of 'while'");
                statement(w.body());
            }
            case RepeatStatement r -> {
                expectType(r.count(), INT, "count of 'repeat'");
                statement(r.body());
            }
            case MoveStatement m -> expectType(m.steps(), INT, "steps of 'move'");
            case TurnStatement t -> {
                // left/right are checked by the grammar; nothing to verify here.
            }
            case PrintStatement p -> typeOf(p.value());
            case Block b -> {
                symbols.enterScope();
                for (Statement inner : b.statements()) {
                    statement(inner);
                }
                symbols.exitScope();
            }
        }
    }

    private void declaration(VarDeclaration d) {
        symbols.lookupInCurrentScope(d.name()).ifPresent(previous -> {
            throw new SemanticException(
                "variable '%s' is already declared in this scope (line %d)".formatted(d.name(), previous.line()),
                d.line(), d.column());
        });
        var symbol = new Symbol(d.name(), ValueType.of(d.type()), d.line(), d.column());
        // The initializer is checked before declaring, so "int x = x;" does not see the new x.
        d.initializer().ifPresent(value -> checkAssignable(symbol, value));
        symbols.declare(symbol);
    }

    private void checkAssignable(Symbol target, Expression value) {
        ValueType valueType = typeOf(value);
        boolean widening = target.type() == FLOAT && valueType == INT;
        if (valueType != target.type() && !widening) {
            throw new SemanticException(
                "cannot assign %s to %s variable '%s'".formatted(valueType, target.type(), target.name()),
                value.line(), value.column());
        }
    }

    private void expectType(Expression expression, ValueType expected, String what) {
        ValueType actual = typeOf(expression);
        if (actual != expected) {
            throw new SemanticException("%s must be %s, found %s".formatted(what, expected, actual),
                expression.line(), expression.column());
        }
    }

    private Symbol resolve(String name, Node where) {
        return symbols.lookup(name).orElseThrow(() -> new SemanticException(
            "variable '%s' is not declared".formatted(name), where.line(), where.column()));
    }

    // Expressions

    public ValueType typeOf(Expression expression) {
        return switch (expression) {
            case IntLiteral i -> INT;
            case FloatLiteral f -> FLOAT;
            case StringLiteral s -> STRING;
            case VariableReference v -> resolve(v.name(), v).type();
            case UnaryExpression u -> unary(u);
            case BinaryExpression b -> binary(b);
        };
    }

    private ValueType unary(UnaryExpression u) {
        ValueType operand = typeOf(u.operand());
        return switch (u.operator()) {
            case NEGATE -> {
                if (!operand.isNumeric()) {
                    throw invalidOperand(u, "operator '-' cannot be applied to " + operand);
                }
                yield operand;
            }
            case NOT -> {
                if (operand != BOOL) {
                    throw invalidOperand(u, "operator 'not' cannot be applied to " + operand);
                }
                yield BOOL;
            }
        };
    }

    private ValueType binary(BinaryExpression b) {
        ValueType left = typeOf(b.left());
        ValueType right = typeOf(b.right());
        ValueType result = switch (b.operator()) {
            case ADD -> left == STRING && right == STRING ? STRING : arithmetic(left, right);
            case SUBTRACT, MULTIPLY, DIVIDE -> arithmetic(left, right);
            case MODULO -> left == INT && right == INT ? INT : null;
            case LESS, LESS_EQUAL, GREATER, GREATER_EQUAL -> left.isNumeric() && right.isNumeric() ? BOOL : null;
            case EQUAL, NOT_EQUAL ->
                (left.isNumeric() && right.isNumeric()) || (left == STRING && right == STRING) ? BOOL : null;
            case AND, OR -> left == BOOL && right == BOOL ? BOOL : null;
        };
        if (result == null) {
            throw invalidOperand(b, "operator '%s' cannot be applied to %s and %s"
                .formatted(b.operator().symbol(), left, right));
        }
        return result;
    }

    /** int with int stays int; any float makes it float; anything else is invalid (null). */
    private static ValueType arithmetic(ValueType left, ValueType right) {
        if (!left.isNumeric() || !right.isNumeric()) {
            return null;
        }
        return left == INT && right == INT ? INT : FLOAT;
    }

    private static SemanticException invalidOperand(Node node, String message) {
        return new SemanticException(message, node.line(), node.column());
    }
}
