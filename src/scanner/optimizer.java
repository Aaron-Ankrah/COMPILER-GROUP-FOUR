private boolean simplifyControlFlow(IrFunction f) {
       boolean changed = false;
       List<Instr> code = f.code;
 
       // (a) jump threading: a jump to a label that immediately jumps elsewhere goes there directly
       Map<String, String> forward = new HashMap<>();
       for (int i = 0; i < code.size(); i++) {
           if (code.get(i).op != Op.LABEL) continue;
           int j = i + 1;
           while (j < code.size() && code.get(j).op == Op.LABEL) j++;
           if (j < code.size() && code.get(j).op == Op.JUMP) forward.put(code.get(i).label, code.get(j).label);
       }
       for (Instr in : code) {
           if (!in.isJump()) continue;
           String t = in.label;
           Set<String> seen = new HashSet<>();
           while (forward.containsKey(t) && seen.add(t)) t = forward.get(t);
           if (!t.equals(in.label)) {
               in.label = t;
               stats.jumpsThreaded++;
               changed = true;
           }
       }
 
       // (b) remove labels nobody jumps to
       Set<String> used = new HashSet<>();
       for (Instr in : code) if (in.isJump()) used.add(in.label);
       List<Instr> step = new ArrayList<>();
       for (Instr in : code) {
           if (in.op == Op.LABEL && !used.contains(in.label)) {
               stats.labelsRemoved++;
               changed = true;
           } else {
               step.add(in);
           }
       }