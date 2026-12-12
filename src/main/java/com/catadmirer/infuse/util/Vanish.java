package com.catadmirer.infuse.util;

import com.catadmirer.infuse.Infuse;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.server.level.ServerPlayer;

/**
 * Hides players from other clients by removing them from the tab list, which is what Bukkit's
 * {@code Player#hidePlayer} did for the original plugin. Restoring re-sends the initialising
 * entry so the client recreates the player and their skin.
 */
public final class Vanish {
    private Vanish() {
    }

    /** Makes {@code target} invisible to {@code viewer}. */
    public static void hide(ServerPlayer viewer, ServerPlayer target) {
        if (viewer == target) return;

        try {
            viewer.connection.send(new ClientboundPlayerInfoRemovePacket(List.of(target.getUUID())));
        } catch (RuntimeException e) {
            Infuse.LOGGER.warn("Could not hide {} from {}: {}", target.getName().getString(),
                viewer.getName().getString(), e.getMessage());
        }
    }

    /** Restores a hidden player for {@code viewer}. */
    public static void show(ServerPlayer viewer, ServerPlayer target) {
        if (viewer == target) return;

        try {
            viewer.connection.send(ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(target)));

            // Re-add the entity so it renders again
            if (viewer.level() == target.level()) {
                viewer.level().getChunkSource().move(target);
            }
        } catch (RuntimeException e) {
            Infuse.LOGGER.warn("Could not show {} to {}: {}", target.getName().getString(),
                viewer.getName().getString(), e.getMessage());
        }
    }

    /** Hides the player from everyone except the players in {@code keepVisible}. */
    public static void hideFromAll(ServerPlayer target, java.util.Set<UUID> keepVisible) {
        for (ServerPlayer viewer : Infuse.getInstance().server().getPlayerList().getPlayers()) {
            if (viewer == target) continue;
            if (keepVisible.contains(viewer.getUUID())) continue;

            hide(viewer, target);
        }
    }

    /** Restores the player for every online player. */
    public static void showToAll(ServerPlayer target) {
        for (ServerPlayer viewer : Infuse.getInstance().server().getPlayerList().getPlayers()) {
            if (viewer == target) continue;

            show(viewer, target);
        }
    }

    /** Makes sure a player that joins later also sees the hidden player. */
    public static void applyTo(ServerPlayer viewer, java.util.Map<UUID, UUID> hidden) {
        hidden.forEach((hiddenUuid, ownerUuid) -> {
            ServerPlayer target = Infuse.getInstance().server().getPlayerList().getPlayer(hiddenUuid);
            if (target != null) hide(viewer, target);
        });
    }
}
