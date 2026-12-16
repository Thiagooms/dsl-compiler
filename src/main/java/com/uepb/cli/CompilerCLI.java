package com.uepb.cli;

import java.io.File;
import java.util.concurrent.Callable;

import com.uepb.exceptions.LexicalException;
import com.uepb.exceptions.RoboLangRuntimeException;
import com.uepb.ast.AstPrinter;
import com.uepb.compiler.RoboLangCompiler;
import com.uepb.exceptions.SemanticException;
import com.uepb.exceptions.SyntaxException;
import com.uepb.interfaces.CompilerEngine;
import com.uepb.lexer.LexicalAnalyzer;

import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

@Command(name = "robolang", mixinStandardHelpOptions = true, version = "1.0",
    description = "Compiles RoboLang programs (.robo) using ANTLR4"
)
public class CompilerCLI implements Callable<Integer>{

    @Option(names = {"-i", "--input"}, required = true, description = "Source file to compile (.robo)")
    private File input;

    @Option(names = {"-o", "--output"}, description = "Output file (default: out.pcode)")
    private File output = new File("out.pcode");

    @Option(names = {"-v", "--verbose"}, description = "Shows the parse tree")
    private boolean verbose = false;

    @Option(names = {"-t", "--tokens"}, description = "Prints the token list and stops after the lexical phase")
    private boolean tokens = false;

    @Option(names = {"-a", "--ast"}, description = "Prints the abstract syntax tree and stops after the syntax phase")
    private boolean ast = false;

    @Option(names = {"-p", "--pcode"}, description = "Generates P-code into the output file instead of running the program")
    private boolean pcode = false;

    private final CompilerEngine engine;

    public CompilerCLI(CompilerEngine engine){
        this.engine = engine;
    }

    @Override
    public Integer call() throws Exception {
        try {
            if (tokens) {
                System.out.print(LexicalAnalyzer.format(new LexicalAnalyzer().tokenize(input.toPath())));
                return 0;
            }
            if (ast) {
                System.out.print(AstPrinter.print(new RoboLangCompiler().buildAst(input, verbose)));
                return 0;
            }
            if (pcode) {
                new RoboLangCompiler().generatePCode(input, output, verbose);
                System.out.println("P-code written to " + output.getPath());
                return 0;
            }
            engine.execute(input, output, verbose);
            return 0;
        } catch (LexicalException | SyntaxException | SemanticException | RoboLangRuntimeException | IllegalArgumentException | ArithmeticException error) {
            System.err.println(error.getMessage());
            return 1;
        }
    }
}
