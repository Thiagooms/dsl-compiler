package com.uepb.compiler;

import java.io.File;
import java.io.IOException;

import com.uepb.ast.Program;
import com.uepb.gui.GuiVizualizerTask;
import com.uepb.interfaces.CompilerEngine;
import com.uepb.lexer.LexicalAnalyzer;
import com.uepb.parser.AstBuilder;
import com.uepb.parser.SyntaxAnalyzer;

/**
 * RoboLang compiler pipeline: lexical analysis, syntax analysis and AST construction.
 * Semantic analysis and the interpreter are added in the next phases.
 */
public class RoboLangCompiler implements CompilerEngine {

    private final LexicalAnalyzer lexicalAnalyzer = new LexicalAnalyzer();
    private final SyntaxAnalyzer syntaxAnalyzer = new SyntaxAnalyzer();
    private final AstBuilder astBuilder = new AstBuilder();

    @Override
    public void execute(File input, File output, boolean verbose) throws IOException {
        buildAst(input, verbose);
    }

    /** Runs the front end and returns the AST. With verbose, also shows the parse tree window. */
    public Program buildAst(File input, boolean verbose) throws IOException {
        var tokens = lexicalAnalyzer.tokenize(input.toPath());
        var result = syntaxAnalyzer.parse(tokens);
        if (verbose) {
            new GuiVizualizerTask(result.parser(), result.tree()).run();
        }
        return astBuilder.build(result.tree());
    }
}
