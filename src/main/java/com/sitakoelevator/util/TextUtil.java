package com.sitakoelevator.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

/**
 * MiniMessage + Legacy color formatting utilities for SitakoElevator.
 */
public final class TextUtil {

    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacyAmpersand();
    private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();

    private TextUtil() {}

    /**
     * Parses MiniMessage (or &-legacy if no MiniMessage tags are present) and disables default GUI italic.
     */
    public static Component parse(String raw) {
        if (raw == null || raw.isEmpty()) return Component.empty();
        Component comp = raw.contains("<") && raw.contains(">")
                ? MM.deserialize(raw)
                : LEGACY.deserialize(raw);
        return comp.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    public static Component mm(String miniMessage) {
        if (miniMessage == null || miniMessage.isEmpty()) return Component.empty();
        return MM.deserialize(miniMessage).decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    public static String plain(Component component) {
        return component == null ? "" : PLAIN.serialize(component);
    }

    public static String escape(String text) {
        return text == null ? "" : MM.escapeTags(text);
    }
}
