package com.catadmirer.infuse.commands;

import com.catadmirer.infuse.Infuse;
import com.catadmirer.infuse.effects.InfuseEffect;
import com.catadmirer.infuse.managers.CooldownManager;
import com.catadmirer.infuse.managers.RecipeManager;
import com.catadmirer.infuse.text.Message;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Server-side self test. Exercises the effect registry, the recipe files, the item format, the
 * cooldown store and the trust list, and - when a player is supplied - the equip/activate/drain
 * cycle. Every check is written to the server log so it can be verified from the console.
 */
public final class SelfTest {
    public record Result(String name, boolean passed, String detail) {
        @Override
        public String toString() {
            return (passed ? "PASS " : "FAIL ") + name + (detail.isEmpty() ? "" : " - " + detail);
        }
    }

    private SelfTest() {
    }

    public static List<Result> run(ServerPlayer player) {
        List<Result> results = new ArrayList<>();
        Infuse plugin = Infuse.getInstance();

        try {
            checkRegistry(results);
            checkRecipes(results);
            checkItemFormat(results);
            checkConfig(results);
            checkLanguage(results);
            checkCooldowns(results);
            checkTrust(results);
            checkEffectStorage(results);

            if (player != null) {
                checkEquipCycle(results, player);
                checkEverySpark(results, player);
            }
        } catch (Throwable t) {
            results.add(new Result("self test aborted", false, t.toString()));
            Infuse.LOGGER.error("Self test aborted", t);
        }

        return results;
    }

    private static void checkRegistry(List<Result> results) {
        int regular = 0;
        int augmented = 0;

        for (InfuseEffect effect : InfuseEffect.getRegisteredEffects()) {
            if (effect.isAugmented()) {
                augmented++;
            } else {
                regular++;
            }
        }

        results.add(new Result("effect registry", regular == 15 && augmented == 15,
            regular + " regular + " + augmented + " augmented (expected 15/15)"));

        boolean idsUnique = InfuseEffect.getRegisteredEffects().stream()
            .filter(effect -> !effect.isAugmented())
            .map(InfuseEffect::getId)
            .distinct()
            .count() == 15;

        results.add(new Result("effect ids unique", idsUnique, ""));
    }

    private static void checkRecipes(List<Result> results) {
        RecipeManager recipes = Infuse.getInstance().recipes();
        List<RecipeManager.Recipe> parsed = recipes.recipes();

        results.add(new Result("recipes parsed", parsed.size() == 15,
            parsed.size() + " of 15 recipes valid"));

        // Round trip: build a grid from each recipe definition and match it again
        int matches = 0;
        StringBuilder missing = new StringBuilder();
        String firstFailure = "";

        for (RecipeManager.Recipe recipe : parsed) {
            ItemStack[] grid = gridFor(recipe);
            RecipeManager.Recipe found = recipes.find(grid);

            if (found != null && found.effect().equals(recipe.effect())) {
                matches++;
            } else {
                missing.append(recipe.effect()).append(' ');

                if (firstFailure.isEmpty()) {
                    firstFailure = describe(recipe, grid, found);
                }
            }
        }

        results.add(new Result("recipe matching", matches == parsed.size(),
            matches + " of " + parsed.size() + " grids matched "
                + (missing.isEmpty() ? "" : "failed: " + missing + "| " + firstFailure)));

        // Vanilla recipes power the recipe book and recipe viewers like JEI
        int registered = 0;
        StringBuilder notRegistered = new StringBuilder();

        for (RecipeManager.Recipe recipe : parsed) {
            var key = net.minecraft.resources.ResourceKey.create(
                net.minecraft.core.registries.Registries.RECIPE,
                net.minecraft.resources.Identifier.parse("infuse:" + recipe.effect().getPlainKey()));

            if (Infuse.getInstance().server().getRecipeManager().byKey(key).isPresent()) {
                registered++;
            } else {
                notRegistered.append(recipe.effect().getPlainKey()).append(' ');
            }
        }

        results.add(new Result("vanilla recipes for JEI", registered == parsed.size(),
            registered + " of " + parsed.size() + " registered "
                + (notRegistered.isEmpty() ? "" : "missing: " + notRegistered)));
    }

