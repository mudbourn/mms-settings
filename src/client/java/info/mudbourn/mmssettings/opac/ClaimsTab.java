package info.mudbourn.mmssettings.opac;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import info.mudbourn.mmsrendercommon.client.panel.Dropdown;
import info.mudbourn.mmsrendercommon.client.panel.HeaderRow;
import info.mudbourn.mmsrendercommon.client.panel.LiveButton;
import info.mudbourn.mmsrendercommon.client.panel.RowList;
import info.mudbourn.mmsrendercommon.client.panel.SettingRow;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import xaero.pac.client.claims.IClientClaimsManager;
import xaero.pac.client.claims.player.IClientPlayerClaimInfo;
import xaero.pac.client.claims.player.mode.ClaimingModeClientHandlers;
import xaero.pac.client.claims.player.mode.ClientClaimingModeHandler;
import xaero.pac.client.player.config.PlayerConfigClientStorage;
import xaero.pac.common.claims.player.IPlayerChunkClaim;
import xaero.pac.common.claims.player.api.IPlayerClaimPosListAPI;
import xaero.pac.common.claims.player.api.IPlayerDimensionClaimsAPI;
import xaero.pac.common.claims.player.mode.ClaimingMode;
import xaero.pac.common.claims.player.mode.api.ClaimingModes;
import xaero.pac.common.server.player.config.api.v2.IPlayerConfigOptionSpecAPI;

final class ClaimsTab implements OpacTab {
    private static final int DROPDOWN_WIDTH = 160;
    private static final int CHUNK_BUTTON_WIDTH = 76;
    private static final int BUTTON_WIDTH = 50;
    private static final int RGB = 0xFFFFFF;

    private final OpacScreen screen;

    ClaimsTab(OpacScreen screen) {
        this.screen = screen;
    }

    @Override
    public Component label() {
        return Component.translatable("mms_settings.opac.tab.claims");
    }

    @Override
    public Component problem() {
        return Opac.claimsProblem();
    }

    @Override
    public Object state() {
        IClientClaimsManager<?, ?, ?> claims = Opac.claims();
        ClaimingMode mode = effectiveMode();

        return Arrays.asList(
            claims.getRawClaimingMode(),
            mode,
            chunk(),
            dimension(),
            claimHere(),
            hasAnchorHere(),
            claims.getClaimCount(mode),
            claims.getClaimLimit(mode),
            claims.getForceloadCount(mode),
            claims.getForceloadLimit(mode),
            claims.getAnchorCount(mode),
            claims.getAnchorLimit(mode),
            claimsName(),
            claimsColor(),
            List.copyOf(config().getSubConfigIds())
        );
    }

    @Override
    public List<RowList.Row> rows(String query) {
        List<RowList.Row> rows = new ArrayList<>();
        rows.add(claimingAs());
        rows.add(claimWith());
        rows.add(new HeaderRow(Component.translatable("mms_settings.opac.chunk")));
        rows.add(thisChunk());
        rows.add(new HeaderRow(Component.translatable("mms_settings.opac.my_claims")));
        rows.add(identity());
        rows.add(info(
            "mms_settings.opac.claims",
            claimCount()
        ));
        rows.add(info(
            "mms_settings.opac.forceloads",
            Opac.count(
                Opac.claims().getForceloadCount(effectiveMode()),
                Opac.claims().getForceloadLimit(effectiveMode())
            )
        ));

        if (Opac.claims().usingAnchorBasedClaiming()) {
            rows.add(info(
                "mms_settings.opac.anchors",
                Opac.count(
                    Opac.claims().getAnchorCount(effectiveMode()),
                    Opac.claims().getAnchorLimit(effectiveMode())
                )
            ));
        }

        rows.addAll(dimensions());

        return rows;
    }

