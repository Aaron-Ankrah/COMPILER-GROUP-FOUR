package compiler.codegen;

/** Instruction set of the MiniLang stack machine. */
public enum OpCode {
    PUSH,       // PUSH n        : push constant n
    LOAD,       // LOAD slot     : push local variable
    STORE,      // STORE slot    : pop into local variable
    POP,        // POP           : discard top of stack
    ADD, SUB, MUL, DIV, MOD,      // pop r, pop l, push l op r
    NEG, NOT,                     // unary
    LT, LE, GT, GE, EQ, NE,       // pop r, pop l, push 1/0
    JMP,        // JMP addr      : unconditional jump
    JZ,         // JZ addr       : pop; jump if zero (false)
    JNZ,        // JNZ addr      : pop; jump if non-zero (true)
    CALL,       // CALL f argc   : call function index f with argc args taken from the stack
    RET,        // RET           : return with the value on top of the stack
    RETV,       // RETV          : return from a void function
    PRINT_INT, PRINT_BOOL,        // pop and print
    PRINT_STR,  // PRINT_STR idx : print string constant idx
    PRINTLN     // PRINTLN       : print a newline
}
