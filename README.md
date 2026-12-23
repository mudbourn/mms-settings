# mms-settings

Client-side Fabric mod for Minecraft 26.3. One "Modpack Settings" keybind
(unbound by default) replaces the separate config keybinds of the pack's mods.

## Hub

A settings menu: categories on the left, rows with a control on the right and
search across every category. A row appears only when its mod is loaded. A
screen is taken from the mod's Mod Menu config factory first, then from the
mod's own screen class by reflection.

- Gameplay: spell hotbar toggle, spell binds, PvP loadout, Better Combat,
  speedometer, origin, emotes
- Adventure: economy, quests and contracts, guilds
- Claims and party: the three Open Parties and Claims tabs
- Map: Xaero's Minimap and waypoints
- Game: controls, video, shaders, Distant Horizons, sounds, voice chat

"All mods" opens the list of every Mod Menu config screen, with search. The hub is also the
Mod Menu config screen of this mod.

The spell hotbar toggle belongs to mms-mod-compat-support 2.2.10 or newer and
is reached through `hub/SpellHotbar`.

## Speedometer

`/speedometer` toggles a blocks-per-second readout beside the offhand slot,
on the side away from the main hand. It averages the last half second of
movement, vertical included.

## Open Parties and Claims view

- Claims: the "Claiming as" and "Claim with" drop-downs, claim, forceload and
  anchor buttons for the current chunk, limits, claim name and color.
- Party: create, join, rename, invite, ranks, kick, allies, leave and disband.
  Claim counts and the map button per member follow the idea of the OPAC UI
  addon, which has no 26.3 build. The map button needs Xaero's World Map.
- Settings: drop-downs pick the config and sub-config, OPAC's own categories
  form a flat sidebar and search covers all of them. Options the player cannot
  change are greyed out and the tooltip says why.
- "OPAC menu" opens OPAC's own main menu. Both OPAC menus get an "MMS view"
  button through optional mixins that are skipped when OPAC is absent.
- OPAC internals are used only in the `opac` package. If the view fails to open
  the failure is logged and OPAC's menu opens instead.

Pinned to Open Parties and Claims 0.33.x (`breaks` outside that range).

## Build

    ./gradlew build

The jar is written to `build/libs/mms-settings-<version>.jar`. The OPAC jar for
compiling lives in `libs/` (not committed).

## Phase 2

TODO: Xaero's Minimap and World Map options as grouped screens like the OPAC
view. Their settings are an internal `ModOptions` enum shown by `GuiSettings`,
read and written through `ModSettings`; pin to Minimap 26.6.2 and World Map
1.47.2. Until then the hub opens Xaero's own screens.
