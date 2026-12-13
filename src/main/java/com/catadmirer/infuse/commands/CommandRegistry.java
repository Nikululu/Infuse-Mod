package com.catadmirer.infuse.commands;

import com.catadmirer.infuse.Infuse;
import com.catadmirer.infuse.effects.InfuseEffect;
import com.catadmirer.infuse.listeners.FabricListeners;
import com.catadmirer.infuse.managers.CooldownManager;
import com.catadmirer.infuse.text.Message;
import com.catadmirer.infuse.text.MiniMessage;
import com.catadmirer.infuse.util.Permissions;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * All Infuse commands.
 *
 * <p>Minecraft 26.4 only accepts its own serializable argument types and permission predicates, so
 * arguments use {@link StringArgument}/{@link EntityArgument}/{@link IntegerArgument} and every
 * permission check happens inside the command body.</p>
 */
public final class CommandRegistry {
    private CommandRegistry() {
    }

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            registerInfuse(dispatcher);
            registerAbilityCommands(dispatcher);
            registerTrustCommands(dispatcher);
            registerUtilityCommands(dispatcher);
        });
    }

    private static void registerInfuse(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("infuse")
            .executes(context -> help(context.getSource()))
            .then(Commands.literal("help").executes(context -> help(context.getSource())))
            .then(Commands.literal("gui").executes(context -> {
                ServerPlayer player = requirePlayer(context.getSource());
                if (player == null) return 0;

                com.catadmirer.infuse.inventories.CraftingGui.openBrowser(player);
                return 1;
            }))
            .then(Commands.literal("reload").executes(context -> {
                if (!guard(context.getSource(), "infuse.commands.infuse.reload", false)) return 0;
                return reload(context.getSource());
            }))
            .then(Commands.literal("recipes").executes(context -> {
                if (!guard(context.getSource(), "infuse.commands.infuse.recipes", true)) return 0;
                return recipes(context.getSource());
            }))
            .then(Commands.literal("reroll")
                .executes(context -> {
                    if (!guard(context.getSource(), "infuse.commands.infuse.reroll", false)) return 0;
                    ServerPlayer player = requirePlayer(context.getSource());
                    return player == null ? 0 : reroll(context.getSource(), player);
                })
                .then(Commands.argument("target", EntityArgument.player()).executes(context -> {
                    if (!guard(context.getSource(), "infuse.commands.infuse.reroll", false)) return 0;
                    return reroll(context.getSource(), EntityArgument.getPlayer(context, "target"));
                })))
            .then(Commands.literal("giveEffect")
                .then(Commands.argument("target", EntityArgument.player())
                    .then(Commands.argument("effect", StringArgument.word())
                        .executes(context -> {
                            if (!guard(context.getSource(), "infuse.commands.infuse.giveEffect", false)) return 0;
                            return giveEffect(context.getSource(),
                                EntityArgument.getPlayer(context, "target"),
                                StringArgument.getString(context, "effect"));
                        }))))
            .then(Commands.literal("setEffect")
                .then(Commands.argument("target", EntityArgument.player())
                    .then(Commands.argument("effect", StringArgument.word())
                        .then(Commands.argument("slot", IntegerArgument.integer(1, 2))
                            .executes(context -> {
                                if (!guard(context.getSource(), "infuse.commands.infuse.setEffect", false)) return 0;
                                return setEffect(context.getSource(),
                                    EntityArgument.getPlayer(context, "target"),
                                    StringArgument.getString(context, "effect"),
                                    String.valueOf(IntegerArgument.getInteger(context, "slot")));
                            })))))
            .then(Commands.literal("clearEffects")
                .executes(context -> {
                    if (!guard(context.getSource(), "infuse.commands.infuse.clearEffects", false)) return 0;
                    ServerPlayer player = requirePlayer(context.getSource());
                    return player == null ? 0 : clearEffects(context.getSource(), player);
                })
                .then(Commands.argument("target", EntityArgument.player()).executes(context -> {
                    if (!guard(context.getSource(), "infuse.commands.infuse.clearEffects", false)) return 0;
                    return clearEffects(context.getSource(), EntityArgument.getPlayer(context, "target"));
                })))
            .then(Commands.literal("getTrusted")
                .executes(context -> {
                    if (!guard(context.getSource(), "infuse.commands.infuse.getTrusted", true)) return 0;
                    ServerPlayer player = requirePlayer(context.getSource());
                    return player == null ? 0 : getTrusted(context.getSource(), player);
                })
                .then(Commands.argument("target", EntityArgument.player()).executes(context -> {
                    if (!guard(context.getSource(), "infuse.commands.infuse.getTrusted", true)) return 0;
                    return getTrusted(context.getSource(), EntityArgument.getPlayer(context, "target"));
                })))
            .then(Commands.literal("cooldown")
                .executes(context -> {
                    if (!guard(context.getSource(), "infuse.commands.infuse.cooldown", false)) return 0;
                    ServerPlayer player = requirePlayer(context.getSource());
                    return player == null ? 0 : resetCooldowns(context.getSource(), player);
                })
                .then(Commands.argument("target", EntityArgument.player()).executes(context -> {
                    if (!guard(context.getSource(), "infuse.commands.infuse.cooldown", false)) return 0;
                    return resetCooldowns(context.getSource(), EntityArgument.getPlayer(context, "target"));
                })))
            .then(Commands.literal("controls")
                .executes(context -> {
                    if (!guard(context.getSource(), "infuse.commands.infuse.controls", true)) return 0;
                    return controls(context.getSource(), null);
                })
                .then(Commands.argument("mode", StringArgument.word()).executes(context -> {
                    if (!guard(context.getSource(), "infuse.commands.infuse.controls", true)) return 0;
                    return controls(context.getSource(), StringArgument.getString(context, "mode"));
                })))
            .then(Commands.literal("selftest")
                .executes(context -> selfTest(context.getSource(), null))
                .then(Commands.argument("target", EntityArgument.player()).executes(context ->
                    selfTest(context.getSource(), EntityArgument.getPlayer(context, "target")))))
        );
    }

    private static void registerAbilityCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("lspark").executes(context -> {
            if (!guard(context.getSource(), "infuse.commands.spark", true)) return 0;
            return spark(context.getSource(), "1");
        }));

        dispatcher.register(Commands.literal("rspark").executes(context -> {
            if (!guard(context.getSource(), "infuse.commands.spark", true)) return 0;
            return spark(context.getSource(), "2");
        }));

        dispatcher.register(Commands.literal("ldrain").executes(context -> {
            if (!guard(context.getSource(), "infuse.commands.drain", true)) return 0;
            return drain(context.getSource(), "1");
        }));

        dispatcher.register(Commands.literal("rdrain").executes(context -> {
            if (!guard(context.getSource(), "infuse.commands.drain", true)) return 0;
            return drain(context.getSource(), "2");
        }));

        dispatcher.register(Commands.literal("swap").executes(context -> {
            if (!guard(context.getSource(), "infuse.commands.swap", true)) return 0;
            return swap(context.getSource());
        }));

        dispatcher.register(Commands.literal("controls")
            .executes(context -> {
                if (!guard(context.getSource(), "infuse.commands.infuse.controls", true)) return 0;
                return controls(context.getSource(), null);
            })
            .then(Commands.argument("mode", StringArgument.word()).executes(context -> {
                if (!guard(context.getSource(), "infuse.commands.infuse.controls", true)) return 0;
                return controls(context.getSource(), StringArgument.getString(context, "mode"));
            })));
    }

    private static void registerTrustCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("trust")
            .then(Commands.argument("player", EntityArgument.player()).executes(context -> {
                if (!guard(context.getSource(), "infuse.commands.trust", true)) return 0;
                return trust(context.getSource(), EntityArgument.getPlayer(context, "player"), true);
            })));

        dispatcher.register(Commands.literal("untrust")
            .then(Commands.argument("player", EntityArgument.player()).executes(context -> {
                if (!guard(context.getSource(), "infuse.commands.trust", true)) return 0;
                return trust(context.getSource(), EntityArgument.getPlayer(context, "player"), false);
            })));
    }

    private static void registerUtilityCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("recipes")
            .executes(context -> recipes(context.getSource())));

        dispatcher.register(Commands.literal("cleareffects")
            .then(Commands.argument("target", EntityArgument.player()).executes(context -> {
                if (!guard(context.getSource(), "infuse.commands.infuse.clearEffects", false)) return 0;
                return clearEffects(context.getSource(), EntityArgument.getPlayer(context, "target"));
            })));

        dispatcher.register(Commands.literal("draw")
            .then(Commands.argument("x1", IntegerArgument.integer())
                .then(Commands.argument("y1", IntegerArgument.integer())
                    .then(Commands.argument("z1", IntegerArgument.integer())
                        .then(Commands.argument("x2", IntegerArgument.integer())
                            .then(Commands.argument("y2", IntegerArgument.integer())
                                .then(Commands.argument("z2", IntegerArgument.integer())
                                    .executes(context -> {
                                        if (!guard(context.getSource(), "infuse.commands.draw", true)) return 0;
                                        return draw(context.getSource(), context, 5);
                                    })
                                    .then(Commands.argument("count", IntegerArgument.integer(1, 50))
                                        .executes(context -> {
                                            if (!guard(context.getSource(), "infuse.commands.draw", true)) return 0;
                                            return draw(context.getSource(), context,
                                                IntegerArgument.getInteger(context, "count"));
                                        })))))))));
    }

    //
    // Helpers
    //

    private static boolean guard(CommandSourceStack source, String node, boolean defaultValue) {
        if (Permissions.check(source, node, defaultValue)) return true;

        source.sendFailure(new Message(Message.MessageType.ERROR_NOT_OP).toComponent());
        return false;
    }

    private static ServerPlayer requirePlayer(CommandSourceStack source) {
        ServerPlayer player = source.getPlayer();

        if (player == null) {
            source.sendFailure(new Message(Message.MessageType.ERROR_NOT_PLAYER).toComponent());
        }

        return player;
    }

    private static InfuseEffect findEffect(String key) {
        String normalized = key.contains(":") ? key : "infuse:" + key;
        return InfuseEffect.getEffect(net.minecraft.resources.Identifier.parse(normalized));
    }

    //
    // Implementations
    //

    private static int help(CommandSourceStack source) {
        Message message = new Message(Message.MessageType.INFUSE_HELP);
        message.rawLines().forEach(line -> source.sendSuccess(() -> MiniMessage.deserialize(line), false));
        return 1;
    }

    private static int reload(CommandSourceStack source) {
        Infuse plugin = Infuse.getInstance();

        plugin.config().load();
        plugin.config().applyUpdates();
        plugin.config().translator().invalidate();
        plugin.recipes().reload();

        source.sendSuccess(() -> Message.toComponent("<green>Infuse reloaded."), true);
        return 1;
    }

    private static int recipes(CommandSourceStack source) {
        Infuse plugin = Infuse.getInstance();

        source.sendSuccess(() -> Message.toComponent(
            "<dark_gray>>----------< <b><dark_purple>Infuse<gold>SMP<dark_gray> >----------<"), false);

        var recipes = plugin.recipes().recipes();
        if (recipes.isEmpty()) {
            source.sendSuccess(() -> new Message(Message.MessageType.RECIPE_NOT_FOUND).toComponent(), false);
            return 0;
        }

        for (var recipe : recipes) {
            String ingredients = recipe.ingredients().values().stream()
                .map(item -> item.getName(new net.minecraft.world.item.ItemStack(item)).getString())
                .collect(java.util.stream.Collectors.joining(", "));

            source.sendSuccess(() -> Message.toComponent(
                "<white>" + recipe.effect().getName().toString() + "<dark_gray>: <gray>" + ingredients), false);
        }

        return 1;
    }

    private static int reroll(CommandSourceStack source, ServerPlayer player) {
        Infuse plugin = Infuse.getInstance();
        plugin.effects().removeEffects(player);
        plugin.effects().giveJoinEffect(player);

        source.sendSuccess(() -> Message.toComponent(
            "<green>Effects rerolled for " + player.getName().getString()), true);
        return 1;
    }

    private static int giveEffect(CommandSourceStack source, ServerPlayer player, String effectKey) {
        InfuseEffect effect = findEffect(effectKey);
        if (effect == null) {
            source.sendFailure(new Message(Message.MessageType.INFUSE_INVALID_PARAM).toComponent());
            return 0;
        }

        var item = effect.createItem();
        if (!player.getInventory().add(item)) {
            player.drop(item, false, net.minecraft.util.Prediction.SERVER_ONLY);
        }

        Message message = new Message(Message.MessageType.INFUSE_GIVEEFFECT_SUCCESS);
        message.applyPlaceholder("effect_color", "");
        message.applyPlaceholder("effect_name", effect.getName());
        source.sendSuccess(() -> message.toComponent(), true);
        return 1;
    }

    private static int setEffect(CommandSourceStack source, ServerPlayer player, String effectKey, String slot) {
        InfuseEffect effect = findEffect(effectKey);
        if (effect == null) {
            source.sendFailure(new Message(Message.MessageType.INFUSE_INVALID_PARAM).toComponent());
            return 0;
        }

        Infuse.getInstance().effects().setEffect(player, effect, slot);

        Message message = new Message(Message.MessageType.INFUSE_SETEFFECT_SUCCESS);
        message.applyPlaceholder("slot", slot);
        message.applyPlaceholder("player_name", player.getName().getString());
        message.applyPlaceholder("effect_name", effect.getName());
        source.sendSuccess(() -> message.toComponent(), true);
        return 1;
    }

    private static int clearEffects(CommandSourceStack source, ServerPlayer player) {
        Infuse.getInstance().effects().removeEffects(player);

        Message message = new Message(Message.MessageType.INFUSE_CLEAREFFECTS_SUCCESS);
        message.applyPlaceholder("player_name", player.getName().getString());
        source.sendSuccess(() -> message.toComponent(), true);
        return 1;
    }

    private static int getTrusted(CommandSourceStack source, ServerPlayer player) {
        Set<UUID> trusted = Infuse.getInstance().trust().getTrusted(player.getUUID());

        if (trusted.isEmpty()) {
            source.sendSuccess(() -> Message.toComponent(
                "<gray>" + player.getName().getString() + " does not trust anyone."), false);
            return 1;
        }

        source.sendSuccess(() -> Message.toComponent("<gray>" + player.getName().getString() + " trusts:"), false);
        for (UUID uuid : trusted) {
            source.sendSuccess(() -> Message.toComponent("<dark_gray>- <white>" + uuid), false);
        }

        return 1;
    }

    private static int resetCooldowns(CommandSourceStack source, ServerPlayer player) {
        CooldownManager.removeAllCooldowns(player.getUUID());

        Message message = new Message(Message.MessageType.INFUSE_COOLDOWN_SUCCESS);
        message.applyPlaceholder("player_name", player.getName().getString());
        source.sendSuccess(() -> message.toComponent(), true);
        return 1;
    }

    private static int controls(CommandSourceStack source, String mode) {
        ServerPlayer player = requirePlayer(source);
        if (player == null) return 0;

        Infuse plugin = Infuse.getInstance();

        if (mode == null) {
            Message message = new Message(Message.MessageType.CONTROL_MODE_NOTIFY);
            message.applyPlaceholder("control_mode", plugin.data().getControlMode(player.getUUID()));
            player.sendSystemMessage(message.toComponent());
            player.sendSystemMessage(Message.toComponent(
                "<gray>Ability key: <white>Options -> Controls -> Key Binds -> \"Swap Item With Off Hand\" <gray>(default <white>F</white>)"));
            player.sendSystemMessage(Message.toComponent(
                "<gray>Deutsch: <white>Optionen -> Steuerung -> Tastenbelegung -> Spielmechanik -> "
                + "\"Gegenstand mit Zweithand tauschen\" <gray>(Standard <white>F</white>)"));
            return 1;
        }

        if (!mode.equals("offhand") && !mode.equals("command")) {
            player.sendSystemMessage(new Message(Message.MessageType.CONTROLS_INVALID_PARAM).toComponent());
            return 0;
        }

        plugin.data().setControlMode(player.getUUID(), mode);

        Message message = new Message(Message.MessageType.INFUSE_CONTROLS_SUCCESS);
        message.applyPlaceholder("control_mode", mode);
        player.sendSystemMessage(message.toComponent());
        return 1;
    }

    private static int spark(CommandSourceStack source, String slot) {
        ServerPlayer player = requirePlayer(source);
        if (player == null) return 0;

        FabricListeners.activateSlot(player, slot);
        return 1;
    }

    private static int drain(CommandSourceStack source, String slot) {
        ServerPlayer player = requirePlayer(source);
        if (player == null) return 0;

        Infuse.getInstance().effects().drainEffect(player, slot);
        return 1;
    }

    private static int swap(CommandSourceStack source) {
        ServerPlayer player = requirePlayer(source);
        if (player == null) return 0;

        Infuse plugin = Infuse.getInstance();
        InfuseEffect left = plugin.data().getEffect(player.getUUID(), "1");
        InfuseEffect right = plugin.data().getEffect(player.getUUID(), "2");

        if (left == null && right == null) {
            player.sendSystemMessage(new Message(Message.MessageType.SWAP_NO_EFFECTS).toComponent());
            return 0;
        }

        if (left != null) plugin.effects().unequipEffect(player, "1");
        if (right != null) plugin.effects().unequipEffect(player, "2");

        if (left != null) plugin.effects().setEffect(player, left, "2");
        if (right != null) plugin.effects().setEffect(player, right, "1");

        player.sendSystemMessage(new Message(Message.MessageType.SWAP_SUCCESS).toComponent());
        return 1;
    }

    private static int trust(CommandSourceStack source, ServerPlayer target, boolean add) {
        ServerPlayer player = requirePlayer(source);
        if (player == null) return 0;

        if (target == player) {
            player.sendSystemMessage(new Message(Message.MessageType.TRUST_SELF).toComponent());
            return 0;
        }

        Infuse plugin = Infuse.getInstance();
        boolean alreadyTrusted = plugin.trust().isTrusted(player.getUUID(), target.getUUID());

        if (add) {
            if (alreadyTrusted) {
                Message message = new Message(Message.MessageType.TRUST_ALREADY_TRUSTED);
                message.applyPlaceholder("target", target.getName().getString());
                player.sendSystemMessage(message.toComponent());
                return 1;
            }

            plugin.trust().addTrust(player.getUUID(), target.getUUID());

            Message message = new Message(Message.MessageType.TRUST_ADDED);
            message.applyPlaceholder("target", target.getName().getString());
            player.sendSystemMessage(message.toComponent());
            return 1;
        }

        if (!alreadyTrusted) {
            Message message = new Message(Message.MessageType.TRUST_NOT_TRUSTED);
            message.applyPlaceholder("target", target.getName().getString());
            player.sendSystemMessage(message.toComponent());
            return 1;
        }

        plugin.trust().removeTrust(player.getUUID(), target.getUUID());

        Message message = new Message(Message.MessageType.TRUST_REMOVED);
        message.applyPlaceholder("target", target.getName().getString());
        player.sendSystemMessage(message.toComponent());
        return 1;
    }

    private static int selfTest(CommandSourceStack source, ServerPlayer target) {
        if (!guard(source, "infuse.commands.infuse.selftest", false)) return 0;

        var results = SelfTest.run(target);
        int failed = SelfTest.report(results);

        source.sendSuccess(() -> Message.toComponent("<dark_gray>[<dark_purple>Infuse<dark_gray>] <gray>self test: <white>"
            + results.size() + " checks, <green>" + (results.size() - failed) + " passed<gray>, <red>" + failed + " failed"), false);

        for (var result : results) {
            String color = result.passed() ? "<green>PASS " : "<red>FAIL ";
            source.sendSuccess(() -> Message.toComponent(color + result.name()
                + (result.detail().isEmpty() ? "" : " <dark_gray>- <gray>" + result.detail())), false);
        }

        return failed == 0 ? 1 : 0;
    }

    private static int draw(CommandSourceStack source, CommandContext<CommandSourceStack> context, int count) {        ServerPlayer player = requirePlayer(source);
        if (player == null) return 0;
        if (!(player.level() instanceof ServerLevel level)) return 0;

        Vec3 start = new Vec3(
            IntegerArgument.getInteger(context, "x1"),
            IntegerArgument.getInteger(context, "y1"),
            IntegerArgument.getInteger(context, "z1"));

        Vec3 end = new Vec3(
            IntegerArgument.getInteger(context, "x2"),
            IntegerArgument.getInteger(context, "y2"),
            IntegerArgument.getInteger(context, "z2"));

        com.catadmirer.infuse.managers.ParticleManager.drawLine(level, start, end, count);
        return 1;
    }
}
