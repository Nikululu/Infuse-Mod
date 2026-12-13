package com.catadmirer.infuse.effects;

import com.catadmirer.infuse.Infuse;
import com.catadmirer.infuse.managers.CooldownManager;
import com.catadmirer.infuse.text.Message;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.TooltipDisplay;

/**
 * Base class for all Infuse effects. Holds the registry, the potion item format and the shared
 * cooldown/icon helpers.
 */
public abstract class InfuseEffect {
    private static final Map<Identifier, InfuseEffect> REGISTERED = new LinkedHashMap<>();

    protected final String plainKey;
    protected final int id;
    protected final boolean augmented;
    protected final int potionColor;
    protected final BossEvent.BossBarColor ritualColor;
    protected final Item backgroundItem;

    /** Cached plugin handle so effect implementations read like the Bukkit originals. */
    protected final Infuse plugin = Infuse.getInstance();

    protected InfuseEffect(String key, int id, boolean augmented, int potionColor,
                           BossEvent.BossBarColor ritualColor, Item backgroundItem) {
        this.plainKey = key;
        this.id = id;
        this.augmented = augmented;
        this.potionColor = potionColor;
        this.ritualColor = ritualColor;
        this.backgroundItem = backgroundItem;
    }

    /** Registers the regular and augmented variant of an effect. */
    public static boolean register(InfuseEffect effect) {
        InfuseEffect regular = effect.getRegularVersion();

        if (regular.id > 100) {
            Infuse.LOGGER.warn("Effect id {} for {} is invalid. Effect ids cannot be >100.", regular.id, regular.key());
            return false;
        }

        if (isRegistered(regular.key())) {
            Infuse.LOGGER.warn("Effect key {} has already been taken.", regular.key());
            return false;
        }

        REGISTERED.put(regular.key(), regular);
        REGISTERED.put(regular.getAugmentedVersion().key(), regular.getAugmentedVersion());
        return true;
    }

    /** Registers every built-in effect that is enabled in the config. */
    public static void registerBuiltins() {
        Infuse plugin = Infuse.getInstance();

        register(new Emerald());
        register(new Ender());
        register(new Feather());
        register(new Fire());
        register(new Frost());
        register(new Haste());
        register(new Heart());
        register(new Invis());
        register(new Ocean());
        register(new Regen());
        register(new Speed());
        register(new Strength());
        register(new Thunder());

        if (plugin.config().enableApophis()) {
            register(new com.catadmirer.infuse.extraeffects.Apophis());
        }

        if (plugin.config().enableThief()) {
            register(new com.catadmirer.infuse.extraeffects.Thief());
        }
    }

    public static boolean isRegistered(Identifier key) {
        return REGISTERED.containsKey(key);
    }

    public static InfuseEffect getEffect(Identifier key) {
        return REGISTERED.get(key);
    }

    /** Resolves the effect a given potion item belongs to, or {@code null}. */
    public static InfuseEffect getEffect(ItemStack item) {
        if (item == null || !item.is(Items.POTION)) return null;

        CustomData data = item.get(DataComponents.CUSTOM_DATA);
        if (data == null) return null;

        String key = data.copyTag().getString(Infuse.CUSTOM_DATA_EFFECT).orElse(null);
        if (key == null) return null;

        return getEffect(parseKey(key));
    }

    public static List<InfuseEffect> getRegisteredEffects() {
        return List.copyOf(REGISTERED.values());
    }

    public static void clearRegistry() {
        REGISTERED.clear();
    }

    private static Identifier parseKey(String input) {
        return input.contains(":") ? Identifier.parse(input) : Identifier.parse("infuse:" + input);
    }

    public int getId() {
        return id;
    }

    public String getPlainKey() {
        return plainKey;
    }

    public Identifier key() {
        return Identifier.parse("infuse:" + this);
    }

    public boolean isAugmented() {
        return augmented;
    }

    public int getPotionColor() {
        return potionColor;
    }

    public BossEvent.BossBarColor getRitualColor() {
        return ritualColor;
    }

    public Item getBackgroundItem() {
        return backgroundItem;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof InfuseEffect effect && effect.augmented == this.augmented && effect.id == this.id;
    }

    @Override
    public int hashCode() {
        return Integer.hashCode(id * 2 + (augmented ? 1 : 0));
    }

    @Override
    public String toString() {
        return (augmented ? "aug_" : "") + plainKey;
    }

