package com.cayadev.kulesavasi.net;

import com.cayadev.kulesavasi.KuleSavasi;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sunucunun hazırladığı menü sayfası. İstemci çizer; düğmeye basınca komutu gönderir ve sayfayı yeniler.
 *
 * @param open false ise yalnız bu sayfa zaten açıksa yenilenir
 */
public record PagePayload(String id, Component title, List<Component> text, List<Entry> buttons, int columns, boolean open) implements CustomPacketPayload {
    /**
     * @param command /kule'den sonraki kısım; "sayfa x" başka sayfa açar
     * @param icon    düğmede çizilecek eşyanın kimliği veya boş
     * @param hint    üstüne gelince görünen açıklama veya boş
     * @param closes  basınca menü kapanır
     */
    public record Entry(Component label, String command, String icon, Component hint, boolean enabled, boolean closes) {
    }

    public static final Type<PagePayload> TYPE = new Type<>(KuleSavasi.id("page"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PagePayload> CODEC = StreamCodec.of((buf, value) -> value.write(buf), PagePayload::read);

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeUtf(id);
        ComponentSerialization.STREAM_CODEC.encode(buf, title);
        buf.writeVarInt(text.size());
        text.forEach(line -> ComponentSerialization.STREAM_CODEC.encode(buf, line));
        buf.writeVarInt(buttons.size());
        for (Entry entry : buttons) {
            ComponentSerialization.STREAM_CODEC.encode(buf, entry.label());
            buf.writeUtf(entry.command());
            buf.writeUtf(entry.icon());
            ComponentSerialization.STREAM_CODEC.encode(buf, entry.hint());
            buf.writeBoolean(entry.enabled());
            buf.writeBoolean(entry.closes());
        }
        buf.writeVarInt(columns);
        buf.writeBoolean(open);
    }

    private static PagePayload read(RegistryFriendlyByteBuf buf) {
        String id = buf.readUtf();
        Component title = ComponentSerialization.STREAM_CODEC.decode(buf);
        List<Component> text = new ArrayList<>();
        for (int i = buf.readVarInt(); i > 0; i--) {
            text.add(ComponentSerialization.STREAM_CODEC.decode(buf));
        }
        List<Entry> buttons = new ArrayList<>();
        for (int i = buf.readVarInt(); i > 0; i--) {
            buttons.add(new Entry(ComponentSerialization.STREAM_CODEC.decode(buf), buf.readUtf(), buf.readUtf(),
                    ComponentSerialization.STREAM_CODEC.decode(buf), buf.readBoolean(), buf.readBoolean()));
        }
        return new PagePayload(id, title, text, buttons, buf.readVarInt(), buf.readBoolean());
    }

    @Override
    public Type<PagePayload> type() {
        return TYPE;
    }
}
