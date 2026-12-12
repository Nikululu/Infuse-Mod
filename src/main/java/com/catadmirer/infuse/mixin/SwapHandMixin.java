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
        if (packet.getAction() != ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND) return;

        Infuse plugin;
        try {
            plugin = Infuse.getInstance();
        } catch (IllegalStateException e) {
            return;
        }

        if (plugin.server() == null || player == null) return;

        // Only the "offhand" control mode uses the F key
        if (!"offhand".equals(plugin.data().getControlMode(player.getUUID()))) return;

        FabricListeners.activateSlot(player, player.isShiftKeyDown() ? "2" : "1");

        // Keeping the vanilla swap from happening
        ci.cancel();
    }
}
