package info.mudbourn.mmssettings.opac;

import java.util.List;

import info.mudbourn.mmsrendercommon.client.panel.LiveButton;
import info.mudbourn.mmsrendercommon.client.panel.NavButton;
import info.mudbourn.mmsrendercommon.client.panel.NavRow;
import info.mudbourn.mmsrendercommon.client.panel.PanelScreen;
import info.mudbourn.mmsrendercommon.client.panel.RowList;
import info.mudbourn.mmsrendercommon.client.panel.SettingRow;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import xaero.pac.client.api.OpenPACClientAPI;

final class OpacScreen extends PanelScreen {
    private static final int TAB_WIDTH = 76;
    private static final int SEARCH_WIDTH = 120;
    private static final int TOOLBAR_WIDTH = 170;
    private static final int BUTTON_WIDTH = 100;

    private final SettingsTab settings = new SettingsTab(this);
    private final List<OpacTab> tabs = List.of(
        new ClaimsTab(this),
        Guilds.active() ? new GuildTab(this) : new PartyTab(this),
        settings
    );
    private OpacTab tab;
    private Object shownState;

    OpacScreen(
        Screen parent,
        int tab
    ) {
        super(
            Component.translatable("mms_settings.opac.title"),
            parent
        );
        this.tab = tabs.get(tab);
        shownState = state();
    }

    void startOn(ConfigKind kind, String subConfig) {
        settings.show(
            kind,
            subConfig
        );
        tab = settings;
        shownState = state();
    }

    void openSettings(ConfigKind kind, String subConfig) {
        settings.show(
            kind,
            subConfig
        );
        select(settings);
    }

    void openClaimSettings(ConfigKind kind, String subConfig) {
        settings.showClaimIdentity(
            kind,
            subConfig
        );
        select(settings);
    }

    void rebuild() {
        shownState = state();
        rebuildWidgets();
    }

    void resetSearch() {
        clearQuery();
        rebuild();
    }

    void confirm(Component question, Component detail, Runnable action) {
        minecraft.gui.setScreen(new ConfirmScreen(
            accepted -> {
                minecraft.gui.setScreen(this);

                if (accepted) {
                    action.run();
                }
            },
            question,
            detail
        ));
    }

    @Override
    protected int buildHeader() {
        boolean searchable = tab.searchable() && tab.problem() == null;
        int available = width - GAP * 2 - (searchable ? SEARCH_WIDTH + GAP : 0);
        int tabWidth = Math.min(
            TAB_WIDTH,
            available / tabs.size()
        );
        int x = GAP;

        for (OpacTab each : tabs) {
            NavButton button = new NavButton(
                each.label(),
                tabWidth,
                true,
                () -> each == tab,
                () -> select(each)
            );
            button.setPosition(
                x,
                GAP
            );
            addRenderableWidget(button);
            x += tabWidth;
        }

        if (searchable) {
            addSearch(
                width - SEARCH_WIDTH - GAP,
                GAP,
                SEARCH_WIDTH
            );
        }

        int top = BAR_HEIGHT;

        if (tab.problem() == null) {
            for (List<AbstractWidget> bar : tab.toolbar()) {
                addBar(
                    bar,
                    GAP,
                    top,
                    width - GAP * 2,
                    TOOLBAR_WIDTH
                );
                top += 24;
            }
        }

        return top;
    }

    @Override
    protected List<NavRow> navigation() {
        return tab.problem() == null ? tab.navigation() : List.of();
    }

    @Override
    protected List<RowList.Row> content() {
        Component problem = tab.problem();

        return problem == null
            ? tab.rows(query())
            : List.of(new SettingRow(
                problem,
                null,
                null
            ));
    }

    @Override
    protected List<AbstractWidget> footer() {
        return List.of(
            new LiveButton(
                BUTTON_WIDTH,
                () -> Component.translatable("mms_settings.opac.original"),
                () -> OpenPACClientAPI.get().openMainMenuScreen(
                    this,
                    this
                )
            ),
            new LiveButton(
                BUTTON_WIDTH,
                () -> CommonComponents.GUI_DONE,
                this::onClose
            )
        );
    }

    @Override
    public void tick() {
        if (!state().equals(shownState)) {
            rebuild();
        }

        super.tick();
    }

    private void select(OpacTab next) {
        tab = next;
        clearQuery();
        rebuild();
    }

    private Object state() {
        Component problem = tab.problem();

        return problem == null ? List.of(
            tab,
            tab.state()
        ) : List.of(
            tab,
            problem
        );
    }
}
