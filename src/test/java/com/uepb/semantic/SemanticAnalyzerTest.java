package com.uepb.semantic;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import com.uepb.ast.Program;
import com.uepb.exceptions.SemanticException;
import com.uepb.lexer.LexicalAnalyzer;
import com.uepb.parser.AstBuilder;
import com.uepb.parser.SyntaxAnalyzer;

class SemanticAnalyzerTest {

    private Program ast(String source) {
        var tokens = new LexicalAnalyzer().tokenize(source);
        return new AstBuilder().build(new SyntaxAnalyzer().parse(tokens).tree());
    }

    private void valid(String source) {
        assertDoesNotThrow(() -> new SemanticAnalyzer().analyze(ast(source)));
    }

    /** Asserts the full error message, which includes line and column. */
    private void invalid(String source, String expectedMessage) {
        Program program = ast(source);
        SemanticException e = assertThrows(SemanticException.class, () -> new SemanticAnalyzer().analyze(program));
        assertEquals(expectedMessage, e.getMessage());
    }

    @Nested
    class Valid {

        @Test
        void exampleProgram() throws Exception {
            valid(Files.readString(Path.of("examples/robot.robo")));
        }

        @Test
        void intIsWidenedToFloat() {
            valid("float f = 3; f = 4; f = f * 2;");
        }

        @Test
        void mixedArithmeticIsFloat() {
            valid("int a = 2; float b = a + 1.5; float c = a / 2;");
        }

        @Test
        void stringConcatenationAndEquality() {
            valid("string s = \"ro\" + \"bot\"; if (s == \"robot\" and s != \"x\") { print(s); }");
        }

        @Test
        void shadowingInInnerBlockIsAllowed() {
            valid("int x = 1; { string x = \"inner\"; print(x); } x = 3;");
        }

        @Test
        void sameNameInSiblingBlocks() {
            valid("if (1 < 2) { int t = 1; } else { int t = 2; } while (1 > 2) { float t = 1.0; }");
        }

        @Test
        void booleanConditions() {
            valid("int n = 3; while (not (n == 0) and n > -1 or n < 10) { n = n - 1; }");
        }

        @Test
        void repeatMoveAndPrintAcceptTheirTypes() {
            valid("int k = 2; repeat k * 2 times { move(k % 2); turn(left); print(k > 1); print(1.5); }");
        }

        @Test
        void declarationWithoutInitializerCanBeAssignedLater() {
            valid("string name; name = \"R2\"; print(name);");
        }

        @Test
        void outerVariableIsVisibleInNestedBlocks() {
            valid("int steps = 1; if (steps > 0) { repeat steps times { move(steps); } }");
        }
    }

    @Nested
    class Invalid {

        @Test
        void undeclaredVariable() {
            invalid("int a = 1;\nmove(b);", "Semantic error [line 2, column 6]: variable 'b' is not declared");
        }

        @Test
        void assignmentToUndeclaredVariable() {
            invalid("y = 2;", "Semantic error [line 1, column 1]: variable 'y' is not declared");
        }

        @Test
        void duplicateInSameScope() {
            invalid("int x = 1;\nfloat x = 2.0;",
                "Semantic error [line 2, column 1]: variable 'x' is already declared in this scope (line 1)");
        }

        @Test
        void variableIsNotVisibleOutsideItsBlock() {
            invalid("{ int inner = 1; }\nprint(inner);",
                "Semantic error [line 2, column 7]: variable 'inner' is not declared");
        }

        @Test
        void variableIsNotVisibleInItsOwnInitializer() {
            invalid("int x = x + 1;", "Semantic error [line 1, column 9]: variable 'x' is not declared");
        }

        @Test
        void stringToInt() {
            invalid("int x = \"abc\";", "Semantic error [line 1, column 9]: cannot assign string to int variable 'x'");
        }

        @Test
        void floatIsNotNarrowedToInt() {
            invalid("int x = 2.5;", "Semantic error [line 1, column 9]: cannot assign float to int variable 'x'");
        }

        @Test
        void assignmentWithWrongType() {
            invalid("int n = 1;\nn = \"one\";", "Semantic error [line 2, column 5]: cannot assign string to int variable 'n'");
        }

        @Test
        void ifConditionMustBeBool() {
            invalid("int n = 1;\nif (n) { }", "Semantic error [line 2, column 5]: condition of 'if' must be bool, found int");
        }

        @Test
        void whileConditionMustBeBool() {
            invalid("while (1) { }", "Semantic error [line 1, column 8]: condition of 'while' must be bool, found int");
        }

        @Test
        void repeatCountMustBeInt() {
            invalid("repeat 2.5 times { }", "Semantic error [line 1, column 8]: count of 'repeat' must be int, found float");
        }

        @Test
        void moveStepsMustBeInt() {
            invalid("move(\"a\");", "Semantic error [line 1, column 6]: steps of 'move' must be int, found string");
        }

        @Test
        void stringsCannotBeOrdered() {
            invalid("if (\"a\" < \"b\") { }",
                "Semantic error [line 1, column 5]: operator '<' cannot be applied to string and string");
        }

        @Test
        void stringPlusNumberIsRejected() {
            invalid("print(\"a\" + 1);",
                "Semantic error [line 1, column 7]: operator '+' cannot be applied to string and int");
        }

        @Test
        void moduloNeedsInts() {
            invalid("print(5 % 2.0);", "Semantic error [line 1, column 7]: operator '%' cannot be applied to int and float");
        }

        @Test
        void notNeedsBool() {
            invalid("print(not 3);", "Semantic error [line 1, column 7]: operator 'not' cannot be applied to int");
        }

        @Test
        void negationNeedsNumber() {
            invalid("print(-\"a\");", "Semantic error [line 1, column 7]: operator '-' cannot be applied to string");
        }

        @Test
        void innermostOperatorIsReported() {
            invalid("print(1 + \"a\" * 2);",
                "Semantic error [line 1, column 11]: operator '*' cannot be applied to string and int");
        }

        @Test
        void andNeedsBools() {
            invalid("int a = 1;\nif (a and a > 0) { }",
                "Semantic error [line 2, column 5]: operator 'and' cannot be applied to int and bool");
        }
    }
}
