package info.mudbourn.mmssettings.opac;

import java.util.Arrays;
import java.util.List;

import net.minecraft.network.chat.Component;
import xaero.pac.client.claims.player.mode.ClaimingModeClientHandlers;
import xaero.pac.client.claims.player.mode.ClientClaimingModeHandler;
import xaero.pac.client.player.config.IPlayerConfigClientStorage;
import xaero.pac.client.player.config.IPlayerConfigClientStorageManager;
import xaero.pac.client.player.config.PlayerConfigClientStorage;

enum ConfigKind {
    MY,
    PARTY,
    DEFAULT,
    SERVER,
    WILDERNESS,
    EXPIRED,
    OTHER;

    static List<ConfigKind> viewable() {
        return Arrays.stream(values())
            .filter(ConfigKind::canView)
            .toList();
    }

    static ConfigKind of(ClientClaimingModeHandler mode) {
        if (mode == ClaimingModeClientHandlers.PARTY) {
            return PARTY;
        }

        return mode == ClaimingModeClientHandlers.SERVER ? SERVER : MY;
    }

    Component label() {
        String key = "mms_settings.opac.config." + name().toLowerCase();

        return this == PARTY ? Guilds.label(key) : Component.translatable(key);
    }

    PlayerConfigClientStorage storage() {
        IPlayerConfigClientStorageManager<?> configs = Opac.configs();
        IPlayerConfigClientStorage<?> storage = switch (this) {
            case MY -> configs.getMyPlayerConfig();
            case PARTY -> configs.getPartyClaimsConfig();
            case DEFAULT -> configs.getDefaultPlayerConfig();
            case SERVER -> configs.getServerClaimsConfig();
            case WILDERNESS -> configs.getWildernessConfig();
            case EXPIRED -> configs.getExpiredClaimsConfig();
            case OTHER -> configs.getOtherPlayerConfig();
        };

        return (PlayerConfigClientStorage) storage;
    }

    private boolean canView() {
        return switch (this) {
            case MY -> ClaimingModeClientHandlers.PLAYER.isConfigScreenViewable(Opac.configs());
            case PARTY -> ClaimingModeClientHandlers.PARTY.isConfigScreenViewable(Opac.configs());
            case SERVER -> ClaimingModeClientHandlers.SERVER.isConfigScreenViewable(Opac.configs());
            case DEFAULT, WILDERNESS, EXPIRED -> storage().getPermissions().canView();
            case OTHER -> Opac.operator();
        };
    }
}
