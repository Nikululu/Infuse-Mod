package com.catadmirer.infuse.managers;

import com.catadmirer.infuse.Infuse;
import com.catadmirer.infuse.effects.InfuseEffect;
import com.catadmirer.infuse.text.Message;
import com.catadmirer.infuse.text.MiniMessage;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;

/**
 * Runs the brew ritual: a broadcast, a boss bar, an optional beacon and the finished effect at the
 * brewing stand once the timer runs out.
 */
public class RitualManager {
    private final Infuse plugin;

    private boolean active;
    private ServerBossEvent bossBar;
    private BlockPos beaconPos;
    private InfuseEffect effect;
    private BlockPos location;
    private ServerLevel level;
    private long remainingSeconds;

    public RitualManager(Infuse plugin) {
        this.plugin = plugin;
    }

    public boolean isActive() {
        return active;
    }

    public InfuseEffect getEffect() {
        return effect;
    }

    public BlockPos getLocation() {
        return location;
    }

    public ServerBossEvent getBossBar() {
        return bossBar;
    }

    public void startRitual(ServerPlayer player, InfuseEffect effect, BlockPos location, ServerLevel level) {
        if (active) {
            player.sendSystemMessage(new Message(Message.MessageType.ERROR_RITUAL_ACTIVE).toComponent());
            return;
        }

        if (plugin.regions().isRitualBlocked(player, effect)) {
            player.sendSystemMessage(Message.toComponent("<red>Rituals are not allowed here."));
            return;
        }

        this.active = true;
        this.effect = effect;
        this.location = location;
        this.level = level;
        this.remainingSeconds = effect.getPlainKey().equals("ender")
            ? plugin.config().ritualDurationEnder()
            : plugin.config().ritualDuration();

        Component name = effect.getName().toComponent();
        this.bossBar = new ServerBossEvent(java.util.UUID.nameUUIDFromBytes(("infuse-ritual-" + effect.key()).getBytes()), name.copy().withStyle(s -> s.withBold(true)),
            effect.getRitualColor(), BossEvent.BossBarOverlay.PROGRESS);

        for (ServerPlayer online : plugin.server().getPlayerList().getPlayers()) {
            bossBar.addPlayer(online);
        }

        if (plugin.config().ritualBeacon()) {
            spawnBeacon(level, location);
        }

        Message broadcast = new Message(Message.MessageType.EFFECT_BROADCAST);
        broadcast.applyPlaceholder("player", player.getName().getString());
        broadcast.applyPlaceholder("item", name);
        broadcast.applyPlaceholder("x", location.getX());
        broadcast.applyPlaceholder("y", location.getY());
        broadcast.applyPlaceholder("z", location.getZ());
        broadcast.applyPlaceholder("dimension", dimensionName(level));

        plugin.server().getPlayerList().broadcastSystemMessage(broadcast.toComponent(), false);

        if (plugin.config().enableDiscordBroadcasts()) {
            String url = plugin.config().discordWebhookUrl();
            if (!url.isBlank()) {
                Webhooks.send(url, "%s started a ritual for %s at %d, %d, %d".formatted(
                    player.getName().getString(), MiniMessage.stripTags(effect.getName().toString()),
                    location.getX(), location.getY(), location.getZ()));
            }
        }
    }

    private void spawnBeacon(ServerLevel level, BlockPos location) {
        // A particle column replaces the ender crystal beacon so no entity or block is created
        beaconPos = location.immutable();
        level.playSound(null, location.getX(), location.getY(), location.getZ(),
            net.minecraft.sounds.SoundEvents.BEACON_ACTIVATE, net.minecraft.sounds.SoundSource.PLAYERS, 1F, 1F);
    }

    private void tickBeacon() {
        if (beaconPos == null || !(level instanceof ServerLevel serverLevel)) return;

        for (int y = 0; y < 24; y++) {
            serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD,
                beaconPos.getX() + 0.5, beaconPos.getY() + 1 + y * 0.5, beaconPos.getZ() + 0.5,
                1, 0, 0, 0, 0);
        }
    }

    /** Advances the ritual timer; called once per second. */
    public void tick() {
        if (!active) return;

        remainingSeconds--;
        tickBeacon();

        if (bossBar != null) {
            float progress = Math.clamp(remainingSeconds / (float) Math.max(1, plugin.config().ritualDuration()), 0, 1);
            bossBar.setProgress(progress);
        }

        if (remainingSeconds > 0) return;

        finish();
    }

    private void finish() {
        Component itemName = effect == null ? Component.empty() : effect.getName().toComponent();

        Message finished = new Message(Message.MessageType.EFFECT_FINISHED);
        finished.applyPlaceholder("item", itemName);
        plugin.server().getPlayerList().broadcastSystemMessage(finished.toComponent(), false);

        beaconPos = null;

        if (bossBar != null) {
            bossBar.removeAllPlayers();
            bossBar = null;
        }

        active = false;
        effect = null;
        location = null;
        level = null;
    }

    public void stopRitual() {
        if (!active) return;

        Component itemName = effect == null ? Component.empty() : effect.getName().toComponent();
        Message interrupted = new Message(Message.MessageType.RITUAL_INTERRUPTED);
        interrupted.applyPlaceholder("effect_name", itemName);
        plugin.server().getPlayerList().broadcastSystemMessage(interrupted.toComponent(), false);

        beaconPos = null;

        if (bossBar != null) {
            bossBar.removeAllPlayers();
            bossBar = null;
        }

        active = false;
        effect = null;
        location = null;
    }

    public void onPlayerJoin(ServerPlayer player) {
        if (bossBar != null) {
            bossBar.addPlayer(player);
        }
    }

    public void onPlayerLeave(ServerPlayer player) {
        if (bossBar != null) {
            bossBar.removePlayer(player);
        }
    }

    private static String dimensionName(ServerLevel level) {
        var dimension = level.dimension().identifier();

        return switch (dimension.getPath()) {
            case "overworld" -> "<green><b>Overworld";
            case "the_nether" -> "<dark_red><b>Nether";
            case "the_end" -> "<dark_purple><b>End";
            default -> "<gray>" + dimension;
        };
    }

}
