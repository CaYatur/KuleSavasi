package com.cayadev.kulesavasi.game;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.phys.Vec3;

/** Oyuncunun saklanan yeri, eşyası ve değerleri. */
public record SavedPlayer(ResourceKey<Level> world, Vec3 position, float yaw, float pitch, GameType mode,
                          float health, int food, int level, float progress, List<Slot> items) {
    public record Slot(int index, ItemStack stack) {
        static final Codec<Slot> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("slot").forGetter(Slot::index),
                ItemStack.CODEC.fieldOf("item").forGetter(Slot::stack)
        ).apply(instance, Slot::new));
    }

    public static final SavedPlayer EMPTY = new SavedPlayer(Level.OVERWORLD, Vec3.ZERO, 0, 0, GameType.SURVIVAL, 20, 20, 0, 0, List.of());

    public static final Codec<SavedPlayer> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Level.RESOURCE_KEY_CODEC.fieldOf("world").forGetter(SavedPlayer::world),
            Vec3.CODEC.fieldOf("position").forGetter(SavedPlayer::position),
            Codec.FLOAT.fieldOf("yaw").forGetter(SavedPlayer::yaw),
            Codec.FLOAT.fieldOf("pitch").forGetter(SavedPlayer::pitch),
            GameType.CODEC.fieldOf("mode").forGetter(SavedPlayer::mode),
            Codec.FLOAT.fieldOf("health").forGetter(SavedPlayer::health),
            Codec.INT.fieldOf("food").forGetter(SavedPlayer::food),
            Codec.INT.fieldOf("level").forGetter(SavedPlayer::level),
            Codec.FLOAT.fieldOf("progress").forGetter(SavedPlayer::progress),
            Slot.CODEC.listOf().fieldOf("items").forGetter(SavedPlayer::items)
    ).apply(instance, SavedPlayer::new));

    public static SavedPlayer of(ServerPlayer player) {
        List<Slot> slots = new ArrayList<>();
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (!stack.isEmpty()) {
                slots.add(new Slot(i, stack.copy()));
            }
        }
        return new SavedPlayer(player.level().dimension(), player.position(), player.getYRot(), player.getXRot(),
                player.gameMode.getGameModeForPlayer(), player.getHealth(), player.getFoodData().getFoodLevel(),
                player.experienceLevel, player.experienceProgress, List.copyOf(slots));
    }

    public void giveItems(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        inventory.clearContent();
        for (Slot slot : items) {
            if (slot.index() < inventory.getContainerSize()) {
                inventory.setItem(slot.index(), slot.stack().copy());
            }
        }
        player.inventoryMenu.broadcastChanges();
    }
}
