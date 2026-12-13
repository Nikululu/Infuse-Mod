package com.catadmirer.infuse.util;

import com.mojang.datafixers.util.Pair;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/**
 * Hides the armour of a player from everyone who is not trusted, replacing the original plugin's
 * {@code Player#sendEquipmentChange} calls of the Invis effect.
 */
public final class ArmorHider {
    private static final EquipmentSlot[] SLOTS = {
        EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    private ArmorHider() {
    }

    public static void hideFromOthers(ServerPlayer target) {
        for (ServerPlayer viewer : target.level().getEntitiesOfClass(ServerPlayer.class, target.getBoundingBox().inflate(64))) {
            hide(target, viewer);
        }
    }

    public static void hide(ServerPlayer target, ServerPlayer viewer) {
        if (viewer == target) return;

        var plugin = com.catadmirer.infuse.Infuse.getInstance();
        if (plugin.trust().isMutuallyTrusted(target.getUUID(), viewer.getUUID())) return;

        viewer.connection.send(equipmentPacket(target, ItemStack.EMPTY));
    }

    public static void showToOthers(ServerPlayer target) {
        for (ServerPlayer viewer : target.level().getEntitiesOfClass(ServerPlayer.class, target.getBoundingBox().inflate(64))) {
            if (viewer == target) continue;

            viewer.connection.send(equipmentPacket(target, null));
        }
    }

    /** {@code override} of {@code null} restores the real armour, otherwise the given stack is used. */
    private static ClientboundSetEquipmentPacket equipmentPacket(ServerPlayer target, ItemStack override) {
        List<Pair<EquipmentSlot, ItemStack>> slots = new ArrayList<>(SLOTS.length);

        for (EquipmentSlot slot : SLOTS) {
            ItemStack stack = override != null ? override : target.getItemBySlot(slot);
            slots.add(Pair.of(slot, stack));
        }

        return new ClientboundSetEquipmentPacket(target.getId(), slots);
    }
}
