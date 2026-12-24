package info.mudbourn.mmssettings.hub;

import com.terraformersmc.modmenu.api.ModMenuApi;
import java.util.ArrayList;
import java.util.List;

import info.mudbourn.mmssettings.MmsSettings;
import info.mudbourn.mmssettings.MmsSettingsClient;
import info.mudbourn.mmsrendercommon.client.panel.HeaderRow;
import info.mudbourn.mmsrendercommon.client.panel.LiveButton;
import info.mudbourn.mmsrendercommon.client.panel.NavButton;
import info.mudbourn.mmsrendercommon.client.panel.NavRow;
import info.mudbourn.mmsrendercommon.client.panel.PanelScreen;
import info.mudbourn.mmsrendercommon.client.panel.RowList;
import info.mudbourn.mmsrendercommon.client.panel.SettingRow;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

public class HubScreen extends PanelScreen {
    private static final int SEARCH_WIDTH = 140;
    private static final int CONTROL_WIDTH = 60;

    private static String lastPage = "";

    private final List<Targets.Page> pages = Targets.pages();

    public HubScreen(Screen parent) {
        super(
            Component.translatable("mms_settings.hub.title"),
            parent
        );
    }

    @Override
    protected int buildHeader() {
        StringWidget heading = new StringWidget(
            title,
            font
        );
        heading.setPosition(
            GAP * 2,
            10
        );
        addRenderableOnly(heading);
        addSearch(
            width - SEARCH_WIDTH - GAP,
            GAP,
            SEARCH_WIDTH
        );

        return BAR_HEIGHT;
    }

    @Override
    protected List<NavRow> navigation() {
        return pages.stream()
            .map(page -> new NavRow(new NavButton(
                page.label(),
                CONTROL_WIDTH,
                false,
                () -> query().isEmpty() && page == current(),
                () -> show(page)
            )))
            .toList();
    }

    @Override
    protected List<RowList.Row> content() {
        List<RowList.Row> rows = new ArrayList<>();
        String query = query();

        if (query.isEmpty()) {
            current().entries().forEach(entry -> rows.add(row(entry)));

            return rows;
        }

        for (Targets.Page page : pages) {
            List<Targets.Entry> found = page.entries()
                .stream()
                .filter(entry -> entry.matches(query))
                .toList();

            if (!found.isEmpty()) {
                rows.add(new HeaderRow(page.label()));
                found.forEach(entry -> rows.add(row(entry)));
            }
        }

        if (rows.isEmpty()) {
            rows.add(new SettingRow(
                Component.translatable("mms_settings.no_results"),
                null,
                null
            ));
        }

        return rows;
    }

    @Override
    protected List<AbstractWidget> footer() {
        List<AbstractWidget> buttons = new ArrayList<>();

        if (MmsSettings.modMenuLoaded()) {
            buttons.add(new LiveButton(
                CONTROL_WIDTH,
                () -> Component.translatable("mms_settings.hub.all_mods"),
                () -> minecraft.gui.setScreen(ModMenuApi.createModsScreen(this))
            ));
        }

        buttons.add(new LiveButton(
            CONTROL_WIDTH,
            () -> CommonComponents.GUI_DONE,
            this::onClose
        ));

        return buttons;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (!(getFocused() instanceof EditBox) && MmsSettingsClient.openHubKey().matches(event)) {
            onClose();

            return true;
        }

        return super.keyPressed(event);
    }

    private Targets.Page current() {
        return pages.stream()
            .filter(page -> page.key().equals(lastPage))
            .findFirst()
            .orElse(pages.getFirst());
    }

    private void show(Targets.Page page) {
        lastPage = page.key();

        if (query().isEmpty()) {
            showRows(false);

            return;
        }

        clearQuery();
        rebuildWidgets();
    }

    private SettingRow row(Targets.Entry entry) {
        return new SettingRow(
            entry.label(),
            entry.detail(),
            null,
            control(entry)
        );
    }

    private LiveButton control(Targets.Entry entry) {
        if (entry.value() != null) {
            return LiveButton.toggle(
                CONTROL_WIDTH,
                entry.value(),
                entry.onChange()
            );
        }

        return new LiveButton(
            CONTROL_WIDTH,
            () -> Component.translatable("mms_settings.hub.open"),
            () -> open(entry)
        )
            .enabledWhen(() -> !entry.needsWorld() || minecraft.level != null)
            .hint(() -> entry.needsWorld() && minecraft.level == null ? Component.translatable("mms_settings.hub.needs_world") : null);
    }

    private void open(Targets.Entry entry) {
        try {
            minecraft.gui.setScreen(entry.opener().apply(this));
        } catch (Throwable error) {
            MmsSettings.LOGGER.warn(
                "Could not open {}",
                entry.key(),
                error
            );
        }
    }
}
