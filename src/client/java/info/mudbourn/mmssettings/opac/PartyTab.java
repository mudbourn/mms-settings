package info.mudbourn.mmssettings.opac;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

import info.mudbourn.mmsrendercommon.client.panel.Dropdown;
import info.mudbourn.mmsrendercommon.client.panel.HeaderRow;
import info.mudbourn.mmsrendercommon.client.panel.LiveButton;
import info.mudbourn.mmsrendercommon.client.panel.RowList;
import info.mudbourn.mmsrendercommon.client.panel.SettingRow;
import info.mudbourn.mmsrendercommon.client.panel.ValueBox;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import xaero.pac.client.claims.player.IClientPlayerClaimInfo;
import xaero.pac.client.parties.party.api.IClientPartyAPI;
import xaero.pac.client.parties.party.api.IClientPartyAllyInfoAPI;
import xaero.pac.common.parties.party.ally.api.IPartyAllyAPI;
import xaero.pac.common.parties.party.api.IPartyPlayerInfoAPI;
import xaero.pac.common.parties.party.member.PartyMemberRank;
import xaero.pac.common.parties.party.member.api.IPartyMemberAPI;
import xaero.pac.common.server.player.config.PlayerConfigStringOptionSpec;
import xaero.pac.common.server.player.config.api.v2.PlayerConfigOptions;

final class PartyTab implements OpacTab {
    private static final int BUTTON_WIDTH = 60;
    private static final int SMALL_WIDTH = 40;
    private static final int RANK_WIDTH = 80;
    private static final int PICKER_WIDTH = 120;
    private static final String OWNER = "OWNER";

    private final OpacScreen screen;

    PartyTab(OpacScreen screen) {
        this.screen = screen;
    }

    static List<String> onlinePlayers() {
        Minecraft minecraft = Minecraft.getInstance();
        UUID self = minecraft.player.getUUID();

        return minecraft.getConnection()
            .getOnlinePlayers()
            .stream()
            .filter(player -> !player.getProfile().id().equals(self))
            .map(player -> player.getProfile().name())
            .sorted(String.CASE_INSENSITIVE_ORDER)
            .toList();
    }

    @Override
    public Component label() {
        return Component.translatable("mms_settings.opac.tab.party");
    }

    @Override
    public Component problem() {
        return Opac.partyProblem();
    }

    @Override
    public Object state() {
        IClientPartyAPI party = party();

        if (party == null) {
            return List.of();
        }

        return Arrays.asList(
            party.getId(),
            Opac.party().getPartyName(),
            party.getOwner().getUUID(),
            members(party).stream()
                .map(member -> member.getUUID() + member.getUsername() + member.getRank() + claimCounts(member.getUUID()).getString())
                .toList(),
            invites(party).stream().map(IPartyPlayerInfoAPI::getUUID).toList(),
            allies(party),
            allies(party).stream().map(this::allyName).toList(),
            Opac.party().getMemberLimit(),
            Opac.party().getInviteLimit(),
            Opac.party().getAllyLimit()
        );
    }

    @Override
    public List<RowList.Row> rows(String query) {
        IClientPartyAPI party = party();

        return party == null ? withoutParty() : withParty(party);
    }

    private List<RowList.Row> withoutParty() {
        return List.of(
            new SettingRow(
                Component.translatable("mms_settings.opac.party.none"),
                Component.translatable("mms_settings.opac.party.create.detail"),
                null,
                commandButton(
                    BUTTON_WIDTH,
                    "create",
                    "oparties create"
                )
            ),
            new SettingRow(
                Component.translatable("mms_settings.opac.party.invited"),
                Component.translatable("mms_settings.opac.party.invited.detail"),
                null,
                commandButton(
                    BUTTON_WIDTH,
                    "join",
                    "oparties join"
                )
            )
        );
    }

