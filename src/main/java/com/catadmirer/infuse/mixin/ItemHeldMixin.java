package com.catadmirer.infuse.mixin;

import com.catadmirer.infuse.Infuse;
import com.catadmirer.infuse.listeners.GameEvents;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Replaces the original plugin's {@code PlayerItemHeldEvent} (used by Haste to enchant tools). */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ItemHeldMixin {
    @Shadow
    public ServerPlayer player;

    @Inject(method = "handleSetCarriedItem", at = @At("TAIL"))
    private void infuse$handleSetCarriedItem(ServerboundSetCarriedItemPacket packet, CallbackInfo ci) {
        Infuse plugin;
        try {
            plugin = Infuse.getInstance();
        } catch (IllegalStateException e) {
            return;
        }

        if (plugin.server() == null || player == null) return;

        try {
            GameEvents.itemHeldChange(plugin, player, player.getInventory().getSelectedItem());
        } catch (RuntimeException e) {
            Infuse.LOGGER.error("Could not handle the held item change", e);
        }
    }
}
