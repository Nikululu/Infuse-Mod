# Configuration

All files live in `config/infuse/`. The keys are the same as in the Paper plugin, so an existing
`config.yml` keeps working. `/infuse reload` re-reads everything except the player data.

## config.yml — general

| Key | Default | Meaning |
|---|---|---|
| `lang` | `en_US` | Locale for all messages (`en_US`, `es`, `ru`, `tr`) |
| `allow_infinite_effects` | `false` | Ignore craft limits |
| `empty_effect_icon` | `true` | Use a filler glyph for empty slots in the action bar |
| `use_custom_font` | `false` | Request the `infuse:effects` font (requires the resource pack) |
| `player_head_drops` | `true` | Drop player heads on death |
| `brewing_gui` | `true` | Right-clicking a brewing stand opens the crafting GUI |
| `brewing_gui_shift_opens_vanilla` | `true` | Shift + right-click opens the normal vanilla brewing stand |
| `drop_on_natural_death` | `true` | Drop effects when a player dies naturally |
| `crafting.delay_seconds` | `300` | Brewing time before a crafted potion is handed out (`0` = instant) |
| `trigger.action` | `swap_offhand` | Which vanilla keybind fires abilities: `swap_offhand` (default F), `drop_item` (default Q) or `both`. Each player can rebind the physical key in **Options → Controls → Key Binds** |
| `effect_drops` | `random` | `random`, `prefer_1`, `prefer_2`, `only_1`, `only_2`, `none` |
| `hit_counter_decay_seconds` | `15` | Decay of the ten-hit counter |
| `join_effects_enabled` | `false` | Give a random effect on join |
| `join_effects` | `[]` | Effect keys used for join effects |
| `craft_limits.<effect>` | `[1, 3]` | `[augmented, regular]` craft limit |

## config.yml — rituals

| Key | Default | Meaning |
|---|---|---|
| `rituals.duration` | `600` | Ritual length in seconds |
| `rituals.ender_duration` | `3600` | Ritual length for the Ender effect |
| `rituals.broadcast_regular` | `true` | Broadcast regular crafts |
| `rituals.beacon` | `true` | Particle beacon column at the ritual location |
| `rituals.immortal_brewing_stands` | `true` | Reserved for the brewing stand behaviour |
| `rituals.send_webhooks` | `false` | Send Discord webhooks |
| `rituals.webhook_url` | `""` | Discord webhook URL |

## config.yml — regions

| Key | Default | Meaning |
|---|---|---|
| `regions.disabled_dimensions` | `[]` | Dimensions where effects and rituals are blocked |
| `regions.blocked_zones` | `[]` | List of `{dimension, x1, y1, z1, x2, y2, z2, no_ritual, no_effect}` |

## config.yml — per effect

Each effect has a block with `cooldown.<default|augmented>`, `duration.<default|augmented>` and
`blacklisted_worlds`. Effect specific keys follow the original plugin:

- `emerald`: `passive.*`, `spark.*`
- `ender`: `passive.radius`, `spark.max_distance`
- `feather`: `land.radius`, `land.damage`
- `fire`: `passive.lava_walk_speed`, `spark.radius`, `spark.explosion_radius`
- `frost`: `passive.snow_changing_radius`, `passive.powdered_snow_walk_speed`,
  `passive.snow_walk_speed`, `passive.ice_walk_speed`, `spark.radius`
- `haste`: `passive.fortune_level`, `passive.efficiency_level`, `passive.unbreaking_level`
- `invis`: `hide_kills`, `hide_deaths`
- `ocean`: `passive.drown_strength`, `passive.drown_damage`, `spark.*`
- `regen`: `spark.heal_trusted_radius`
- `speed`: `spark.dash_multiplier`, `spark.player_velocity_multiplier`
- `thunder`: `spark.base_radius`, `spark.per_player_boost_radius`, `spark.strikes_per_player`,
  `thunder_damage`, `passive.chain_lightning_radius`
- `apophis`, `thief`: `enabled` plus their own blocks

## recipes.yml

```yaml
emerald:
  shape:
    - "ABA"
    - "BCB"
    - "ABA"
  ingredients:
    A: minecraft:emerald
    B: minecraft:gold_ingot
    C: minecraft:nether_star
```

- `shape` must be exactly 3 lines of 3 characters. A space means "empty slot".
- `ingredients` maps each shape character to a **vanilla item id** (`minecraft:...`).
- Unknown items or labels without an ingredient disable only that one recipe and log a warning.

## lang/*.yml

Same structure as the original: one key per message, MiniMessage formatting, `%placeholder%`
substitutions. Supported tags: named colours, `#RRGGBB`, `<b>`, `<i>`, `<u>`, `<st>`, `<obf>`,
`<reset>` and their closing variants.
