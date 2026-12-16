package com.uepb.interpreter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import com.uepb.ast.Program;
import com.uepb.exceptions.RoboLangRuntimeException;
import com.uepb.lexer.LexicalAnalyzer;
import com.uepb.parser.AstBuilder;
import com.uepb.parser.SyntaxAnalyzer;
import com.uepb.semantic.SemanticAnalyzer;

class InterpreterTest {

    private static final String START_FINAL = "[robot] final position (0, 0) facing north\n";

    /** Runs the whole pipeline and returns everything the program printed. */
    private String run(String source) {
        var tokens = new LexicalAnalyzer().tokenize(source);
        Program program = new AstBuilder().build(new SyntaxAnalyzer().parse(tokens).tree());
        new SemanticAnalyzer().analyze(program);
        var buffer = new ByteArrayOutputStream();
        new Interpreter(new PrintStream(buffer, true, StandardCharsets.UTF_8)).run(program);
        return buffer.toString(StandardCharsets.UTF_8).replace("\r\n", "\n");
    }

    /** Output of print statements only, for programs that do not move the robot. */
    private String printed(String source) {
        String output = run(source);
        assertTrue(output.endsWith(START_FINAL), output);
        return output.substring(0, output.length() - START_FINAL.length());
    }

    private RoboLangRuntimeException error(String source) {
        return assertThrows(RoboLangRuntimeException.class, () -> run(source));
    }

    @Nested
    class Valid {

        @Test
        void exampleProgram() throws Exception {
            String expected = """
                [robot] moved to (0, 1) facing north
                [robot] moved to (0, 2) facing north
                [robot] moved to (0, 3) facing north
                [robot] turned right, now facing east
                [robot] final position (0, 3) facing east
                """;
            assertEquals(expected, run(Files.readString(Path.of("examples/robot.robo"))));
        }

        @Test
        void integerArithmetic() {
            assertEquals("14\n3\n-3\n1\n-6\n", printed(
                "print(2 + 3 * 4); print(7 / 2); print(-7 / 2); print(7 % 3); print(-(2 * 3));"));
        }

        @Test
        void floatAndMixedArithmetic() {
            assertEquals("3.5\n2.0\n1.5\n", printed(
                "float f = 2; print(f + 1.5); print(f); print(3 / 2.0);"));
        }

        @Test
        void stringsAndBooleans() {
            assertEquals("robot\ntrue\nfalse\ntrue\n", printed(
                "string s = \"ro\" + \"bot\"; print(s); print(s == \"robot\"); print(2 > 3); print(2 == 2.0);"));
        }

        @Test
        void escapesArePrinted() {
            assertEquals("a \"b\"\nc\n", printed("print(\"a \\\"b\\\"\\nc\");"));
        }

        @Test
        void defaultValues() {
            assertEquals("0\n0.0\n\n", printed("int i; float f; string s; print(i); print(f); print(s);"));
        }

        @Test
        void ifElseIfChain() {
            String program = "int n = %d; if (n < 0) { print(\"neg\"); } else if (n == 0) { print(\"zero\"); } else { print(\"pos\"); }";
            assertEquals("neg\n", printed(program.formatted(-1)));
            assertEquals("zero\n", printed(program.formatted(0)));
            assertEquals("pos\n", printed(program.formatted(5)));
        }

        @Test
        void whileLoop() {
            assertEquals("3\n2\n1\n", printed("int n = 3; while (n > 0) { print(n); n = n - 1; }"));
        }

        @Test
        void repeatRunsNTimesAndEvaluatesCountOnce() {
            assertEquals("1\n2\n3\n", printed("int n = 3; int i = 0; repeat n times { n = 10; i = i + 1; print(i); }"));
            assertEquals("", printed("repeat 0 times { print(\"never\"); } repeat -2 times { print(\"never\"); }"));
        }

        @Test
        void andOrShortCircuit() {
            // The right side would divide by zero if it were evaluated.
            assertEquals("false\ntrue\n", printed("int z = 0; print(1 > 2 and 1 / z == 0); print(1 < 2 or 1 / z == 0);"));
        }

        @Test
        void shadowedVariableDoesNotChangeOuterOne() {
            assertEquals("inner\n1\n2\n", printed(
                "int x = 1; { string x = \"inner\"; print(x); } print(x); { x = 2; } print(x);"));
        }

        @Test
        void robotTurnsThroughAllHeadings() {
            String expected = """
                [robot] moved to (0, 2) facing north
                [robot] turned right, now facing east
                [robot] moved to (3, 2) facing east
                [robot] turned right, now facing south
                [robot] moved to (3, 1) facing south
                [robot] turned right, now facing west
                [robot] moved to (1, 1) facing west
                [robot] turned left, now facing south
                [robot] final position (1, 1) facing south
                """;
            assertEquals(expected, run(
                "move(2); turn(right); move(3); turn(right); move(1); turn(right); move(2); turn(left);"));
        }

        @Test
        void robotCanReachTheFarCorner() {
            String output = run("move(9); turn(right); move(9); move(0);");
            assertTrue(output.endsWith("[robot] final position (9, 9) facing east\n"), output);
        }
    }

    @Nested
    class Invalid {

        @Test
        void divisionByZero() {
            RoboLangRuntimeException e = error("int z = 0; print(1 / z);");
            assertEquals("Runtime error [line 1, column 18]: division by zero", e.getMessage());
        }

        @Test
        void floatDivisionByZero() {
            RoboLangRuntimeException e = error("float z = 0.0; print(1.5 / z);");
            assertEquals("Runtime error [line 1, column 22]: division by zero", e.getMessage());
        }

        @Test
        void moduloByZero() {
            RoboLangRuntimeException e = error("int z = 0;\nprint(5 % z);");
            assertEquals("Runtime error [line 2, column 7]: modulo by zero", e.getMessage());
        }

        @Test
        void negativeMove() {
            RoboLangRuntimeException e = error("move(-1);");
            assertEquals("Runtime error [line 1, column 1]: move steps must not be negative, got -1", e.getMessage());
        }

        @Test
        void wallNorth() {
            RoboLangRuntimeException e = error("move(11);");
            assertEquals("Runtime error [line 1, column 1]: robot hit the wall at (0, 9) facing north", e.getMessage());
        }

        @Test
        void wallEast() {
            RoboLangRuntimeException e = error("turn(right);\nmove(10);");
            assertEquals("Runtime error [line 2, column 1]: robot hit the wall at (9, 0) facing east", e.getMessage());
        }

        @Test
        void wallSouthAndWest() {
            assertTrue(error("turn(right); turn(right); move(1);").getMessage()
                .endsWith("robot hit the wall at (0, 0) facing south"));
            assertTrue(error("turn(left); move(1);").getMessage()
                .endsWith("robot hit the wall at (0, 0) facing west"));
        }
    }
}
