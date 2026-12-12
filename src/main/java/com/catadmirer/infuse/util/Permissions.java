package com.catadmirer.infuse.util;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;

/**
 * Permission checks with a LuckPerms-backed provider when available, otherwise plain operator
 * status - matching the {@code default: op} semantics of the original plugin.yml.
 */
public final class Permissions {
    /** LuckPerms ships the v0 permissions API as a nested jar, so it is only linked when present. */
    private static final boolean PERMISSIONS_API = FabricLoader.getInstance().isModLoaded("fabric-permissions-api-v0");

    private Permissions() {
    }

    public static boolean check(ServerPlayer player, String node) {
        return check(player, node, false);
    }

    public static boolean check(ServerPlayer player, String node, boolean defaultValue) {
        if (defaultValue) return true;

        if (PERMISSIONS_API) {
            try {
                if (LuckPermsBridge.check(player, node, false)) {
                    return true;
                }
            } catch (RuntimeException | LinkageError e) {
                com.catadmirer.infuse.Infuse.LOGGER.warn("Permission provider failed for {}: {}", node, e.getMessage());
            }
        }

        // Operators keep full access even when a permission provider is installed
        return operatorFallback(player, defaultValue);
    }

    public static boolean check(CommandSourceStack source, String node, boolean defaultValue) {
        ServerPlayer player = source.getPlayer();

        if (player != null) {
            return check(player, node, defaultValue);
        }

        // Console and command blocks always pass
        return true;
    }

    private static boolean operatorFallback(ServerPlayer player, boolean defaultValue) {
        if (defaultValue) return true;

        var server = player.level().getServer();
        if (server == null) return false;

        return server.getPlayerList().isOp(player.nameAndId());
    }
}
