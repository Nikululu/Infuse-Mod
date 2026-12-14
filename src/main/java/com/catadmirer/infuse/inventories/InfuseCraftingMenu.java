package com.catadmirer.infuse.inventories;

import com.catadmirer.infuse.Infuse;
import com.catadmirer.infuse.effects.InfuseEffect;
import com.catadmirer.infuse.managers.RecipeManager;
import com.catadmirer.infuse.text.Message;
import com.catadmirer.infuse.text.MiniMessage;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.TooltipDisplay;

/**
 * Brewing stand crafting GUI. Reuses the vanilla 9x6 container menu so no client mod is needed.
 *
 * <pre>
 *   . . . . . . . . .        row 0  frame
 *   . G G G . . . . .        row 1  3x3 grid
 *   . G G G . > [ ] . .      row 2  grid, arrow, result
 *   . G G G . . . . .        row 3
 *   . . . . . . . . .        rows 4-5 frame
 * </pre>
 */
public class InfuseCraftingMenu extends AbstractContainerMenu {
    public static final Component TITLE = Component.literal("Infuse  \u00b7  Effect Crafting");

    /** Grid slots, row-major 3x3. */
    public static final int[] GRID_SLOTS = {10, 11, 12, 19, 20, 21, 28, 29, 30};
    public static final int RESULT_SLOT = 24;
    /** Slots that surround the result and show whether the recipe matches. */
    private static final int[] RESULT_FRAME = {15, 16, 17, 25, 26, 33, 34, 35};
    private static final int ARROW_SLOT = 23;
    private static final int INFO_SLOT = 32;
    private static final int GRID_SIZE = 54;

    private final SimpleContainer container = new SimpleContainer(GRID_SIZE) {
        @Override
        public void setChanged() {
            super.setChanged();

            if (!InfuseCraftingMenu.this.refreshing) {
                InfuseCraftingMenu.this.refreshResult();
            }
        }
    };

    private final ServerPlayer owner;
    private final net.minecraft.server.level.ServerLevel level;
    private final net.minecraft.core.BlockPos stand;
    private InfuseEffect pending;
    private boolean refreshing;
    private boolean decorating;

