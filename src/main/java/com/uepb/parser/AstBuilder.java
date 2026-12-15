package com.uepb.parser;

import java.util.List;
import java.util.Optional;

import org.antlr.v4.runtime.ParserRuleContext;
import org.antlr.v4.runtime.Token;
import org.antlr.v4.runtime.tree.TerminalNode;

import com.uepb.RoboLangLexer;
import com.uepb.RoboLangParser.*;
import com.uepb.ast.*;
import com.uepb.exceptions.SyntaxException;

/**
 * Converts ANTLR's parse tree into the AST. The parse tree mirrors the grammar
 * (semicolons, parentheses, one node per precedence level); the AST keeps only
 * what the next phases need.
 */
public class AstBuilder {

    public Program build(ProgramContext ctx) {
        return new Program(statements(ctx.statement()), line(ctx), column(ctx));
    }

    private List<Statement> statements(List<StatementContext> contexts) {
        return contexts.stream().map(this::statement).toList();
    }

    private Statement statement(StatementContext ctx) {
        if (ctx.declaration() != null) return declaration(ctx.declaration());
        if (ctx.assignment() != null) return assignment(ctx.assignment());
        if (ctx.ifStatement() != null) return ifStatement(ctx.ifStatement());
        if (ctx.whileStatement() != null) return whileStatement(ctx.whileStatement());
        if (ctx.repeatStatement() != null) return repeatStatement(ctx.repeatStatement());
        if (ctx.moveStatement() != null) return moveStatement(ctx.moveStatement());
        if (ctx.turnStatement() != null) return turnStatement(ctx.turnStatement());
        if (ctx.printStatement() != null) return printStatement(ctx.printStatement());
        return block(ctx.block());
    }

    private VarDeclaration declaration(DeclarationContext ctx) {
        Type type = switch (ctx.type().getStart().getType()) {
            case RoboLangLexer.INT_TYPE -> Type.INT;
            case RoboLangLexer.FLOAT_TYPE -> Type.FLOAT;
            default -> Type.STRING;
        };
        Optional<Expression> initializer = Optional.ofNullable(ctx.expression()).map(this::expression);
        return new VarDeclaration(type, ctx.ID().getText(), initializer, line(ctx), column(ctx));
    }

    private Assignment assignment(AssignmentContext ctx) {
        return new Assignment(ctx.ID().getText(), expression(ctx.expression()), line(ctx), column(ctx));
    }

    private IfStatement ifStatement(IfStatementContext ctx) {
        Optional<Statement> elseBranch = Optional.empty();
        if (ctx.ifStatement() != null) {
            elseBranch = Optional.of(ifStatement(ctx.ifStatement()));
        } else if (ctx.block().size() > 1) {
            elseBranch = Optional.of(block(ctx.block(1)));
        }
        return new IfStatement(expression(ctx.expression()), block(ctx.block(0)), elseBranch, line(ctx), column(ctx));
    }

    private WhileStatement whileStatement(WhileStatementContext ctx) {
        return new WhileStatement(expression(ctx.expression()), block(ctx.block()), line(ctx), column(ctx));
    }

    private RepeatStatement repeatStatement(RepeatStatementContext ctx) {
        return new RepeatStatement(expression(ctx.expression()), block(ctx.block()), line(ctx), column(ctx));
    }

    private MoveStatement moveStatement(MoveStatementContext ctx) {
        return new MoveStatement(expression(ctx.expression()), line(ctx), column(ctx));
    }

    private TurnStatement turnStatement(TurnStatementContext ctx) {
        Direction direction = ctx.direction.getType() == RoboLangLexer.LEFT ? Direction.LEFT : Direction.RIGHT;
        return new TurnStatement(direction, line(ctx), column(ctx));
    }

    private PrintStatement printStatement(PrintStatementContext ctx) {
        return new PrintStatement(expression(ctx.expression()), line(ctx), column(ctx));
    }

    private Block block(BlockContext ctx) {
        return new Block(statements(ctx.statement()), line(ctx), column(ctx));
    }

    // Expressions

    private Expression expression(ExpressionContext ctx) {
        return orExpression(ctx.orExpression());
    }

    private Expression orExpression(OrExpressionContext ctx) {
        Expression result = andExpression(ctx.andExpression(0));
        for (int i = 1; i < ctx.andExpression().size(); i++) {
            result = binary(BinaryOperator.OR, result, andExpression(ctx.andExpression(i)));
        }
        return result;
    }

