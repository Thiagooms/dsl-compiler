package com.uepb.ast;

/**
 * Text views of the AST.
 * print(): indented tree, one node per line, used by the --ast option.
 * compact(): one-line prefix form such as (+ 1 (* 2 3)), used by the tests.
 */
public final class AstPrinter {

    private AstPrinter() {
    }

    public static String print(Program program) {
        var out = new StringBuilder("Program\n");
        for (Statement statement : program.statements()) {
            statement(statement, 1, out);
        }
        return out.toString();
    }

    private static void statement(Statement statement, int depth, StringBuilder out) {
        switch (statement) {
            case VarDeclaration d -> {
                line(depth, out, "VarDeclaration %s %s".formatted(d.type().keyword(), d.name()));
                d.initializer().ifPresent(e -> expression(e, depth + 1, out));
            }
            case Assignment a -> {
                line(depth, out, "Assignment " + a.name());
                expression(a.value(), depth + 1, out);
            }
            case IfStatement i -> {
                line(depth, out, "If");
                expression(i.condition(), depth + 1, out);
                statement(i.thenBlock(), depth + 1, out);
                i.elseBranch().ifPresent(e -> {
                    line(depth + 1, out, "Else");
                    statement(e, depth + 2, out);
                });
            }
            case WhileStatement w -> {
                line(depth, out, "While");
                expression(w.condition(), depth + 1, out);
                statement(w.body(), depth + 1, out);
            }
            case RepeatStatement r -> {
                line(depth, out, "Repeat");
                expression(r.count(), depth + 1, out);
                statement(r.body(), depth + 1, out);
            }
            case MoveStatement m -> {
                line(depth, out, "Move");
                expression(m.steps(), depth + 1, out);
            }
            case TurnStatement t -> line(depth, out, "Turn " + t.direction().name().toLowerCase());
            case PrintStatement p -> {
                line(depth, out, "Print");
                expression(p.value(), depth + 1, out);
            }
            case Block b -> {
                line(depth, out, "Block");
                for (Statement inner : b.statements()) {
                    statement(inner, depth + 1, out);
                }
            }
        }
    }

    private static void expression(Expression expression, int depth, StringBuilder out) {
        switch (expression) {
            case BinaryExpression b -> {
                line(depth, out, "Binary " + b.operator().symbol());
                expression(b.left(), depth + 1, out);
                expression(b.right(), depth + 1, out);
            }
            case UnaryExpression u -> {
                line(depth, out, "Unary " + u.operator().symbol());
                expression(u.operand(), depth + 1, out);
            }
            default -> line(depth, out, compact(expression));
        }
    }

    public static String compact(Expression expression) {
        return switch (expression) {
            case IntLiteral i -> Integer.toString(i.value());
            case FloatLiteral f -> Double.toString(f.value());
            case StringLiteral s -> '"' + s.value().replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + '"';
            case VariableReference v -> v.name();
            case BinaryExpression b ->
                "(%s %s %s)".formatted(b.operator().symbol(), compact(b.left()), compact(b.right()));
            case UnaryExpression u -> "(%s %s)".formatted(u.operator().symbol(), compact(u.operand()));
        };
    }

    private static void line(int depth, StringBuilder out, String text) {
        out.append("  ".repeat(depth)).append(text).append('\n');
    }
}
