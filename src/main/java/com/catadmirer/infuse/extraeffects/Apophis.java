package com.catadmirer.infuse.extraeffects;

import com.catadmirer.infuse.effects.EffectConstants;
import com.catadmirer.infuse.effects.InfuseEffect;
import com.catadmirer.infuse.text.Message;
import com.catadmirer.infuse.util.ItemUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.Vec3;

/**
 * Apophis: the extra effect that combines Emerald's loot and Fire's mobility. The original uses
 * packets to fake a player skin; this port keeps the gameplay and drops the cosmetic disguise.
 */
public class Apophis extends InfuseEffect {
    private static final String LOOTING_KEY = "infuse_apophis_looting";
    private static final String HEALTH_KEY = "infuse_apophis_health";

    public Apophis() {
        this(false);
    }

    public Apophis(boolean augmented) {
        super("apophis", EffectConstants.Id.APOPHIS, augmented,
            EffectConstants.PotionColor.APOPHIS, EffectConstants.RitualColor.APOPHIS,
            EffectConstants.Background.APOPHIS);
    }

    @Override
    public void equip(ServerPlayer owner, String slot) {
        if (plugin.regions().isEffectBlocked(owner, this)) return;

        owner.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, -1, 0, false, false));
        owner.addEffect(new MobEffectInstance(MobEffects.HERO_OF_THE_VILLAGE, -1, 0, false, false));

        var attribute = owner.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
        if (attribute != null && attribute.getModifier(net.minecraft.resources.Identifier.parse(HEALTH_KEY)) == null) {
            attribute.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                net.minecraft.resources.Identifier.parse(HEALTH_KEY), 10,
                net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE));
        }

        ItemStack mainHand = owner.getMainHandItem();
        if (ItemUtil.isSword(mainHand)) {
            ItemUtil.applySpecialEnchantment(mainHand, LOOTING_KEY,
                holder(owner, Enchantments.LOOTING), plugin.config().apophisLootingLevel());
        }
    }

    @Override
    public void unequip(ServerPlayer owner, String slot) {
        owner.removeEffect(MobEffects.FIRE_RESISTANCE);
        owner.removeEffect(MobEffects.HERO_OF_THE_VILLAGE);

        var attribute = owner.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
        if (attribute != null) {
            attribute.removeModifier(net.minecraft.resources.Identifier.parse(HEALTH_KEY));
        }

        var inventory = owner.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemUtil.removeSpecialEnchant(inventory.getItem(i), LOOTING_KEY, holder(owner, Enchantments.LOOTING));
        }
    }

    @Override
    public void applyPassives(ServerPlayer owner, String slot) {
        if (plugin.regions().isEffectBlocked(owner, this)) return;

        if (owner.isInLava()) {
            Vec3 direction = owner.getLookAngle().normalize().scale(Math.max(0.1, plugin.config().apophisLavaWalkSpeed()));
            owner.setDeltaMovement(direction);
        }

        ItemStack mainHand = owner.getMainHandItem();
        if (ItemUtil.isSword(mainHand)) {
            ItemUtil.applySpecialEnchantment(mainHand, LOOTING_KEY,
                holder(owner, Enchantments.LOOTING), plugin.config().apophisLootingLevel());
        }
    }

    @Override
    public void activateSpark(ServerPlayer owner, String slot) {
        if (!startSpark(owner, slot)) return;
        if (!(owner.level() instanceof ServerLevel level)) return;

        double radius = Math.max(1, plugin.config().apophisSparkExplosionRadius());

        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, owner.getBoundingBox().inflate(radius))) {
            if (target == owner) continue;
            if (target instanceof ServerPlayer other && plugin.trust().isMutuallyTrusted(owner.getUUID(), other.getUUID())) continue;
            if (target instanceof ServerPlayer other && plugin.regions().isEffectBlocked(other, this)) continue;

            target.setRemainingFireTicks(100);
            target.hurtServer(level, level.damageSources().playerAttack(owner), 6 * power());
            target.setDeltaMovement(target.getDeltaMovement().add(0, 0.8, 0));
        }

        level.sendParticles(net.minecraft.core.particles.ParticleTypes.EXPLOSION_EMITTER,
            owner.getX(), owner.getY(), owner.getZ(), 4, radius / 4, 0.2, radius / 4, 0);
        level.playSound(null, owner.getX(), owner.getY(), owner.getZ(),
            net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE, net.minecraft.sounds.SoundSource.PLAYERS, 1F, 1F);
    }

    @Override
    public InfuseEffect getRegularVersion() {
        return new Apophis();
    }

    @Override
    public InfuseEffect getAugmentedVersion() {
        return new Apophis(true);
    }

    @Override
    public Message getName() {
        return new Message(augmented ? Message.MessageType.AUG_APOPHIS_NAME : Message.MessageType.APOPHIS_NAME);
    }

    @Override
    public Message getLore() {
        return new Message(augmented ? Message.MessageType.AUG_APOPHIS_LORE : Message.MessageType.APOPHIS_LORE);
    }

    @Override
    public void onTenHitsGiven(ServerPlayer attacker, LivingEntity target) {
        if (!plugin.data().hasEffect(attacker.getUUID(), this)) return;
        if (plugin.regions().isEffectBlocked(attacker, this)) return;

        target.setRemainingFireTicks(100);
        attacker.sendSystemMessage(Message.toComponent(
            String.format("<dark_gray>[<dark_purple>Apophis<dark_gray>] <red><b>%.1f \u2764", target.getHealth())));
    }

    @Override
    public void onItemHeldChange(ServerPlayer player, ItemStack newItem) {
        if (!plugin.data().hasEffect(player.getUUID(), this)) return;
        if (!ItemUtil.isSword(newItem)) return;

        ItemUtil.applySpecialEnchantment(newItem, LOOTING_KEY,
            holder(player, Enchantments.LOOTING), plugin.config().apophisLootingLevel());
    }

    private static net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment> holder(
        ServerPlayer player, net.minecraft.resources.ResourceKey<net.minecraft.world.item.enchantment.Enchantment> key) {
        return player.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT).getOrThrow(key);
    }
}
