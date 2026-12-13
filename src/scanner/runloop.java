case JMP: cur.pc = in.a(); break;
               case JZ: if (pop() == 0) cur.pc = in.a(); break;
               case JNZ: if (pop() != 0) cur.pc = in.a(); break;
               case CALL: {
                   BcFunction callee = program.functions.get(in.a());
                   if (callStack.size() >= MAX_CALL_DEPTH) {
                       throw new VmException("stack overflow: call depth exceeded " + MAX_CALL_DEPTH
                               + " (infinite recursion?)");
                   }
                   int[] locals = new int[callee.numLocals];
                   for (int i = in.b() - 1; i >= 0; i--) locals[i] = pop();
                   callStack.push(cur);
                   cur = new Frame(callee, locals);
                   break;
               }
               case RET:   // return value stays on the shared stack for the caller
               case RETV:
                   if (callStack.isEmpty()) {
                       out.flush();
                       return;
                   }
                   cur = callStack.pop();
                   break;
               case PRINT_INT: out.print(pop()); break;
               case PRINT_BOOL: out.print(pop() != 0 ? "true" : "false"); break;
               case PRINT_STR: out.print(program.strings.get(in.a())); break;
               case PRINTLN: out.print('\n'); break;
               default: throw new VmException("illegal instruction " + in);
           }
       }
   }