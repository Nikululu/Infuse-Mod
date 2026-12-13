package com.catadmirer.infuse.listeners;

import com.catadmirer.infuse.Infuse;
import com.catadmirer.infuse.effects.InfuseEffect;
import com.catadmirer.infuse.text.MiniMessage;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Runs every second: reapplies passives, respawns effect particles and updates the action bar
 * with the equipped effects.
 */
public final class PassiveLoop {
    private static final Set<UUID> leftDisabled = new HashSet<>();
    private static final Set<UUID> rightDisabled = new HashSet<>();
    private static final java.util.Map<UUID, net.minecraft.world.phys.Vec3> lastPositions = new java.util.HashMap<>();

    private PassiveLoop() {
    }

    /**
     * Runs every server tick and forwards real position changes to the effects. The vanilla
     * equivalent of the original plugin's {@code PlayerMoveEvent} is the per-tick movement, so the
     * walking abilities (lava, snow, powder snow, feather landing) react without a client mod.
     */
    public static void tickMovement(Infuse plugin) {
        for (ServerPlayer player : plugin.server().getPlayerList().getPlayers()) {
            net.minecraft.world.phys.Vec3 current = player.position();
            net.minecraft.world.phys.Vec3 previous = lastPositions.put(player.getUUID(), current);

            if (previous == null) continue;
            if (previous.distanceToSqr(current) < 1.0E-6) continue;

            if (plugin.data().getEffect(player.getUUID(), "1") == null
                && plugin.data().getEffect(player.getUUID(), "2") == null) {
                continue;
            }

            try {
                GameEvents.playerMove(plugin, player, previous, current);
            } catch (RuntimeException e) {
                Infuse.LOGGER.error("Movement hook failed for {}", player.getName().getString(), e);
            }
        }
    }

    public static void tick(Infuse plugin) {
        try {
            plugin.craftingQueue().tick();
        } catch (RuntimeException e) {
            Infuse.LOGGER.error("Crafting queue tick failed", e);
        }

        for (ServerPlayer player : plugin.server().getPlayerList().getPlayers()) {
            InfuseEffect left = plugin.data().getEffect(player.getUUID(), "1");
            InfuseEffect right = plugin.data().getEffect(player.getUUID(), "2");

            runSlot(plugin, player, left, "1", leftDisabled);
            runSlot(plugin, player, right, "2", rightDisabled);

            com.catadmirer.infuse.managers.ParticleManager.spawnCursedParticles(player);

            try {
                updateActionBar(plugin, player, left, right);
            } catch (RuntimeException e) {
                Infuse.LOGGER.error("Could not update action bar for {}", player.getName().getString(), e);
            }
        }
    }

    /** Immediately re-renders the action bar for one player after their effects changed. */
    public static void refreshActionBar(ServerPlayer player) {
        Infuse plugin = Infuse.getInstance();

        try {
            updateActionBar(plugin, player,
                plugin.data().getEffect(player.getUUID(), "1"),
                plugin.data().getEffect(player.getUUID(), "2"));
        } catch (RuntimeException e) {
            Infuse.LOGGER.error("Could not refresh the action bar for {}", player.getName().getString(), e);
        }
    }

    private static void runSlot(Infuse plugin, ServerPlayer player, InfuseEffect effect, String slot, Set<UUID> disabled) {
        if (effect == null) {
            disabled.remove(player.getUUID());
            return;
        }

        boolean shouldBlock = plugin.regions().isEffectBlocked(player, effect);
        boolean isBlocked = disabled.contains(player.getUUID());

        if (shouldBlock && !isBlocked) {
            effect.unequip(player, slot);
            disabled.add(player.getUUID());
            isBlocked = true;
        } else if (!shouldBlock && isBlocked) {
            effect.equip(player, slot);
            disabled.remove(player.getUUID());
            isBlocked = false;
        }

        if (isBlocked) return;

        try {
            effect.applyPassives(player, slot);
            com.catadmirer.infuse.managers.ParticleManager.spawnEffectParticles(player, effect);
        } catch (RuntimeException e) {
            Infuse.LOGGER.error("Effect {} failed while ticking passives", effect, e);
        }
    }

    private static void updateActionBar(Infuse plugin, ServerPlayer player, InfuseEffect left, InfuseEffect right) {
        if (plugin.config().useCustomFont()) {
            char placeholder = plugin.config().emptyEffectIcon() ? '\uffff' : ' ';
            char leftIcon = left == null ? placeholder : left.getIcon(player, "1");
            char rightIcon = right == null ? placeholder : right.getIcon(player, "2");
            player.sendSystemMessage(Component.literal(leftIcon + " " + rightIcon), true);
            return;
        }

        String leftText = left == null ? "<dark_gray>--" : "<white>" + left.getName();
        String rightText = right == null ? "<dark_gray>--" : "<white>" + right.getName();

        String heart = com.catadmirer.infuse.effects.Heart.watchedHealthText(player.getUUID());
        String suffix = heart == null ? "" : "<dark_gray> | " + heart;

        Component line = MiniMessage.deserialize("<dark_gray>[" + leftText + "<dark_gray>] <gray>| <dark_gray>["
            + rightText + "<dark_gray>]" + suffix);

        player.sendSystemMessage(line, true);
    }

    public static void clear() {
        leftDisabled.clear();
        rightDisabled.clear();
        lastPositions.clear();
    }
}
