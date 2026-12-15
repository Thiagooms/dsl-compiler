package com.uepb.ast;

public sealed interface Statement extends Node
    permits VarDeclaration, Assignment, IfStatement, WhileStatement, RepeatStatement,
            MoveStatement, TurnStatement, PrintStatement, Block {
}
