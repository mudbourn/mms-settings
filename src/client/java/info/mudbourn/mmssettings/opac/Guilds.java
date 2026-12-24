package info.mudbourn.mmssettings.opac;

import info.mudbourn.mmssettings.hub.Targets;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

final class Guilds {
    private static final Identifier CHANNEL = Identifier.fromNamespaceAndPath(
        "mms_dungeons",
        "guild_menu_action"
    );

    private Guilds() {
    }

    static boolean active() {
        return FabricLoader.getInstance().isModLoaded("mms_dungeons") && ClientPlayNetworking.canSend(CHANNEL);
    }

    static Component label(String key) {
        return Component.translatable(active() ? key + ".guild" : key);
    }

    static void openMenu(Screen parent) {
        Minecraft.getInstance().gui.setScreen(Targets.guildMenu(parent));
    }
}
