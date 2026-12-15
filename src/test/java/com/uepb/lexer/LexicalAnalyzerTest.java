package com.uepb.lexer;

import static com.uepb.RoboLangLexer.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;

import org.antlr.v4.runtime.Token;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import com.uepb.exceptions.LexicalException;

class LexicalAnalyzerTest {

    private final LexicalAnalyzer analyzer = new LexicalAnalyzer();

    /** Token types without the trailing EOF. */
    private List<Integer> types(String source) {
        List<Token> tokens = analyzer.tokenize(source);
        assertEquals(Token.EOF, tokens.get(tokens.size() - 1).getType());
        return tokens.subList(0, tokens.size() - 1).stream().map(Token::getType).toList();
    }

    private LexicalException error(String source) {
        return assertThrows(LexicalException.class, () -> analyzer.tokenize(source));
    }

    @Nested
    class Valid {

        @Test
        void exampleProgramProducesExpectedTokenSequence() throws Exception {
            List<Token> tokens = analyzer.tokenize(Path.of("src/test/resources/lexer/robot.robo"));
            List<Integer> actual = tokens.stream().map(Token::getType).toList();

            List<Integer> expected = List.of(
                INT_TYPE, ID, ASSIGN, INT_LITERAL, SEMI,
                FLOAT_TYPE, ID, ASSIGN, FLOAT_LITERAL, SEMI,
                STRING_TYPE, ID, ASSIGN, STRING_LITERAL, SEMI,
                REPEAT, ID, TIMES, LBRACE,
                    MOVE, LPAREN, INT_LITERAL, RPAREN, SEMI,
                RBRACE,
                IF, LPAREN, ID, GE, INT_LITERAL, RPAREN, LBRACE,
                    TURN, LPAREN, RIGHT, RPAREN, SEMI,
                RBRACE, ELSE, LBRACE,
                    PRINT, LPAREN, STRING_LITERAL, RPAREN, SEMI,
                RBRACE,
                Token.EOF);
            assertEquals(expected, actual);
        }

        @Test
        void emptySourceProducesNoTokens() {
            assertEquals(List.of(), types(""));
        }

        @Test
        void commentsAndWhitespaceAreSkipped() {
            assertEquals(List.of(), types("// line comment\n/* block\n comment */\n\t  \r\n"));
        }

        @Test
        void keywordPrefixInsideWordIsAnIdentifier() {
            assertEquals(List.of(ID, ID, ID), types("elsex moves _turn"));
        }

        @Test
        void everyKeywordIsRecognized() {
            assertEquals(
                List.of(INT_TYPE, FLOAT_TYPE, STRING_TYPE, IF, ELSE, WHILE, REPEAT, TIMES,
                        MOVE, TURN, PRINT, LEFT, RIGHT, AND, OR, NOT),
                types("int float string if else while repeat times move turn print left right and or not"));
        }

        @Test
        void twoCharacterOperatorsAreSingleTokens() {
            assertEquals(List.of(GE, LE, EQ, NEQ, GT, LT, ASSIGN), types(">= <= == != > < ="));
        }

        @Test
        void arithmeticAndPunctuation() {
            assertEquals(List.of(PLUS, MINUS, STAR, SLASH, MOD, SEMI, COMMA, LPAREN, RPAREN, LBRACE, RBRACE),
                types("+ - * / % ; , ( ) { }"));
        }

        @Test
        void numericLiterals() {
            assertEquals(List.of(INT_LITERAL, FLOAT_LITERAL, INT_LITERAL), types("42 3.14 0"));
        }

        @Test
        void stringWithAllowedEscapes() {
            List<Token> tokens = analyzer.tokenize("\"say \\\"hi\\\" \\\\ ok\\n\"");
            assertEquals(STRING_LITERAL, tokens.get(0).getType());
            assertEquals(2, tokens.size());
        }

        @Test
        void tokenPositionsAreOneBasedColumns() {
            Token second = analyzer.tokenize("int  x").get(1);
            assertEquals(1, second.getLine());
            assertEquals(6, second.getCharPositionInLine() + 1);
        }
    }

    @Nested
    class Invalid {

        @Test
        void unexpectedCharacter() {
            LexicalException e = error("int x = 3 @ 2;");
            assertEquals("Lexical error [line 1, column 11]: unexpected character '@'", e.getMessage());
        }

        @Test
        void unterminatedStringReportsLineWhereItStarts() {
            LexicalException e = error("int a = 1;\nstring t = \"abc\nprint(t);");
            assertEquals(2, e.getLine());
            assertEquals(12, e.getColumn());
            assertTrue(e.getMessage().contains("unterminated string literal"));
        }

        @Test
        void invalidEscapeInString() {
            LexicalException e = error("print(\"bad \\q escape\");");
            assertEquals(1, e.getLine());
            assertTrue(e.getMessage().contains("invalid escape sequence"));
        }

        @Test
        void unterminatedBlockComment() {
            LexicalException e = error("move(1);\n/* never closed\nmove(2);");
            assertEquals(2, e.getLine());
            assertEquals(1, e.getColumn());
            assertTrue(e.getMessage().contains("unterminated block comment"));
        }

        @Test
        void floatWithoutFractionalDigits() {
            LexicalException e = error("float f = 3.;");
            assertEquals("Lexical error [line 1, column 11]: malformed float literal '3.' "
                + "(expected digits on both sides of '.')", e.getMessage());
        }

        @Test
        void floatWithoutIntegerDigits() {
            LexicalException e = error("float f = .5;");
            assertTrue(e.getMessage().contains("malformed float literal '.5'"));
        }

        @Test
        void identifierStartingWithDigit() {
            LexicalException e = error("int 2steps = 1;");
            assertEquals("Lexical error [line 1, column 5]: invalid identifier '2steps' "
                + "(identifiers cannot start with a digit)", e.getMessage());
        }

        @Test
        void accentedIdentifierIsRejected() {
            LexicalException e = error("int posição = 1;");
            assertEquals("Lexical error [line 1, column 9]: unexpected character 'ç'", e.getMessage());
        }

        @Test
        void errorOnLaterLineReportsThatLine() {
            LexicalException e = error("move(1);\nmove(2);\nturn(left) $");
            assertEquals(3, e.getLine());
            assertEquals(12, e.getColumn());
        }
    }
}
