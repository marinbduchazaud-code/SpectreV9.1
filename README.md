# Spectre Client V6

A small client-side utility mod for Minecraft Java (Fabric, 1.21.11) with a module system, an in-game menu and an on-screen list of active modules. Works in singleplayer and multiplayer; set `singleplayerOnly` to true in the config to lock it to singleplayer.

## Modules

Open the ClickGUI with `Right Shift`: category sidebar, searchable module cards, a settings panel (sliders, toggles, mode lists) on the right.
Left click a card to select it, click its switch (or right click the card) to toggle. Mouse wheel scrolls long lists. The HUD Editor button is in the sidebar.

**Render**

| Module | What it does |
| --- | --- |
| Block ESP | Highlights chosen blocks through walls, bedrock to build limit |
| Entity ESP | Boxes around players, hostile mobs, animals, dropped items |
| Tracers | Lines from your crosshair to players and hostile mobs |
| Freecam | Detached camera while your body stays put |
| Fullbright | Client-side night vision |
| Zoom | Narrow FOV, restored when switched off |
| Waypoints | Tall markers on waypoints saved with `/wp add <name>` |

**Movement**

| Module | What it does |
| --- | --- |
| Fly | Creative-style flight |
| Jesus | Walk on water and lava (Shift to sink) |
| Step | Walk up full blocks |
| Speed | Move faster |
| Spider | Climb walls |
| AutoSprint | Sprint automatically |
| AutoWalk | Holds forward for you |
| AirJump | Jump again in mid-air |
| HighJump | Much higher jumps |
| AutoJump | Bunny-hop while moving |
| Sneak | Holds sneak for you |

**Player**

| Module | What it does |
| --- | --- |
| AutoClicker | Repeats left click while held, CPS configurable |
| FastPlace | Places a block every tick while holding right click |
| AutoRespawn | Respawns instantly |
| AntiAFK | Jumps, swings and turns now and then |
| Twerk | Spams sneak, others see it |
| Spin | Spins your character, others see it |
| AutoTool | Picks the fastest hotbar tool for the block you mine |
| AutoEat | Eats hotbar food when hunger is low |
| Derp | Head looks in random directions, others see it |
| SwingSpam | Arm swings non-stop, others see it |
| Jitter | Character shakes left and right, others see it |
| Dance | Sneak, hop and turn loop, others see it |

**Combat** (off by default, for servers where cheats are allowed; friends are never targeted)

| Module | What it does |
| --- | --- |
| KillAura | Looks at and hits the nearest player/hostile mob in range at full cooldown |
| AimAssist | Smoothly pulls your aim toward targets while you hold attack |
| TriggerBot | Hits what your crosshair is on at full cooldown |

Commands: `/spectre friend add|remove|list <name>`, `/spectre range <1-6>`, `/spectre aimspeed <0.5-60>`.

**HUD** (on by default, toggle in the menu, drag with the HUD editor)

| Element | What it shows |
| --- | --- |
| Watermark | Title in the top-left corner |
| Coordinates | XYZ, Nether/Overworld equivalent, facing |
| Info | FPS, ping, speed in blocks per second |
| Armor | Armor pieces with durability |
| Last Death | Where you last died, with distance |
| Module List | Active modules, top right, rainbow colors |

## Controls

| Key | Action |
| --- | --- |
| `Right Shift` | Open the module menu (HUD tab: **Edit HUD layout**) |
| `C` | Toggle Zoom (rebindable) |
| `B` | Toggle Block ESP |
| `V` | Toggle Freecam |

Every module also has its own key, unbound by default: *Options → Controls → Spectre*. Zoom starts on `C`.

## Commands

```
/spectre list                  show every module and its state
/spectre toggle <module>       toggle a module (tab-completes)
/spectre flyspeed <0.01-1>
/spectre speed <0.05-3>
/spectre cps <1-20>
/spectre jumpboost <0.42-3>
/wp add|remove|list <name>    save and manage waypoints
/esp [add|remove|list|clear|radius] ...
/freecam [speed <v>]
```

## Config

`config/spectre.json`

| Option | Default | Description |
| --- | --- | --- |
| `radius` | 24 | Block ESP horizontal radius (4-128) |
| `fillAlpha` | 0.25 | Opacity of the colored fill |
| `outlines` | true | Solid edges around highlighted boxes |
| `freecamSpeed` | 0.8 | Blocks per tick |
| `freecamBlockInteractions` | true | Block hit/use/break while in freecam |
| `flySpeed` | 0.05 | Fly module speed |
| `speed` | 0.35 | Speed module (blocks per tick) |
| `stepHeight` | 1.0 | Step module height |
| `cps` | 8 | AutoClicker clicks per second |
| `spinSpeed` | 25 | Spin module degrees per tick |
| `jumpBoost` | 0.8 | HighJump strength |
| `hudOff` | [] | HUD elements you switched off (managed automatically) |
| `hudPos` | {} | Saved HUD panel positions (managed by the HUD editor) |
| `showHud` | true | Master switch for the whole HUD |
| `singleplayerOnly` | false | Set to true to make the mod refuse to run on multiplayer servers |
| `blocks` | ores, spawner, chest | Block IDs to highlight |

## Building

Requires JDK 21. Uses Mojang mappings.

```bash
gradle wrapper --gradle-version 9.2.1   # once, to generate ./gradlew
./gradlew build
```

