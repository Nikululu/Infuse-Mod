package com.catadmirer.infuse.mixin;

import com.catadmirer.infuse.Infuse;
import com.catadmirer.infuse.listeners.FabricListeners;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Turns the offhand-swap key (F) into the Infuse ability trigger, matching the original plugin's
 * {@code PlayerSwapHandItemsEvent} behaviour: normal press activates slot 1, sneaking activates
 * slot 2, and the vanilla hand swap is suppressed.
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class SwapHandMixin {
    @Shadow
    public ServerPlayer player;

    @Inject(method = "handlePlayerAction", at = @At("HEAD"), cancellable = true)
    private void infuse$handlePlayerAction(ServerboundPlayerActionPacket packet, CallbackInfo ci) {
        Infuse plugin;
        try {
            plugin = Infuse.getInstance();
        } catch (IllegalStateException e) {
            return;
        }

        if (plugin.server() == null || player == null) return;
        if (!"offhand".equals(plugin.data().getControlMode(player.getUUID()))) return;

        String trigger = plugin.config().triggerAction();
        boolean swapEnabled = trigger.equals("both") || trigger.equals("swap_offhand");
        boolean dropEnabled = trigger.equals("both") || trigger.equals("drop_item");

        String slot = player.isShiftKeyDown() ? "2" : "1";

        if (packet.getAction() == ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND && swapEnabled) {
            FabricListeners.activateSlot(player, slot);

            // Keeping the vanilla hand swap from happening
            ci.cancel();
            return;
        }

        if (packet.getAction() == ServerboundPlayerActionPacket.Action.DROP_ITEM && dropEnabled) {
            // Without an equipped ability the key keeps its normal meaning
            if (plugin.data().getEffect(player.getUUID(), "1") == null
                && plugin.data().getEffect(player.getUUID(), "2") == null) {
                return;
            }

            FabricListeners.activateSlot(player, slot);
            ci.cancel();
        }
    }
}