    private List<RowList.Row> withParty(IClientPartyAPI party) {
        List<RowList.Row> rows = new ArrayList<>();
        PartyMemberRank rank = rank(party);
        boolean owner = isOwner(
            party,
            self()
        );
        boolean staff = owner || rank.ordinal() >= PartyMemberRank.MODERATOR.ordinal();

        rows.add(nameRow(
            party,
            owner
        ));
        rows.add(membershipRow(owner));
        rows.add(new HeaderRow(Component.translatable(
            "mms_settings.opac.party.members",
            Opac.count(
                Opac.party().getUIMemberCount(),
                Opac.party().getMemberLimit()
            )
        )));
        members(party).forEach(member -> rows.add(memberRow(
            party,
            member,
            rank,
            owner
        )));
        rows.add(new HeaderRow(Component.translatable(
            "mms_settings.opac.party.invites",
            Opac.count(
                Opac.party().getUIInviteCount(),
                Opac.party().getInviteLimit()
            )
        )));

        if (staff) {
            rows.add(pickerRow(
                "invite",
                "oparties member invite ",
                this::invitable
            ));
        }

        invites(party).forEach(player -> rows.add(new SettingRow(
            Component.literal(player.getUsername()),
            null,
            null,
            staff ? new AbstractWidget[] {commandButton(
                BUTTON_WIDTH,
                "revoke",
                "oparties member kick " + player.getUsername()
            )} : new AbstractWidget[0]
        )));
        rows.add(new HeaderRow(Component.translatable(
            "mms_settings.opac.party.allies",
            Opac.count(
                Opac.party().getUIAllyCount(),
                Opac.party().getAllyLimit()
            )
        )));

        if (staff) {
            rows.add(pickerRow(
                "ally",
                "oparties ally add ",
                this::outsiders
            ));
        }

        allies(party).forEach(ally -> rows.add(allyRow(
            ally,
            staff
        )));

        return rows;
    }

    private SettingRow nameRow(IClientPartyAPI party, boolean owner) {
        String name = partyName(party);

        if (!owner) {
            return new SettingRow(
                Component.literal(name),
                Component.translatable(
                    "mms_settings.opac.party.owner",
                    party.getOwner().getUsername()
                ),
                null,
                aboutButton()
            );
        }

        ValueBox box = new ValueBox(
            PICKER_WIDTH,
            Component.translatable("mms_settings.opac.party.name"),
            ((PlayerConfigStringOptionSpec) PlayerConfigOptions.PARTY_NAME).getMaxLength(),
            () -> Opac.myConfig().getOption(PlayerConfigOptions.PARTY_NAME).getValue(),
            text -> Opac.myConfig()
                .getOption(PlayerConfigOptions.PARTY_NAME)
                .getStringValidator()
                .test(
                    Opac.myConfig(),
                    text
                ),
            () -> Opac.myConfig().getPermissions().canEdit(),
            text -> Opac.write(
                Opac.myConfig(),
                PlayerConfigOptions.PARTY_NAME,
                text
            )
        );
        box.setHint(Component.literal(name));

        return new SettingRow(
            Component.translatable("mms_settings.opac.party.name"),
            null,
            null,
            box,
            new LiveButton(
                SMALL_WIDTH,
                () -> Component.translatable("mms_settings.opac.set"),
                box::submit
            )
                .enabledWhen(box::canSubmit)
        );
    }

    private SettingRow membershipRow(boolean owner) {
        String action = owner ? "disband" : "leave";
        LiveButton exit = new LiveButton(
            BUTTON_WIDTH,
            () -> Component.translatable("mms_settings.opac.party." + action),
            () -> screen.confirm(
                Component.translatable("mms_settings.opac.party." + action + ".confirm"),
                Component.translatable("mms_settings.opac.party.exit.detail"),
                () -> Opac.command(owner ? "oparties destroy confirm" : "oparties leave")
            )
        );
        Component label = Component.translatable("mms_settings.opac.party.membership");

        return owner
            ? new SettingRow(
                label,
                null,
                null,
                aboutButton(),
                exit
            )
            : new SettingRow(
                label,
                null,
                null,
                exit
            );
    }

