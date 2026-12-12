package com.catadmirer.infuse.effects;

import com.catadmirer.infuse.events.DamageContext;
import com.catadmirer.infuse.managers.CooldownManager;
import com.catadmirer.infuse.text.Message;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Ender: glowing aura, look-direction teleport, curse sharing and cursed dragon breath. */
public class Ender extends InfuseEffect {
    public static final Set<UUID> cursedPlayers = new HashSet<>();
    private static final java.util.Map<UUID, Long> curseExpiry = new java.util.HashMap<>();

    public Ender() {
        this(false);
    }

    public Ender(boolean augmented) {
        super("ender", EffectConstants.Id.ENDER, augmented,
            EffectConstants.PotionColor.ENDER, EffectConstants.RitualColor.ENDER,
            EffectConstants.Background.ENDER);
    }

    @Override
    public void equip(ServerPlayer owner, String slot) {
    }

    @Override
    public void unequip(ServerPlayer owner, String slot) {
    }

    @Override
    public void applyPassives(ServerPlayer owner, String slot) {
        if (plugin.regions().isEffectBlocked(owner, this)) return;
        if (!(owner.level() instanceof ServerLevel level)) return;

        double radius = Math.max(1, plugin.config().enderPassiveRadius());

        for (ServerPlayer other : level.getEntitiesOfClass(ServerPlayer.class, owner.getBoundingBox().inflate(radius))) {
            if (other == owner) continue;
            if (plugin.trust().isMutuallyTrusted(owner.getUUID(), other.getUUID())) continue;

            other.addEffect(new MobEffectInstance(MobEffects.GLOWING, 40, 0, false, false));
        }
    }

    @Override
    public void activateSpark(ServerPlayer owner, String slot) {
        if (!startSpark(owner, slot)) return;
        if (!(owner.level() instanceof ServerLevel level)) return;

        Vec3 start = owner.getEyePosition();
        Vec3 direction = owner.getLookAngle().normalize();
        int maxDistance = Math.max(1, plugin.config().enderSparkMaxDistance());

        Vec3 target = null;
        for (int i = 1; i <= maxDistance; i++) {
            Vec3 candidate = start.add(direction.scale(i));

            if (isSafe(level, candidate)) {
                target = candidate;
            } else {
                break;
            }
        }

        if (target == null) return;

        owner.teleportTo(level, target.x, target.y, target.z, java.util.Set.of(),
            owner.getYRot(), owner.getXRot(), true);
    }

    private boolean isSafe(ServerLevel level, Vec3 pos) {
        BlockPos below = BlockPos.containing(pos.x, pos.y - 1, pos.z);
        BlockPos at = BlockPos.containing(pos);

        return level.getBlockState(at).isAir() && level.getBlockState(at.above()).isAir()
            && !level.getBlockState(below).isAir();
    }

    @Override
    public InfuseEffect getRegularVersion() {
        return new Ender();
    }

    @Override
    public InfuseEffect getAugmentedVersion() {
        return new Ender(true);
    }

    @Override
    public Message getName() {
        return new Message(augmented ? Message.MessageType.AUG_ENDER_NAME : Message.MessageType.ENDER_NAME);
    }

    @Override
    public Message getLore() {
        return new Message(augmented ? Message.MessageType.AUG_ENDER_LORE : Message.MessageType.ENDER_LORE);
    }

    @Override
    public void onRightClick(ServerPlayer player, ItemStack stack) {
        if (!stack.is(Items.DRAGON_BREATH)) return;
        if (!plugin.data().hasEffect(player.getUUID(), this)) return;
        if (plugin.regions().isEffectBlocked(player, this)) return;
        if (CooldownManager.isOnCooldown(player.getUUID(), "ender_fireball")) return;

        shootCursingFireball(player);
    }

    private void shootCursingFireball(ServerPlayer player) {
        ItemStack hand = player.getMainHandItem();
        if (hand.getCount() > 1) {
            hand.shrink(1);
        } else {
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        }

        net.minecraft.world.entity.projectile.hurtingprojectile.DragonFireball fireball =
            new net.minecraft.world.entity.projectile.hurtingprojectile.DragonFireball(player.level(), player,
                player.getLookAngle().scale(2));

        fireball.setPos(player.getX(), player.getEyeY() - 0.2, player.getZ());

        player.level().addFreshEntity(fireball);
        CooldownManager.setCooldown(player.getUUID(), "ender_fireball", 30);
    }

    @Override
    public void onAttack(ServerPlayer attacker, LivingEntity target, DamageContext ctx) {
        if (!plugin.data().hasEffect(attacker.getUUID(), this)) return;
        if (plugin.regions().isEffectBlocked(attacker, this)) return;

        // Spark: one-hit non-player mobs
        if (!(target instanceof Player) && CooldownManager.isEffectActive(attacker.getUUID(), "ender")) {
            ctx.setDamage(target.getHealth() + 1);
            return;
        }

        if (target instanceof ServerPlayer victim) {
            curse(victim.getUUID());
        }
    }

    @Override
    public void onDamaged(ServerPlayer victim, net.minecraft.world.damagesource.DamageSource source, DamageContext ctx) {
        if (!cursedPlayers.contains(victim.getUUID())) return;
        if (plugin.regions().isEffectBlocked(victim, this)) return;

        double damage = ctx.damage();
        if (damage <= 0) return;

        for (UUID cursed : Set.copyOf(cursedPlayers)) {
            if (cursed.equals(victim.getUUID())) continue;

            ServerPlayer other = plugin.server().getPlayerList().getPlayer(cursed);
            if (other == null) continue;
            if (plugin.regions().isEffectBlocked(other, this)) continue;
            if (ctx.cancelled()) continue;

            com.catadmirer.infuse.listeners.GameEvents.suppress(cursed, () ->
                other.hurtServer((ServerLevel) other.level(), other.damageSources().magic(), (float) damage * power()));
        }
    }

    /** Curses last for 20 minutes, matching the original plugin. */
    public static void curse(UUID uuid) {
        cursedPlayers.add(uuid);
        curseExpiry.put(uuid, System.currentTimeMillis() + 20 * 60 * 1000L);
    }

    /** Expires curses; driven by the mod tick loop so no scheduler is needed. */
    public static void tickCurses() {
        long now = System.currentTimeMillis();
        curseExpiry.entrySet().removeIf(entry -> {
            if (entry.getValue() > now) return false;
            cursedPlayers.remove(entry.getKey());
            return true;
        });
    }

    public static void clear(UUID uuid) {
        cursedPlayers.remove(uuid);
        curseExpiry.remove(uuid);
    }
}
