package com.uepb.lexer;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import org.antlr.v4.runtime.CharStream;
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;
import org.antlr.v4.runtime.Token;

import com.uepb.RoboLangLexer;
import com.uepb.exceptions.LexicalException;

/**
 * Runs the generated RoboLang lexer and turns its error tokens into LexicalException.
 * Later phases receive only valid tokens.
 */
public class LexicalAnalyzer {

    public List<Token> tokenize(Path source) throws IOException {
        return tokenize(CharStreams.fromPath(source));
    }

    public List<Token> tokenize(String source) {
        return tokenize(CharStreams.fromString(source));
    }

    private List<Token> tokenize(CharStream input) {
        var lexer = new RoboLangLexer(input);
        // ERROR_CHAR matches any leftover character, so ANTLR's default listener never fires.
        lexer.removeErrorListeners();

        var stream = new CommonTokenStream(lexer);
        stream.fill();
        List<Token> tokens = stream.getTokens();

        for (Token token : tokens) {
            String message = errorMessage(token);
            if (message != null) {
                throw new LexicalException(message, token.getLine(), token.getCharPositionInLine() + 1);
            }
        }
        return tokens;
    }

    private static String errorMessage(Token token) {
        String text = token.getText();
        return switch (token.getType()) {
            case RoboLangLexer.ERROR_CHAR -> "unexpected character '%s'".formatted(text);
            case RoboLangLexer.UNTERMINATED_STRING -> "unterminated string literal";
            case RoboLangLexer.INVALID_ESCAPE ->
                "invalid escape sequence in string %s (allowed: \\\" \\\\ \\n)".formatted(text);
            case RoboLangLexer.UNTERMINATED_COMMENT -> "unterminated block comment";
            case RoboLangLexer.MALFORMED_FLOAT ->
                "malformed float literal '%s' (expected digits on both sides of '.')".formatted(text);
            case RoboLangLexer.INVALID_IDENTIFIER ->
                "invalid identifier '%s' (identifiers cannot start with a digit)".formatted(text);
            default -> null;
        };
    }

    /** One line per token: line:column TYPE 'text'. Used by the --tokens option. */
    public static String format(List<Token> tokens) {
        var out = new StringBuilder();
        for (Token token : tokens) {
            String name = token.getType() == Token.EOF
                ? "EOF"
                : RoboLangLexer.VOCABULARY.getSymbolicName(token.getType());
            out.append("%d:%d %s '%s'%n".formatted(
                token.getLine(), token.getCharPositionInLine() + 1, name,
                token.getType() == Token.EOF ? "" : token.getText()));
        }
        return out.toString();
    }
}
