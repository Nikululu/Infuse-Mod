package com.catadmirer.infuse.text;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;

/**
 * Minimal MiniMessage implementation covering the tag set used by the Infuse locale files
 * (named colors, hex colors, bold/italic/underline/strikethrough/obfuscated, reset).
 *
 * <p>Minecraft components default to inherited italics; like the original plugin we always
 * pin italic to {@code false} unless the message explicitly asks for it.</p>
 */
public final class MiniMessage {
    private static final Map<String, ChatFormatting> COLORS = Map.ofEntries(
        Map.entry("black", ChatFormatting.BLACK),
        Map.entry("dark_blue", ChatFormatting.DARK_BLUE),
        Map.entry("dark_green", ChatFormatting.DARK_GREEN),
        Map.entry("dark_aqua", ChatFormatting.DARK_AQUA),
        Map.entry("dark_red", ChatFormatting.DARK_RED),
        Map.entry("dark_purple", ChatFormatting.DARK_PURPLE),
        Map.entry("gold", ChatFormatting.GOLD),
        Map.entry("gray", ChatFormatting.GRAY),
        Map.entry("dark_gray", ChatFormatting.DARK_GRAY),
        Map.entry("blue", ChatFormatting.BLUE),
        Map.entry("green", ChatFormatting.GREEN),
        Map.entry("aqua", ChatFormatting.AQUA),
        Map.entry("red", ChatFormatting.RED),
        Map.entry("light_purple", ChatFormatting.LIGHT_PURPLE),
        Map.entry("yellow", ChatFormatting.YELLOW),
        Map.entry("white", ChatFormatting.WHITE)
    );

    private MiniMessage() {
    }

    public static Component deserialize(String input) {
        return deserialize(input, Style.EMPTY.withItalic(false));
    }

    public static Component deserialize(String input, Style base) {
        MutableComponent root = Component.empty();
        Deque<Style> stack = new ArrayDeque<>();
        stack.push(base);

        StringBuilder buffer = new StringBuilder();
        int i = 0;

        while (i < input.length()) {
            char c = input.charAt(i);

            if (c == '\\' && i + 1 < input.length() && input.charAt(i + 1) == '<') {
                buffer.append('<');
                i += 2;
                continue;
            }

            if (c == '<') {
                int end = input.indexOf('>', i + 1);

                // A tag must start with a letter, a hex marker or a slash and contain no spaces.
                // Anything else (like ">----------< <b>" in the help header) is literal text.
                char next = i + 1 < input.length() ? input.charAt(i + 1) : '\0';
                boolean looksLikeTag = Character.isLetter(next) || next == '#' || next == '/';

                if (end < 0 || !looksLikeTag) {
                    buffer.append('<');
                    i++;
                    continue;
                }

                String tag = input.substring(i + 1, end);

                if (tag.isEmpty() || tag.indexOf(' ') >= 0 || !isKnownTag(tag)) {
                    buffer.append('<');
                    i++;
                    continue;
                }

                flush(root, buffer, stack.peek());

                if (tag.startsWith("/")) {
                    if (stack.size() > 1) stack.pop();
                } else if (tag.equals("reset")) {
                    while (stack.size() > 1) stack.pop();
                    stack.pop();
                    stack.push(base);
                } else {
                    stack.push(applyTag(stack.peek(), tag));
                }

                i = end + 1;
                continue;
            }

            buffer.append(c);
            i++;
        }

        flush(root, buffer, stack.peek());
        return root;
    }

    private static void flush(MutableComponent root, StringBuilder buffer, Style style) {
        if (buffer.isEmpty()) return;

        String text = buffer.toString();
        buffer.setLength(0);
        root.append(Component.literal(text).withStyle(style));
    }

    private static boolean isKnownTag(String tag) {
        String name = tag.startsWith("/") ? tag.substring(1) : tag;
        name = name.toLowerCase(Locale.ROOT);

        if (name.equals("b") || name.equals("bold") || name.equals("i") || name.equals("italic")
            || name.equals("u") || name.equals("underlined") || name.equals("st") || name.equals("obf")
            || name.equals("reset")) {
            return true;
        }

        if (name.contains(":")) {
            String key = name.substring(0, name.indexOf(':'));
            return key.equals("b") || key.equals("bold") || key.equals("i") || key.equals("italic")
                || key.equals("u") || key.equals("underlined") || key.equals("st")
                || key.equals("obf");
        }

        if (name.startsWith("#") && name.length() == 7) {
            return isHex(name.substring(1));
        }

        return COLORS.containsKey(name);
    }

    private static Style applyTag(Style current, String tag) {
        String name = tag.toLowerCase(Locale.ROOT);
        String value = null;

        if (name.contains(":")) {
            value = name.substring(name.indexOf(':') + 1);
            name = name.substring(0, name.indexOf(':'));
        }

        Boolean state = value == null ? Boolean.TRUE : !value.equals("false");

        switch (name) {
            case "b", "bold" -> {
                return current.withBold(state);
            }
            case "i", "italic" -> {
                return current.withItalic(state);
            }
            case "u", "underlined" -> {
                return current.withUnderlined(state);
            }
            case "st" -> {
                return current.withStrikethrough(state);
            }
            case "obf" -> {
                return current.withObfuscated(state);
            }
            default -> {
            }
        }

        ChatFormatting color = COLORS.get(name);
        if (color != null) {
            return current.withColor(color);
        }

        if (name.startsWith("#") && isHex(name.substring(1))) {
            return current.withColor(TextColor.fromRgb(Integer.parseInt(name.substring(1), 16)));
        }

        return current;
    }

    private static boolean isHex(String value) {
        for (int i = 0; i < value.length(); i++) {
            if (Character.digit(value.charAt(i), 16) < 0) return false;
        }

        return true;
    }

    /** Removes all MiniMessage tags from a string, keeping escaped angle brackets. */
    public static String stripTags(String input) {
        StringBuilder out = new StringBuilder();
        int i = 0;

        while (i < input.length()) {
            char c = input.charAt(i);

            if (c == '\\' && i + 1 < input.length() && input.charAt(i + 1) == '<') {
                out.append('<');
                i += 2;
                continue;
            }

            if (c == '<') {
                int end = input.indexOf('>', i + 1);
                char next = i + 1 < input.length() ? input.charAt(i + 1) : '\0';
                boolean tagStart = Character.isLetter(next) || next == '#' || next == '/';

                if (end > 0 && tagStart) {
                    String tag = input.substring(i + 1, end);
                    if (tag.indexOf(' ') < 0 && isKnownTag(tag)) {
                        i = end + 1;
                        continue;
                    }
                }
            }

            out.append(c);
            i++;
        }

        return out.toString();
    }
}
