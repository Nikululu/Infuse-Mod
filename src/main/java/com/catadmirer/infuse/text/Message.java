package com.catadmirer.infuse.text;

import com.catadmirer.infuse.Infuse;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;

/** A localizable chat message, equivalent to the original {@code Message} class. */
public class Message {
    private String message;
    private final List<String> placeholders;

    public Message(MessageType messageType) {
        this.message = translator().translate(Infuse.getInstance().config().lang(), messageType.name().toLowerCase());
        this.placeholders = new ArrayList<>(messageType.placeholders);
    }

    private static MessageTranslator translator() {
        return Infuse.getInstance().config().translator();
    }

    public void applyPlaceholder(String placeholder, Message value) {
        applyPlaceholder(placeholder, value.toString());
    }

    public void applyPlaceholder(String placeholder, Component component) {
        applyPlaceholder(placeholder, component.getString());
    }

    public void applyPlaceholder(String placeholder, Object value) {
        placeholders.remove(placeholder);
        this.message = this.message.replace("%" + placeholder + "%", String.valueOf(value));
    }

    public List<Component> toComponentList() {
        requirePlaceholders();
        return List.of(message.split("\n")).stream().map(MiniMessage::deserialize).toList();
    }

    public Component toComponent() {
        requirePlaceholders();
        return MiniMessage.deserialize(message);
    }

    @Override
    public String toString() {
        requirePlaceholders();
        return MiniMessage.stripTags(message);
    }

    public List<String> toStringList() {
        requirePlaceholders();
        return List.of(MiniMessage.stripTags(message).split("\n"));
    }

    /** Raw MiniMessage lines, used where every line is rendered separately. */
    public List<String> rawLines() {
        requirePlaceholders();
        return List.of(message.split("\n"));
    }

    private void requirePlaceholders() {
        if (!placeholders.isEmpty()) {
            throw new IllegalStateException("Not all placeholders have been registered: " + placeholders);
        }
    }

    /** Parses an arbitrary MiniMessage string. */
    public static Component toComponent(String message) {
        return MiniMessage.deserialize(message);
    }

    public enum MessageType {
        UPDATE_AVAILABLE("current_version", "latest_version"),
        EFFECT_BROADCAST("player", "item", "x", "y", "z", "dimension"),
        DISCORD_BROADCAST("player", "item", "x", "y", "z", "dimension"),
        EFFECT_FINISHED("item"),
        REGULAR_BROADCAST("item", "x", "y", "z", "dimension"),
        SLOT_EMPTY("slot"),
        EFFECT_NONE_EQUIPPED("slot"),
        WITHDRAW_INVALID,
        TRUST_CONSOLE_USAGE,
        TRUST_INCORRECT_USAGE("label"),
        TRUST_NO_PLAYER,
        TRUST_SELF,
        TRUST_ADDED("target"),
        TRUST_ALREADY_TRUSTED("target"),
        TRUST_REMOVED("target"),
        TRUST_NOT_TRUSTED("target"),
        EFFECT_NO_BREWING,
        DEATH_MESSAGE("victim", "killer"),
        CONTROLS_USAGE,
        CONTROLS_INVALID_PARAM,
        INFUSE_INVALID_PARAM,
        INFUSE_INVALID_SLOT("slot"),
        INFUSE_HELP,
        INFUSE_CONTROLS_USAGE,
        INFUSE_CONTROLS_SUCCESS("control_mode"),
        INFUSE_SETEFFECT_USAGE,
        INFUSE_SETEFFECT_SUCCESS("slot", "player_name", "effect_name"),
        INFUSE_GIVEEFFECT_USAGE,
        INFUSE_GIVEEFFECT_SUCCESS("effect_color", "effect_name"),
        INFUSE_CLEAREFFECTS_USAGE,
        INFUSE_CLEAREFFECTS_SUCCESS("player_name"),
        INFUSE_COOLDOWN_USAGE,
        INFUSE_COOLDOWN_SUCCESS("player_name"),
        CONTROL_MODE_NOTIFY("control_mode"),
        DRAIN_SUCCESS("effect_name"),
        DRAIN_CANCELLED,
        EFFECT_EQUIPPED("effect_name"),
        SWAP_NO_EFFECTS,
        SWAP_SUCCESS,
        THIEF_STEAL("victim", "effect_name"),
        RECIPE_NOT_FOUND,
        RECIPE_DISABLED,
        ERROR_INV_FULL,
        ERROR_NOT_PLAYER,
        ERROR_NOT_OP,
        ERROR_INVALID_COMMAND,
        ERROR_RITUAL_ACTIVE,
        ERROR_TARGET_NOT_FOUND,
        RITUAL_INTERRUPTED("effect_name"),

        // Effect messages
        EMERALD_NAME,
        EMERALD_LORE,
        AUG_EMERALD_NAME,
        AUG_EMERALD_LORE,
        ENDER_NAME,
        ENDER_LORE,
        AUG_ENDER_NAME,
        AUG_ENDER_LORE,
        FEATHER_NAME,
        FEATHER_LORE,
        AUG_FEATHER_NAME,
        AUG_FEATHER_LORE,
        FIRE_NAME,
        FIRE_LORE,
        AUG_FIRE_NAME,
        AUG_FIRE_LORE,
        FROST_NAME,
        FROST_LORE,
        AUG_FROST_NAME,
        AUG_FROST_LORE,
        HASTE_NAME,
        HASTE_LORE,
        AUG_HASTE_NAME,
        AUG_HASTE_LORE,
        HEART_NAME,
        HEART_LORE,
        AUG_HEART_NAME,
        AUG_HEART_LORE,
        INVIS_NAME,
        INVIS_LORE,
        AUG_INVIS_NAME,
        AUG_INVIS_LORE,
        OCEAN_NAME,
        OCEAN_LORE,
        AUG_OCEAN_NAME,
        AUG_OCEAN_LORE,
        REGEN_NAME,
        REGEN_LORE,
        AUG_REGEN_NAME,
        AUG_REGEN_LORE,
        SPEED_NAME,
        SPEED_LORE,
        AUG_SPEED_NAME,
        AUG_SPEED_LORE,
        STRENGTH_NAME,
        STRENGTH_LORE,
        AUG_STRENGTH_NAME,
        AUG_STRENGTH_LORE,
        THUNDER_NAME,
        THUNDER_LORE,
        AUG_THUNDER_NAME,
        AUG_THUNDER_LORE,

        // Extra effect messages
        APOPHIS_NAME,
        APOPHIS_LORE,
        AUG_APOPHIS_NAME,
        AUG_APOPHIS_LORE,
        THIEF_NAME,
        THIEF_LORE,
        AUG_THIEF_NAME,
        AUG_THIEF_LORE;

        public final List<String> placeholders;

        MessageType(String... placeholders) {
            this.placeholders = List.of(placeholders);
        }
    }
}
