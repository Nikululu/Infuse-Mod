package com.catadmirer.infuse.listeners;

import com.catadmirer.infuse.Infuse;
import com.catadmirer.infuse.effects.InfuseEffect;
import com.catadmirer.infuse.text.Message;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

/** Registers the Minecraft event hooks that drive the effects. */
public final class FabricListeners {
    private FabricListeners() {
    }

    public static void onServerStarted(Infuse plugin) {
        plugin.recipes().registerDefaultRecipes();
    }

    public static void register() {
        UseBlockCallback.EVENT.register((player, world, hand, hitResult) -> {
            if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResult.PASS;

            Infuse plugin = Infuse.getInstance();
            var state = world.getBlockState(hitResult.getBlockPos());

            if (state.is(Blocks.BREWING_STAND)) {
                if (plugin.config().brewingGui()) {
                    try {
                        com.catadmirer.infuse.inventories.CraftingGui.open(serverPlayer, hitResult.getBlockPos());
                        return InteractionResult.SUCCESS;
                    } catch (Throwable t) {
                        Infuse.LOGGER.error("Could not open the crafting menu", t);
                        return InteractionResult.PASS;
                    }
                }

                return InteractionResult.PASS;
            }

            ItemStack stack = player.getItemInHand(hand);
            if (!stack.isEmpty() && hand == InteractionHand.MAIN_HAND) {
                GameEvents.rightClick(plugin, serverPlayer, stack);
            }

            // Sneak + right click activates the equipped effect without any client mod
            if (player.isShiftKeyDown() && hand == InteractionHand.MAIN_HAND) {
                activateSlot(serverPlayer, "1");
                return InteractionResult.SUCCESS;
            }

            return InteractionResult.PASS;
        });

        UseItemCallback.EVENT.register((player, world, hand) -> {
            if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResult.PASS;

            Infuse plugin = Infuse.getInstance();
            ItemStack stack = player.getItemInHand(hand);

            if (stack.isEmpty()) return InteractionResult.PASS;

            GameEvents.rightClick(plugin, serverPlayer, stack);

            if (stack.get(DataComponents.FOOD) != null) {
                try {
                    GameEvents.consume(plugin, serverPlayer, stack);
                } catch (RuntimeException e) {
                    Infuse.LOGGER.error("Consume hook failed", e);
                }
            }

            if (player.isShiftKeyDown() && !player.isSpectator()) {
                activateSlot(serverPlayer, "1");
                return InteractionResult.SUCCESS;
            }

            return InteractionResult.PASS;
        });

        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, blockEntity) -> {
            if (!(player instanceof ServerPlayer serverPlayer)) return;
            GameEvents.blockBreak(Infuse.getInstance(), serverPlayer, pos);
        });

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            Infuse plugin = Infuse.getInstance();
            ServerPlayer player = handler.getPlayer();

            try {
                plugin.effects().restoreEquippedEffects(player);
            } catch (RuntimeException e) {
                Infuse.LOGGER.error("Could not restore effects for {}", player.getName().getString(), e);
            }

            if (plugin.config().joinEffectsEnabled()) {
                plugin.effects().giveJoinEffect(player);
            }
        });

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            Infuse plugin = Infuse.getInstance();

            plugin.hits().removeTarget(handler.getPlayer().getUUID());
            plugin.data().saveCooldowns(com.catadmirer.infuse.managers.CooldownManager.snapshot());
        });
    }

    /** Runs the active ability of the given slot and reports the usual feedback messages. */
    public static void activateSlot(ServerPlayer player, String slot) {
        Infuse plugin = Infuse.getInstance();
        InfuseEffect effect = plugin.data().getEffect(player.getUUID(), slot);

        if (effect == null) {
            Message msg = new Message(Message.MessageType.SLOT_EMPTY);
            msg.applyPlaceholder("slot", slot);
            player.sendSystemMessage(msg.toComponent());
            return;
        }

        try {
            effect.activateSpark(player, slot);
        } catch (RuntimeException e) {
            Infuse.LOGGER.error("Effect {} failed to activate", effect, e);
        }
    }
}
