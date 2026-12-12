package com.catadmirer.infuse.managers;

import com.catadmirer.infuse.Infuse;
import com.catadmirer.infuse.effects.InfuseEffect;
import com.catadmirer.infuse.util.YamlConfig;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Loads {@code config/infuse/recipes.yml}. The shape and ingredient layout match the Bukkit
 * plugin, so existing recipe files keep working.
 */
public class RecipeManager {
    private record Ingredient(char label, Item item) {
    }

    /** A parsed recipe definition. */
    public record Recipe(char[] shape, Map<Character, Item> ingredients, InfuseEffect effect) {
        /** Returns true when the 3x3 crafting grid matches this recipe. */
        public boolean matches(ItemStack[] grid) {
            if (shape.length != 9 || grid.length != 9) return false;

            for (int row = 0; row < 3; row++) {
                for (int column = 0; column < 3; column++) {
                    char expected = shape[row * 3 + column];
                    ItemStack actual = grid[row * 3 + column];

                    if (expected == ' ') {
                        if (!actual.isEmpty()) return false;
                        continue;
                    }

                    Item ingredient = ingredients.get(expected);
                    if (ingredient == null) return false;
                    if (!actual.is(ingredient)) return false;
                }
            }

            return true;
        }
    }

    private final Path file;
    private final YamlConfig config;
    /** Parsed recipes, rebuilt whenever the file is (re)loaded. */
    private List<Recipe> cached;

    public RecipeManager() {
        this.file = Infuse.dataFolder().resolve("recipes.yml");
        this.config = new YamlConfig(file);
    }

    public void load() {
        com.catadmirer.infuse.util.Resources.copyIfMissing(Infuse.dataFolder(), "recipes.yml");

        if (!config.load()) {
            Infuse.LOGGER.warn("Could not read recipes.yml. Effect crafting will be unavailable.");
        }

        cached = null;
    }

    /** Called on server start; recipes are resolved on demand, so only the file is validated. */
    public void registerDefaultRecipes() {
        load();

        List<Recipe> recipes = recipes();
        Infuse.LOGGER.info("Loaded {} effect recipes", recipes.size());
    }

    public void reload() {
        load();
    }

    /** All recipes that have a valid shape and ingredient mapping. */
    public List<Recipe> recipes() {
        if (cached != null) return cached;

        List<Recipe> result = new ArrayList<>();

        for (InfuseEffect effect : InfuseEffect.getRegisteredEffects()) {
            if (effect.isAugmented()) continue;

            Recipe recipe = recipe(effect);
            if (recipe != null) {
                result.add(recipe);
            }
        }

        cached = List.copyOf(result);
        return cached;
    }

    /** Resolves the recipe for an effect, or {@code null} when it is misconfigured. */
    public Recipe recipe(InfuseEffect effect) {
        String baseKey = effect.getPlainKey();

        if (!config.contains(baseKey)) {
            Infuse.LOGGER.warn("No recipe defined for effect {}", baseKey);
            return null;
        }

        List<String> shapeList = config.getStringList(baseKey + ".shape");
        if (shapeList.size() != 3 || shapeList.stream().anyMatch(line -> line.length() != 3)) {
            Infuse.LOGGER.warn("Recipe for {} needs a 3x3 shape (found {})", baseKey, shapeList);
            return null;
        }

        char[] shape = new char[9];
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 3; column++) {
                shape[row * 3 + column] = shapeList.get(row).charAt(column);
            }
        }

        Map<String, Object> ingredientSection = config.getSection(baseKey + ".ingredients");
        Map<Character, Item> ingredients = new java.util.HashMap<>();

        for (var entry : ingredientSection.entrySet()) {
            char label = entry.getKey().charAt(0);
            String itemName = String.valueOf(entry.getValue());

            Identifier id = Identifier.tryParse(itemName.toLowerCase());
            if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) {
                Infuse.LOGGER.warn("Recipe for {} references unknown item '{}'", baseKey, itemName);
                return null;
            }

            ingredients.put(label, BuiltInRegistries.ITEM.getValue(id));
        }

        for (char label : shape) {
            if (label == ' ') continue;
            if (!ingredients.containsKey(label)) {
                Infuse.LOGGER.warn("Recipe for {} uses label '{}' without an ingredient", baseKey, label);
                return null;
            }
        }

        return new Recipe(shape, ingredients, effect);
    }

    /** Finds the recipe matching the given crafting grid. */
    public Recipe find(ItemStack[] grid) {
        for (Recipe recipe : recipes()) {
            if (recipe.matches(grid)) {
                return recipe;
            }
        }

        return null;
    }

    public Path file() {
        return file;
    }
}
