package com.cayadev.kulesavasi.show;

import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.core.Stat;
import com.cayadev.kulesavasi.core.show.Awards;
import com.cayadev.kulesavasi.core.show.Clip;
import com.cayadev.kulesavasi.game.GameService;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Raunt sonu gösterisinin ve sahne müziklerinin paketleri. */
public final class ShowPayloads {
    /** Müziğin tek pakette giden parçası. */
    public static final int PART = 8192;
    public static final int MAX_PARTS = (Clip.MAX_BYTES + PART - 1) / PART;

    private ShowPayloads() {
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("show1");
        registrar.playToClient(Start.TYPE, Start.CODEC);
        registrar.playToClient(Sync.TYPE, Sync.CODEC);
        registrar.playToClient(Danced.TYPE, Danced.CODEC);
        registrar.playToClient(End.TYPE, End.CODEC);
        registrar.playToClient(Choice.TYPE, Choice.CODEC);
        registrar.playToClient(Offer.TYPE, Offer.CODEC);
        registrar.playToClient(Part.TYPE, Part.CODEC);
        registrar.playToServer(Dance.TYPE, Dance.CODEC, (payload, context) -> on(context.player(), (game, player) -> game.show().dance(player, payload.dance)));
        registrar.playToServer(Skip.TYPE, Skip.CODEC, (payload, context) -> on(context.player(), (game, player) -> game.show().vote(player)));
        registrar.playToServer(Choose.TYPE, Choose.CODEC, (payload, context) -> on(context.player(), (game, player) -> game.show().music().choose(player, payload.tune)));
        registrar.playToServer(Want.TYPE, Want.CODEC, (payload, context) -> on(context.player(), (game, player) -> game.show().music().want(player, payload.hash)));
        registrar.playToServer(Upload.TYPE, Upload.CODEC, (payload, context) -> on(context.player(), (game, player) -> game.show().music().receive(player, payload)));
    }

    private static void on(Object player, java.util.function.BiConsumer<GameService, ServerPlayer> action) {
        GameService game = GameService.get();
        if (game != null && player instanceof ServerPlayer server) {
            action.accept(game, server);
        }
    }

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> type(String name) {
        return new CustomPacketPayload.Type<>(KuleSavasi.id("show_" + name));
    }

    /** İşin adı ve sayısı; ad {@link Stat#key} ile çevrilir. */
    public record Line(Stat stat, int value) {
        static void write(FriendlyByteBuf buf, Line line) {
            buf.writeEnum(line.stat);
            buf.writeVarInt(line.value);
        }

        static Line read(FriendlyByteBuf buf) {
            return new Line(buf.readEnum(Stat.class), buf.readVarInt());
        }

        public static Line of(Awards.Reason reason) {
            return new Line(reason.stat(), reason.value());
        }
    }

    /**
     * Sahnedeki bir oyuncu.
     *
     * @param armor baştan ayağa dört parça
     * @param best  öne çıkan işi; yoksa boş liste
     */
    public record Star(UUID id, String name, int color, int dance, List<ItemStack> armor, List<Line> best) {
        static void write(RegistryFriendlyByteBuf buf, Star star) {
            buf.writeUUID(star.id);
            buf.writeUtf(star.name, 64);
            buf.writeInt(star.color);
            buf.writeByte(star.dance);
            for (int i = 0; i < 4; i++) {
                ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, star.armor.get(i));
            }
            list(buf, star.best, Line::write);
        }