    static LiveButton mapButton(OpacScreen screen, UUID player) {
        return new LiveButton(
            BUTTON_WIDTH,
            () -> Component.translatable("mms_settings.opac.map"),
            () -> WorldMap.open(
                screen,
                nearest(player)
            )
        )
            .enabledWhen(() -> nearest(player) != null)
            .hint(() -> Component.translatable(nearest(player) == null ? "mms_settings.opac.map.none" : "mms_settings.opac.map.hint"));
    }

    private SettingRow claimingAs() {
        return new SettingRow(
            Component.translatable("mms_settings.opac.claiming_as"),
            null,
            Component.translatable("gui.xaero_pac_ui_claiming_mode_dropdown_tooltip"),
            new Dropdown<>(
                screen,
                DROPDOWN_WIDTH,
                this::modes,
                () -> (ClaimingMode) Opac.claims().getRawClaimingMode(),
                this::modeLabel,
                this::selectMode
            )
        );
    }

    private SettingRow claimWith() {
        Component label = Component.translatable("mms_settings.opac.claim_with");
        IPlayerConfigOptionSpecAPI<String> option = config().getType().getSubClaimOption();
        LiveButton settings = new LiveButton(
            BUTTON_WIDTH,
            () -> Component.translatable("mms_settings.opac.edit"),
            () -> screen.openSettings(
                ConfigKind.of(handler()),
                option == null ? Opac.MAIN : subClaim(option)
            )
        ).enabledWhen(() -> handler().isConfigScreenViewable(Opac.configs()));

        if (option == null) {
            return new SettingRow(
                label,
                Component.translatable("gui.xaero_pac_ui_sub_config_dropdown_not_supported"),
                null,
                settings
            );
        }

        return new SettingRow(
            label,
            null,
            Component.translatable("gui.xaero_pac_ui_subclaim_dropdown_tooltip"),
            new Dropdown<>(
                screen,
                DROPDOWN_WIDTH,
                this::subClaims,
                () -> subClaim(option),
                SettingsTab::subConfigLabel,
                id -> selectSubClaim(option, id)
            ),
            settings
        );
    }

    private SettingRow thisChunk() {
        IPlayerChunkClaim claim = claimHere();
        ChunkPos chunk = chunk();
        List<AbstractWidget> buttons = new ArrayList<>();
        buttons.add(chunkButton(
            wouldClaim() ? "claim" : "unclaim",
            () -> Opac.command(wouldClaim() ? "oclaims claim" : "oclaims unclaim"),
            true
        ));
        buttons.add(chunkButton(
            claim != null && claim.isForceloadable() ? "unforceload" : "forceload",
            () -> Opac.command(claim.isForceloadable() ? "oclaims unforceload" : "oclaims forceload"),
            claim != null && (Opac.claims().isAdminMode() || claim.getPlayerId().equals(Opac.claims().getPotentialClaimStateReflection().getPlayerId()))
        ));

        if (Opac.claims().usingAnchorBasedClaiming()) {
            buttons.add(chunkButton(
                hasAnchorHere() ? "unanchor" : "anchor",
                this::toggleAnchor,
                !effectiveMode().isGlobal()
            ));
        }

        return new SettingRow(
            claim == null ? Component.translatable("mms_settings.opac.unclaimed") : Opac.claims().getFullName(claim),
            Component.translatable(
                "mms_settings.opac.chunk.position",
                chunk.x(),
                chunk.z()
            ),
            null,
            buttons.toArray(AbstractWidget[]::new)
        );
    }

    private LiveButton chunkButton(String key, Runnable action, boolean enabled) {
        return new LiveButton(
            CHUNK_BUTTON_WIDTH,
            () -> Component.translatable("gui.xaero_pac_ui_" + key),
            action
        )
            .enabledWhen(() -> enabled);
    }

    private void toggleAnchor() {
        if (!hasAnchorHere()) {
            Opac.command("oclaims anchor");

            return;
        }

        screen.confirm(
            Component.translatable("gui.xaero_pac_ui_unanchor_confirm_line1"),
            Component.translatable("gui.xaero_pac_ui_unanchor_confirm_line2"),
            () -> Opac.command("oclaims unanchor confirm")
        );
    }

