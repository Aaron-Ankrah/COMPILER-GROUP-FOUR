    /** Folds constants and applies algebraic identities. Returns true if the instruction changed. */
    private boolean simplify(Instr in) {
        if (in.isBinary()) {
            if (in.a.isConst() && in.b.isConst()) {
                Integer v = evaluate(in.op, in.a.value, in.b.value);
                if (v != null) {
                    toAssign(in, Operand.konst(v));
                    stats.folded++;
                    return true;
                }
                return false;
            }
            return algebraic(in);
        }
        if ((in.op == Op.NEG || in.op == Op.NOT) && in.a.isConst()) {
            int v = in.op == Op.NEG ? -in.a.value : (in.a.value == 0 ? 1 : 0);
            toAssign(in, Operand.konst(v));
            stats.folded++;
            return true;
        }
        return false;
    }

    /** Evaluates a binary operation with the exact semantics of the VM. Returns null if it must not be folded. */
    static Integer evaluate(Op op, int l, int r) {
        switch (op) {
            case ADD: return l + r;
            case SUB: return l - r;
            case MUL: return l * r;
            case DIV: return r == 0 ? null : l / r; // keep the runtime error
            case MOD: return r == 0 ? null : l % r;
            case LT: return l < r ? 1 : 0;
            case LE: return l <= r ? 1 : 0;
            case GT: return l > r ? 1 : 0;
            case GE: return l >= r ? 1 : 0;
            case EQ: return l == r ? 1 : 0;
            case NE: return l != r ? 1 : 0;
            default: return null;
        }
    }
