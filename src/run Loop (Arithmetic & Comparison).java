    public void run() {
        if (program.mainIndex < 0) throw new VmException("no 'main' function");
        Deque<Frame> callStack = new ArrayDeque<>();
        BcFunction mainFn = program.functions.get(program.mainIndex);
        Frame cur = new Frame(mainFn, new int[mainFn.numLocals]);

        while (true) {
            BcInstr in = cur.fn.code.get(cur.pc++);
            if (++steps > maxSteps) throw new VmException("execution step limit exceeded (possible infinite loop)");
            switch (in.op()) {
                case PUSH: push(in.a()); break;
                case LOAD: push(cur.locals[in.a()]); break;
                case STORE: cur.locals[in.a()] = pop(); break;
                case POP: pop(); break;
                case ADD: { int r = pop(), l = pop(); push(l + r); break; }
                case SUB: { int r = pop(), l = pop(); push(l - r); break; }
                case MUL: { int r = pop(), l = pop(); push(l * r); break; }
                case DIV: {
                    int r = pop(), l = pop();
                    if (r == 0) throw new VmException("division by zero in function '" + cur.fn.name + "'");
                    push(l / r);
                    break;
                }
                case MOD: {
                    int r = pop(), l = pop();
                    if (r == 0) throw new VmException("modulo by zero in function '" + cur.fn.name + "'");
                    push(l % r);
                    break;
                }
                case NEG: push(-pop()); break;
                case NOT: push(pop() == 0 ? 1 : 0); break;
                case LT: { int r = pop(), l = pop(); push(l < r ? 1 : 0); break; }
                case LE: { int r = pop(), l = pop(); push(l <= r ? 1 : 0); break; }
                case GT: { int r = pop(), l = pop(); push(l > r ? 1 : 0); break; }
                case GE: { int r = pop(), l = pop(); push(l >= r ? 1 : 0); break; }
                case EQ: { int r = pop(), l = pop(); push(l == r ? 1 : 0); break; }
                case NE: { int r = pop(), l = pop(); push(l != r ? 1 : 0); break; }

