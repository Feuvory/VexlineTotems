package dev.vexline.crafttotems.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

public final class Text {
    private static final MiniMessage MINI = MiniMessage.miniMessage();
    private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();

    private Text() {
    }

    public static Component parse(String text, TagResolver... resolvers) {
        return MINI.deserialize(text == null ? "" : text, resolvers);
    }

    public static String plain(Component component) {
        return PLAIN.serialize(component);
    }
}
