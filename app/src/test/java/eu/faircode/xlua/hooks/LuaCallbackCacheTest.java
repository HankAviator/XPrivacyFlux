package eu.faircode.xlua.hooks;

import org.junit.Test;
import org.luaj.vm2.Globals;
import org.luaj.vm2.LuaValue;
import org.luaj.vm2.Prototype;
import org.luaj.vm2.compiler.LuaC;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.Assert.*;

public class LuaCallbackCacheTest {
    private static Prototype compile(String source) throws Exception {
        return LuaC.instance.compile(new ByteArrayInputStream(
                source.getBytes(StandardCharsets.UTF_8)), "test");
    }

    @Test public void callbacksAreReusedOnlyWithinTheirEnvironment() throws Exception {
        Prototype script = compile("function after(h, p) return p end");
        LuaLocals first = new LuaLocals(new Globals());
        LuaLocals second = new LuaLocals(new Globals());
        first.prepare(script);
        LuaValue callback = first.get("after");
        assertTrue(first.get("before").isnil());
        first.prepare(script);
        assertSame(callback, first.get("after"));
        assertEquals(12, callback.call(LuaValue.NIL, LuaValue.valueOf(12)).toint());
        second.prepare(script);
        assertNotSame(callback, second.get("after"));
        first.rawset(LuaValue.valueOf("after"), second.get("after"));
        first.prepare(script);
        assertNotSame(second.get("after"), first.get("after"));
    }

    @Test public void statefulScriptsRunTheirInitializerForEachCall() throws Exception {
        LuaLocals env = new LuaLocals(new Globals());
        Prototype script = compile("local n = 0; function before() n = n + 1; return n end");
        for (int i = 0; i < 3; i++) {
            env.prepare(script);
            assertEquals(1, env.get("before").call().toint());
        }
        assertFalse(LuaLocals.declarationsOnly(compile("setup(); function after() end")));
        assertFalse(LuaLocals.declarationsOnly(compile("function before() after = function() end end")));
    }
}
