package info.mudbourn.mmssettings.hub;

import java.lang.reflect.Constructor;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Stream;

import info.mudbourn.mmssettings.MmsSettings;
import info.mudbourn.mmssettings.Speedometer;
import info.mudbourn.mmssettings.opac.OpacScreens;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.SoundOptionsScreen;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public final class Targets {
    record Page(String key, List<Entry> entries) {
        Component label() {
            return Component.translatable("mms_settings.hub.page." + key);
        }
    }

    record Entry(
        String key,
        boolean needsWorld,
        Function<Screen, Screen> opener,
        BooleanSupplier value,
        Consumer<Boolean> onChange
    ) {
        static Entry open(String key, boolean needsWorld, Function<Screen, Screen> opener) {
            return new Entry(
                key,
                needsWorld,
                opener,
                null,
                null
            );
        }

        static Entry toggle(String key, BooleanSupplier value, Consumer<Boolean> onChange) {
            return new Entry(
                key,
                false,
                null,
                value,
                onChange
            );
        }

        Component label() {
            return Component.translatable("mms_settings.hub.entry." + key);
        }

        Component detail() {
            return Component.translatable("mms_settings.hub.entry." + key + ".detail");
        }

        boolean matches(String query) {
            return (label().getString() + " " + detail().getString()).toLowerCase().contains(query);
        }
    }

    private Targets() {
    }

    static List<Page> pages() {
        return Stream.of(
            new Page(
                "gameplay",
                gameplay()
            ),
            new Page(
                "adventure",
                adventure()
            ),
            new Page(
                "claims",
                claims()
            ),
            new Page(
                "map",
                map()
            ),
            new Page(
                "game",
                game()
            )
        )
            .filter(page -> !page.entries().isEmpty())
            .toList();
    }

    private static List<Entry> gameplay() {
        List<Entry> entries = new ArrayList<>();

        if (SpellHotbar.available()) {
            entries.add(Entry.toggle(
                "spell_hotbar",
                SpellHotbar::on,
                SpellHotbar::set
            ));
        }

        if (loaded("mms_weapons")) {
            entries.add(Entry.open(
                "spell_binds",
                true,
                parent -> construct("info.mudbourn.mmsweapons.client.spellengine.SpellBindsScreen", parent)
            ));
        }

        if (loaded("mms_combat")) {
            entries.add(Entry.open(
                "loadout",
                true,
                Targets::loadout
            ));
        }

        mod(
            entries,
            "bettercombat",
            null
        );
        entries.add(Entry.toggle(
            "speedometer",
            Speedometer::enabled,
            Speedometer::setEnabled
        ));

        if (loaded("origins-legacy")) {
            entries.add(Entry.open(
                "origin",
                true,
                parent -> construct("io.github.apace100.origins.screen.ViewOriginScreen", null)
            ));
        }

        if (loaded("essential")) {
            entries.add(Entry.open(
                "emotes",
                false,
                Targets::essentialEmotes
            ));
        }

        return entries;
    }

    private static List<Entry> adventure() {
        List<Entry> entries = new ArrayList<>();

        if (loaded("mms_economy")) {
            entries.add(Entry.open(
                "mms_economy",
                true,
                Targets::economyHub
            ));
        }

        if (loaded("mms_dungeons")) {
            entries.add(Entry.open(
                "my_bounties",
                true,
                parent -> construct("info.mudbourn.mmsdungeons.client.guild.MyBountiesScreen", parent)
            ));
            entries.add(Entry.open(
                "guilds",
                true,
                Targets::guildMenu
            ));
        }

        return entries;
    }

    private static List<Entry> claims() {
        if (!MmsSettings.opacLoaded()) {
            return List.of();
        }

        return List.of(
            Entry.open(
                "opac_claims",
                true,
                parent -> OpacScreens.create(
                    parent,
                    OpacScreens.CLAIMS
                )
            ),
            Entry.open(
                "opac_party",
                true,
                parent -> OpacScreens.create(
                    parent,
                    OpacScreens.PARTY
                )
            ),
            Entry.open(
                "opac_settings",
                true,
                parent -> OpacScreens.create(
                    parent,
                    OpacScreens.SETTINGS
                )
            )
        );
    }

    private static List<Entry> map() {
        List<Entry> entries = new ArrayList<>();

        mod(
            entries,
            "xaerominimap",
            Targets::xaeroSettings
        );

        if (loaded("xaerominimap")) {
            entries.add(Entry.open(
                "waypoints",
                true,
                Targets::xaeroWaypoints
            ));
        }

        return entries;
    }

    private static List<Entry> game() {
        List<Entry> entries = new ArrayList<>();
        Minecraft minecraft = Minecraft.getInstance();

        entries.add(Entry.open(
            "controls",
            false,
            parent -> new KeyBindsScreen(
                parent,
                minecraft.options
            )
        ));
        entries.add(Entry.open(
            "video",
            false,
            parent -> new VideoSettingsScreen(
                parent,
                minecraft,
                minecraft.options
            )
        ));
        mod(
            entries,
            "iris",
            parent -> construct("net.irisshaders.iris.gui.screen.ShaderPackScreen", parent)
        );
        mod(
            entries,
            "distanthorizons",
            Targets::distantHorizonsSettings
        );
        entries.add(Entry.open(
            "sounds",
            false,
            parent -> new SoundOptionsScreen(
                parent,
                minecraft.options
            )
        ));
        mod(
            entries,
            "voicechat",
            parent -> construct("de.maxhenkel.voicechat.gui.VoiceChatSettingsScreen", parent)
        );

        return entries;
    }

    private static boolean loaded(String modId) {
        return FabricLoader.getInstance().isModLoaded(modId);
    }

    private static void mod(List<Entry> entries, String modId, Function<Screen, Screen> fallback) {
        if (!loaded(modId)) {
            return;
        }

        Function<Screen, Screen> opener = MmsSettings.modMenuLoaded()
            ? ModMenuSources.factoryFor(modId).orElse(fallback)
            : fallback;

        if (opener != null) {
            entries.add(Entry.open(
                modId,
                false,
                opener
            ));
        }
    }

    private static Screen economyHub(Screen parent) {
        try {
            Object request = Class.forName("info.mudbourn.mmseconomy.network.EconomyNetworking$RequestHub")
                .getDeclaredConstructor()
                .newInstance();

            ClientPlayNetworking.send((CustomPacketPayload) request);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException(
                "MMS Economy hub request not found",
                error
            );
        }

        return null;
    }

    private static Screen loadout(Screen parent) {
        Minecraft.getInstance().player.connection.sendCommand("loadout");

        return null;
    }

    private static Screen essentialEmotes(Screen parent) {
        try {
            Class<?> wardrobe = Class.forName("gg.essential.gui.wardrobe.Wardrobe");
            Class<?> category = Class.forName("gg.essential.gui.wardrobe.WardrobeCategory");
            Object emotes = Class.forName("gg.essential.gui.wardrobe.WardrobeCategory$Emotes").getField("INSTANCE").get(null);
            Constructor<?> constructor = wardrobe.getConstructor(
                category,
                boolean.class
            );
            Class<?> function0 = Class.forName("kotlin.jvm.functions.Function0");
            Object factory = Proxy.newProxyInstance(
                function0.getClassLoader(),
                new Class<?>[] {function0},
                (proxy, method, args) -> switch (method.getName()) {
                    case "invoke" -> constructor.newInstance(
                        emotes,
                        true
                    );
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "equals" -> proxy == args[0];
                    default -> "EssentialEmotesFactory";
                }
            );

            Class.forName("gg.essential.util.GuiUtil")
                .getMethod(
                    "openScreen",
                    Class.class,
                    function0
                )
                .invoke(
                    null,
                    wardrobe,
                    factory
                );
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException(
                "Cannot open Essential's emote editor",
                error
            );
        }

        return null;
    }

    public static Screen guildMenu(Screen parent) {
        return construct(
            "info.mudbourn.mmsdungeons.client.guild.GuildMenuScreen",
            parent
        );
    }

    private static Screen construct(String className, Screen parent) {
        try {
            Class<?> type = Class.forName(className);
            Object screen = parent == null
                ? type.getDeclaredConstructor().newInstance()
                : type.getDeclaredConstructor(Screen.class).newInstance(parent);

            return (Screen) screen;
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException(
                "Could not open " + className,
                error
            );
        }
    }

    private static Screen distantHorizonsSettings(Screen parent) {
        try {
            Class<?> type = Class.forName("com.seibel.distanthorizons.common.wrappers.gui.GetConfigScreen");

            return (Screen) type.getMethod(
                "getScreen",
                Screen.class
            ).invoke(
                null,
                parent
            );
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException(
                "Cannot open Distant Horizons settings",
                error
            );
        }
    }

    private static Screen xaeroSettings(Screen parent) {
        try {
            Object mod = Class.forName("xaero.common.HudMod").getField("INSTANCE").get(null);
            Object helper = mod.getClass().getMethod("getGuiHelper").invoke(mod);

            return (Screen) helper.getClass().getMethod(
                "getMainSettingsScreen",
                Screen.class
            ).invoke(
                helper,
                parent
            );
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException(
                "Cannot open Xaero's Minimap settings",
                error
            );
        }
    }

    private static Screen xaeroWaypoints(Screen parent) {
        try {
            Object mod = Class.forName("xaero.common.HudMod").getField("INSTANCE").get(null);
            Object module = Class.forName("xaero.hud.minimap.BuiltInHudModules").getField("MINIMAP").get(null);
            Object session = module.getClass().getMethod("getCurrentSession").invoke(module);

            for (Constructor<?> constructor : Class.forName("xaero.common.gui.GuiWaypoints").getConstructors()) {
                if (constructor.getParameterCount() == 4) {
                    return (Screen) constructor.newInstance(
                        mod,
                        session,
                        parent,
                        parent
                    );
                }
            }

            throw new IllegalStateException("No GuiWaypoints constructor with four parameters");
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException(
                "Cannot open Xaero's waypoints menu",
                error
            );
        }
    }
}
