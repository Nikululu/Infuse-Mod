package com.catadmirer.infuse.regions;

import com.catadmirer.infuse.effects.InfuseEffect;
import net.minecraft.server.level.ServerPlayer;

/**
 * Replaces the WorldGuard hook of the original plugin. Implementations decide whether effects and
 * rituals are allowed at a player's location.
 */
public interface RegionBlocker {
    void init();

    boolean isEffectBlocked(ServerPlayer player, InfuseEffect effect);

    boolean isRitualBlocked(ServerPlayer player, InfuseEffect effect);
}
