package com.catadmirer.infuse.util;

import net.minecraft.server.level.ServerPlayer;

/** Isolated so the class is only loaded when the permissions API is on the classpath. */
final class LuckPermsBridge {
    private LuckPermsBridge() {
    }

    static boolean check(ServerPlayer player, String node, boolean defaultValue) {
        return me.lucko.fabric.api.permissions.v0.Permissions.check(player, node, defaultValue);
    }
}
