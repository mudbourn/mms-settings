package info.mudbourn.mmssettings.opac;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import info.mudbourn.mmsrendercommon.client.panel.Dropdown;
import info.mudbourn.mmsrendercommon.client.panel.HeaderRow;
import info.mudbourn.mmsrendercommon.client.panel.LiveButton;
import info.mudbourn.mmsrendercommon.client.panel.RowList;
import info.mudbourn.mmsrendercommon.client.panel.SettingRow;
import net.minecraft.network.chat.Component;
import xaero.pac.client.claims.player.mode.ClaimingModeClientHandlers;
import xaero.pac.client.player.config.PlayerConfigClientStorage;
import xaero.pac.common.server.player.config.api.v2.PlayerConfigOptions;

final class GuildTab implements OpacTab {
    private static final int BUTTON_WIDTH = 50;
    private static final int DROPDOWN_WIDTH = 160;

    private final OpacScreen screen;

    GuildTab(OpacScreen screen) {
        this.screen = screen;
    }

    @Override
    public Component label() {
        return Component.translatable("mms_settings.opac.tab.party.guild");
    }

    @Override
    public Component problem() {
        return Opac.claimsProblem();
    }

    @Override
    public Object state() {
        return Arrays.asList(
            hasLand(),
            List.copyOf(config().getSubConfigIds()),
            config().getPermissions().canEdit()
        );
    }

    @Override
    public List<RowList.Row> rows(String query) {
        List<RowList.Row> rows = new ArrayList<>();
        rows.add(new SettingRow(
            Component.translatable("mms_settings.opac.guild.menu"),
            Component.translatable("mms_settings.opac.guild.menu.detail"),
            null,
            new LiveButton(
                BUTTON_WIDTH,
                () -> Component.translatable("mms_settings.opac.guild.menu.open"),
                () -> Guilds.openMenu(screen)
            )
        ));

        if (hasLand()) {
            rows.add(new HeaderRow(Component.translatable("mms_settings.opac.guild.land")));
            rows.add(subclaim());
        }

        return rows;
    }

    private SettingRow subclaim() {
        return new SettingRow(
            Component.translatable("mms_settings.opac.guild.subclaim"),
            Component.translatable("mms_settings.opac.guild.subclaim.detail"),
            null,
            new Dropdown<>(
                screen,
                DROPDOWN_WIDTH,
                this::subclaims,
                this::used,
                SettingsTab::subConfigLabel,
                this::select
            ),
            new LiveButton(
                BUTTON_WIDTH,
                () -> Component.translatable("mms_settings.opac.edit"),
                () -> screen.openSettings(
                    ConfigKind.PARTY,
                    used()
                )
            )
        );
    }

    private List<String> subclaims() {
        List<String> ids = new ArrayList<>(config().getSubConfigIds());

        if (config().getPermissions().canEdit()) {
            ids.add(SettingsTab.NEW);
        }

        return ids;
    }

    private String used() {
        String id = Opac.myConfig().getOption(PlayerConfigOptions.USED_PARTY_SUBCLAIM).getValue();

        return id != null && config().getSubConfigIds().contains(id) ? id : Opac.MAIN;
    }

    private void select(String id) {
        if (id.equals(SettingsTab.NEW)) {
            SettingsTab.createSubConfig(
                config(),
                screen
            );

            return;
        }

        Opac.write(
            Opac.myConfig(),
            PlayerConfigOptions.USED_PARTY_SUBCLAIM,
            id
        );
    }

    private static boolean hasLand() {
        return ClaimingModeClientHandlers.PARTY.isConfigScreenViewable(Opac.configs());
    }

    private static PlayerConfigClientStorage config() {
        return ConfigKind.PARTY.storage();
    }
}
