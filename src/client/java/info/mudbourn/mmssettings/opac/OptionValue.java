package info.mudbourn.mmssettings.opac;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import info.mudbourn.mmsrendercommon.client.panel.Dropdown;
import info.mudbourn.mmsrendercommon.client.panel.LiveButton;
import info.mudbourn.mmsrendercommon.client.panel.PanelScreen;
import info.mudbourn.mmsrendercommon.client.panel.SettingRow;
import info.mudbourn.mmsrendercommon.client.panel.ValueBox;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import xaero.pac.client.gui.PlayerConfigScreen;
import xaero.pac.client.player.config.PlayerConfigClientStorage;
import xaero.pac.client.player.config.PlayerConfigStringableOptionClientStorage;
import xaero.pac.common.server.player.config.PlayerConfigHexOptionSpec;
import xaero.pac.common.server.player.config.PlayerConfigListIterationOptionSpec;
import xaero.pac.common.server.player.config.PlayerConfigOptionCategory;
import xaero.pac.common.server.player.config.PlayerConfigOptionSpec;
import xaero.pac.common.server.player.config.PlayerConfigStringOptionSpec;
import xaero.pac.common.server.player.config.api.PlayerConfigType;

final class OptionValue {
    private static final int CONTROL_WIDTH = 110;
    private static final int SET_WIDTH = 32;
    private static final int NUMBER_LENGTH = 100;

    private final PlayerConfigClientStorage main;
    private final PlayerConfigClientStorage config;
    private final PlayerConfigOptionSpec<Object> spec;
    private final Class<?> type;

    @SuppressWarnings("unchecked")
    OptionValue(
        PlayerConfigClientStorage main,
        PlayerConfigClientStorage config,
        PlayerConfigOptionSpec<?> spec
    ) {
        this.main = main;
        this.config = config;
        this.spec = (PlayerConfigOptionSpec<Object>) spec;
        this.type = spec.getType();
    }

    static List<OptionValue> all(PlayerConfigClientStorage main, PlayerConfigClientStorage config) {
        return main.typedOptionStream()
            .filter(option -> option.isSyncable() && option.isDirectlyConfigurable())
            .filter(option -> option.getOption().getConfigTypeFilter().test(main.getType()))
            .filter(option -> !Opac.SELECTORS.contains(option.getOption()))
            .map(option -> new OptionValue(
                main,
                config,
                option.getOption()
            ))
            .toList();
    }

    PlayerConfigOptionCategory category() {
        return spec.getCategory();
    }

    boolean matches(String query) {
        return title().getString().toLowerCase().contains(query) || spec.getId().toLowerCase().contains(query);
    }

    SettingRow row(PanelScreen screen) {
        return new SettingRow(
            title(),
            null,
            tooltip(),
            controls(screen)
        );
    }

    private AbstractWidget[] controls(PanelScreen screen) {
        if (type == Boolean.class && !isSub()) {
            return new AbstractWidget[] {
                new LiveButton(
                    CONTROL_WIDTH,
                    () -> display(current()),
                    () -> write(current() != Boolean.TRUE)
                )
                    .enabledWhen(this::editable)
                    .hint(this::lockReason)
            };
        }

        if (type == Boolean.class || spec instanceof PlayerConfigListIterationOptionSpec<?>) {
            Dropdown<Object> dropdown = new Dropdown<>(
                screen,
                CONTROL_WIDTH,
                this::choices,
                this::current,
                this::display,
                this::write
            ).enabledWhen(this::editable);
            Component reason = lockReason();

            return new AbstractWidget[] {reason == null ? dropdown : dropdown.hint(reason)};
        }

        ValueBox box = new ValueBox(
            CONTROL_WIDTH,
            title(),
            maxLength(),
            this::text,
            this::valid,
            this::editable,
            input -> write(input.isEmpty() && isSub() ? null : option().getCommandInputParser().apply(input))
        );
        box.setHint(isSub() ? display(null) : Component.empty());

        return new AbstractWidget[] {
            box,
            new LiveButton(
                SET_WIDTH,
                () -> Component.translatable("mms_settings.opac.set"),
                box::submit
            )
                .enabledWhen(box::canSubmit)
                .hint(this::lockReason)
        };
    }