    /** Human readable dump of the first recipe that failed to match. */
    private static String describe(RecipeManager.Recipe recipe, ItemStack[] grid, RecipeManager.Recipe found) {
        StringBuilder shape = new StringBuilder();
        for (char c : recipe.shape()) {
            shape.append(c == ' ' ? '.' : c);
        }

        StringBuilder items = new StringBuilder();
        for (int i = 0; i < 9; i++) {
            items.append(i).append('=').append(grid[i].isEmpty() ? "empty" : grid[i].getItem()).append(' ');
        }

        StringBuilder expected = new StringBuilder();
        recipe.ingredients().forEach((label, item) -> expected.append(label).append("->")
            .append(item).append(' '));

        return recipe.effect() + " shape=" + shape + " ingredients=[" + expected + "] grid=[" + items
            + "] found=" + (found == null ? "none" : found.effect());
    }

    /** Builds the 3x3 crafting grid that the recipe expects. */
    private static ItemStack[] gridFor(RecipeManager.Recipe recipe) {
        ItemStack[] grid = new ItemStack[9];
        char[] shape = recipe.shape();

        for (int i = 0; i < 9; i++) {
            var ingredient = recipe.ingredients().get(shape[i]);
            grid[i] = ingredient == null ? ItemStack.EMPTY : new ItemStack(ingredient);
        }

        return grid;
    }

    private static void checkItemFormat(List<Result> results) {
        int roundTrips = 0;
        StringBuilder broken = new StringBuilder();

        for (InfuseEffect effect : InfuseEffect.getRegisteredEffects()) {
            ItemStack item = effect.createItem();
            InfuseEffect resolved = InfuseEffect.getEffect(item);

            boolean ok = item.is(Items.POTION)
                && resolved != null
                && resolved.equals(effect)
                && item.get(DataComponents.CUSTOM_NAME) != null;

            if (ok) {
                roundTrips++;
            } else {
                broken.append(effect).append(' ');
            }
        }

        int expected = InfuseEffect.getRegisteredEffects().size();

        results.add(new Result("effect items round-trip", roundTrips == expected,
            roundTrips + " of " + expected + " items resolved back " + (broken.isEmpty() ? "" : "failed: " + broken)));
    }

    private static void checkConfig(List<Result> results) {
        com.catadmirer.infuse.config.MainConfig config = Infuse.getInstance().config();
        StringBuilder invalid = new StringBuilder();

        for (InfuseEffect effect : InfuseEffect.getRegisteredEffects()) {
            if (config.duration(effect) <= 0 || config.cooldown(effect) <= 0) {
                invalid.append(effect).append(' ');
            }
        }

        results.add(new Result("effect timing config", invalid.isEmpty(),
            invalid.isEmpty() ? "durations and cooldowns set" : "missing: " + invalid));

        boolean craftLimits = InfuseEffect.getRegisteredEffects().stream()
            .allMatch(effect -> config.getCraftLimit(effect) >= 0);

        results.add(new Result("craft limits", craftLimits, ""));
        results.add(new Result("ritual duration", config.ritualDuration() > 0, config.ritualDuration() + "s"));
    }

    private static void checkLanguage(List<Result> results) {
        try {
            Message help = new Message(Message.MessageType.INFUSE_HELP);
            List<String> lines = help.rawLines();

            boolean ok = !lines.isEmpty() && lines.get(0).contains("Infuse");
            results.add(new Result("locale en_US", ok, lines.size() + " help lines"));
        } catch (RuntimeException e) {
            results.add(new Result("locale en_US", false, e.getMessage()));
        }

        try {
            Message broadcast = new Message(Message.MessageType.EFFECT_BROADCAST);
            broadcast.applyPlaceholder("player", "TestBot");
            broadcast.applyPlaceholder("item", "Test Effect");
            broadcast.applyPlaceholder("x", 0);
            broadcast.applyPlaceholder("y", 64);
            broadcast.applyPlaceholder("z", 0);
            broadcast.applyPlaceholder("dimension", "Overworld");
            broadcast.toComponent();

            results.add(new Result("placeholders", true, ""));
        } catch (RuntimeException e) {
            results.add(new Result("placeholders", false, e.getMessage()));
        }
    }