    private SettingRow memberRow(IClientPartyAPI party, IPartyMemberAPI member, PartyMemberRank rank, boolean owner) {
        boolean self = member.getUUID().equals(self());
        boolean leads = isOwner(
            party,
            member.getUUID()
        );
        List<AbstractWidget> controls = new ArrayList<>();

        if (WorldMap.available()) {
            controls.add(ClaimsTab.mapButton(
                screen,
                member.getUUID()
            ));
        }

        if (!self && !leads && (owner || member.getRank().ordinal() < rank.ordinal())) {
            controls.add(new Dropdown<>(
                screen,
                RANK_WIDTH,
                () -> ranks(rank, owner),
                () -> member.getRank().name(),
                PartyTab::rankLabel,
                choice -> setRank(member, choice)
            ));
        }

        if (!self && !leads && (owner || rank.ordinal() >= PartyMemberRank.MODERATOR.ordinal() && member.getRank().ordinal() <= rank.ordinal())) {
            controls.add(new LiveButton(
                SMALL_WIDTH,
                () -> Component.translatable("mms_settings.opac.party.kick"),
                () -> screen.confirm(
                    Component.translatable(
                        "mms_settings.opac.party.kick.confirm",
                        member.getUsername()
                    ),
                    Component.translatable("mms_settings.opac.party.kick.detail"),
                    () -> Opac.command("oparties member kick " + member.getUsername())
                )
            ));
        }

        Component name = Component.literal(member.getUsername()).withStyle(member.getRank().getColor());
        Component role = leads ? Component.translatable("mms_settings.opac.rank.owner") : rankLabel(member.getRank().name());

        return new SettingRow(
            name,
            Component.translatable(
                "mms_settings.opac.party.member",
                role,
                claimCounts(member.getUUID())
            ),
            null,
            controls.toArray(AbstractWidget[]::new)
        );
    }

    private SettingRow allyRow(IPartyAllyAPI ally, boolean staff) {
        IClientPartyAllyInfoAPI info = Opac.party().getAllyInfoStorage().get(ally.getPartyId());
        String owner = info == null ? "" : info.getAllyDefaultName();
        String name = allyName(ally);

        return new SettingRow(
            Component.literal(name),
            name.equals(owner) || info == null ? null : Component.literal(owner),
            null,
            staff && info != null
                ? new AbstractWidget[] {commandButton(
                    BUTTON_WIDTH,
                    "remove",
                    "oparties ally remove " + ownerName(owner)
                )}
                : new AbstractWidget[0]
        );
    }

    private SettingRow pickerRow(String key, String command, Supplier<List<String>> players) {
        return new SettingRow(
            Component.translatable("mms_settings.opac.party." + key),
            null,
            null,
            new Dropdown<>(
                screen,
                PICKER_WIDTH,
                players,
                () -> null,
                name -> name == null ? Component.translatable("mms_settings.opac.party.pick") : Component.literal(name),
                name -> Opac.command(command + name)
            )
                .enabledWhen(() -> !players.get().isEmpty())
        );
    }

    private void setRank(IPartyMemberAPI member, String choice) {
        if (!choice.equals(OWNER)) {
            Opac.command("oparties member rank " + choice + " " + member.getUsername());

            return;
        }

        screen.confirm(
            Component.translatable(
                "mms_settings.opac.party.transfer.confirm",
                member.getUsername()
            ),
            Component.translatable("mms_settings.opac.party.transfer.detail"),
            () -> Opac.command("oparties transfer " + member.getUsername() + " confirm")
        );
    }

    private static List<String> ranks(PartyMemberRank own, boolean owner) {
        List<String> ranks = new ArrayList<>(Arrays.stream(PartyMemberRank.values())
            .filter(rank -> owner || rank.ordinal() < own.ordinal())
            .map(PartyMemberRank::name)
            .toList());

        if (owner) {
            ranks.add(OWNER);
        }

        return ranks;
    }

