package com.catadmirer.infuse.mixin;

import com.catadmirer.infuse.Infuse;
import com.catadmirer.infuse.listeners.GameEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.CrossbowItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Replaces the original plugin's {@code EntityShootBowEvent} for crossbows. */
@Mixin(CrossbowItem.class)
public abstract class CrossbowShootMixin {
    @Inject(method = "shootProjectile", at = @At("HEAD"))
    private void infuse$shootProjectile(LivingEntity shooter, Projectile projectile, int index,
                                        float velocity, float inaccuracy, float power,
                                        LivingEntity target, CallbackInfo ci) {
        if (!(shooter instanceof ServerPlayer player)) return;
        if (!(projectile instanceof AbstractArrow arrow)) return;

        Infuse plugin;
        try {
            plugin = Infuse.getInstance();
        } catch (IllegalStateException e) {
            return;
        }

        if (plugin.server() == null) return;

        try {
            GameEvents.bowShoot(plugin, player, arrow, velocity);
        } catch (RuntimeException e) {
            Infuse.LOGGER.error("Crossbow hook failed", e);
        }
    }
}
