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
  semantic/                   SemanticAnalyzer e SymbolTable: escopos e tipos
  interpreter/                Interpreter, Environment e Robot: execução do programa
  pcode/                      PCodeGenerator e AddressAllocator: geração de P-code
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
| `-p` | Gera P-code no arquivo do `-o` (padrão `out.pcode`) em vez de executar |
| `-o <arquivo>` | Arquivo de saída do P-code |

Sem `-t` ou `-a`, o programa passa pelas quatro fases e é executado:

```
$ java -jar target/compiler.jar -i examples/robot.robo
[robot] moved to (0, 1) facing north
[robot] moved to (0, 2) facing north
[robot] moved to (0, 3) facing north
[robot] turned right, now facing east
[robot] final position (0, 3) facing east
```

### P-code

Com `-p`, o compilador gera código para a P-Code Machine da disciplina (`pcode.jar`), em vez de executar o programa:

```bash
java -jar target/compiler.jar -p -i examples/robot.robo   # gera out.pcode
java -jar pcode.jar -i=out.pcode -d=false                 # executa na P-Code Machine
```

A saída é a mesma do interpretador. O estado do robô fica na memória da máquina (`$0` = x, `$1` = y, `$2` = direção), e as variáveis do programa ocupam os endereços seguintes. Há duas limitações, que vêm da própria máquina: ela não compara strings corretamente (por isso `==` e `!=` entre strings geram um erro no modo `-p`), e ela imprime floats em precisão simples.

---

## Fases do compilador

| Fase | Classe | O que faz |
|------|--------|-----------|
| 1. Léxica | `LexicalAnalyzer` | Divide o texto em tokens e descarta espaços e comentários |
| 2. Sintática | `SyntaxAnalyzer` + `AstBuilder` | Confere a ordem dos tokens pela gramática e monta a AST |
| 3. Semântica | `SemanticAnalyzer` + `SymbolTable` | Confere declarações, escopos e tipos |
| 4. Execução | `Interpreter` + `Robot` | Executa a AST e simula o robô na grade |
| 4. P-code (`-p`) | `PCodeGenerator` | Traduz a AST para instruções da P-Code Machine |

A compilação para no primeiro erro, e o compilador termina com código de saída 1:

| Fase | Exemplo de programa | Mensagem |
|------|---------------------|----------|
| Léxica | `int x = 3 @ 2;` | `Lexical error [line 1, column 11]: unexpected character '@'` |
| Sintática | `int x = 3` + quebra de linha + `move(x);` | `Syntax error [line 2, column 1]: missing ';' at 'move'` |
| Semântica | `int x = "abc";` | `Semantic error [line 1, column 9]: cannot assign string to int variable 'x'` |
| Execução | `move(11);` | `Runtime error [line 1, column 1]: robot hit the wall at (0, 9) facing north` |

### Regras de tipo

- Cada bloco `{ }` abre um escopo. Uma variável só pode ser usada depois de declarada, e não pode ser declarada duas vezes no mesmo escopo. Declarar o mesmo nome num bloco interno é permitido (sombreamento).
- `int` é convertido para `float` automaticamente. O contrário não acontece.
- `+ - * /`: entre dois `int`, o resultado é `int` (`7 / 2` vale `3`). Se houver algum `float`, o resultado é `float`. `%` só aceita `int`. `+` entre duas `string` faz a concatenação.
- `< <= > >=` só comparam números. `== !=` comparam números ou duas `string`. `and`, `or` e `not` só aceitam condições.
- As condições de `if` e `while` precisam ser comparações ou combinações delas. A quantidade do `repeat` e os passos do `move` precisam ser `int`.
- Uma variável declarada sem valor começa com `0`, `0.0` ou `""`.

### O robô

- A grade tem 10 x 10 células, de `(0, 0)` a `(9, 9)`. O robô começa em `(0, 0)` virado para o norte.
- `move(n)` anda `n` células para a frente. `turn(left)` e `turn(right)` giram 90 graus.
- Sair da grade, usar `move` com valor negativo e dividir por zero são erros de execução.

---

## Testes

`./mvnw test` roda 118 testes JUnit 5, com casos válidos e inválidos para cada fase:

| Fase | Arquivo | Válidos | Inválidos |
|------|---------|---------|-----------|
| Léxica | `LexicalAnalyzerTest` | 10 | 9 |
| Sintática | `SyntaxAnalyzerTest` | 12 | 11 |
| Semântica | `SemanticAnalyzerTest` | 10 | 19 |
| Execução | `InterpreterTest` | 13 | 7 |
| P-code | `PCodeGeneratorTest` | 20 | 7 |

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

## Trabalho futuro

- Controlar um robô físico (Arduino com chassi 2WD) pela porta serial, enviando os comandos `move` e `turn` do interpretador.

---

Baseado no template da disciplina [antlr4_java_template](https://github.com/tiduswr/antlr4_java_template).
