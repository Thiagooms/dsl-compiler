package com.uepb.pcode;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.uepb.ast.Program;
import com.uepb.exceptions.RoboLangRuntimeException;
import com.uepb.exceptions.SemanticException;
import com.uepb.interpreter.Interpreter;
import com.uepb.lexer.LexicalAnalyzer;
import com.uepb.parser.AstBuilder;
import com.uepb.parser.SyntaxAnalyzer;
import com.uepb.semantic.SemanticAnalyzer;

class PCodeGeneratorTest {

    @TempDir
    Path tempDir;

    private static Program ast(String source) {
        var tokens = new LexicalAnalyzer().tokenize(source);
        Program program = new AstBuilder().build(new SyntaxAnalyzer().parse(tokens).tree());
        new SemanticAnalyzer().analyze(program);
        return program;
    }

    /** The generated code, without the fixed robot setup and the final position report. */
    private static String body(String source) {
        String code = new PCodeGenerator().generate(ast(source));
        String setup = "push $0\npush 0\nsto\npush $1\npush 0\nsto\npush $2\npush 0\nsto\n";
        assertTrue(code.startsWith(setup), code);
        assertTrue(code.endsWith("hlt\n"), code);
        return code.substring(setup.length(), code.indexOf("push \"[robot] final position \""));
    }

    /** What the Interpreter prints, with a runtime error appended the way the P-code prints it. */
    private static String interpreterOutput(String source) {
        var buffer = new ByteArrayOutputStream();
        var out = new PrintStream(buffer, true, StandardCharsets.UTF_8);
        try {
            new Interpreter(out).run(ast(source));
        } catch (RoboLangRuntimeException e) {
            out.println(e.getMessage());
        }
        return buffer.toString(StandardCharsets.UTF_8).replace("\r\n", "\n");
    }

    /** Generates the P-code, runs it on the course's pcode.jar and returns what it printed. */
    private String pcodeMachineOutput(String source) throws IOException, InterruptedException {
        Path file = tempDir.resolve("program.pcode");
        Files.writeString(file, new PCodeGenerator().generate(ast(source)));
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        Process process = new ProcessBuilder(java, "-jar", "pcode.jar", "-i=" + file, "-d=false")
            .redirectError(ProcessBuilder.Redirect.DISCARD)
            .start();
        byte[] output = process.getInputStream().readAllBytes();
        assertTrue(process.waitFor(30, TimeUnit.SECONDS), "pcode.jar did not finish");
        return new String(output, StandardCharsets.UTF_8).replace("\r\n", "\n");
    }

    @Nested
    class GeneratedCode {

        @Test
        void declarationStoresValueInNewAddress() {
            assertEquals("push $3\npush 5\nsto\n", body("int a = 5;"));
        }

        @Test
        void declarationWithoutValueStoresDefault() {
            assertEquals("push $3\npush 0.0\nsto\npush $4\npush \"\"\nsto\n", body("float f; string s;"));
        }

        @Test
        void intIsConvertedWhenStoredInFloat() {
            assertEquals("push $3\npush 2\nto float\nsto\n", body("float f = 2;"));
        }

        @Test
        void expressionIsPostfix() {
            assertEquals("push $3\npush 1\npush 2\npush 3\nmul\nadd\nsto\n", body("int r = 1 + 2 * 3;"));
        }

        @Test
        void variableIsLoadedFromItsAddress() {
            assertEquals("push $3\npush 1\nsto\npush $3\npush $3\nlod\npush 1\nadd\nsto\n", body("int a = 1; a = a + 1;"));
        }

        @Test
        void printWritesValueAndNewline() {
            assertEquals("push \"hi\"\nout\npush \"\\n\"\nout\n", body("print(\"hi\");"));
        }

        @Test
        void whileUsesLabelsAndJumps() {
            String code = body("int n = 2; while (n > 0) { n = n - 1; }");
            assertEquals("""
                push $3
                push 2
                sto
                L0:
                push $3
                lod
                push 0
                grt
                fjp L1
                push $3
                push $3
                lod
                push 1
                sub
                sto
                ujp L0
                L1:
                """, code);
        }

        @Test
        void blockAddressesAreReused() {
            String code = body("{ int a = 1; } int b = 2;");
            assertEquals("push $3\npush 1\nsto\npush $3\npush 2\nsto\n", code);
        }

        @Test
        void stringComparisonIsRejected() {
            Program program = ast("print(\"a\" == \"a\");");
            SemanticException e = assertThrows(SemanticException.class, () -> new PCodeGenerator().generate(program));
            assertEquals("Semantic error [line 1, column 7]: P-code backend does not support string comparison",
                e.getMessage());
        }
    }

    /** Runs each program on both backends: the P-code machine must print exactly what the interpreter prints. */
    @Nested
    class SameOutputAsInterpreter {

        @Test
        void exampleProgram() throws Exception {
            String source = Files.readString(Path.of("examples/robot.robo"));
            assertEquals(interpreterOutput(source), pcodeMachineOutput(source));
        }

        @ParameterizedTest
        @ValueSource(strings = {
            "print(2 + 3 * 4); print(7 / 2); print(-7 / 2); print(7 % 3); print(-(2 * 3)); print(10 - 4 - 3);",
            "string s = \"ro\" + \"bot\"; print(s); print(\"a \\\"q\\\"\\nb\"); print(1 < 2); print(2 >= 3); print(3 != 3);",
            "int i; string s; print(i); print(s);",
            "int n = 0; if (n < 0) { print(\"neg\"); } else if (n == 0) { print(\"zero\"); } else { print(\"pos\"); }",
            "int n = 3; while (n > 0) { print(n); n = n - 1; }",
            "int n = 3; int i = 0; repeat n times { n = 10; i = i + 1; print(i); } repeat 0 times { print(0); }",
            "int z = 0; print(1 > 2 and 1 / z == 0); print(1 < 2 or 1 / z == 0); print(not (1 == 1));",
            "int x = 1; { int x = 2; print(x); } print(x); { x = 5; } print(x);",
            "move(2); turn(right); move(3); turn(right); move(1); turn(right); move(2); turn(left);",
            "repeat 4 times { repeat 2 times { move(1); } turn(right); }",
            "move(9); turn(right); move(9); move(0);",
        })
        void validPrograms(String source) throws Exception {
            assertEquals(interpreterOutput(source), pcodeMachineOutput(source));
        }

        @ParameterizedTest
        @ValueSource(strings = {
            "move(1); move(11);",
            "turn(right);\nmove(10);",
            "turn(left); move(1);",
            "int z = 0; print(1 / z);",
            "int z = 0;\nprint(5 % z);",
            "print(1); move(-1);",
        })
        void runtimeErrors(String source) throws Exception {
            String expected = interpreterOutput(source);
            assertTrue(expected.contains("Runtime error"), expected);
            assertEquals(expected, pcodeMachineOutput(source));
        }
    }
}