    private static Component rankLabel(String rank) {
        return Component.translatable(rank.equals(OWNER) ? "mms_settings.opac.party.make_owner" : "mms_settings.opac.rank." + rank.toLowerCase());
    }

    private LiveButton aboutButton() {
        return new LiveButton(
            BUTTON_WIDTH,
            () -> Component.translatable("gui.xaero_pac_ui_about_party"),
            () -> {
                Opac.command("oparties about");
                Minecraft.getInstance().gui.setScreen(null);
            }
        ).hint(() -> Component.translatable("mms_settings.opac.party.about.hint"));
    }

    private static LiveButton commandButton(int width, String key, String command) {
        return new LiveButton(
            width,
            () -> Component.translatable("mms_settings.opac.party." + key),
            () -> Opac.command(command)
        );
    }

    private static Component claimCounts(UUID player) {
        IClientPlayerClaimInfo<?> info = Opac.claims().hasPlayerInfo(player) ? Opac.claims().getPlayerInfo(player) : null;

        return Component.translatable(
            "mms_settings.opac.party.claims",
            info == null ? 0 : info.getClaimCount(),
            info == null ? 0 : info.getForceloadCount()
        );
    }

    private List<String> invitable() {
        IClientPartyAPI party = party();
        List<String> invited = invites(party).stream()
            .map(IPartyPlayerInfoAPI::getUsername)
            .toList();

        return outsiders().stream()
            .filter(name -> !invited.contains(name))
            .toList();
    }

    private List<String> outsiders() {
        List<String> members = members(party()).stream()
            .map(IPartyMemberAPI::getUsername)
            .toList();

        return onlinePlayers().stream()
            .filter(name -> !members.contains(name))
            .toList();
    }

    private String allyName(IPartyAllyAPI ally) {
        IClientPartyAllyInfoAPI info = Opac.party().getAllyInfoStorage().get(ally.getPartyId());

        if (info == null) {
            return "...";
        }

        String name = info.getAllyName();

        return name == null || name.isEmpty() ? info.getAllyDefaultName() : name;
    }

    private static String ownerName(String defaultName) {
        return defaultName.replaceFirst(
            "'s Party$",
            ""
        );
    }

    private static String partyName(IClientPartyAPI party) {
        String name = Opac.party().getPartyName();

        return name == null || name.isEmpty() ? party.getDefaultName() : name;
    }

    private static IClientPartyAPI party() {
        return Opac.party().getParty();
    }

    private static UUID self() {
        return Minecraft.getInstance().player.getUUID();
    }

    private static boolean isOwner(IClientPartyAPI party, UUID player) {
        return party.getOwner().getUUID().equals(player);
    }

    private static PartyMemberRank rank(IClientPartyAPI party) {
        IPartyMemberAPI member = party.getMemberInfo(self());

        return member == null ? PartyMemberRank.MEMBER : member.getRank();
    }

    private static List<IPartyMemberAPI> members(IClientPartyAPI party) {
        return party.getMemberInfoStream()
            .sorted(Comparator.<IPartyMemberAPI, Boolean>comparing(member -> !isOwner(
                party,
                member.getUUID()
            ))
                .thenComparing(
                    IPartyMemberAPI::getRank,
                    Comparator.reverseOrder()
                )
                .thenComparing(
                    IPartyMemberAPI::getUsername,
                    String.CASE_INSENSITIVE_ORDER
                ))
            .toList();
    }

    private static List<IPartyPlayerInfoAPI> invites(IClientPartyAPI party) {
        return party.getInvitedPlayersStream()
            .sorted(Comparator.comparing(
                IPartyPlayerInfoAPI::getUsername,
                String.CASE_INSENSITIVE_ORDER
            ))
            .toList();
    }

    private static List<IPartyAllyAPI> allies(IClientPartyAPI party) {
        return party.getAllyPartiesStream()
            .map(IPartyAllyAPI.class::cast)
            .toList();
    }
}
