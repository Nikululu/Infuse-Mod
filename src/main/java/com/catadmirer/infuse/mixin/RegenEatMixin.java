package com.catadmirer.infuse.mixin;

import com.catadmirer.infuse.Infuse;
import com.catadmirer.infuse.effects.InfuseEffect;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Replaces the original plugin's {@code PlayerInteractEvent} that made food edible at any hunger
 * level for Regen users.
 */
@Mixin(Player.class)
public abstract class RegenEatMixin {
    @Inject(method = "canEat", at = @At("HEAD"), cancellable = true)
    private void infuse$canEat(boolean ignoreHunger, CallbackInfoReturnable<Boolean> cir) {
        if (!((Object) this instanceof ServerPlayer player)) return;

        Infuse plugin;
        try {
            plugin = Infuse.getInstance();
        } catch (IllegalStateException e) {
            return;
        }

        if (plugin.server() == null) return;

        InfuseEffect regen = InfuseEffect.getEffect(Identifier.parse("infuse:regen"));
        if (regen == null) return;
        if (!plugin.data().hasEffect(player.getUUID(), regen)) return;
        if (plugin.regions().isEffectBlocked(player, regen)) return;

        cir.setReturnValue(true);
    }
}
