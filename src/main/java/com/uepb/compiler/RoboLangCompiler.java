package com.uepb.compiler;

import java.io.File;
import java.io.IOException;

import com.uepb.ast.Program;
import com.uepb.gui.GuiVizualizerTask;
import com.uepb.interfaces.CompilerEngine;
import com.uepb.interpreter.Interpreter;
import com.uepb.lexer.LexicalAnalyzer;
import com.uepb.parser.AstBuilder;
import com.uepb.parser.SyntaxAnalyzer;
import com.uepb.semantic.SemanticAnalyzer;

/**
 * RoboLang compiler pipeline: lexical analysis, syntax analysis, AST construction,
 * semantic analysis and execution by the AST interpreter. The -o output file is
 * not used: P-code generation is an optional extra.
 */
public class RoboLangCompiler implements CompilerEngine {

    private final LexicalAnalyzer lexicalAnalyzer = new LexicalAnalyzer();
    private final SyntaxAnalyzer syntaxAnalyzer = new SyntaxAnalyzer();
    private final AstBuilder astBuilder = new AstBuilder();
    private final SemanticAnalyzer semanticAnalyzer = new SemanticAnalyzer();

    @Override
    public void execute(File input, File output, boolean verbose) throws IOException {
        Program program = buildAst(input, verbose);
        semanticAnalyzer.analyze(program);
        new Interpreter(System.out).run(program);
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
