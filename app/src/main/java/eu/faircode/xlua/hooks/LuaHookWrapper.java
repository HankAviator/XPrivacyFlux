package eu.faircode.xlua.hooks;

import android.content.Context;

import org.luaj.vm2.Globals;
import org.luaj.vm2.LuaClosure;
import org.luaj.vm2.LuaValue;
import org.luaj.vm2.Prototype;
import org.luaj.vm2.Varargs;
import org.luaj.vm2.lib.jse.CoerceJavaToLua;

import java.lang.reflect.Field;
import java.util.Map;

import eu.faircode.xlua.xposed.api101.ModernMethodHook;
import eu.faircode.xlua.api.hook.XLuaHook;
import eu.faircode.xlua.XParam;
import eu.faircode.xlua.x.ui.adapters.hooks.elements.XHook;

public class LuaHookWrapper {
    public final Globals globals;
    public final LuaClosure closure;
    public final LuaValue func;
    public final LuaValue[] args;
    public final boolean isMemberOrMethod;

    public LuaHookWrapper(
            Context context,
            XHook hook,
            Map<String, String> settings,
            Map<String, Integer> propSettings,
            Map<String, String> propMaps,
            Prototype compiledScript,
            String function,
            ModernMethodHook.MethodHookParam param,
            Globals globals,
            String key,
            boolean useDefault,
            String packageName) {
        isMemberOrMethod = true;
        this.globals = globals;
        if (globals instanceof LuaLocals) {
            closure = ((LuaLocals) globals).prepare(compiledScript);
        } else {
            closure = new LuaClosure(compiledScript, globals);
            closure.call();
        }
        func = globals.get(function);
        args = isValid() ? new LuaValue[]{
                CoerceJavaToLua.coerce(hook),
                CoerceJavaToLua.coerce(new XParam(context, param, settings, propSettings, propMaps, key, useDefault, packageName))
        } : null;
    }

    public LuaHookWrapper(
            Context context,
            XHook hook,
            Map<String, String> settings,
            Map<String, Integer> propSettings,
            Map<String, String> propMaps,
            Prototype compiledScript,
            Field field,
            String key,
            boolean useDefault,
            String packageName) {
        isMemberOrMethod = false;
        globals = XHookUtil.getHookGlobals(context, hook, settings, propSettings, propMaps, key, useDefault, packageName);
        closure = new LuaClosure(compiledScript, globals);
        closure.call();
        func = globals.get("after");
        args = isValid() ? new LuaValue[]{
                CoerceJavaToLua.coerce(hook),
                CoerceJavaToLua.coerce(new XParam(context, field, settings, propSettings, propMaps, key, useDefault, packageName))
        } : null;
    }

    public boolean isValid() { return func != null && !func.isnil(); }
    public Varargs invoke() {
        if(!isValid()) return null;
        return func.invoke(args);
    }

    public static LuaHookWrapper createMember(
            Context context,
            XHook hook,
            Map<String, String> settings,
            Map<String, Integer> propSettings,
            Map<String, String> propMaps,
            Prototype compiledScript,
            String function,
            ModernMethodHook.MethodHookParam param,
            Globals globals,
            String key,
            boolean useDefault,
            String packageName) {
        return new LuaHookWrapper(context, hook, settings, propSettings, propMaps, compiledScript, function, param, globals, key, useDefault, packageName);
    }

    public static LuaHookWrapper createField(
            Context context,
            XHook hook,
            Map<String, String> settings,
            Map<String, Integer> propSettings,
            Map<String, String> propMaps, Prototype compiledScript,
            Field field,
            String key,
            boolean useDefault,
            String packageName) {
        return new LuaHookWrapper(context, hook, settings, propSettings, propMaps, compiledScript, field, key, useDefault, packageName);
    }
}
