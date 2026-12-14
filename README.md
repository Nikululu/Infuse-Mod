# Infuse — Fabric port

Fabric port of the Paper plugin [Infuse 2.4.5](https://github.com/PluginMart/Infuse) for
**Minecraft 26.4** (Fabric Loader 0.20.1, Java 25).

Craftable ability potions: 15 effects, two equipment slots, cooldowns, crafting GUI, rituals,
trust lists, effect drops and a config that is byte-compatible with the Bukkit original.

This is a **server-side only** mod. Players do not need to install anything.

## Requirements

| Component | Version |
|---|---|
| Minecraft | 26.4 |
| Fabric Loader | 0.20.1 |
| Fabric API | 0.169.3+26.4 |
| Java | 25 |

Optional: LuckPerms (Fabric) for permission nodes. Without it the mod falls back to operator
status, which matches the `default: op` semantics of the original `plugin.yml`.

## Install

1. Drop `infuse-3.0.0+fabric-26.4.jar` into the server `mods/` folder.
2. Start the server once — the mod creates `config/infuse/`.
3. Edit `config/infuse/config.yml`, `recipes.yml` and `lang/*.yml` as needed.
4. `/infuse reload` applies config and recipe changes without a restart.

## Usage

| Action | Result |
|---|---|
| Drink an effect potion | Equips it into slot 1 (sneak while drinking → slot 2) |
| Press the ability key | Fires the ability of slot 1 (sneak → slot 2) |
| Right-click a brewing stand | Opens the Infuse crafting menu |
| Shift + right-click a brewing stand | Opens the normal vanilla brewing stand |
| `/lspark` `/rspark` | Same, usable from a macro or command block |

The ability key is **F** by default. It is the vanilla *Swap Item With Offhand* key, so every player
can pick another key in **Options → Controls → Key Binds** and the ability follows automatically.
Servers that prefer the drop key can set `trigger.action: drop_item` in `config.yml` to use
*Drop Selected Item* (default Q) instead.

## Commands

| Command | Permission | Description |
|---|---|---|
| `/infuse` / `/infuse help` | — | Help |
| `/infuse gui` | — | Opens the effect crafting menu |
| `/infuse reload` | `infuse.commands.infuse.reload` | Reloads config and recipes |
| `/infuse recipes` | `infuse.commands.infuse.recipes` (default true) | Lists all recipes |
| `/infuse reroll [target]` | `infuse.commands.infuse.reroll` | Rerolls a player's effects |
| `/infuse giveEffect <target> <effect>` | `infuse.commands.infuse.giveEffect` | Gives an effect potion |
| `/infuse setEffect <target> <effect> <slot>` | `infuse.commands.infuse.setEffect` | Equips an effect |
| `/infuse clearEffects [target]` | `infuse.commands.infuse.clearEffects` | Removes all effects |
| `/infuse getTrusted [target]` | `infuse.commands.infuse.getTrusted` (default true) | Lists trusted players |
| `/infuse cooldown [target]` | `infuse.commands.infuse.cooldown` | Resets cooldowns |
| `/infuse controls [offhand\|command]` | `infuse.commands.infuse.controls` (default true) | Shows/sets control mode |
| `/lspark` `/rspark` | `infuse.commands.spark` (default true) | Activates slot 1 / 2 |
| `/ldrain` `/rdrain` | `infuse.commands.drain` (default true) | Removes the effect in slot 1 / 2 |
| `/swap` | `infuse.commands.swap` (default true) | Swaps both slots |
| `/trust <player>` / `/untrust <player>` | `infuse.commands.trust` (default true) | Manages the trust list |
| `/recipes` | — | Recipe list |
| `/draw <x1> <y1> <z1> <x2> <y2> <z2> [count]` | `infuse.commands.draw` (default true) | Particle line |

## How it plays

1. Right-click a **brewing stand** to open the Infuse crafting GUI.
2. Put the ingredients of an effect recipe into the 3×3 grid — the result appears in the middle.
3. Take the potion, hold it and use **sneak + right-click** to activate the equipped effect.
4. `/lspark` and `/rspark` do the same from the command line.

Equipped effects are shown in the action bar.

## Differences from the Bukkit plugin

These are deliberate, platform-driven changes:

| Area | Original (Paper) | This port |
|---|---|---|
| Mappings | Yarn/Mojang mappings with remapping | Minecraft 26.x is unobfuscated → `net.fabricmc.fabric-loom` without mappings |
| Crafting | `CraftItemEvent` inside a Paper crafting view bound to a brewing stand | Own 9×6 menu (`InfuseCraftingMenu`) driven by `recipes.yml` |
| Events | Bukkit event listeners per effect | Central dispatcher (`GameEvents`) + one damage mixin |
| Permission checks | `plugin.yml` permissions | LuckPerms via `fabric-permissions-api`, operator fallback |
| Placeholders | PlaceholderAPI | Not included; locale files are rendered directly |
| Regions | WorldGuard | `regions.disabled_dimensions` + `regions.blocked_zones` |
| Teams | BetterTeams | Local trust system only |
| Action bar icons | Custom resource pack font | Text by default; set `use_custom_font: true` if you ship the pack |
| Apophis/Thief disguise | Packet-based skin disguise | Gameplay kept, cosmetic disguise dropped |
| Resource pack | Plugin-sent pack | Use vanilla `resource-pack` settings in `server.properties` |
| Update check | Modrinth API | Removed (no plugin registry for this fork) |

## Building

```bash
./gradlew build            # jar in build/libs
./gradlew runServer        # local dev server with the mod
```

Requires JDK 25. The Gradle wrapper downloads Gradle 9.9.4, which is the minimum for Loom 1.20.2.

## Licence

GPL-3.0-or-later, inherited from the original plugin. Original authors: CatAdmirer, TurboJax,
duff_mans_jnr. Contributors: RealKai295, melut42.
