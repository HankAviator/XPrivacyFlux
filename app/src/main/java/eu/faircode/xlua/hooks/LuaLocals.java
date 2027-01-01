package eu.faircode.xlua.hooks;

import org.luaj.vm2.Globals;
import org.luaj.vm2.Lua;
import org.luaj.vm2.LuaClosure;
import org.luaj.vm2.Prototype;
import org.luaj.vm2.LuaValue;
import org.luaj.vm2.Varargs;

public class LuaLocals extends Globals {
    // Each method hook owns one LuaLocals per thread. Never cache Java call arguments.
    private Prototype script;
    private LuaClosure initialized;
    private boolean reusable;

    LuaClosure prepare(Prototype prototype) {
        if (script != prototype) {
            script = prototype;
            reusable = declarationsOnly(prototype);
            initialized = null;
        }
        if (initialized != null) return initialized;

        LuaClosure closure = new LuaClosure(prototype, this);
        closure.call();
        if (reusable) initialized = closure;
        return closure;
    }

    // Only accept sequences of global function declarations followed by return.
    // Locals, calls, conditional definitions and other top-level effects must run every time.
    static boolean declarationsOnly(Prototype prototype) {
        int[] code = prototype.code;
        if (code.length < 3 || code.length % 2 == 0
                || Lua.GET_OPCODE(code[code.length - 1]) != Lua.OP_RETURN) return false;
        for (int i = 0; i < code.length - 1; i += 2) {
            int create = code[i], store = code[i + 1];
            if (Lua.GET_OPCODE(create) != Lua.OP_CLOSURE
                    || Lua.GET_OPCODE(store) != Lua.OP_SETTABUP
                    || Lua.GETARG_A(store) != 0 || !Lua.ISK(Lua.GETARG_B(store))
                    || Lua.GETARG_C(store) != Lua.GETARG_A(create)) return false;
            // Captures of top-level locals and reassignment of _ENV change future calls.
            Prototype fn = prototype.p[Lua.GETARG_Bx(create)];
            for (org.luaj.vm2.Upvaldesc up : fn.upvalues)
                if (up.instack || up.idx != 0) return false;
            if (writesUpvalue(fn)) return false;
        }
        return true;
    }

    private static boolean writesUpvalue(Prototype fn) {
        for (int instruction : fn.code) {
            int op = Lua.GET_OPCODE(instruction);
            if (op == Lua.OP_SETUPVAL || op == Lua.OP_SETTABUP) return true;
        }
        for (Prototype child : fn.p)
            if (writesUpvalue(child)) return true;
        return false;
    }

    LuaLocals(Globals globals) {
        this.presize(globals.length(), 0);
        Varargs entry = globals.next(LuaValue.NIL);
        while (!entry.arg1().isnil()) {
            LuaValue key = entry.arg1();
            LuaValue value = entry.arg(2);
            super.rawset(key, value);
            entry = globals.next(entry.arg1());
        }
    }

    @Override
    public void set(int key, LuaValue value) {
        if (value.isfunction())
            super.set(key, value);
        else
            error("Globals not allowed: set " + value);
    }

    @Override
    public void rawset(int key, LuaValue value) {
        if (value.isfunction())
            super.rawset(key, value);
        else
            error("Globals not allowed: rawset " + value);
    }

    @Override
    public void rawset(LuaValue key, LuaValue value) {
        initialized = null;
        if (value.isfunction())
            super.rawset(key, value);
        else
            error("Globals not allowed: " + key + "=" + value);
    }
}