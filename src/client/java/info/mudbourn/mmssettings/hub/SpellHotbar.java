package info.mudbourn.mmssettings.hub;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

import info.mudbourn.mmssettings.MmsSettings;
import net.fabricmc.loader.api.FabricLoader;

final class SpellHotbar {
    private static final String TOGGLE = "info.mudbourn.mmscompat.client.spellengine.SpellHotbarToggle";
    private static final MethodHandle GET;
    private static final MethodHandle SET;

    static {
        MethodHandle get = null;
        MethodHandle set = null;

        if (FabricLoader.getInstance().isModLoaded("mms_compat") && FabricLoader.getInstance().isModLoaded("spell_engine")) {
            try {
                Class<?> toggle = Class.forName(TOGGLE);
                get = MethodHandles.publicLookup().findStatic(
                    toggle,
                    "on",
                    MethodType.methodType(boolean.class)
                );
                set = MethodHandles.publicLookup().findStatic(
                    toggle,
                    "set",
                    MethodType.methodType(
                        void.class,
                        boolean.class
                    )
                );
            } catch (ReflectiveOperationException error) {
                MmsSettings.LOGGER.warn(
                    "Spell hotbar toggle needs a newer MMS Mod Compat Support",
                    error
                );
            }
        }

        GET = get;
        SET = set;
    }

    private SpellHotbar() {
    }

    static boolean available() {
        return GET != null && SET != null;
    }

    static boolean on() {
        try {
            return (boolean) GET.invokeExact();
        } catch (Throwable error) {
            throw new IllegalStateException(
                "Cannot read the spell hotbar toggle",
                error
            );
        }
    }

    static void set(boolean value) {
        try {
            SET.invokeExact(value);
        } catch (Throwable error) {
            throw new IllegalStateException(
                "Cannot change the spell hotbar toggle",
                error
            );
        }
    }
}
