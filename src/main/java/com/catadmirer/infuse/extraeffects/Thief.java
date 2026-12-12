package com.catadmirer.infuse.extraeffects;

import com.catadmirer.infuse.effects.EffectConstants;
import com.catadmirer.infuse.effects.InfuseEffect;
import com.catadmirer.infuse.managers.CooldownManager;
import com.catadmirer.infuse.text.Message;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * Thief: steals the ability of the player it hits while its spark is active. The Bukkit original
 * also disguised the thief through packets; the port keeps the steal mechanic.
 */
public class Thief extends InfuseEffect {
    public Thief() {
        this(false);
    }

    public Thief(boolean augmented) {
        super("thief", EffectConstants.Id.THIEF, augmented,
            EffectConstants.PotionColor.THIEF, EffectConstants.RitualColor.THIEF,
            EffectConstants.Background.THIEF);
    }

    @Override
    public void equip(ServerPlayer owner, String slot) {
        // The thief is hidden from the tab list while the effect is equipped, like the original
        com.catadmirer.infuse.util.Vanish.hideFromAll(owner, java.util.Set.of(owner.getUUID()));
    }

    @Override
    public void unequip(ServerPlayer owner, String slot) {
        com.catadmirer.infuse.util.Vanish.showToAll(owner);
    }

    @Override
    public void activateSpark(ServerPlayer owner, String slot) {
        startSpark(owner, slot);
    }

    @Override
    public InfuseEffect getRegularVersion() {
        return new Thief();
    }

    @Override
    public InfuseEffect getAugmentedVersion() {
        return new Thief(true);
    }

    @Override
    public Message getName() {
        return new Message(augmented ? Message.MessageType.AUG_THIEF_NAME : Message.MessageType.THIEF_NAME);
    }

    @Override
    public Message getLore() {
        return new Message(augmented ? Message.MessageType.AUG_THIEF_LORE : Message.MessageType.THIEF_LORE);
    }

    @Override
    public void onAttack(ServerPlayer attacker, LivingEntity target, com.catadmirer.infuse.events.DamageContext ctx) {
        if (!plugin.data().hasEffect(attacker.getUUID(), this)) return;
        if (plugin.regions().isEffectBlocked(attacker, this)) return;
        if (!(target instanceof ServerPlayer victim)) return;
        if (!CooldownManager.isEffectActive(attacker.getUUID(), "thief")) return;

        InfuseEffect stolen = firstEquipped(victim);
        if (stolen == null) return;

        if (CooldownManager.isOnCooldown(attacker.getUUID(), plainKey + "_" + stolen.key() + "_1")) return;

        Message msg = new Message(Message.MessageType.THIEF_STEAL);
        msg.applyPlaceholder("victim", victim.getName().getString());
        msg.applyPlaceholder("effect_name", stolen.getName());
        attacker.sendSystemMessage(msg.toComponent());

        String slot = plugin.data().getEffect(victim.getUUID(), "1") != null ? "1" : "2";

        try {
            stolen.activateSpark(attacker, slot);
        } catch (RuntimeException e) {
            com.catadmirer.infuse.Infuse.LOGGER.error("Stolen effect {} failed to activate", stolen, e);
        }

        // Drop the stolen ability's own cooldown, then charge the thief cooldown instead
        CooldownManager.clearSpecificCooldown(attacker.getUUID(), stolen.getPlainKey() + "_" + slot);
        CooldownManager.clearSpecificDuration(attacker.getUUID(), stolen.getPlainKey() + "_" + slot);

        long cooldown = plugin.config().cooldown(stolen);
        long duration = plugin.config().duration(stolen);

        CooldownManager.setTimes(attacker.getUUID(), plainKey + "_" + stolen.key() + "_" + slot, duration, cooldown * 2);
    }

    private InfuseEffect firstEquipped(ServerPlayer victim) {
        InfuseEffect left = plugin.data().getEffect(victim.getUUID(), "1");
        if (left != null) return left;

        return plugin.data().getEffect(victim.getUUID(), "2");
    }
}
