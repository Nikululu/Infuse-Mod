package com.catadmirer.infuse.listeners;

import com.catadmirer.infuse.Infuse;
import com.catadmirer.infuse.effects.InfuseEffect;
import com.catadmirer.infuse.events.DamageContext;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Central dispatcher that forwards Minecraft events to the registered effects. */
public final class GameEvents {
    private static final Set<UUID> suppressed = new HashSet<>();
    private static final Set<UUID> blockedSlots = new HashSet<>();

    private GameEvents() {
    }

    public static void attack(Infuse plugin, net.minecraft.server.level.ServerPlayer attacker, net.minecraft.world.entity.LivingEntity target, DamageContext ctx) {
        plugin.hits().registerHit(attacker, target);

        for (InfuseEffect effect : InfuseEffect.getRegisteredEffects()) {
            try {
                effect.onAttack(attacker, target, ctx);
            } catch (RuntimeException e) {
                Infuse.LOGGER.error("Effect {} failed in onAttack", effect, e);
            }
        }
    }

    public static void damaged(Infuse plugin, net.minecraft.server.level.ServerPlayer victim, net.minecraft.world.damagesource.DamageSource source, DamageContext ctx) {
        for (InfuseEffect effect : InfuseEffect.getRegisteredEffects()) {
            try {
                effect.onDamaged(victim, source, ctx);
            } catch (RuntimeException e) {
                Infuse.LOGGER.error("Effect {} failed in onDamaged", effect, e);
            }
        }
    }

    public static void consume(Infuse plugin, net.minecraft.server.level.ServerPlayer player, net.minecraft.world.item.ItemStack stack) {        for (InfuseEffect effect : InfuseEffect.getRegisteredEffects()) {
            try {
                effect.onConsume(player, stack);
            } catch (RuntimeException e) {
                Infuse.LOGGER.error("Effect {} failed in onConsume", effect, e);
            }
        }
    }

    public static int experienceGain(Infuse plugin, net.minecraft.server.level.ServerPlayer player, int amount) {
        int current = amount;

        for (InfuseEffect effect : InfuseEffect.getRegisteredEffects()) {
            try {
                current = effect.onExperienceGain(player, current);
            } catch (RuntimeException e) {
                Infuse.LOGGER.error("Effect {} failed in onExperienceGain", effect, e);
            }
        }

        return current;
    }

    public static void rightClick(Infuse plugin, net.minecraft.server.level.ServerPlayer player, net.minecraft.world.item.ItemStack stack) {
        for (InfuseEffect effect : InfuseEffect.getRegisteredEffects()) {
            try {
                effect.onRightClick(player, stack);
            } catch (RuntimeException e) {
                Infuse.LOGGER.error("Effect {} failed in onRightClick", effect, e);
            }
        }
    }

    public static void itemHeldChange(Infuse plugin, net.minecraft.server.level.ServerPlayer player, net.minecraft.world.item.ItemStack stack) {
        for (InfuseEffect effect : InfuseEffect.getRegisteredEffects()) {
            try {
                effect.onItemHeldChange(player, stack);
            } catch (RuntimeException e) {
                Infuse.LOGGER.error("Effect {} failed in onItemHeldChange", effect, e);
            }
        }
    }

    public static void dropItem(Infuse plugin, net.minecraft.server.level.ServerPlayer player, net.minecraft.world.item.ItemStack stack) {
        for (InfuseEffect effect : InfuseEffect.getRegisteredEffects()) {
            try {
                effect.onDropItem(player, stack);
            } catch (RuntimeException e) {
                Infuse.LOGGER.error("Effect {} failed in onDropItem", effect, e);
            }
        }
    }

    public static void bowShoot(Infuse plugin, net.minecraft.server.level.ServerPlayer player,
                                net.minecraft.world.entity.projectile.arrow.AbstractArrow arrow, float velocity) {
        for (InfuseEffect effect : InfuseEffect.getRegisteredEffects()) {
            try {
                effect.onBowShoot(player, arrow, velocity);
            } catch (RuntimeException e) {
                Infuse.LOGGER.error("Effect {} failed in onBowShoot", effect, e);
            }
        }
    }

    public static void playerMove(Infuse plugin, net.minecraft.server.level.ServerPlayer player,
                                  net.minecraft.world.phys.Vec3 from, net.minecraft.world.phys.Vec3 to) {
        for (InfuseEffect effect : InfuseEffect.getRegisteredEffects()) {
            try {
                effect.onPlayerMove(player, from, to);
            } catch (RuntimeException e) {
                Infuse.LOGGER.error("Effect {} failed in onPlayerMove", effect, e);
            }
        }
    }

    public static void blockBreak(Infuse plugin, net.minecraft.server.level.ServerPlayer player, net.minecraft.core.BlockPos pos) {
        for (InfuseEffect effect : InfuseEffect.getRegisteredEffects()) {
            try {
                effect.onBlockBreak(player, pos);
            } catch (RuntimeException e) {
                Infuse.LOGGER.error("Effect {} failed in onBlockBreak", effect, e);
            }
        }
    }

    public static void suppress(UUID uuid, Runnable action) {
        suppressed.add(uuid);
        try {
            action.run();
        } finally {
            suppressed.remove(uuid);
        }
    }
}
