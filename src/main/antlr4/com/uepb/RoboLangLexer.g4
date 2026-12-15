lexer grammar RoboLangLexer;

// Keywords come before ID: on equal match length, ANTLR picks the rule defined first.

// Types
INT_TYPE    : 'int' ;
FLOAT_TYPE  : 'float' ;
STRING_TYPE : 'string' ;

// Control flow
IF     : 'if' ;
ELSE   : 'else' ;
WHILE  : 'while' ;
REPEAT : 'repeat' ;
TIMES  : 'times' ;

// Robot commands and directions
MOVE  : 'move' ;
TURN  : 'turn' ;
PRINT : 'print' ;
LEFT  : 'left' ;
RIGHT : 'right' ;

// Logical operators
AND : 'and' ;
OR  : 'or' ;
NOT : 'not' ;

// Comparison operators (longest match turns ">=" into one token, not ">" then "=")
EQ  : '==' ;
NEQ : '!=' ;
LE  : '<=' ;
GE  : '>=' ;
LT  : '<' ;
GT  : '>' ;

// Arithmetic operators
PLUS  : '+' ;
MINUS : '-' ;
STAR  : '*' ;
SLASH : '/' ;
MOD   : '%' ;

ASSIGN : '=' ;

// Punctuation
SEMI   : ';' ;
COMMA  : ',' ;
LPAREN : '(' ;
RPAREN : ')' ;
LBRACE : '{' ;
RBRACE : '}' ;

// Literals
FLOAT_LITERAL  : DIGIT+ '.' DIGIT+ ;
INT_LITERAL    : DIGIT+ ;
STRING_LITERAL : '"' STRING_CHAR* '"' ;

ID : [a-zA-Z_] [a-zA-Z_0-9]* ;

// Ignored input
LINE_COMMENT  : '//' ~[\r\n]* -> skip ;
BLOCK_COMMENT : '/*' .*? '*/' -> skip ;
WS            : [ \t\r\n]+ -> skip ;

// Error tokens. Each one matches a specific mistake so it can be reported clearly.
// They never reach the parser: LexicalAnalyzer turns them into a LexicalException.

// "abc with no closing quote on the same line
UNTERMINATED_STRING : '"' STRING_CHAR* ;

// A string using an escape other than \" \\ \n
INVALID_ESCAPE : '"' STRING_CHAR* '\\' ~["\\n\r\n] ( STRING_CHAR | '\\' ~[\r\n] )* '"' ;

// /* ... with no */ before the end of the file
UNTERMINATED_COMMENT : '/*' ( ~'*' | '*'+ ~[*/] )* '*'* EOF ;

// 1. or .5
MALFORMED_FLOAT : DIGIT+ '.' | '.' DIGIT+ ;

// 2abc
INVALID_IDENTIFIER : DIGIT+ [a-zA-Z_] [a-zA-Z_0-9]* ;

// Anything else, such as @ or an accented letter. Must stay the last rule.
ERROR_CHAR : . ;

fragment DIGIT       : [0-9] ;
fragment ESCAPE      : '\\' ["\\n] ;
fragment STRING_CHAR : ESCAPE | ~["\\\r\n] ;
