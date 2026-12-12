package com.catadmirer.infuse.managers;

import com.catadmirer.infuse.Infuse;
import com.catadmirer.infuse.effects.InfuseEffect;
import com.catadmirer.infuse.text.Message;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Equipping, draining and dropping effects, mirroring the Bukkit {@code EffectManager}. */
public class EffectManager {
    private final Infuse plugin;

    public EffectManager(Infuse plugin) {
        this.plugin = plugin;
    }

    /** Re-applies passive behaviour for every effect that is still equipped after a restart. */
    public void restoreEquippedEffects() {
        for (ServerPlayer player : plugin.server().getPlayerList().getPlayers()) {
            restoreEquippedEffects(player);
        }
    }

    /** Re-applies the passives of a single player's equipped effects. */
    public void restoreEquippedEffects(ServerPlayer player) {
        for (String slot : new String[] {"1", "2"}) {
            InfuseEffect effect = plugin.data().getEffect(player.getUUID(), slot);
            if (effect == null) continue;

            if (!plugin.regions().isEffectBlocked(player, effect)) {
                effect.equip(player, slot);
            }
        }
    }

    public EquipResult giveJoinEffect(ServerPlayer player) {
        List<InfuseEffect> effects = plugin.config().joinEffects();
        if (effects.isEmpty()) return new EquipResult(EquipResultType.FAIL);

        InfuseEffect effect = effects.get((int) (Math.random() * effects.size()));
        return equipEffect(player, effect, "1", false);
    }

    public EquipResult setEffect(ServerPlayer player, InfuseEffect effect, String slot) {
        return equipEffect(player, effect, slot, true);
    }

    public EquipResult equipEffect(ServerPlayer player, InfuseEffect effect, String slot, boolean override) {
        InfuseEffect equipped = plugin.data().getEffect(player.getUUID(), slot);
        if (equipped != null && !override) return new EquipResult(EquipResultType.FAIL);

        if (equipped != null) {
            EquipResult result = unequipEffect(player, slot);
            if (result.type != EquipResultType.SUCCESS) return new EquipResult(result.type, effect);
        }

        if (!plugin.regions().isEffectBlocked(player, effect)) {
            effect.equip(player, slot);
        }

        plugin.data().setEffect(player.getUUID(), slot, effect);
        com.catadmirer.infuse.listeners.PassiveLoop.refreshActionBar(player);
        return new EquipResult(EquipResultType.SUCCESS, effect);
    }

    public void removeEffects(ServerPlayer player) {
        removeEffect(player, "1");
        removeEffect(player, "2");
    }

    public void removeEffect(ServerPlayer player, String slot) {
        InfuseEffect effect = plugin.data().getEffect(player.getUUID(), slot);
        if (effect == null) return;

        effect.unequip(player, slot);
        plugin.data().removeEffect(player.getUUID(), slot);
        com.catadmirer.infuse.listeners.PassiveLoop.refreshActionBar(player);
    }

    public EquipResult drainEffect(ServerPlayer player, String slot) {
        EquipResult result = unequipEffect(player, slot);

        if (result.type == EquipResultType.FAIL) {
            Message msg = new Message(Message.MessageType.EFFECT_NONE_EQUIPPED);
            msg.applyPlaceholder("slot", slot);
            player.sendSystemMessage(msg.toComponent());
            return result;
        }

        if (result.type == EquipResultType.CANCELLED) {
            return result;
        }

        if (!hasRoom(player)) {
            player.sendSystemMessage(new Message(Message.MessageType.ERROR_INV_FULL).toComponent());
            return new EquipResult(EquipResultType.FAIL);
        }

        player.getInventory().add(result.effect.createItem());

        Message msg = new Message(Message.MessageType.DRAIN_SUCCESS);
        msg.applyPlaceholder("effect_name", result.effect.getName());
        player.sendSystemMessage(msg.toComponent());

        return result;
    }

    public EquipResult dropEffect(ServerPlayer player, String slot) {
        EquipResult result = unequipEffect(player, slot);
        if (result.type != EquipResultType.SUCCESS) return result;

        ItemStack item = result.effect.createItem();
        player.drop(item, false, net.minecraft.util.Prediction.SERVER_ONLY);
        return result;
    }

    public EquipResult unequipEffect(ServerPlayer player, String slot) {
        InfuseEffect effect = plugin.data().getEffect(player.getUUID(), slot);
        if (effect == null) return new EquipResult(EquipResultType.FAIL);

        effect.unequip(player, slot);
        plugin.data().removeEffect(player.getUUID(), slot);
        com.catadmirer.infuse.listeners.PassiveLoop.refreshActionBar(player);

        return new EquipResult(EquipResultType.SUCCESS, effect);
    }

    private boolean hasRoom(ServerPlayer player) {
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (inventory.getItem(i).isEmpty()) return true;
        }

        return false;
    }

    public record EquipResult(EquipResultType type, InfuseEffect effect) {
        public EquipResult(EquipResultType type) {
            this(type, null);
        }
    }

    public enum EquipResultType {
        FAIL,
        CANCELLED,
        SUCCESS
    }
}
