package info.mudbourn.mmssettings.opac;

import java.util.Set;

import net.minecraft.client.Minecraft;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import xaero.pac.OpenPartiesAndClaims;
import xaero.pac.client.claims.IClientClaimsManager;
import xaero.pac.client.parties.party.IClientPartyStorage;
import xaero.pac.client.player.config.IPlayerConfigClientStorageManager;
import xaero.pac.client.player.config.PlayerConfigClientStorage;
import xaero.pac.client.player.config.PlayerConfigClientSynchronizer;
import xaero.pac.client.player.config.PlayerConfigStringableOptionClientStorage;
import xaero.pac.client.world.capability.ClientWorldMainCapability;
import xaero.pac.client.world.capability.api.ClientWorldCapabilityTypes;
import xaero.pac.common.server.player.config.api.v2.IPlayerConfigOptionSpecAPI;
import xaero.pac.common.server.player.config.api.v2.PlayerConfigOptions;

final class Opac {
    static final String MAIN = "main";
    static final Set<IPlayerConfigOptionSpecAPI<?>> SELECTORS = Set.of(
        PlayerConfigOptions.USED_SUBCLAIM,
        PlayerConfigOptions.USED_SERVER_SUBCLAIM,
        PlayerConfigOptions.USED_PARTY_SUBCLAIM
    );

    private Opac() {
    }

    static IPlayerConfigClientStorageManager<?> configs() {
        return OpenPartiesAndClaims.INSTANCE.getClientDataInternal().getPlayerConfigStorageManager();
    }

    static IClientClaimsManager<?, ?, ?> claims() {
        return OpenPartiesAndClaims.INSTANCE.getClientDataInternal().getClaimsManager();
    }

    static IClientPartyStorage<?, ?, ?> party() {
        return OpenPartiesAndClaims.INSTANCE.getClientDataInternal().getClientPartyStorage();
    }

    static PlayerConfigClientSynchronizer sync() {
        return OpenPartiesAndClaims.INSTANCE.getClientDataInternal().getPlayerConfigClientSynchronizer();
    }

    static PlayerConfigClientStorage myConfig() {
        return (PlayerConfigClientStorage) configs().getMyPlayerConfig();
    }

    static <T> void write(PlayerConfigClientStorage config, IPlayerConfigOptionSpecAPI<T> spec, T value) {
        PlayerConfigStringableOptionClientStorage<T> option = config.getOption(spec);
        option.setCastValue(value);
        sync().syncToServer(
            config,
            option
        );
    }

    static void command(String command) {
        Minecraft.getInstance().player.connection.sendCommand(command);
    }

    static boolean operator() {
        return Commands.LEVEL_GAMEMASTERS.check(Minecraft.getInstance().player.permissions()) && configs().isAdmin();
    }

    static Component claimsProblem() {
        if (!world().getClientWorldData().serverHasMod()) {
            return Component.translatable("gui.xaero_pac_ui_handshake_not_received");
        }

        if (!world().getClientWorldData().serverHasClaimsEnabled()) {
            return Component.translatable("gui.xaero_pac_ui_claims_disabled");
        }

        return claims().isLoading() ? Component.translatable("gui.xaero_pac_ui_claims_syncing") : null;
    }

    static Component partyProblem() {
        if (!world().getClientWorldData().serverHasMod()) {
            return Component.translatable("gui.xaero_pac_ui_handshake_not_received");
        }

        if (!world().getClientWorldData().serverHasPartiesEnabled()) {
            return Component.translatable("gui.xaero_pac_ui_parties_disabled");
        }

        return party().isLoading() ? Component.translatable("gui.xaero_pac_ui_party_syncing") : null;
    }

    static Component configProblem() {
        return world().getClientWorldData().serverHasMod()
            ? null
            : Component.translatable("gui.xaero_pac_ui_handshake_not_received");
    }

    static Component count(int value, int limit) {
        return Component.translatable(
            "mms_settings.opac.count",
            value,
            limit == Integer.MAX_VALUE ? Component.translatable("mms_settings.opac.no_limit") : limit
        );
    }

    private static ClientWorldMainCapability world() {
        return (ClientWorldMainCapability) OpenPartiesAndClaims.INSTANCE.getCapabilityHelper()
            .getCapability(
                Minecraft.getInstance().level,
                ClientWorldCapabilityTypes.MAIN_CAP
            );
    }
}
