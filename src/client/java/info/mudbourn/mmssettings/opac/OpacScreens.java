package info.mudbourn.mmssettings.opac;

import info.mudbourn.mmssettings.MmsSettings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import xaero.pac.client.api.OpenPACClientAPI;

public final class OpacScreens {
    public static final int CLAIMS = 0;
    public static final int PARTY = 1;
    public static final int SETTINGS = 2;

    private OpacScreens() {
    }

    public static Screen guildClaims(Screen parent, String subclaim) {
        Screen screen = create(
            parent,
            SETTINGS
        );

        if (screen instanceof OpacScreen opac) {
            opac.startOn(
                ConfigKind.PARTY,
                subclaim
            );
        }

        return screen;
    }

    public static Screen create(Screen parent, int tab) {
        try {
            return new OpacScreen(
                parent,
                tab
            );
        } catch (Throwable error) {
            MmsSettings.LOGGER.warn(
                "MMS OPAC view failed, opening the OPAC menu instead",
                error
            );
            OpenPACClientAPI.get().openMainMenuScreen(
                parent,
                parent
            );

            return Minecraft.getInstance().gui.screen();
        }
    }
}