The jar ends up in `build/libs/`. Or push to GitHub and download `spectre-jar` from the Actions tab.

## Notes

Using ESP, fly and similar mods on public servers is against most server rules and can get you banned. Use it in your own worlds or with friends who agreed.

## License

MIT

## V6 additions

- Settings system (toggles, sliders, mode lists) shown in the ClickGUI and saved in `config/spectre.json`
- Combat: AutoWeapon, AntiBot (AutoClicker moved here)
- Movement: Glide, LongJump, Parkour
- Player: AutoTotem
- World: Waypoints, ChunkBorders
- HUD (off by default, enable in the HUD tab): Keystrokes, CPS, Clock, MemoryUsage, SessionInfo, DirectionHUD, WorldInfo, PotionHUD, TargetHUD


## V3 changes

- New menu (Right Shift): sidebar with categories, search, module cards with keybind and gear, settings panel with sliders, dropdowns, toggles, color picker, block list editor, **Keybind** row and **Réinitialiser** button. "Paramètres" page and a "Configs" page (save / load profiles).
- **Tracers** redone: lines keep a constant thickness in screen pixels (default 1 px) at any distance. Options: targets (players / mobs / animals / items), color mode (by type / distance / custom / rainbow), thickness, opacity, range, origin (crosshair / bottom of screen), target point (body / feet / eyes), friend color.
- **Block ESP**: per-block colors, block list editor, optional tracers to the nearest highlighted blocks. **Entity ESP**: per-type toggles and colors.
- Combat: **AutoMace** (smash on fall, optional wind charge launch), **Crystal Macro** (hold right click: place + break crystals), **Anchor Macro** (place, charge, detonate). AimAssist now has FOV, smoothness, mode, "prefer players", "through walls".
- **Bot** (Misc): mine a zone layer by layer, mine ores from your list, or build (fill / walls / floor / hollow box). Select the zone with `/bot pos1`, `/bot pos2` (or the buttons), start with the module toggle or `/bot start`. `/bot ore add|remove|list <block>`. Simple straight-line movement, no real pathfinding.
- HUD editor rewritten (panels are drawn by the editor itself, snap to edges/center). Watermark is dark with a black phantom logo; HUD panels are plain dark. Accent color / rainbow in "Paramètres".
- Multiplayer fixes: hotbar changes are now sent to the server immediately (AutoTool, AutoWeapon, AutoEat and the new modules used to hit with the old item online); Fly has an anti-kick option; Fullbright only removes its own effect.
- Per-module keybinds are stored in the config (`bind.<Module>`); Zoom starts on C. The old per-module entries in Options > Controls are gone.

## Freecam (V3.1)

- Break, place and hit **from the camera**: the crosshair of the free camera is what you act on (left click = hit / break, right click = use / place). The targeted block is outlined, and your real body is drawn as a blue box.
- Settings: speed, sprint multiplier, inertia (glide), interaction range, auto best tool, show my player, and a switch to turn camera interactions off.
- The server checks the distance between your real body and the block: on a vanilla server anything farther than ~4.5-6 blocks from your player is refused.

## V3.2

- Watermark shows "by Moxa766"; the main menu has a new dark overlay (banner, module card, active HUD list).
- **Schematic** module (Misc): put `.litematic` / `.schem` files in `.minecraft/schematics`, load one from the module settings (or `/schem load <file>`), set the origin (`/schem origin`) and enable the module. It walks, places the blocks bottom-up and takes missing blocks from your inventory. Orientation of stairs/logs etc. is not reproduced.

## V3.3

- **Base Finder** (Render): scores loaded chunks by player-made blocks (storage, utility, redstone, colored building blocks), merges neighbouring chunks into one base, can ignore villages, and shows a red box, a vertical beam, optional tracers, a list on the left of the screen and a chat alert.
- Main menu: only the watermark (and clock / memory if enabled) are drawn, no module list.
- Bot has a 4th mode "Schematic (litematica)" linked to the Schematic module (same files, origin and builder).

- **Freelook** (Render, default key Left Alt): look around without turning your player. Hold or toggle mode.

- **Donut** (Misc): repeats a command on a timer (default `/sell all`, change it with `/donut cmd <text>`) and warns when another player comes close.

## V3.4 - combat

- Shared aiming: aims at the closest point of the hitbox (or head / center), predicts the target's movement (ticks), optional smoothing; targets by distance (to the hitbox), lowest health or crosshair angle; players only or players + mobs.
- **AutoMace** aims much better (prediction while you fall, closest hitbox point, reach checked against the hitbox). **KillAura**, **TriggerBot**, **AutoClicker** (CPS variation, right click option), **AutoTotem** (health threshold) have more settings.
- New **Velocity** module: scales down the knockback you take.

## V3.5

- Combat: **AutoPot**, **WTap**, **BowAimbot**, **AutoShield**.
- Player: **ChestStealer** (empty / fill an open chest), **AutoFish**.
- Misc: **Macro** (`/macro set a; b; c`, `/macro run`, bind a key), per-server profiles (`/serverprofile save`, loaded automatically on join), schematic preview (bounding box + ghost blocks).
- HUD: **Reach** element (distance to the entity you aim at).
- Block ESP presets: storage (chests, barrels, shulkers, ender chests), ores, clear all.
