parser grammar RoboLangParser;

options { tokenVocab = RoboLangLexer; }

program : statement* EOF ;

statement
    : declaration
    | assignment
    | ifStatement
    | whileStatement
    | repeatStatement
    | moveStatement
    | turnStatement
    | printStatement
    | block
    ;

declaration : type ID (ASSIGN expression)? SEMI ;

type : INT_TYPE | FLOAT_TYPE | STRING_TYPE ;

assignment : ID ASSIGN expression SEMI ;

ifStatement : IF LPAREN expression RPAREN block (ELSE (block | ifStatement))? ;

whileStatement : WHILE LPAREN expression RPAREN block ;

repeatStatement : REPEAT expression TIMES block ;

moveStatement : MOVE LPAREN expression RPAREN SEMI ;

turnStatement : TURN LPAREN direction=(LEFT | RIGHT) RPAREN SEMI ;

printStatement : PRINT LPAREN expression RPAREN SEMI ;

block : LBRACE statement* RBRACE ;

// Expressions: one rule per precedence level, lowest first.
// Each level only reaches the next one down, which is what fixes the precedence.

expression : orExpression ;

orExpression : andExpression (OR andExpression)* ;

andExpression : notExpression (AND notExpression)* ;

notExpression
    : NOT notExpression
    | comparison
    ;

// At most one comparison operator: "a < b < c" stops after "a < b" and the
// next "<" becomes a syntax error.
comparison : additive (operator=(EQ | NEQ | LT | LE | GT | GE) additive)? ;

additive : multiplicative ((PLUS | MINUS) multiplicative)* ;

multiplicative : unary ((STAR | SLASH | MOD) unary)* ;

unary
    : MINUS unary
    | primary
    ;

primary
    : INT_LITERAL                    # intLiteral
    | FLOAT_LITERAL                  # floatLiteral
    | STRING_LITERAL                 # stringLiteral
    | ID                             # variableReference
    | LPAREN expression RPAREN       # parenthesized
    ;
