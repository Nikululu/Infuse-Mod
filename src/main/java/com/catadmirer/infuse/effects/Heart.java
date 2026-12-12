package com.catadmirer.infuse.effects;

import com.catadmirer.infuse.text.Message;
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

/** Heart: extra max health while equipped plus a temporary health surge on activation. */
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

        // The surge lasts for the configured duration
        long durationTicks = Math.max(20, plugin.config().duration(this) * 20);
        Heart.ScheduledRemoval.schedule(owner, slot, durationTicks);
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

    @Override
    public void onTenHitsGiven(ServerPlayer attacker, LivingEntity target) {
        if (!plugin.data().hasEffect(attacker.getUUID(), this)) return;
        if (plugin.regions().isEffectBlocked(attacker, this)) return;

        String health = String.format("<red><b>%.1f \u2764", target.getHealth());
        attacker.sendSystemMessage(Message.toComponent(
            "<dark_gray>[<gold>Heart<dark_gray>] " + health + " <gray>" + target.getName().getString()));
    }

    /** Deferred removal of the temporary health modifier. */
    private static final class ScheduledRemoval {
        private static final java.util.List<Object[]> PENDING = new java.util.ArrayList<>();

        static void schedule(ServerPlayer owner, String slot, long ticks) {
            PENDING.add(new Object[] {owner.getUUID(), slot, ticks});
        }

        static void tick() {
            if (PENDING.isEmpty()) return;

            var iterator = PENDING.iterator();
            while (iterator.hasNext()) {
                Object[] entry = iterator.next();
                long remaining = (long) entry[2] - 1;

                if (remaining > 0) {
                    entry[2] = remaining;
                    continue;
                }

                iterator.remove();

                var server = com.catadmirer.infuse.Infuse.getInstance().server();
                ServerPlayer player = server.getPlayerList().getPlayer((java.util.UUID) entry[0]);
                if (player == null) continue;

                var attribute = player.getAttribute(Attributes.MAX_HEALTH);
                if (attribute != null) {
                    attribute.removeModifier(sparkBoostId((String) entry[1]));
                }
            }
        }
    }

    /** Called once per server tick by the mod bootstrap. */
    public static void tickScheduled() {
        ScheduledRemoval.tick();
    }
}
