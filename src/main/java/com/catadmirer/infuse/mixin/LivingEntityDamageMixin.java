package com.catadmirer.infuse.mixin;

import com.catadmirer.infuse.Infuse;
import com.catadmirer.infuse.effects.InfuseEffect;
import com.catadmirer.infuse.events.DamageContext;
import com.catadmirer.infuse.listeners.GameEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Routes all incoming entity damage through the effect hooks so abilities can scale or cancel it.
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityDamageMixin {
    @ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private float infuse$modifyDamage(float amount, ServerLevel level, DamageSource source) {
        LivingEntity self = (LivingEntity) (Object) this;

        Infuse plugin;
        try {
            plugin = Infuse.getInstance();
        } catch (IllegalStateException e) {
            return amount;
        }

        if (plugin.server() == null) return amount;

        if (source.is(DamageTypeTags.IS_FALL) && self instanceof ServerPlayer player) {
            if (hasEffect(plugin, player, "infuse:feather")) {
                return 0;
            }
        }

        DamageContext ctx = new DamageContext(amount, self instanceof ServerPlayer);

        if (source.getEntity() instanceof ServerPlayer attacker && attacker != self) {
            try {
                GameEvents.attack(plugin, attacker, self, ctx);
            } catch (RuntimeException e) {
                Infuse.LOGGER.error("Attack hook failed", e);
            }
        }

        if (self instanceof ServerPlayer victim) {
            try {
                GameEvents.damaged(plugin, victim, source, ctx);
            } catch (RuntimeException e) {
                Infuse.LOGGER.error("Damaged hook failed", e);
            }
        }

        return (float) Math.max(0, ctx.damage());
    }

    @Inject(method = "hurtServer", at = @At("HEAD"), cancellable = true)
    private void infuse$cancelDamage(ServerLevel level, DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        LivingEntity self = (LivingEntity) (Object) this;

        if (!(self instanceof ServerPlayer player)) return;

        Infuse plugin;
        try {
            plugin = Infuse.getInstance();
        } catch (IllegalStateException e) {
            return;
        }

        if (plugin.server() == null) return;

        if (source.is(DamageTypeTags.IS_FALL) && hasEffect(plugin, player, "infuse:feather")) {
            cir.setReturnValue(false);
        }
    }

    private static boolean hasEffect(Infuse plugin, ServerPlayer player, String key) {
        InfuseEffect effect = InfuseEffect.getEffect(Identifier.parse(key));
        return effect != null
            && plugin.data().hasEffect(player.getUUID(), effect)
            && !plugin.regions().isEffectBlocked(player, effect);
    }
}
