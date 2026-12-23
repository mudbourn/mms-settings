package info.mudbourn.mmssettings.opac;

import java.util.List;

import info.mudbourn.mmssettings.ui.NavRow;
import info.mudbourn.mmssettings.ui.RowList;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;

interface OpacTab {
    Component label();

    Component problem();

    List<RowList.Row> rows(String query);

    Object state();

    default List<List<AbstractWidget>> toolbar() {
        return List.of();
    }

    default List<NavRow> navigation() {
        return List.of();
    }

    default boolean searchable() {
        return false;
    }
}
