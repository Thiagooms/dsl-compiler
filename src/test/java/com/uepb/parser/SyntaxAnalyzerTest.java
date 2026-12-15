package com.uepb.parser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import com.uepb.ast.*;
import com.uepb.exceptions.LexicalException;
import com.uepb.exceptions.SyntaxException;
import com.uepb.lexer.LexicalAnalyzer;

class SyntaxAnalyzerTest {

    private Program parse(String source) {
        var tokens = new LexicalAnalyzer().tokenize(source);
        var result = new SyntaxAnalyzer().parse(tokens);
        return new AstBuilder().build(result.tree());
    }

    /** Parses "int r = <expression>;" and returns the expression in prefix form. */
    private String expr(String expression) {
        var declaration = (VarDeclaration) parse("int r = " + expression + ";").statements().get(0);
        return AstPrinter.compact(declaration.initializer().orElseThrow());
    }

    private SyntaxException error(String source) {
        return assertThrows(SyntaxException.class, () -> parse(source));
    }

    @Nested
    class Valid {

        @Test
        void exampleProgramBuildsExpectedAst() throws Exception {
            Program program = parse(Files.readString(Path.of("src/test/resources/lexer/robot.robo")));
            String expected = """
                Program
                  VarDeclaration int steps
                    3
                  VarDeclaration float speed
                    1.5
                  VarDeclaration string name
                    "R2"
                  Repeat
                    steps
                    Block
                      Move
                        1
                  If
                    Binary >=
                      steps
                      3
                    Block
                      Turn right
                    Else
                      Block
                        Print
                          "stopped"
                """;
            assertEquals(expected, AstPrinter.print(program));
        }

        @Test
        void emptyProgram() {
            assertEquals(List.of(), parse("// nothing here\n").statements());
        }

        @Test
        void multiplicationBindsTighterThanAddition() {
            assertEquals("(+ 1 (* 2 3))", expr("1 + 2 * 3"));
            assertEquals("(* (+ 1 2) 3)", expr("(1 + 2) * 3"));
        }

        @Test
        void sameLevelOperatorsAreLeftAssociative() {
            assertEquals("(- (- 10 4) 3)", expr("10 - 4 - 3"));
            assertEquals("(% (/ 8 4) 3)", expr("8 / 4 % 3"));
        }

        @Test
        void andBindsTighterThanOr() {
            assertEquals("(or a (and b c))", expr("a or b and c"));
        }

        @Test
        void notAppliesToWholeComparison() {
            assertEquals("(or (not (== a b)) c)", expr("not a == b or c"));
        }

        @Test
        void unaryMinus() {
            assertEquals("(+ (- 2) (- (- x)))", expr("-2 + --x"));
            assertEquals("(* (- a) b)", expr("-a * b"));
        }

        @Test
        void stringEscapesAreResolved() {
            var declaration = (VarDeclaration) parse("string s = \"a\\\"b\\\\c\\nd\";").statements().get(0);
            assertEquals("a\"b\\c\nd", ((StringLiteral) declaration.initializer().orElseThrow()).value());
        }

        @Test
        void elseIfChain() {
            Program program = parse("if (x == 1) { } else if (x == 2) { } else { print(x); }");
            var first = (IfStatement) program.statements().get(0);
            var second = assertInstanceOf(IfStatement.class, first.elseBranch().orElseThrow());
            var last = assertInstanceOf(Block.class, second.elseBranch().orElseThrow());
            assertEquals(1, last.statements().size());
        }

        @Test
        void nestedBlocksAndLoops() {
            Program program = parse("""
                while (x < 10) {
                    repeat 2 times {
                        { move(1); }
                        turn(left);
                    }
                    x = x + 1;
                }
                """);
            var loop = (WhileStatement) program.statements().get(0);
            var repeat = (RepeatStatement) loop.body().statements().get(0);
            assertInstanceOf(Block.class, repeat.body().statements().get(0));
            assertEquals(Direction.LEFT, ((TurnStatement) repeat.body().statements().get(1)).direction());
            assertInstanceOf(Assignment.class, loop.body().statements().get(1));
        }

        @Test
        void declarationWithoutInitializer() {
            var declaration = (VarDeclaration) parse("float f;").statements().get(0);
            assertEquals(Type.FLOAT, declaration.type());
            assertTrue(declaration.initializer().isEmpty());
        }

        @Test
        void nodesKeepSourcePositions() {
            Program program = parse("int a = 1;\n  move(a + 2);");
            var move = (MoveStatement) program.statements().get(1);
            assertEquals(2, move.line());
            assertEquals(3, move.column());
            var sum = (BinaryExpression) move.steps();
            assertEquals(8, sum.column());
        }
    }

    @Nested
    class Invalid {

        @Test
        void missingSemicolonPointsToNextToken() {
            SyntaxException e = error("int x = 3\nmove(x);");
            assertEquals(2, e.getLine());
            assertEquals(1, e.getColumn());
            assertTrue(e.getMessage().startsWith("Syntax error [line 2, column 1]: missing ';'"), e.getMessage());
        }

        @Test
        void missingClosingParenthesis() {
            SyntaxException e = error("move(1;");
            assertEquals(1, e.getLine());
            assertEquals(7, e.getColumn());
        }

        @Test
        void unclosedBlockReportsEndOfFile() {
            SyntaxException e = error("repeat 2 times {\n  move(1);\n");
            assertEquals(3, e.getLine());
            assertTrue(e.getMessage().contains("<EOF>"), e.getMessage());
        }

        @Test
        void elseWithoutIf() {
            SyntaxException e = error("move(1);\nelse { move(2); }");
            assertEquals(2, e.getLine());
            assertEquals(1, e.getColumn());
        }

        @Test
        void repeatWithoutTimes() {
            SyntaxException e = error("repeat 3 { move(1); }");
            assertEquals(1, e.getLine());
            assertEquals(10, e.getColumn());
        }

        @Test
        void expressionIsNotAStatement() {
            SyntaxException e = error("3 + 4;");
            assertEquals(1, e.getColumn());
        }

        @Test
        void cannotAssignToLiteral() {
            SyntaxException e = error("int x;\n3 = x;");
            assertEquals(2, e.getLine());
        }

        @Test
        void turnAcceptsOnlyDirections() {
            SyntaxException e = error("turn(5);");
            assertEquals(6, e.getColumn());
        }

        @Test
        void chainedComparisonIsRejected() {
            SyntaxException e = error("if (a < b < c) { }");
            assertEquals(1, e.getLine());
            assertEquals(11, e.getColumn());
        }

        @Test
        void integerLiteralOutOfRange() {
            SyntaxException e = error("int big = 99999999999;");
            assertTrue(e.getMessage().contains("out of range"), e.getMessage());
            assertEquals(11, e.getColumn());
        }

        @Test
        void lexicalErrorsAreReportedBeforeSyntaxErrors() {
            assertThrows(LexicalException.class, () -> parse("int x = @"));
        }
    }
}
