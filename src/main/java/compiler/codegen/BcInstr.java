package compiler.codegen;

/** One bytecode instruction with up to two integer operands. */
public record BcInstr(OpCode op, int a, int b) {
    public static BcInstr of(OpCode op) { return new BcInstr(op, 0, 0); }
    public static BcInstr of(OpCode op, int a) { return new BcInstr(op, a, 0); }

    @Override
    public String toString() {
        switch (op) {
            case PUSH: case LOAD: case STORE: case JMP: case JZ: case JNZ: case PRINT_STR:
                return op + " " + a;
            case CALL:
                return op + " " + a + ", " + b;
            default:
                return op.name();
        }
    }
}
