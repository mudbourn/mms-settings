package info.mudbourn.mmssettings.opac;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import info.mudbourn.mmsrendercommon.client.panel.Dropdown;
import info.mudbourn.mmsrendercommon.client.panel.HeaderRow;
import info.mudbourn.mmsrendercommon.client.panel.LiveButton;
import info.mudbourn.mmsrendercommon.client.panel.NavButton;
import info.mudbourn.mmsrendercommon.client.panel.NavRow;
import info.mudbourn.mmsrendercommon.client.panel.RowList;
import info.mudbourn.mmsrendercommon.client.panel.SettingRow;
import info.mudbourn.mmsrendercommon.client.panel.ValueBox;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import xaero.pac.client.gui.CreateSubConfigScreen;
import xaero.pac.client.gui.group.PlayerGroupsScreen;
import xaero.pac.client.player.config.PlayerConfigClientStorage;
import xaero.pac.common.server.player.config.PlayerConfigOptionCategory;
import xaero.pac.common.server.player.config.api.PlayerConfigType;
import xaero.pac.common.server.player.config.api.v2.IPlayerConfigOptionSpecAPI;

final class SettingsTab implements OpacTab {
    static final String NEW = "";
    private static final int NAME_LENGTH = 16;
    private static final int NAME_WIDTH = 110;
    private static final int BUTTON_WIDTH = 50;

    private static PlayerConfigOptionCategory page = PlayerConfigOptionCategory.GENERAL_CLAIMS;

    private final OpacScreen screen;
    private ConfigKind kind = ConfigKind.MY;
    private String otherPlayer = "";
    private boolean choosingPlayer;

    SettingsTab(OpacScreen screen) {
        this.screen = screen;
    }

    void show(ConfigKind next, String subConfig) {
        kind = next;
        choosingPlayer = false;

        if (subConfig != null) {
            kind.storage().setSelectedSubConfig(subConfig);
        }
    }

    void showClaimIdentity(ConfigKind next, String subConfig) {
        show(
            next,
            subConfig
        );
        page = PlayerConfigOptionCategory.GENERAL_CLAIMS;
    }

    @Override
    public Component label() {
        return Component.translatable("mms_settings.opac.tab.settings");
    }

    @Override
    public Component problem() {
        return Opac.configProblem();
    }

    @Override
    public boolean searchable() {
        return !choosingPlayer;
    }

    @Override
    public Object state() {
        if (choosingPlayer) {
            return List.of(ConfigKind.viewable());
        }

        PlayerConfigClientStorage main = main();
        PlayerConfigClientStorage config = selected();

        return List.of(
            ConfigKind.viewable(),
            kind,
            System.identityHashCode(main),
            main.isSyncInProgress(),
            List.copyOf(main.getSubConfigIds()),
            subConfigId(),
            config.isBeingDeleted(),
            config.getPermissions().canEdit(),
            Opac.configs().isAdmin()
        );
    }

    @Override
    public List<List<AbstractWidget>> toolbar() {
        List<AbstractWidget> choices = new ArrayList<>();
        choices.add(new Dropdown<>(
            screen,
            NAME_WIDTH,
            ConfigKind::viewable,
            () -> choosingPlayer ? ConfigKind.OTHER : kind,
            this::kindLabel,
            this::selectKind
        ).hint(Component.translatable("mms_settings.opac.config.hint")));

        if (choosingPlayer) {
            return List.of(choices);
        }

        PlayerConfigClientStorage main = main();

        if (main.getType().supportsSubConfigs() && !main.isSyncInProgress()) {
            choices.add(new Dropdown<>(
                screen,
                NAME_WIDTH,
                this::subConfigChoices,
                this::subConfigId,
                SettingsTab::subConfigLabel,
                this::selectSubConfig
            ).hint(Component.translatable("mms_settings.opac.sub.hint")));
        }

        List<AbstractWidget> actions = actions(main);

        return actions.isEmpty() ? List.of(choices) : List.of(
            choices,
            actions
        );
    }

    @Override
    public List<NavRow> navigation() {
        if (choosingPlayer || main().isSyncInProgress()) {
            return List.of();
        }

        List<PlayerConfigOptionCategory> pages = pages();

        return pages.stream()
            .map(category -> new NavRow(new NavButton(
                category.getDisplayName(),
                BUTTON_WIDTH,
                false,
                () -> category == currentPage(pages),
                () -> {
                    page = category;
                    screen.resetSearch();
                }
            )))
            .toList();
    }