        static Star read(RegistryFriendlyByteBuf buf) {
            UUID id = buf.readUUID();
            String name = buf.readUtf(64);
            int color = buf.readInt();
            int dance = buf.readByte();
            List<ItemStack> armor = new ArrayList<>();
            for (int i = 0; i < 4; i++) {
                armor.add(ItemStack.OPTIONAL_STREAM_CODEC.decode(buf));
            }
            return new Star(id, name, color, dance, armor, list(buf, Line::read));
        }
    }

    /** Adı ve takım rengi. */
    public record Name(String name, int color) {
        static void write(FriendlyByteBuf buf, Name name) {
            buf.writeUtf(name.name, 64);
            buf.writeInt(name.color);
        }

        static Name read(FriendlyByteBuf buf) {
            return new Name(buf.readUtf(64), buf.readInt());
        }

        public static Name of(Awards.Person person) {
            return new Name(person.name(), person.team().rgb());
        }
    }

    public record Prize(Awards.Award award, int value, List<Name> holders) {
        static void write(FriendlyByteBuf buf, Prize prize) {
            buf.writeEnum(prize.award);
            buf.writeVarInt(prize.value);
            list(buf, prize.holders, Name::write);
        }

        static Prize read(FriendlyByteBuf buf) {
            return new Prize(buf.readEnum(Awards.Award.class), buf.readVarInt(), list(buf, Name::read));
        }
    }

    /**
     * @param owner müziği seçen; kimse seçmediyse boş
     * @param tune  hazır müziğin adı; kendi müziği çalınamazsa da bu çalar
     * @param hash  oyuncunun kendi müziği; yoksa boş
     */
    public record Music(String owner, String tune, String hash) {
        static void write(FriendlyByteBuf buf, Music music) {
            buf.writeUtf(music.owner, 64);
            buf.writeUtf(music.tune, 16);
            buf.writeUtf(music.hash, 64);
        }

        static Music read(FriendlyByteBuf buf) {
            return new Music(buf.readUtf(64), buf.readUtf(16), buf.readUtf(64));
        }
    }

    /**
     * Gösteri başlar veya sonradan gelene kaldığı yerden anlatılır.
     *
     * @param y      arena zemininin üstü
     * @param halfX  arenanın ortasından kenarına
     * @param winner kazanan takımın adı; berabere veya tek kişilik denemede boş
     * @param color  sahnenin rengi
     * @param points MVP puanı; MVP yoksa 0 ve {@code mvp} boştur
     */
    public record Start(int elapsed, int bombTicks, int stageTicks, double x, double y, double z, float halfX, float halfZ, int seed,
                        String winner, int color, List<Star> stars, List<Name> mvp, int points, List<Line> reasons, List<Prize> prizes, Music music)
            implements CustomPacketPayload {
        public static final Type<Start> TYPE = ShowPayloads.type("start");
        public static final StreamCodec<RegistryFriendlyByteBuf, Start> CODEC = StreamCodec.ofMember((p, buf) -> {
            buf.writeVarInt(p.elapsed);
            buf.writeVarInt(p.bombTicks);
            buf.writeVarInt(p.stageTicks);
            buf.writeDouble(p.x);
            buf.writeDouble(p.y);
            buf.writeDouble(p.z);
            buf.writeFloat(p.halfX);
            buf.writeFloat(p.halfZ);
            buf.writeInt(p.seed);
            buf.writeUtf(p.winner, 64);
            buf.writeInt(p.color);
            buf.writeVarInt(p.stars.size());
            p.stars.forEach(star -> Star.write(buf, star));
            list(buf, p.mvp, Name::write);
            buf.writeVarInt(p.points);
            list(buf, p.reasons, Line::write);
            list(buf, p.prizes, Prize::write);
            Music.write(buf, p.music);
        }, buf -> {
            int elapsed = buf.readVarInt();
            int bomb = buf.readVarInt();
            int stage = buf.readVarInt();
            double x = buf.readDouble();
            double y = buf.readDouble();
            double z = buf.readDouble();
            float halfX = buf.readFloat();
            float halfZ = buf.readFloat();
            int seed = buf.readInt();
            String winner = buf.readUtf(64);
            int color = buf.readInt();
            int count = Math.min(64, buf.readVarInt());
            List<Star> stars = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                stars.add(Star.read(buf));
            }
            return new Start(elapsed, bomb, stage, x, y, z, halfX, halfZ, seed, winner, color, stars, list(buf, Name::read), buf.readVarInt(),
                    list(buf, Line::read), list(buf, Prize::read), Music.read(buf));
        });

        @Override
        public Type<Start> type() {
            return TYPE;
        }
    }

    /** Sunucunun saati ve atlama oyları. */
    public record Sync(int elapsed, int votes, int viewers) implements CustomPacketPayload {
        public static final Type<Sync> TYPE = ShowPayloads.type("sync");
        public static final StreamCodec<FriendlyByteBuf, Sync> CODEC = StreamCodec.ofMember((p, buf) -> {
            buf.writeVarInt(p.elapsed);
            buf.writeVarInt(p.votes);
            buf.writeVarInt(p.viewers);
        }, buf -> new Sync(buf.readVarInt(), buf.readVarInt(), buf.readVarInt()));

        @Override
        public Type<Sync> type() {
            return TYPE;
        }
    }

    /** Sahnedeki biri dansını değiştirdi. */
    public record Danced(UUID id, int dance) implements CustomPacketPayload {
        public static final Type<Danced> TYPE = ShowPayloads.type("danced");
        public static final StreamCodec<FriendlyByteBuf, Danced> CODEC = StreamCodec.ofMember((p, buf) -> {
            buf.writeUUID(p.id);
            buf.writeByte(p.dance);
        }, buf -> new Danced(buf.readUUID(), buf.readByte()));

        @Override
        public Type<Danced> type() {
            return TYPE;
        }
    }

    public record End() implements CustomPacketPayload {
        public static final Type<End> TYPE = ShowPayloads.type("end");
        public static final StreamCodec<FriendlyByteBuf, End> CODEC = StreamCodec.unit(new End());

        @Override
        public Type<End> type() {
            return TYPE;
        }
    }

    public record Dance(int dance) implements CustomPacketPayload {
        public static final Type<Dance> TYPE = ShowPayloads.type("dance");
        public static final StreamCodec<FriendlyByteBuf, Dance> CODEC = StreamCodec.ofMember((p, buf) -> buf.writeByte(p.dance), buf -> new Dance(buf.readByte()));

        @Override
        public Type<Dance> type() {
            return TYPE;
        }
    }

    public record Skip() implements CustomPacketPayload {
        public static final Type<Skip> TYPE = ShowPayloads.type("skip");
        public static final StreamCodec<FriendlyByteBuf, Skip> CODEC = StreamCodec.unit(new Skip());

        @Override
        public Type<Skip> type() {
            return TYPE;
        }
    }

    // --- Müzik

    /**
     * Oyuncunun sunucudaki seçimi.
     *
     * @param tune    hazır müziğin adı, kendi müziği için {@code kendi}
     * @param own     yüklediği müzik; yoksa boş
     * @param allowed sunucu kendi müziğe izin veriyor mu
     */
    public record Choice(String tune, String own, boolean allowed) implements CustomPacketPayload {
        public static final Type<Choice> TYPE = ShowPayloads.type("choice");
        public static final StreamCodec<FriendlyByteBuf, Choice> CODEC = StreamCodec.ofMember((p, buf) -> {
            buf.writeUtf(p.tune, 16);
            buf.writeUtf(p.own, 64);
            buf.writeBoolean(p.allowed);
        }, buf -> new Choice(buf.readUtf(16), buf.readUtf(64), buf.readBoolean()));

        @Override
        public Type<Choice> type() {
            return TYPE;
        }
    }

    public record Choose(String tune) implements CustomPacketPayload {
        public static final Type<Choose> TYPE = ShowPayloads.type("choose");
        public static final StreamCodec<FriendlyByteBuf, Choose> CODEC = StreamCodec.ofMember((p, buf) -> buf.writeUtf(p.tune, 16), buf -> new Choose(buf.readUtf(16)));

        @Override
        public Type<Choose> type() {
            return TYPE;
        }
    }

    /** Sunucuda bu müzik var; istemcide yoksa {@link Want} ile ister. */
    public record Offer(String hash) implements CustomPacketPayload {
        public static final Type<Offer> TYPE = ShowPayloads.type("offer");
        public static final StreamCodec<FriendlyByteBuf, Offer> CODEC = StreamCodec.ofMember((p, buf) -> buf.writeUtf(p.hash, 64), buf -> new Offer(buf.readUtf(64)));

        @Override
        public Type<Offer> type() {
            return TYPE;
        }
    }

    public record Want(String hash) implements CustomPacketPayload {
        public static final Type<Want> TYPE = ShowPayloads.type("want");
        public static final StreamCodec<FriendlyByteBuf, Want> CODEC = StreamCodec.ofMember((p, buf) -> buf.writeUtf(p.hash, 64), buf -> new Want(buf.readUtf(64)));

        @Override
        public Type<Want> type() {
            return TYPE;
        }
    }

    private static void part(FriendlyByteBuf buf, String hash, int index, int total, byte[] data) {
        buf.writeUtf(hash, 64);
        buf.writeVarInt(index);
        buf.writeVarInt(total);
        buf.writeByteArray(data);
    }

    /** Sunucudan istemciye müzik parçası. */
    public record Part(String hash, int index, int total, byte[] data) implements CustomPacketPayload {
        public static final Type<Part> TYPE = ShowPayloads.type("part");
        public static final StreamCodec<FriendlyByteBuf, Part> CODEC = StreamCodec.ofMember((p, buf) -> part(buf, p.hash, p.index, p.total, p.data),
                buf -> new Part(buf.readUtf(64), buf.readVarInt(), buf.readVarInt(), buf.readByteArray(PART)));

        @Override
        public Type<Part> type() {
            return TYPE;
        }
    }

    /** Oyuncunun kendi müziği, sunucuya. */
    public record Upload(String hash, int index, int total, byte[] data) implements CustomPacketPayload {
        public static final Type<Upload> TYPE = ShowPayloads.type("upload");
        public static final StreamCodec<FriendlyByteBuf, Upload> CODEC = StreamCodec.ofMember((p, buf) -> part(buf, p.hash, p.index, p.total, p.data),
                buf -> new Upload(buf.readUtf(64), buf.readVarInt(), buf.readVarInt(), buf.readByteArray(PART)));

        @Override
        public Type<Upload> type() {
            return TYPE;
        }
    }

    // --- Listeler

    private interface Writer<T> {
        void write(FriendlyByteBuf buf, T value);
    }

    private interface Reader<T> {
        T read(FriendlyByteBuf buf);
    }

    private static <T> void list(FriendlyByteBuf buf, List<T> values, Writer<T> writer) {
        buf.writeVarInt(values.size());
        values.forEach(value -> writer.write(buf, value));
    }

    private static <T> List<T> list(FriendlyByteBuf buf, Reader<T> reader) {
        int count = Math.min(256, buf.readVarInt());
        List<T> values = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            values.add(reader.read(buf));
        }
        return values;
    }
}
