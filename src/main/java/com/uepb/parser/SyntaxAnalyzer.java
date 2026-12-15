package com.uepb.parser;

import java.util.List;

import org.antlr.v4.runtime.BaseErrorListener;
import org.antlr.v4.runtime.CommonTokenStream;
import org.antlr.v4.runtime.ListTokenSource;
import org.antlr.v4.runtime.RecognitionException;
import org.antlr.v4.runtime.Recognizer;
import org.antlr.v4.runtime.Token;

import com.uepb.RoboLangParser;
import com.uepb.RoboLangParser.ProgramContext;
import com.uepb.exceptions.SyntaxException;

/**
 * Runs the generated RoboLang parser over tokens that already passed the lexical phase.
 * The first syntax error stops the compilation.
 */
public class SyntaxAnalyzer {

    /** The parser is kept because the -v option needs it to draw the parse tree. */
    public record ParseResult(RoboLangParser parser, ProgramContext tree) {
    }

    public ParseResult parse(List<Token> tokens) {
        var parser = new RoboLangParser(new CommonTokenStream(new ListTokenSource(tokens)));
        parser.removeErrorListeners();
        parser.addErrorListener(new BaseErrorListener() {
            @Override
            public void syntaxError(Recognizer<?, ?> recognizer, Object offendingSymbol,
                    int line, int column, String message, RecognitionException error) {
                throw new SyntaxException(message, line, column + 1);
            }
        });
        return new ParseResult(parser, parser.program());
    }
}
