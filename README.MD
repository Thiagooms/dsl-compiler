# RoboLang

## Sobre o projeto

A **RoboLang** é uma linguagem de domínio específico (DSL) para controlar um robô que anda em uma grade. Com ela é possível declarar variáveis (`int`, `float`, `string`), fazer contas, usar `if`/`else`, `while` e `repeat`, e dar comandos ao robô: `move`, `turn` e `print`.

Este repositório contém o compilador da linguagem, desenvolvido para o Projeto 02 da disciplina de Compiladores (UEPB) com **Java 21**, **ANTLR 4** e **Maven**.

---

## Estrutura do projeto

```
src/main/antlr4/com/uepb/     gramáticas ANTLR (RoboLangLexer.g4, RoboLangParser.g4)
src/main/java/com/uepb/
  Main.java                   ponto de entrada
  cli/                        linha de comando (Picocli)
  compiler/                   RoboLangCompiler: liga as fases do compilador
  lexer/                      LexicalAnalyzer: tokens e erros léxicos
  parser/                     SyntaxAnalyzer (parse tree) e AstBuilder (AST)
  ast/                        nós da AST
  exceptions/                 erros léxicos, sintáticos e semânticos
  gui/                        janela de visualização da parse tree
src/test/java/com/uepb/       testes JUnit
examples/                     programas .robo de exemplo
```

<details>
<summary><strong>Diagramas da análise léxica</strong></summary>

<br>

O `Main` cria o motor do compilador (`RoboLangCompiler`) e a linha de comando (`CompilerCLI`).

![Main](docs/images/main.png)

O `CompilerCLI` lê as opções do terminal com o Picocli e chama o motor.

![CompilerCLI](docs/images/compiler-cli.png)

O `CompilerEngine` é o contrato que o `RoboLangCompiler` implementa.

![CompilerEngine](docs/images/compiler-engine.png)

O `LexicalAnalyzer` usa o lexer gerado pelo ANTLR, transforma o código em tokens e barra os erros léxicos.

![LexicalAnalyzer](docs/images/lexical-analyzer.png)

</details>

---

## Como rodar

Requisito: Java 21. O Maven Wrapper já vem no projeto (no Windows, use `mvnw.cmd`).

```bash
./mvnw clean package                                  # compila e gera target/compiler.jar
java -jar target/compiler.jar -i examples/robot.robo  # compila um programa
./mvnw test                                           # roda os testes
```

| Opção | Descrição |
|-------|-----------|
| `-i <arquivo>` | Arquivo `.robo` de entrada (obrigatório) |
| `-t` | Mostra os tokens e para após a análise léxica |
| `-a` | Mostra a AST e para após a análise sintática |
| `-v` | Abre a janela com a parse tree |

---

## Gramática

Arquivos completos: [`RoboLangLexer.g4`](src/main/antlr4/com/uepb/RoboLangLexer.g4) e [`RoboLangParser.g4`](src/main/antlr4/com/uepb/RoboLangParser.g4).

```antlr
program : statement* EOF ;

statement
    : declaration | assignment | ifStatement | whileStatement
    | repeatStatement | moveStatement | turnStatement | printStatement | block
    ;

declaration     : type ID (ASSIGN expression)? SEMI ;
type            : INT_TYPE | FLOAT_TYPE | STRING_TYPE ;
assignment      : ID ASSIGN expression SEMI ;
ifStatement     : IF LPAREN expression RPAREN block (ELSE (block | ifStatement))? ;
whileStatement  : WHILE LPAREN expression RPAREN block ;
repeatStatement : REPEAT expression TIMES block ;
moveStatement   : MOVE LPAREN expression RPAREN SEMI ;
turnStatement   : TURN LPAREN (LEFT | RIGHT) RPAREN SEMI ;
printStatement  : PRINT LPAREN expression RPAREN SEMI ;
block           : LBRACE statement* RBRACE ;

expression     : orExpression ;
orExpression   : andExpression (OR andExpression)* ;
andExpression  : notExpression (AND notExpression)* ;
notExpression  : NOT notExpression | comparison ;
comparison     : additive ((EQ | NEQ | LT | LE | GT | GE) additive)? ;
additive       : multiplicative ((PLUS | MINUS) multiplicative)* ;
multiplicative : unary ((STAR | SLASH | MOD) unary)* ;
unary          : MINUS unary | primary ;
primary        : INT_LITERAL | FLOAT_LITERAL | STRING_LITERAL | ID | LPAREN expression RPAREN ;
```

Literais: `INT_LITERAL : [0-9]+`, `FLOAT_LITERAL : [0-9]+ '.' [0-9]+`, `STRING_LITERAL` entre aspas (escapes `\"`, `\\`, `\n`), `ID : [a-zA-Z_][a-zA-Z_0-9]*`. Comentários `//` e `/* */` são ignorados.

---

Baseado no template da disciplina [antlr4_java_template](https://github.com/tiduswr/antlr4_java_template).