    public InfuseCraftingMenu(int syncId, Inventory playerInventory, ServerPlayer owner,
                              net.minecraft.server.level.ServerLevel level, net.minecraft.core.BlockPos stand) {
        super(MenuType.GENERIC_9x6, syncId);
        this.owner = owner;
        this.level = level;
        this.stand = stand;

        for (int index = 0; index < GRID_SIZE; index++) {
            int column = index % 9;
            int row = index / 9;
            int x = 8 + column * 18;
            int y = 18 + row * 18;

            if (isGrid(index)) {
                this.addSlot(new Slot(container, index, x, y, Slot.Section.CONTAINER));
            } else if (index == RESULT_SLOT) {
                this.addSlot(new Slot(container, index, x, y, Slot.Section.RESULT) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return false;
                    }

                    @Override
                    public boolean mayPickup(Player player) {
                        // The click handler starts the craft instead
                        return false;
                    }
                });
            } else {
                this.addSlot(new Slot(container, index, x, y, Slot.Section.CONTAINER) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return false;
                    }

                    @Override
                    public boolean mayPickup(Player player) {
                        return false;
                    }
                });
            }
        }

        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                this.addSlot(new Slot(playerInventory, column + row * 9 + 9,
                    8 + column * 18, 140 + row * 18, Slot.Section.INVENTORY));
            }
        }

        for (int column = 0; column < 9; column++) {
            this.addSlot(new Slot(playerInventory, column, 8 + column * 18, 198, Slot.Section.HOTBAR));
        }

        fillDecorations();
    }

    private static boolean isGrid(int index) {
        for (int slot : GRID_SLOTS) {
            if (slot == index) return true;
        }

        return false;
    }

    private static boolean isResultFrame(int index) {
        for (int slot : RESULT_FRAME) {
            if (slot == index) return true;
        }

        return false;
    }

    private static ItemStack pane(DyeColor color) {
        ItemStack stack = new ItemStack(Items.STAINED_GLASS_PANE.pick(color));
        stack.set(DataComponents.TOOLTIP_DISPLAY, new TooltipDisplay(true, false, new java.util.LinkedHashSet<>()));
        return stack;
    }

    private void fillDecorations() {
        decorating = true;
        try {
            ItemStack dark = pane(DyeColor.BLACK);
            ItemStack mid = pane(DyeColor.GRAY);

            for (int index = 0; index < GRID_SIZE; index++) {
                if (isGrid(index) || index == RESULT_SLOT) continue;

                boolean outer = index < 9 || index >= 45 || index % 9 == 0 || index % 9 == 8;
                container.setItem(index, outer ? dark : mid);
            }

            container.setItem(ARROW_SLOT, arrow());
        } finally {
            decorating = false;
        }

        refreshResult();
    }

    private static ItemStack arrow() {
        ItemStack stack = new ItemStack(Items.ARROW);
        stack.set(DataComponents.CUSTOM_NAME, MiniMessage.deserialize("<gray>craft \u2192"));
        stack.set(DataComponents.TOOLTIP_DISPLAY, new TooltipDisplay(true, false, new java.util.LinkedHashSet<>()));
        return stack;
    }

    /** Recomputes the result slot, the frame colours and the info item. */
    public void refreshResult() {
        if (decorating || refreshing) return;

        refreshing = true;
        try {
            ItemStack[] grid = new ItemStack[9];
            for (int i = 0; i < 9; i++) {
                grid[i] = container.getItem(GRID_SLOTS[i]);
            }

            RecipeManager.Recipe recipe = Infuse.getInstance().recipes().find(grid);
            ItemStack result = recipe == null ? ItemStack.EMPTY : recipe.effect().createItem();

            pending = recipe == null ? null : nextVariant(recipe.effect());

            ItemStack current = container.getItem(RESULT_SLOT);
            if (!ItemStack.matches(current, result)) {
                container.setItem(RESULT_SLOT, result);
            }

            updateFrame(recipe != null);
            updateInfo(recipe);
        } finally {
            refreshing = false;
        }
    }

    /** The first potion of each type is the augmented one, as in the original plugin. */
    private InfuseEffect nextVariant(InfuseEffect effect) {
        Infuse plugin = Infuse.getInstance();

        if (plugin.config().allowInfiniteEffects()) {
            return effect.getAugmentedVersion();
        }

        InfuseEffect augmented = effect.getAugmentedVersion();
        int limit = plugin.config().getCraftLimit(augmented);
        int crafted = plugin.data().getExistingCount(augmented);

        return crafted < limit ? augmented : effect;
    }

    private void updateFrame(boolean matched) {
        ItemStack frame = pane(matched ? DyeColor.LIME : DyeColor.RED);

        decorating = true;
        try {
            for (int index : RESULT_FRAME) {
                container.setItem(index, frame);
            }
        } finally {
            decorating = false;
        }
    }

    private void updateInfo(RecipeManager.Recipe recipe) {
        Infuse plugin = Infuse.getInstance();

        if (plugin.craftingQueue().isCrafting(owner.getUUID())) {
            long left = plugin.craftingQueue().remainingSeconds(owner.getUUID());

            ItemStack clock = new ItemStack(Items.CLOCK);
            clock.set(DataComponents.CUSTOM_NAME, MiniMessage.deserialize("<gold>Brewing\u2026 <white>"
                + formatSeconds(left)));
            clock.set(DataComponents.LORE, new ItemLore(java.util.List.of(
                MiniMessage.deserialize("<gray>The potion is ready in " + formatSeconds(left) + "."))));

            decorating = true;
            try {
                container.setItem(INFO_SLOT, clock);
            } finally {
                decorating = false;
            }

            return;
        }

        if (recipe == null) {
            ItemStack hint = new ItemStack(Items.BOOK);
            hint.set(DataComponents.CUSTOM_NAME, MiniMessage.deserialize("<gray>Place the ingredients"));
            hint.set(DataComponents.LORE, new ItemLore(java.util.List.of(
                MiniMessage.deserialize("<dark_gray>Use /recipes to see them."),
                MiniMessage.deserialize("<dark_gray>Shift + right click opens the normal brewing stand."))));

            decorating = true;
            try {
                container.setItem(INFO_SLOT, hint);
            } finally {
                decorating = false;
            }

            return;
        }

        ItemStack info = new ItemStack(Items.EXPERIENCE_BOTTLE);
        info.set(DataComponents.CUSTOM_NAME, MiniMessage.deserialize("<green>" + recipe.effect().getName().toString()));

        int delay = Math.max(0, plugin.config().craftDelaySeconds());
        String delayText = delay == 0 ? "<green>instant" : "<gold>" + formatSeconds(delay);

        info.set(DataComponents.LORE, new ItemLore(java.util.List.of(
            MiniMessage.deserialize("<gray>Click the result to craft"),
            MiniMessage.deserialize("<gray>Brewing time: " + delayText))));

        decorating = true;
        try {
            container.setItem(INFO_SLOT, info);
        } finally {
            decorating = false;
        }
    }

    public static String formatSeconds(long seconds) {
        long minutes = seconds / 60;
        long rest = seconds % 60;
        return String.format("%d:%02d", minutes, rest);
    }

    @Override
    public void clicked(int slotId, int button, ContainerInput input, Player player) {
        if (slotId == RESULT_SLOT) {
            attemptCraft();
            return;
        }

        if (slotId >= 0 && slotId < GRID_SIZE && !isGrid(slotId)) {
            return;
        }

        super.clicked(slotId, button, input, player);
    }

    /** Starts the craft for the current grid contents. */
    private void attemptCraft() {
        if (pending == null) return;

        Infuse plugin = Infuse.getInstance();

        try {
            if (plugin.craftingQueue().isCrafting(owner.getUUID())) {
                long left = plugin.craftingQueue().remainingSeconds(owner.getUUID());
                owner.sendSystemMessage(MiniMessage.deserialize(
                    "<red>You are already brewing something. Ready in " + formatSeconds(left) + "."));
                return;
            }

            InfuseEffect effect = pending;

            // Craft limits
            if (!plugin.config().allowInfiniteEffects()) {
                int limit = plugin.config().getCraftLimit(effect);
                int crafted = plugin.data().getExistingCount(effect);

                if (limit >= 0 && crafted >= limit) {
                    owner.sendSystemMessage(MiniMessage.deserialize(
                        "<red>The maximum number of <white>" + effect.getName().toString() + " <red>has been reached."));
                    return;
                }
            }

            // Consume the ingredients
            for (int index : GRID_SLOTS) {
                ItemStack stack = container.getItem(index);
                if (stack.isEmpty()) continue;

                stack.shrink(1);
                container.setItem(index, stack.isEmpty() ? ItemStack.EMPTY : stack);
            }

            plugin.data().setExistingCount(effect, plugin.data().getExistingCount(effect) + 1);

            int delay = Math.max(0, plugin.config().craftDelaySeconds());

            if (delay == 0) {
                ItemStack item = effect.createItem();
                if (!owner.getInventory().add(item)) {
                    owner.drop(item, false, net.minecraft.util.Prediction.SERVER_ONLY);
                }

                owner.sendSystemMessage(MiniMessage.deserialize(
                    "<green>You crafted <white>" + effect.getName().toString() + "<green>."));
            } else {
                if (!plugin.craftingQueue().start(owner, effect, level, stand)) return;

                owner.sendSystemMessage(MiniMessage.deserialize(
                    "<green>You start brewing <white>" + effect.getName().toString()
                        + "<green>. Ready in <gold>" + formatSeconds(delay) + "<green>."));

                if (plugin.config().regularBroadcast()) {
                    Message message = new Message(Message.MessageType.REGULAR_BROADCAST);
                    message.applyPlaceholder("player", owner.getName().getString());
                    message.applyPlaceholder("item", effect.getName());
                    message.applyPlaceholder("x", owner.blockPosition().getX());
                    message.applyPlaceholder("y", owner.blockPosition().getY());
                    message.applyPlaceholder("z", owner.blockPosition().getZ());
                    message.applyPlaceholder("dimension", dimensionName(owner));

                    plugin.server().getPlayerList().broadcastSystemMessage(message.toComponent(), false);
                }
            }

            owner.closeContainer();
        } catch (Throwable t) {
            Infuse.LOGGER.error("Crafting an Infuse effect failed", t);
            owner.sendSystemMessage(MiniMessage.deserialize("<red>Something went wrong, see the server log."));
        } finally {
            refreshResult();
        }
    }

    static String dimensionName(ServerPlayer player) {
        var dimension = player.level().dimension().identifier();

        return switch (dimension.getPath()) {
            case "overworld" -> "<green><b>Overworld";
            case "the_nether" -> "<dark_red><b>Nether";
            case "the_end" -> "<dark_purple><b>End";
            default -> "<gray>" + dimension;
        };
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        // Shift-clicking is deliberately unsupported so the craft limits stay exact
        return ItemStack.EMPTY;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);

        try {
            for (int index : GRID_SLOTS) {
                ItemStack stack = container.getItem(index);
                if (stack.isEmpty()) continue;

                if (!player.getInventory().add(stack)) {
                    player.drop(stack, false, net.minecraft.util.Prediction.SERVER_ONLY);
                }

                container.setItem(index, ItemStack.EMPTY);
            }
        } catch (Throwable t) {
            Infuse.LOGGER.error("Returning the crafting grid contents failed", t);
        }
    }
}
