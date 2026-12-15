package com.uepb.compiler;

import java.io.File;
import java.io.IOException;

import com.uepb.interfaces.CompilerEngine;
import com.uepb.lexer.LexicalAnalyzer;

/**
 * RoboLang compiler pipeline. For now it runs only the lexical phase;
 * the parser, semantic analysis and interpreter are added in the next phases.
 */
public class RoboLangCompiler implements CompilerEngine {

    private final LexicalAnalyzer lexicalAnalyzer = new LexicalAnalyzer();

    @Override
    public void execute(File input, File output, boolean verbose) throws IOException {
        lexicalAnalyzer.tokenize(input.toPath());
    }
}