    private Expression andExpression(AndExpressionContext ctx) {
        Expression result = notExpression(ctx.notExpression(0));
        for (int i = 1; i < ctx.notExpression().size(); i++) {
            result = binary(BinaryOperator.AND, result, notExpression(ctx.notExpression(i)));
        }
        return result;
    }

    private Expression notExpression(NotExpressionContext ctx) {
        if (ctx.NOT() != null) {
            return new UnaryExpression(UnaryOperator.NOT, notExpression(ctx.notExpression()), line(ctx), column(ctx));
        }
        return comparison(ctx.comparison());
    }

    private Expression comparison(ComparisonContext ctx) {
        Expression left = additive(ctx.additive(0));
        if (ctx.operator == null) {
            return left;
        }
        return binary(BinaryOperator.fromSymbol(ctx.operator.getText()), left, additive(ctx.additive(1)));
    }

    /** Left-associative fold: a - b - c becomes (a - b) - c. */
    private Expression additive(AdditiveContext ctx) {
        Expression result = multiplicative(ctx.multiplicative(0));
        for (int i = 1; i < ctx.multiplicative().size(); i++) {
            String symbol = operatorBefore(ctx, ctx.multiplicative(i));
            result = binary(BinaryOperator.fromSymbol(symbol), result, multiplicative(ctx.multiplicative(i)));
        }
        return result;
    }

    private Expression multiplicative(MultiplicativeContext ctx) {
        Expression result = unary(ctx.unary(0));
        for (int i = 1; i < ctx.unary().size(); i++) {
            String symbol = operatorBefore(ctx, ctx.unary(i));
            result = binary(BinaryOperator.fromSymbol(symbol), result, unary(ctx.unary(i)));
        }
        return result;
    }

    private Expression unary(UnaryContext ctx) {
        if (ctx.MINUS() != null) {
            return new UnaryExpression(UnaryOperator.NEGATE, unary(ctx.unary()), line(ctx), column(ctx));
        }
        return primary(ctx.primary());
    }

    private Expression primary(PrimaryContext ctx) {
        return switch (ctx) {
            case IntLiteralContext c -> new IntLiteral(parseInt(c.INT_LITERAL()), line(c), column(c));
            case FloatLiteralContext c ->
                new FloatLiteral(Double.parseDouble(c.FLOAT_LITERAL().getText()), line(c), column(c));
            case StringLiteralContext c ->
                new StringLiteral(unescape(c.STRING_LITERAL().getText()), line(c), column(c));
            case VariableReferenceContext c -> new VariableReference(c.ID().getText(), line(c), column(c));
            case ParenthesizedContext c -> expression(c.expression());
            default -> throw new IllegalStateException("unexpected primary: " + ctx.getText());
        };
    }

    // Helpers

    /** A binary node starts where its left operand starts. */
    private static BinaryExpression binary(BinaryOperator operator, Expression left, Expression right) {
        return new BinaryExpression(operator, left, right, left.line(), left.column());
    }

    /** The operator token is the child right before the given operand. */
    private static String operatorBefore(ParserRuleContext parent, ParserRuleContext operand) {
        int index = parent.children.indexOf(operand);
        return parent.getChild(index - 1).getText();
    }

    private static int parseInt(TerminalNode node) {
        try {
            return Integer.parseInt(node.getText());
        } catch (NumberFormatException e) {
            Token token = node.getSymbol();
            throw new SyntaxException("integer literal '%s' is out of range".formatted(node.getText()),
                token.getLine(), token.getCharPositionInLine() + 1);
        }
    }

    /** Removes the quotes and resolves \" \\ \n, the only escapes the lexer accepts. */
    static String unescape(String literal) {
        String body = literal.substring(1, literal.length() - 1);
        var out = new StringBuilder();
        for (int i = 0; i < body.length(); i++) {
            char c = body.charAt(i);
            if (c == '\\') {
                char next = body.charAt(++i);
                out.append(next == 'n' ? '\n' : next);
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }

    private static int line(ParserRuleContext ctx) {
        return ctx.getStart().getLine();
    }

    private static int column(ParserRuleContext ctx) {
        return ctx.getStart().getCharPositionInLine() + 1;
    }
}