    private SettingRow identity() {
        String name = claimsName();
        Component shown = name == null || name.isEmpty()
            ? Component.translatable("mms_settings.opac.no_name")
            : Component.literal(name);

        return new SettingRow(
            Component.translatable(
                "mms_settings.opac.claims_name",
                shown.copy().withColor(claimsColor() & RGB)
            ),
            Component.translatable(
                "mms_settings.opac.claims_color",
                String.format("%06X", claimsColor() & RGB)
            ),
            null,
            new LiveButton(
                BUTTON_WIDTH,
                () -> Component.translatable("mms_settings.opac.edit"),
                () -> screen.openClaimSettings(
                    ConfigKind.of(handler()),
                    Opac.claims().getCurrentSubConfigId(effectiveMode())
                )
            ).enabledWhen(() -> handler().isConfigScreenViewable(Opac.configs()))
        );
    }

    private List<RowList.Row> dimensions() {
        List<RowList.Row> rows = new ArrayList<>();
        IClientPlayerClaimInfo<?> info = ownerInfo();

        if (info == null) {
            return rows;
        }

        info.getStream()
            .filter(entry -> count(entry.getValue()) > 0)
            .sorted(Comparator.comparing(entry -> entry.getKey().toString()))
            .forEach(entry -> {
                Component label = Component.literal(entry.getKey().toString());
                Component detail = Component.translatable(
                    "mms_settings.opac.dimension_claims",
                    count(entry.getValue())
                );

                rows.add(WorldMap.available() && entry.getKey().equals(dimension())
                    ? new SettingRow(
                        label,
                        detail,
                        null,
                        mapButton(
                            screen,
                            info.getPlayerId()
                        )
                    )
                    : new SettingRow(
                        label,
                        detail,
                        null
                    ));
            });

        return rows;
    }

    private static int count(IPlayerDimensionClaimsAPI claims) {
        return claims.getStream()
            .mapToInt(IPlayerClaimPosListAPI::getCount)
            .sum();
    }

    private SettingRow info(String key, Component value) {
        return new SettingRow(
            Component.translatable(
                key,
                value
            ),
            null,
            null
        );
    }

    private List<ClaimingMode> modes() {
        List<ClaimingMode> modes = new ArrayList<>();
        modes.add(null);
        ((Collection<?>) ClaimingModes.ALL_IMMUTABLE.values()).stream()
            .map(ClaimingMode.class::cast)
            .filter(this::isVisible)
            .sorted(Comparator.comparing(ClaimingMode::getId))
            .forEach(modes::add);

        return modes;
    }

    private boolean isVisible(ClaimingMode mode) {
        ClientClaimingModeHandler handler = ClaimingModeClientHandlers.get(mode);

        return handler.getVisibilityGetter() == null || handler.getVisibilityGetter().test(
            Opac.claims(),
            Opac.configs()
        );
    }

    private Component modeLabel(ClaimingMode mode) {
        return mode == null
            ? Component.translatable(
                "gui.xaero_pac_claiming_as_default",
                activeLabel((ClaimingMode) Opac.claims().getEffectiveClaimingMode(null))
            )
            : activeLabel(mode);
    }

    private static Component activeLabel(ClaimingMode mode) {
        return mode == ClaimingModes.PARTY && Guilds.active()
            ? Component.translatable("mms_settings.opac.guild.claiming_as")
            : mode.getActiveLabel();
    }

    private void selectMode(ClaimingMode mode) {
        Opac.claims().setClaimingMode(mode);
        Opac.command("oclaims " + (mode == null ? "default" : mode.getId()) + "-claim-mode");
    }

    private List<String> subClaims() {
        List<String> ids = new ArrayList<>(config().getSubConfigIds());

        if (config().getPermissions().canEdit()) {
            ids.add(SettingsTab.NEW);
        }

        return ids;
    }

