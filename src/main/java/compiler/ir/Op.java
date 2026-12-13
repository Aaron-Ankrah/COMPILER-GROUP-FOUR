package compiler.ir;

/** Three-address-code operations. The symbol is used when pretty-printing. */
public enum Op {
    ASSIGN(null),
    ADD("+"), SUB("-"), MUL("*"), DIV("/"), MOD("%"),
    LT("<"), LE("<="), GT(">"), GE(">="), EQ("=="), NE("!="),
    NEG("-"), NOT("!"),
    LABEL(null), JUMP(null), JUMP_IF_FALSE(null), JUMP_IF_TRUE(null),
    PARAM(null), CALL(null), RETURN(null),
    PRINT_INT(null), PRINT_BOOL(null), PRINT_STR(null), PRINTLN(null);

    public final String symbol;

    Op(String symbol) {
        this.symbol = symbol;
    }
}