    // Effect behaviour

    public abstract void equip(ServerPlayer owner, String slot);

    public abstract void unequip(ServerPlayer owner, String slot);

    public void applyPassives(ServerPlayer owner, String slot) {
    }

    public abstract void activateSpark(ServerPlayer owner, String slot);

    public abstract InfuseEffect getRegularVersion();

    public abstract InfuseEffect getAugmentedVersion();

    public abstract Message getName();

    public abstract Message getLore();

    // ------------------------------------------------------------------
    // Gameplay hooks. Replaces the Bukkit event handlers of the original
    // plugin: the listeners call every registered effect for each event.
    // ------------------------------------------------------------------

    /** The owner dealt damage to {@code target}. */
    public void onAttack(ServerPlayer attacker, net.minecraft.world.entity.LivingEntity target, com.catadmirer.infuse.events.DamageContext ctx) {
    }

    /** The owner is about to take damage. */
    public void onDamaged(ServerPlayer victim, net.minecraft.world.damagesource.DamageSource source, com.catadmirer.infuse.events.DamageContext ctx) {
    }

    /** The owner would gain {@code amount} experience; return the adjusted amount. */
    public int onExperienceGain(ServerPlayer player, int amount) {
        return amount;
    }

    /** The owner consumed an item. */
    public void onConsume(ServerPlayer player, ItemStack stack) {
    }

    /** The owner's food level is about to change. */
    public void onFoodLevelChange(ServerPlayer player, int newFood) {
    }

    /** The owner has hit their current target ten times. */
    public void onTenHitsGiven(ServerPlayer attacker, net.minecraft.world.entity.LivingEntity target) {
    }

    /** The owner was hit ten times by {@code attacker}. */
    public void onTenHitsTaken(ServerPlayer victim, net.minecraft.world.entity.LivingEntity attacker) {
    }

    /** The owner right-clicked with {@code stack}. */
    public void onRightClick(ServerPlayer player, ItemStack stack) {
    }

    /** The owner switched their held item. */
    public void onItemHeldChange(ServerPlayer player, ItemStack newItem) {
    }

    /** The owner dropped an item. */
    public void onDropItem(ServerPlayer player, ItemStack stack) {
    }

    /** The owner shot a projectile. {@code velocity} is the initial speed of the arrow. */
    public void onBowShoot(ServerPlayer player, net.minecraft.world.entity.projectile.arrow.AbstractArrow arrow, float velocity) {
    }

    /** The owner's held item took durability damage. */
    public void onItemDamage(ServerPlayer player, ItemStack stack, com.catadmirer.infuse.events.DamageContext ctx) {
    }

    /** The owner moved. Called at most once per tick, only when the position actually changed. */
    public void onPlayerMove(ServerPlayer player, net.minecraft.world.phys.Vec3 from, net.minecraft.world.phys.Vec3 to) {
    }

    /** The owner broke a block. */
    public void onBlockBreak(ServerPlayer player, net.minecraft.core.BlockPos pos) {
    }

    /** Character shown in the action bar for this effect, including cooldown shading. */
    public char getIcon(ServerPlayer user, String slot) {
        String key = String.format("%s_%s", this.plainKey, slot);

        if (CooldownManager.isEffectActive(user.getUUID(), key)) {
            long maxDuration = Math.max(1, Infuse.getInstance().config().duration(this));
            long duration = CooldownManager.getEffectTimeLeft(user.getUUID(), key) / 1000;
            return icon(true, (float) duration / maxDuration);
        }

        if (CooldownManager.isOnCooldown(user.getUUID(), key)) {
            long maxCooldown = Math.max(1, Infuse.getInstance().config().cooldown(this));
            long cooldown = CooldownManager.getCooldownTimeLeft(user.getUUID(), key) / 1000;
            return icon(false, (float) cooldown / maxCooldown);
        }

        return baseIcon();
    }

    public char icon(boolean active, float fill) {
        fill = Math.clamp(fill, 0, 1);

        char icon = baseIcon();
        icon += (char) (((int) (fill * 21)) << 8);
        if (active) icon += (char) (1 << 6);

        return icon;
    }

    public char baseIcon() {
        return (char) (0xe001 + (augmented ? 0x80 : 0x0) + id);
    }

    // ------------------------------------------------------------------
    // Shared spark helpers
    // ------------------------------------------------------------------