    @Override
    public List<RowList.Row> rows(String query) {
        if (choosingPlayer) {
            return playerRows();
        }

        PlayerConfigClientStorage main = main();
        PlayerConfigClientStorage config = selected();

        if (main.isSyncInProgress()) {
            return message("gui.xaero_pac_ui_player_config_syncing");
        }

        if (config.isBeingDeleted()) {
            return message("gui.xaero_pac_ui_player_config_being_deleted");
        }

        List<OptionValue> options = OptionValue.all(
            main,
            config
        );
        List<RowList.Row> rows = new ArrayList<>();

        if (query.isEmpty()) {
            PlayerConfigOptionCategory current = currentPage(pages());
            options.stream()
                .filter(option -> option.category() == current)
                .forEach(option -> rows.add(option.row(screen)));
        } else {
            for (PlayerConfigOptionCategory category : PlayerConfigOptionCategory.values()) {
                List<OptionValue> found = options.stream()
                    .filter(option -> option.category() == category && option.matches(query))
                    .toList();

                if (!found.isEmpty()) {
                    rows.add(new HeaderRow(category.getDisplayName()));
                    found.forEach(option -> rows.add(option.row(screen)));
                }
            }
        }

        return rows.isEmpty() ? message("mms_settings.no_results") : rows;
    }

    private List<RowList.Row> message(String key) {
        return List.of(new SettingRow(
            Component.translatable(key),
            null,
            null
        ));
    }

    private List<RowList.Row> playerRows() {
        ValueBox name = new ValueBox(
            NAME_WIDTH,
            Component.translatable("gui.xaero_pac_ui_other_player_config_name_field"),
            NAME_LENGTH,
            () -> "",
            this::isOtherPlayer,
            () -> true,
            this::openPlayer
        );
        List<RowList.Row> rows = new ArrayList<>();
        rows.add(new SettingRow(
            Component.translatable("mms_settings.opac.other.name"),
            Component.translatable("mms_settings.opac.other.detail"),
            null,
            name,
            new LiveButton(
                BUTTON_WIDTH,
                () -> Component.translatable("mms_settings.hub.open"),
                name::submit
            )
                .enabledWhen(name::canSubmit)
        ));

        List<String> online = PartyTab.onlinePlayers();

        if (!online.isEmpty()) {
            rows.add(new HeaderRow(Component.translatable("mms_settings.opac.other.online")));
            online.forEach(player -> rows.add(new SettingRow(
                Component.literal(player),
                null,
                null,
                new LiveButton(
                    BUTTON_WIDTH,
                    () -> Component.translatable("mms_settings.hub.open"),
                    () -> openPlayer(player)
                )
            )));
        }

        return rows;
    }

    private List<AbstractWidget> actions(PlayerConfigClientStorage main) {
        List<AbstractWidget> actions = new ArrayList<>();

        if (main.isSyncInProgress()) {
            return actions;
        }

        IPlayerConfigOptionSpecAPI<String> claimOption = main.getType().getSubClaimOption();

        if (claimOption != null && main.getType().supportsSubConfigs() && !main.getType().hasDimensionSubConfigs()) {
            PlayerConfigClientStorage owner = main.getType() == PlayerConfigType.PLAYER ? main : Opac.myConfig();
            actions.add(new LiveButton(
                BUTTON_WIDTH,
                () -> Component.translatable(usesSelected(
                    owner,
                    claimOption
                ) ? "mms_settings.opac.sub.used" : "mms_settings.opac.sub.use"),
                () -> Opac.write(
                    owner,
                    claimOption,
                    subConfigId()
                )
            )
                .enabledWhen(() -> !usesSelected(
                    owner,
                    claimOption
                ))
                .hint(() -> Component.translatable("gui.xaero_pac_ui_sub_config_use_button_tooltip")));
        }

        if (main.getPlayerGroups() != null) {
            actions.add(new LiveButton(
                BUTTON_WIDTH,
                () -> Component.translatable("gui.xaero_pac_ui_player_config_player_groups"),
                () -> Minecraft.getInstance().gui.setScreen(PlayerGroupsScreen.Builder.begin()
                    .setConfigData(main)
                    .setEscape(screen)
                    .setParent(screen)
                    .setConfigTitle(kindLabel(kind))
                    .build())
            ));
        }

        if (selected() != main && main.getPermissions().canEdit()) {
            actions.add(new LiveButton(
                BUTTON_WIDTH,
                () -> Component.translatable("mms_settings.opac.sub.delete"),
                this::deleteSubConfig
            ).enabledWhen(() -> !selected().isBeingDeleted()));
        }

        if (kind == ConfigKind.OTHER) {
            actions.add(new LiveButton(
                BUTTON_WIDTH,
                () -> Component.translatable("gui.xaero_pac_ui_player_config_refresh"),
                () -> openPlayer(otherPlayer)
            ));
        }

        return actions;
    }

