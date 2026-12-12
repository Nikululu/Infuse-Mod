# Deployment

## What you need

The mod jar is a single file. **No new Minecraft server, Java runtime or launcher is needed** —
it is dropped into the `mods/` folder of the existing Fabric server.

| Requirement | Value |
|---|---|
| Minecraft | 26.4 |
| Fabric Loader | 0.20.1 (already present on the target server) |
| Fabric API | 0.169.3+26.4 (already present) |
| Java | 25 (already present) |
| Optional | LuckPerms (Fabric) |

## Install on an existing server

```bash
# 1. Stop the server cleanly so no data is lost
#    (in the server console / tmux session)
stop

# 2. Copy the jar
cp infuse-3.0.0+fabric-26.4.jar /srv/minecraft/mods/

# 3. Start the server again the way it was started before
```

The mod creates `config/infuse/` on first start:

```
config/infuse/
├── config.yml              # all gameplay settings (same keys as the Bukkit plugin)
├── recipes.yml             # crafting recipes per effect
├── data/playerdata.yml     # equipped effects, trust lists, control modes, cooldowns
└── lang/
    ├── en_US.yml           # generated from the bundled defaults
    ├── es.yml
    ├── ru.yml
    └── tr.yml
```

Edit any of them and run `/infuse reload`.

## Verifying the install

```bash
# in the server console
infuse reload        # -> "Infuse reloaded."
recipes              # -> lists all 15 effects with their ingredients
infuse help          # -> command overview
```

In game (as operator):

```
/infuse giveEffect <player> emerald
/lspark
```

The action bar should show the equipped effect and the activation should play the beacon sound.

## Update / rollback

```bash
# update
cp infuse-3.0.0+fabric-26.4.jar mods/
# restart

# rollback
cp mods_backup/infuse-<old>.jar mods/
```

Keep the old jar in a backup folder and stop the server before swapping files.

## Removing the mod

Delete the jar from `mods/`. `config/infuse/` can stay — it is ignored when the mod is absent.
Note that players keep any effect potions in their inventory; those items become normal potions
without the mod.

## Notes for this specific server

The target server (`/root/minecraft-modded`) runs Minecraft 26.4 with Fabric Loader 0.20.1 and is
started through a tmux session, not systemd. Two things matter when adding the mod:

1. **Memory:** the server starts with `-Xms4G -Xmx8G` on a machine with ~8 GB RAM and no swap.
   Adding the mod is cheap (it allocates nothing at startup beyond config parsing), but the
   existing `-Xmx8G` already exceeds the physical memory. Consider reducing it to `-Xmx5G`.
2. **Restart:** the mod only loads after a restart of the Minecraft process. There is no way to
   hot-load it into a running server.