    private static void checkCooldowns(List<Result> results) {
        UUID probe = UUID.randomUUID();

        CooldownManager.setTimes(probe, "selftest_1", 10, 5);

        boolean active = CooldownManager.isEffectActive(probe, "selftest_1");
        boolean cooling = CooldownManager.isOnCooldown(probe, "selftest_1");
        long durationLeft = CooldownManager.getEffectTimeLeft(probe, "selftest_1");

        CooldownManager.removeAllCooldowns(probe);

        results.add(new Result("cooldown store", active && cooling && durationLeft > 0,
            "active=" + active + " cooling=" + cooling + " left=" + durationLeft + "ms"));
        results.add(new Result("cooldown cleanup", !CooldownManager.isOnCooldown(probe, "selftest_1"), ""));
    }

    /**
     * Regression test: removing an equipped effect must really delete it from the player data
     * (nested YAML sections used to survive the delete, so the action bar kept the old effect).
     */
    private static void checkEffectStorage(List<Result> results) {
        Infuse plugin = Infuse.getInstance();
        UUID owner = UUID.randomUUID();
        InfuseEffect effect = InfuseEffect.getEffect(net.minecraft.resources.Identifier.parse("infuse:strength"));

        if (effect == null) {
            results.add(new Result("equipped effect storage", false, "strength effect missing"));
            return;
        }

        try {
            plugin.data().setEffect(owner, "1", effect);
            boolean stored = effect.equals(plugin.data().getEffect(owner, "1"));

            plugin.data().removeEffect(owner, "1");
            boolean cleared = plugin.data().getEffect(owner, "1") == null;

            results.add(new Result("equipped effect storage", stored && cleared,
                "stored=" + stored + " removed=" + cleared));
        } catch (RuntimeException e) {
            results.add(new Result("equipped effect storage", false, e.getMessage()));
        } finally {
            plugin.data().removeEffect(owner, "1");
            plugin.data().save();
        }
    }

    private static void checkTrust(List<Result> results) {        UUID owner = UUID.randomUUID();
        UUID friend = UUID.randomUUID();
        Infuse plugin = Infuse.getInstance();

        try {
            plugin.trust().addTrust(owner, friend);
            boolean added = plugin.trust().getTrusted(owner).contains(friend);

            plugin.trust().removeTrust(owner, friend);
            boolean removed = !plugin.trust().getTrusted(owner).contains(friend);

            results.add(new Result("trust store", added && removed, "added=" + added + " removed=" + removed));
        } catch (RuntimeException e) {
            results.add(new Result("trust store", false, e.getMessage()));
        } finally {
            plugin.trust().setTrusted(owner, java.util.Set.of());
            plugin.data().setTrusted(owner, java.util.Set.of());
        }
    }

