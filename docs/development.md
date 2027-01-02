# Developing XPrivacyFlux (XpF)

For branch conventions and release instructions, see [AGENTS.md](../AGENTS.md). Use the [README development commands](../README.md#development) to build locally; CI performs lint, tests and APK assembly. The device smoke test requires an Android device or emulator. Keep it separate from the installed production module.

## Definition and script references

XpF includes a definition editor and JSON-based definitions, rather than relying on the old XPrivacyLua companion app. The current model and JSON serialization are documented by [XHook](../app/src/main/java/eu/faircode/xlua/x/ui/adapters/hooks/elements/XHook.java) and [XHookIO](../app/src/main/java/eu/faircode/xlua/x/ui/adapters/hooks/elements/XHookIO.java). Earlier XPrivacyLua definitions and examples may not match the current schema.

The embedded LuaJ version identifies itself as [Luaj-jse 3.0.2](../app/src/main/java/org/luaj/vm2/Lua.java). See the [utility reference](reference/xparam-extra.md) for inherited general utility documentation. The [Lua manual](https://www.lua.org/manual/5.2/) explains the Lua language itself. The [Lua asset syntax test](../app/src/test/java/eu/faircode/xlua/LuaAssetsSyntaxTest.java) checks scripts shipped in the project; syntax checks alone do not prove Android runtime compatibility.

## Limitations

The project's older XPrivacyLua and API 101 migration documents describe predecessor versions, not the current release. Refer to the current source, [user guide](user-guide.md) and [release notes](releases/) instead. Use a test device for runtime validation; a desktop build does not verify behavior inside Android processes.
