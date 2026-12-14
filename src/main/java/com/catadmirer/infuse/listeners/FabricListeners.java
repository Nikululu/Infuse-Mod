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
                if (player.isShiftKeyDown() && plugin.config().shiftOpensVanillaBrewingStand()) {
                    var provider = state.getMenuProvider(world, hitResult.getBlockPos());
                    if (provider != null) {
                        serverPlayer.openMenu(provider);
                        return InteractionResult.SUCCESS;
                    }
                }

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
            if (player.isShiftKeyDown() && hand == InteractionHand.MAIN_HAND
                && !"command".equals(plugin.data().getControlMode(serverPlayer.getUUID()))) {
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

            // Drinking an Infuse potion equips the effect; sneaking targets the second slot
            if (InfuseEffect.getEffect(stack) != null) {
                equipFromPotion(serverPlayer, stack, player.isShiftKeyDown() ? "2" : "1");
                return InteractionResult.SUCCESS;
            }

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

        net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (!(entity instanceof ServerPlayer player)) return;

            Infuse plugin = Infuse.getInstance();
            handleDeathDrops(plugin, player, source);

            if (source.getEntity() instanceof ServerPlayer killer && killer != player) {
                try {
                    com.catadmirer.infuse.extraeffects.Thief.onKill(plugin, killer, player);
                } catch (RuntimeException e) {
                    Infuse.LOGGER.error("Thief disguise failed", e);
                }
            }

            try {
                com.catadmirer.infuse.extraeffects.Thief.onDeath(plugin, player);
            } catch (RuntimeException e) {
                Infuse.LOGGER.error("Thief disguise cleanup failed", e);
            }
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

            try {
                plugin.craftingQueue().deliverPending(player);
            } catch (RuntimeException e) {
                Infuse.LOGGER.error("Could not deliver pending crafts for {}", player.getName().getString(), e);
            }

            // Players carrying the thief effect stay hidden from everyone who joins later
            InfuseEffect thief = InfuseEffect.getEffect(net.minecraft.resources.Identifier.parse("infuse:thief"));
            if (thief != null) {
                for (ServerPlayer other : server.getPlayerList().getPlayers()) {
                    if (other == player) continue;

                    if (plugin.data().hasEffect(other.getUUID(), thief)) {
                        com.catadmirer.infuse.util.Vanish.hide(player, other);
                    }
                }
            }
        });

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            Infuse plugin = Infuse.getInstance();

            plugin.hits().removeTarget(handler.getPlayer().getUUID());
            plugin.data().saveCooldowns(com.catadmirer.infuse.managers.CooldownManager.snapshot());
        });
    }

    /**
     * Equips the effect of a potion the player just used. Slot 1 by default, slot 2 while sneaking;
     * if the chosen slot is taken the other one is used (draining whatever was in it).
     */
    public static void equipFromPotion(ServerPlayer player, ItemStack stack, String preferredSlot) {
        Infuse plugin = Infuse.getInstance();

        InfuseEffect effect = InfuseEffect.getEffect(stack);
        if (effect == null) return;

        String otherSlot = preferredSlot.equals("1") ? "2" : "1";

        var result = plugin.effects().equipEffect(player, effect, preferredSlot, false);

        if (result.type() == com.catadmirer.infuse.managers.EffectManager.EquipResultType.FAIL) {
            // Chosen slot is taken: free the other slot and use that one
            if (plugin.data().getEffect(player.getUUID(), otherSlot) != null) {
                var drained = plugin.effects().drainEffect(player, otherSlot);
                if (drained.type() != com.catadmirer.infuse.managers.EffectManager.EquipResultType.SUCCESS) {
                    return;
                }
            }

            result = plugin.effects().equipEffect(player, effect, otherSlot, false);
        }

        if (result.type() != com.catadmirer.infuse.managers.EffectManager.EquipResultType.SUCCESS) {
            return;
        }

        Message message = new Message(Message.MessageType.EFFECT_EQUIPPED);
        message.applyPlaceholder("effect_name", effect.getName());
        player.sendSystemMessage(message.toComponent());

        stack.shrink(1);
        player.getInventory().setChanged();
        player.containerMenu.broadcastChanges();
    }

    /** Drops equipped effects (and optionally a head) when a player dies. */
    private static void handleDeathDrops(Infuse plugin, ServerPlayer player, net.minecraft.world.damagesource.DamageSource source) {
        try {
            boolean pvp = source.getEntity() instanceof ServerPlayer killer && killer != player;

            if (!pvp && !plugin.config().dropOnNaturalDeath()) {
                return;
            }

            if (plugin.config().playerHeadDrops()) {
                ItemStack head = new ItemStack(net.minecraft.world.item.Items.PLAYER_HEAD);
                head.set(net.minecraft.core.component.DataComponents.PROFILE,
                    net.minecraft.world.item.component.ResolvableProfile.createResolved(player.getGameProfile()));
                player.drop(head, false, net.minecraft.util.Prediction.SERVER_ONLY);
            }

            String mode = plugin.config().effectDrops().toLowerCase();

            switch (mode) {
                case "random" -> {
                    String slot = Math.random() > 0.5 ? "1" : "2";
                    if (dropSlot(player, slot) == null) {
                        dropSlot(player, slot.equals("1") ? "2" : "1");
                    }
                }
                case "prefer_1" -> {
                    if (dropSlot(player, "1") == null) dropSlot(player, "2");
                }
                case "prefer_2" -> {
                    if (dropSlot(player, "2") == null) dropSlot(player, "1");
                }
                case "only_1" -> dropSlot(player, "1");
                case "only_2" -> dropSlot(player, "2");
                case "both" -> {
                    dropSlot(player, "1");
                    dropSlot(player, "2");
                }
                default -> {
                    // "none" and unknown values drop nothing
                }
            }
        } catch (Throwable t) {
            Infuse.LOGGER.error("Effect drop on death failed for {}", player.getName().getString(), t);
        }
    }

    private static Object dropSlot(ServerPlayer player, String slot) {
        var result = Infuse.getInstance().effects().dropEffect(player, slot);

        return result.type() == com.catadmirer.infuse.managers.EffectManager.EquipResultType.SUCCESS
            ? result.effect()
            : null;
    }

    /** Runs the active ability of the given slot and reports the usual feedback messages. */
    public static void activateSlot(ServerPlayer player, String slot) {        Infuse plugin = Infuse.getInstance();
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
