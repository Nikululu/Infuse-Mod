package com.catadmirer.infuse.effects;

import com.catadmirer.infuse.text.Message;
import com.catadmirer.infuse.util.Ticker;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Heart: extra max health while equipped, a temporary health surge and absorption from food. */
public class Heart extends InfuseEffect {
    private static Identifier boostId(String slot) {
        return Identifier.parse("infuse:heart_boost_" + slot);
    }

    private static Identifier sparkBoostId(String slot) {
        return Identifier.parse("infuse:heart_spark_boost_" + slot);
    }

    public Heart() {
        this(false);
    }

    public Heart(boolean augmented) {
        super("heart", EffectConstants.Id.HEART, augmented,
            EffectConstants.PotionColor.HEART, EffectConstants.RitualColor.HEART,
            EffectConstants.Background.HEART);
    }

    @Override
    public void equip(ServerPlayer owner, String slot) {
        if (plugin.regions().isEffectBlocked(owner, this)) return;

        AttributeInstance attribute = owner.getAttribute(Attributes.MAX_HEALTH);
        if (attribute == null) return;

        if (attribute.getModifier(boostId(slot)) == null) {
            attribute.addTransientModifier(new AttributeModifier(boostId(slot), 10 * power(),
                AttributeModifier.Operation.ADD_VALUE));
            owner.heal(10 * power());
        }
    }

    @Override
    public void unequip(ServerPlayer owner, String slot) {
        AttributeInstance attribute = owner.getAttribute(Attributes.MAX_HEALTH);
        if (attribute == null) return;

        attribute.removeModifier(boostId(slot));
        attribute.removeModifier(sparkBoostId(slot));
    }

    @Override
    public void activateSpark(ServerPlayer owner, String slot) {
        if (!startSpark(owner, slot)) return;

        AttributeInstance attribute = owner.getAttribute(Attributes.MAX_HEALTH);
        if (attribute == null) return;

        if (attribute.getModifier(sparkBoostId(slot)) == null) {
            attribute.addTransientModifier(new AttributeModifier(sparkBoostId(slot), 10 * power(),
                AttributeModifier.Operation.ADD_VALUE));
        }

        owner.heal((float) attribute.getValue());

        // The surge only lasts for the configured duration
        long durationTicks = Math.max(20, plugin.config().duration(this) * 20L);
        Ticker.after(durationTicks, () -> {
            if (owner.isRemoved()) return false;

            AttributeInstance current = owner.getAttribute(Attributes.MAX_HEALTH);
            if (current != null) {
                current.removeModifier(sparkBoostId(slot));
            }

            return false;
        });
    }

    @Override
    public InfuseEffect getRegularVersion() {
        return new Heart();
    }

    @Override
    public InfuseEffect getAugmentedVersion() {
        return new Heart(true);
    }

    @Override
    public Message getName() {
        return new Message(augmented ? Message.MessageType.AUG_HEART_NAME : Message.MessageType.HEART_NAME);
    }

    @Override
    public Message getLore() {
        return new Message(augmented ? Message.MessageType.AUG_HEART_LORE : Message.MessageType.HEART_LORE);
    }

    @Override
    public void onConsume(ServerPlayer player, ItemStack stack) {
        if (!plugin.data().hasEffect(player.getUUID(), this)) return;
        if (plugin.regions().isEffectBlocked(player, this)) return;

        if (stack.is(Items.ENCHANTED_GOLDEN_APPLE)) {
            player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 2400, scaledInt(4) - 1, false, false));
        } else {
            player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 600, 0, false, false));
        }
    }

    private static final java.util.Map<java.util.UUID, Watched> WATCHED = new java.util.HashMap<>();

    private record Watched(LivingEntity target, long until) {
    }

    @Override
    public void onTenHitsGiven(ServerPlayer attacker, LivingEntity target) {
        if (!plugin.data().hasEffect(attacker.getUUID(), this)) return;
        if (plugin.regions().isEffectBlocked(attacker, this)) return;

        notifyWatched(attacker, target);
    }

    /** Shows the exact health of {@code target} in the action bar of {@code viewer} for ten seconds. */
    public static void notifyWatched(ServerPlayer viewer, LivingEntity target) {
        WATCHED.put(viewer.getUUID(), new Watched(target, System.currentTimeMillis() + 10_000L));
    }

    /** Health readout for the action bar, or {@code null} when nothing is being watched. */
    public static String watchedHealthText(java.util.UUID viewer) {
        Watched watched = WATCHED.get(viewer);
        if (watched == null) return null;

        if (watched.until() < System.currentTimeMillis() || watched.target().isRemoved()) {
            WATCHED.remove(viewer);
            return null;
        }

        String color = watched.target().getAbsorptionAmount() > 0 ? "<yellow>" : "<red>";
        return String.format("%s<b>%.1f \u2764", color, watched.target().getHealth());
    }
}