    private int maxLength() {
        return (PlayerConfigOptionSpec<?>) spec instanceof PlayerConfigStringOptionSpec text ? text.getMaxLength() : NUMBER_LENGTH;
    }

    private Component title() {
        return Component.translatable(
            spec.getTranslation(),
            (Object[]) spec.getTranslationArgs()
        );
    }

    private Component tooltip() {
        Component comment = PlayerConfigScreen.getUICommentForOption(spec);
        Component reason = lockReason();

        return reason == null
            ? comment
            : Component.empty().append(comment).append("\n\n").append(reason);
    }

    private PlayerConfigStringableOptionClientStorage<Object> option() {
        return config.getOption(spec);
    }

    private boolean isSub() {
        return config != main;
    }

    private boolean overridable() {
        return spec.isOverridable() || main.getType().hasDimensionSubConfigs() && spec.isOnlyDimensionOverridable();
    }

    private Object current() {
        if (isSub()) {
            return overridable() ? option().getValue() : mainValue();
        }

        return mainValue();
    }

    private Object mainValue() {
        PlayerConfigStringableOptionClientStorage<Object> option = main.getOption(spec);

        return option.isDefaulted()
            ? ConfigKind.DEFAULT.storage().getOption(spec).getValue()
            : option.getValue();
    }

    private String text() {
        Object value = current();

        return value == null ? "" : option().getStringWriterCast().apply(value);
    }

    private boolean valid(String input) {
        if (input.isEmpty() && isSub()) {
            return true;
        }

        return allowed(input) && option().getStringValidator().test(
            config,
            input
        );
    }

    private boolean allowed(String input) {
        if ((PlayerConfigOptionSpec<?>) spec instanceof PlayerConfigHexOptionSpec) {
            return input.matches("[0-9A-Fa-f]{1,8}");
        }

        if (type == Integer.class) {
            return input.matches("[-0-9]+");
        }

        return type == String.class || input.matches("[-.0-9]+");
    }

    private void write(Object value) {
        Opac.write(
            config,
            spec,
            value
        );
    }

    private Component lockReason() {
        if (isSub() && !overridable()) {
            return Component.translatable("mms_settings.opac.locked.main_only");
        }

        if (!config.getPermissions().canEdit()) {
            return Component.translatable("mms_settings.opac.locked.view_only");
        }

        PlayerConfigStringableOptionClientStorage<Object> option = option();

        return option.isPlayerMutable() || Opac.configs().isAdmin() && option.isAdminMutable()
            ? null
            : Component.translatable("mms_settings.opac.locked.server");
    }

    private boolean editable() {
        return lockReason() == null && !config.isBeingDeleted();
    }

    private Component display(Object value) {
        if (value == null) {
            return Component.translatable(
                "mms_settings.opac.inherit",
                display(mainValue())
            );
        }

        if (value instanceof Boolean on) {
            return on ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF;
        }

        Component name = spec.getValueDisplayName(value);
        String key = spec.getTranslation() + "_" + name.getString();

        return value instanceof Integer && Language.getInstance().has(key) ? Component.translatable(key) : name;
    }

    private List<Object> choices() {
        List<Object> choices = new ArrayList<>();

        if (isSub()) {
            choices.add(null);
        }

        if (spec instanceof PlayerConfigListIterationOptionSpec<Object> list) {
            boolean usesDefault = main.getType() == PlayerConfigType.PLAYER && main.getOption(spec).isDefaulted();
            List<Object> values = list.getClientSideListGetter().apply(usesDefault ? ConfigKind.DEFAULT.storage() : config);
            choices.addAll(values == null ? List.of(mainValue()) : values);
        } else {
            choices.addAll(Arrays.asList(
                true,
                false
            ));
        }

        return choices.stream()
            .distinct()
            .filter(choice -> choice != null || isSub())
            .toList();
    }
}
