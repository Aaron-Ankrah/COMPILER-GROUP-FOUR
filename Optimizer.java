       // (c) remove unreachable code (between an unconditional jump/return and the next label)
       List<Instr> reach = new ArrayList<>();
       boolean dead = false;
       for (Instr in : step) {
           if (in.op == Op.LABEL) {
               dead = false;
               reach.add(in);
           } else if (dead) {
               stats.unreachableRemoved++;
               changed = true;
           } else {
               reach.add(in);
               if (in.op == Op.JUMP || in.op == Op.RETURN) dead = true;
           }
       }
 
       // (d) remove jumps whose target is the very next instruction
       List<Instr> fin = new ArrayList<>();
       for (int i = 0; i < reach.size(); i++) {
           Instr in = reach.get(i);
           if (in.isJump() && targetsNext(reach, i)) {
               stats.redundantJumps++;
               changed = true;
           } else {
               fin.add(in);
           }
       }
       f.code = fin;
       return changed;
   }
 
   private boolean targetsNext(List<Instr> code, int i) {
       for (int j = i + 1; j < code.size() && code.get(j).op == Op.LABEL; j++) {
           if (code.get(j).label.equals(code.get(i).label)) return true;
       }
       return false;
   }