    private String subClaim(IPlayerConfigOptionSpecAPI<String> option) {
        String id = Opac.myConfig().getOption(option).getValue();

        return id != null && config().getSubConfigIds().contains(id) ? id : Opac.MAIN;
    }

    private void selectSubClaim(IPlayerConfigOptionSpecAPI<String> option, String id) {
        if (id.equals(SettingsTab.NEW)) {
            SettingsTab.createSubConfig(
                config(),
                screen
            );
        } else {
            Opac.write(
                Opac.myConfig(),
                option,
                id
            );
        }
    }

    private static ClaimingMode effectiveMode() {
        return (ClaimingMode) Opac.claims().getClaimingMode();
    }

    private static ClientClaimingModeHandler handler() {
        return ClaimingModeClientHandlers.get(effectiveMode());
    }

    private static PlayerConfigClientStorage config() {
        return (PlayerConfigClientStorage) handler().getConfigStorage(Opac.configs());
    }

    private static IClientPlayerClaimInfo<?> ownerInfo() {
        UUID owner = handler().getClaimReflectionOwnerGetter().apply(Opac.claims());

        return owner != null && Opac.claims().hasPlayerInfo(owner) ? Opac.claims().getPlayerInfo(owner) : null;
    }

    private static Component claimCount() {
        int count = Opac.claims().getClaimCount(effectiveMode());

        if (Guilds.active() && effectiveMode() == ClaimingModes.PARTY) {
            return Component.literal(Integer.toString(count));
        }

        return Opac.count(
            count,
            Opac.claims().getClaimLimit(effectiveMode())
        );
    }

    private static String claimsName() {
        IClientPlayerClaimInfo<?> info = ownerInfo();

        if (info == null) {
            return null;
        }

        String name = info.getClaimsName(Opac.claims().getCurrentSubConfigIndex(effectiveMode()));

        return name == null ? info.getClaimsName() : name;
    }

    private static int claimsColor() {
        IClientPlayerClaimInfo<?> info = ownerInfo();

        if (info == null) {
            return RGB;
        }

        Integer color = info.getClaimsColor(Opac.claims().getCurrentSubConfigIndex(effectiveMode()));

        return color == null ? info.getClaimsColor() : color;
    }

    private static boolean wouldClaim() {
        IPlayerChunkClaim claim = claimHere();

        return claim == null || !claim.isSameClaimType(Opac.claims().getPotentialClaimStateReflection());
    }

    private static boolean hasAnchorHere() {
        IPlayerChunkClaim claim = claimHere();
        IPlayerChunkClaim potential = (IPlayerChunkClaim) Opac.claims().getPotentialClaimStateReflection();

        if (claim == null || potential == null || !claim.getPlayerId().equals(potential.getPlayerId())) {
            return false;
        }

        IPlayerDimensionClaimsAPI claims = Opac.claims().getPlayerInfo(claim.getPlayerId()).getDimension(dimension());

        return claims != null && claims.getAnchors().contains(chunk());
    }

    private static IPlayerChunkClaim claimHere() {
        ChunkPos chunk = chunk();

        return (IPlayerChunkClaim) Opac.claims().get(
            dimension(),
            chunk.x(),
            chunk.z()
        );
    }

    private static ChunkPos nearest(UUID player) {
        if (!Opac.claims().hasPlayerInfo(player)) {
            return null;
        }

        IPlayerDimensionClaimsAPI claims = Opac.claims().getPlayerInfo(player).getDimension(dimension());
        ChunkPos here = chunk();

        return claims == null
            ? null
            : claims.getStream()
                .flatMap(list -> list.getStream())
                .min(Comparator.comparingInt(chunk -> chunk.distanceSquared(here)))
                .orElse(null);
    }

    private static ChunkPos chunk() {
        return Minecraft.getInstance().player.chunkPosition();
    }

    private static Identifier dimension() {
        return Minecraft.getInstance().level.dimension().identifier();
    }
}