    /** Plays the standard activation sound for the owner. */
    protected void playSelectSound(net.minecraft.server.level.ServerPlayer owner) {
        owner.level().playSound(null, owner.getX(), owner.getY(), owner.getZ(),
            net.minecraft.sounds.SoundEvents.BEACON_POWER_SELECT,
            net.minecraft.sounds.SoundSource.PLAYERS, 1F, 1F);
    }

    /**
     * Common prologue of every active ability: cooldown and region checks, sound and cooldown bookkeeping.
     *
     * @return {@code true} when the ability should run.
     */
    protected boolean startSpark(net.minecraft.server.level.ServerPlayer owner, String slot) {
        java.util.UUID uuid = owner.getUUID();
        String cooldownKey = plainKey + "_" + slot;

        if (CooldownManager.isOnCooldown(uuid, cooldownKey)) return false;
        if (plugin.regions().isEffectBlocked(owner, this)) return false;

        long cooldown = plugin.config().cooldown(this);
        long duration = plugin.config().duration(this);

        CooldownManager.setTimes(uuid, cooldownKey, duration, cooldown);
        playSelectSound(owner);

        return true;
    }

    /** Same as {@link #startSpark} but without applying a cooldown, for abilities with a custom timer. */
    protected boolean startSparkWithoutCooldown(net.minecraft.server.level.ServerPlayer owner) {
        if (plugin.regions().isEffectBlocked(owner, this)) return false;
        playSelectSound(owner);
        return true;
    }

    /** Marks the effect as active for the configured duration without starting a cooldown. */
    protected void startDuration(net.minecraft.server.level.ServerPlayer owner, String slot) {
        CooldownManager.setDuration(owner.getUUID(), plainKey + "_" + slot, plugin.config().duration(this));
    }

    /**
     * Effect strength multiplier. The first potion of each type is augmented and works at full
     * power; every further potion of the same type is regular and only half as strong.
     */
    protected float power() {
        return augmented ? 1.0F : 0.5F;
    }

    /** Scales a base value with {@link #power()} and keeps at least {@code minimum}. */
    protected float scaled(float base, float minimum) {
        return Math.max(minimum, base * power());
    }

    /** Scales an integer base value with {@link #power()}. */
    protected int scaledInt(int base) {
        return Math.max(1, Math.round(base * power()));
    }

    /** Builds the consumable potion item for this effect. */
    public ItemStack createItem() {
        ItemStack item = new ItemStack(Items.POTION);

        item.set(DataComponents.CUSTOM_NAME, getName().toComponent());
        item.set(DataComponents.LORE, new ItemLore(getLore().toComponentList()));

        CustomData.update(DataComponents.CUSTOM_DATA, item, tag -> {
            tag.putString(Infuse.CUSTOM_DATA_EFFECT, key().toString());
            if (augmented) {
                tag.putBoolean(Infuse.CUSTOM_DATA_AUG, true);
            }
        });

        item.set(DataComponents.POTION_CONTENTS,
            new PotionContents(Optional.empty(), Optional.of(potionColor), List.of(), Optional.empty()));

        item.set(DataComponents.TOOLTIP_DISPLAY,
            new TooltipDisplay(false, false, new java.util.LinkedHashSet<>(List.of(DataComponents.POTION_CONTENTS))));

        if (augmented) {
            item.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        }

        return item;
    }

    /** Variant of {@link #createItem()} that shows the remaining craft limits in the lore. */
    public ItemStack createItemWithLimits() {
        if (isAugmented()) return null;

        ItemStack potion = createItem();
        Infuse plugin = Infuse.getInstance();

        int augLeft = plugin.config().getCraftLimit(getAugmentedVersion())
            - plugin.data().getExistingCount(getAugmentedVersion());
        int regLeft = plugin.config().getCraftLimit(getRegularVersion())
            - plugin.data().getExistingCount(getRegularVersion());

        List<Component> lore = new ArrayList<>();
        lore.add(Message.toComponent("<gray>Augmented Limit: <aqua>" + augLeft));
        lore.add(Message.toComponent("<gray>Regular Limit: <aqua>" + regLeft));
        potion.set(DataComponents.LORE, new ItemLore(lore));

        return potion;
    }

    public boolean itemMatches(ItemStack item) {
        InfuseEffect effect = getEffect(item);
        return effect != null && effect.key().equals(key());
    }

}