    /** Equips, activates and drains an effect on a real player, then restores their state. */
    private static void checkEquipCycle(List<Result> results, ServerPlayer player) {
        Infuse plugin = Infuse.getInstance();

        InfuseEffect previous1 = plugin.data().getEffect(player.getUUID(), "1");
        InfuseEffect previous2 = plugin.data().getEffect(player.getUUID(), "2");

        InfuseEffect test = InfuseEffect.getEffect(net.minecraft.resources.Identifier.parse("infuse:strength"));
        if (test == null) {
            results.add(new Result("equip cycle", false, "strength effect missing"));
            return;
        }

        try {
            var equip = plugin.effects().setEffect(player, test, "1");
            InfuseEffect stored = plugin.data().getEffect(player.getUUID(), "1");

            results.add(new Result("equip effect", equip.type() == com.catadmirer.infuse.managers.EffectManager.EquipResultType.SUCCESS
                && test.equals(stored), "stored=" + stored));

            CooldownManager.removeAllCooldowns(player.getUUID());
            test.activateSpark(player, "1");

            boolean cooling = CooldownManager.isOnCooldown(player.getUUID(), "strength_1");
            results.add(new Result("activate spark", cooling, "cooldown started=" + cooling));

            // Second activation must not reset the running cooldown
            long before = CooldownManager.getCooldownTimeLeft(player.getUUID(), "strength_1");
            test.activateSpark(player, "1");
            long after = CooldownManager.getCooldownTimeLeft(player.getUUID(), "strength_1");

            results.add(new Result("cooldown respected", after <= before, before + " -> " + after));

            ItemStack emptyProbe = new ItemStack(Items.POTION);
            results.add(new Result("foreign item ignored", InfuseEffect.getEffect(emptyProbe) == null, ""));

            var drain = plugin.effects().drainEffect(player, "1");
            boolean drained = drain.type() == com.catadmirer.infuse.managers.EffectManager.EquipResultType.SUCCESS;
            boolean hasItem = player.getInventory().contains(new ItemStack(Items.POTION));
            boolean slotEmpty = plugin.data().getEffect(player.getUUID(), "1") == null;

            results.add(new Result("drain effect", drained && slotEmpty,
                "drained=" + drained + " slotEmpty=" + slotEmpty + " potionInInventory=" + hasItem));

            // Remove the potion we just added so the player's inventory is unchanged
            for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
                ItemStack stack = player.getInventory().getItem(slot);
                if (InfuseEffect.getEffect(stack) != null) {
                    player.getInventory().setItem(slot, ItemStack.EMPTY);
                }
            }
        } catch (Throwable t) {
            results.add(new Result("equip cycle", false, t.toString()));
            Infuse.LOGGER.error("Equip cycle test failed", t);
        } finally {
            plugin.effects().removeEffects(player);
            CooldownManager.removeAllCooldowns(player.getUUID());

            if (previous1 != null) plugin.effects().setEffect(player, previous1, "1");
            if (previous2 != null) plugin.effects().setEffect(player, previous2, "2");
        }
    }

    /**
     * Equips every registered effect and activates its ability on a real player. This is the only
     * way to prove that all fifteen effects actually run, including their timers and packets.
     */
    private static void checkEverySpark(List<Result> results, ServerPlayer player) {
        Infuse plugin = Infuse.getInstance();

        InfuseEffect previous1 = plugin.data().getEffect(player.getUUID(), "1");
        InfuseEffect previous2 = plugin.data().getEffect(player.getUUID(), "2");
        net.minecraft.world.phys.Vec3 startPosition = player.position();

        List<InfuseEffect> tested = new ArrayList<>();

        try {
            for (InfuseEffect effect : InfuseEffect.getRegisteredEffects()) {
                if (effect.isAugmented()) continue;
                if (tested.stream().anyMatch(other -> other.getId() == effect.getId())) continue;

                tested.add(effect);

                try {
                    plugin.data().setEffect(player.getUUID(), "1", effect);
                    CooldownManager.removeAllCooldowns(player.getUUID());

                    effect.activateSpark(player, "1");

                    boolean started = CooldownManager.isOnCooldown(player.getUUID(), effect.getPlainKey());
                    results.add(new Result("spark " + effect.getPlainKey(), started,
                        started ? "" : "no cooldown started"));
                } catch (Throwable t) {
                    results.add(new Result("spark " + effect.getPlainKey(), false, t.toString()));
                    Infuse.LOGGER.error("Spark test failed for {}", effect.getPlainKey(), t);
                } finally {
                    try {
                        plugin.effects().removeEffects(player);
                    } catch (Throwable t) {
                        Infuse.LOGGER.error("Could not clean up after the spark test", t);
                    }

                    CooldownManager.removeAllCooldowns(player.getUUID());
                    player.teleportTo((net.minecraft.server.level.ServerLevel) player.level(),
                        startPosition.x, startPosition.y, startPosition.z, java.util.Set.of(),
                        player.getYRot(), player.getXRot(), true);
                }
            }

            results.add(new Result("every effect activates", tested.size() == 15,
                tested.size() + " effects tested"));
        } finally {
            plugin.effects().removeEffects(player);

            if (previous1 != null) plugin.effects().setEffect(player, previous1, "1");
            if (previous2 != null) plugin.effects().setEffect(player, previous2, "2");
        }
    }

    /** Writes the report to the log and returns the number of failed checks. */    public static int report(List<Result> results) {
        long passed = results.stream().filter(Result::passed).count();
        long failed = results.size() - passed;

        Infuse.LOGGER.info("=== Infuse self test: {}/{} passed ===", passed, results.size());
        results.forEach(result -> {
            if (result.passed()) {
                Infuse.LOGGER.info("[Infuse self test] {}", result);
            } else {
                Infuse.LOGGER.error("[Infuse self test] {}", result);
            }
        });

        return (int) failed;
    }
}
