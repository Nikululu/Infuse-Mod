package com.catadmirer.infuse.mixin;

import com.catadmirer.infuse.Infuse;
import com.catadmirer.infuse.effects.Emerald;
import com.catadmirer.infuse.listeners.GameEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Replaces the original plugin's {@code PlayerPickupExperienceEvent} and
 * {@code PlayerExpChangeEvent} handlers used by the Emerald effect: the multiplier applies to every
 * experience gain and the ten-hit lock stops the gain completely.
 */
@Mixin(Player.class)
public abstract class ExperienceMixin {
    @ModifyVariable(method = "giveExperiencePoints", at = @At("HEAD"), argsOnly = true)
    private int infuse$modifyExperience(int amount) {
        if (amount <= 0) return amount;
        if (!((Object) this instanceof ServerPlayer player)) return amount;

        Infuse plugin;
        try {
            plugin = Infuse.getInstance();
        } catch (IllegalStateException e) {
            return amount;
        }

        if (plugin.server() == null) return amount;
        if (Emerald.isGranting()) return amount;

        try {
            return GameEvents.experienceGain(plugin, player, amount);
        } catch (RuntimeException e) {
            Infuse.LOGGER.error("Experience hook failed", e);
            return amount;
        }
    }
}
