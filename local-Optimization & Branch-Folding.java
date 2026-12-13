

            // 5. update what we know after this instruction
            Operand d = in.def();
            if (d != null) {
                env.remove(d);
                final Operand killed = d;
                env.values().removeIf(v -> v.equals(killed));
                if (in.op == Op.ASSIGN) env.put(d, in.a);
            }
            out.add(in);
        }
        f.code = out;
        return changed;
    }

    private Operand subst(Operand o, Map<Operand, Operand> env) {
        if (o == null || !o.isLocal()) return o;
        Operand known = env.get(o);
        return known != null ? known : o;
    }

    private boolean same(Operand x, Operand y) {
        return x == y || (x != null && x.equals(y));
    }