    private void deleteSubConfig() {
        PlayerConfigClientStorage main = main();
        PlayerConfigClientStorage config = selected();
        String id = subConfigId();

        screen.confirm(
            Component.translatable(
                "gui.xaero_pac_ui_sub_config_delete_button_confirm1",
                id
            ),
            Component.translatable("gui.xaero_pac_ui_sub_config_delete_button_confirm2"),
            () -> {
                config.setBeingDeleted(true);
                Opac.sync().requestDeleteSubConfig(
                    main,
                    id
                );
            }
        );
    }

    private void selectKind(ConfigKind next) {
        choosingPlayer = next == ConfigKind.OTHER;

        if (!choosingPlayer) {
            kind = next;
        }

        screen.resetSearch();
    }

    private void selectSubConfig(String id) {
        if (id.equals(NEW)) {
            createSubConfig(
                main(),
                screen
            );
        } else {
            main().setSelectedSubConfig(id);
            screen.rebuild();
        }
    }

    static void createSubConfig(PlayerConfigClientStorage config, OpacScreen screen) {
        Minecraft.getInstance().gui.setScreen(CreateSubConfigScreen.Builder.begin()
            .setConfigData(config)
            .setTargetScreenSupplier(() -> screen)
            .setParent(screen)
            .build());
    }

    private void openPlayer(String player) {
        Minecraft.getInstance().gui.setScreen(new OtherPlayerScreen(
            screen,
            player,
            () -> {
                otherPlayer = player;
                show(
                    ConfigKind.OTHER,
                    null
                );
                Minecraft.getInstance().gui.setScreen(screen);
                screen.rebuild();
            }
        ));
    }

    private boolean isOtherPlayer(String name) {
        return name.matches("[a-zA-Z0-9_]+") && !name.equalsIgnoreCase(Minecraft.getInstance().player.getGameProfile().name());
    }

    private Component kindLabel(ConfigKind value) {
        return value == ConfigKind.OTHER && kind == ConfigKind.OTHER && !choosingPlayer
            ? Component.translatable(
                "gui.xaero_pac_ui_other_player_config",
                otherPlayer
            )
            : value.label();
    }

    private List<String> subConfigChoices() {
        List<String> choices = new ArrayList<>(main().getSubConfigIds());

        if (main().getPermissions().canEdit()) {
            choices.add(NEW);
        }

        return choices;
    }

    static Component subConfigLabel(String id) {
        if (id.equals(NEW)) {
            return Component.translatable("gui.xaero_pac_ui_sub_config_dropdown_create");
        }

        return id.equals(Opac.MAIN) ? Component.translatable("mms_settings.opac.sub.main") : Component.literal(id);
    }

    private boolean usesSelected(PlayerConfigClientStorage owner, IPlayerConfigOptionSpecAPI<String> option) {
        return subConfigId().equals(owner.getOption(option).getValue());
    }

    private String subConfigId() {
        String id = main().getSelectedSubConfig();

        return id != null && main().getSubConfigIds().contains(id) ? id : Opac.MAIN;
    }

    private PlayerConfigClientStorage main() {
        return kind.storage();
    }

    private PlayerConfigClientStorage selected() {
        return (PlayerConfigClientStorage) main().getEffectiveSubConfig(subConfigId());
    }

    private List<PlayerConfigOptionCategory> pages() {
        List<OptionValue> options = OptionValue.all(
            main(),
            main()
        );

        return Arrays.stream(PlayerConfigOptionCategory.values())
            .filter(category -> options.stream().anyMatch(option -> option.category() == category))
            .toList();
    }

    private PlayerConfigOptionCategory currentPage(List<PlayerConfigOptionCategory> pages) {
        return pages.contains(page) || pages.isEmpty() ? page : pages.getFirst();
    }
}
