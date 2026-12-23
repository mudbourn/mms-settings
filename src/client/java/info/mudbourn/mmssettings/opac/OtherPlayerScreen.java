package info.mudbourn.mmssettings.opac;

import net.minecraft.client.gui.screens.Screen;
import xaero.pac.client.gui.OtherPlayerConfigWaitScreen;
import xaero.pac.client.player.config.PlayerConfigClientStorage;

final class OtherPlayerScreen extends OtherPlayerConfigWaitScreen {
    private final PlayerConfigClientStorage previous = ConfigKind.OTHER.storage();
    private final Runnable onReady;

    OtherPlayerScreen(
        Screen parent,
        String playerName,
        Runnable onReady
    ) {
        super(
            parent,
            parent,
            playerName
        );
        this.onReady = onReady;
    }

    @Override
    public Listener getListener() {
        return null;
    }

    @Override
    public void tick() {
        super.tick();

        PlayerConfigClientStorage next = ConfigKind.OTHER.storage();

        if (next != null && next != previous && !next.isSyncInProgress()) {
            onReady.run();
        }
    }
}
