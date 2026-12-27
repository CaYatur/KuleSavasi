package com.cayadev.kulesavasi.gun;

import com.cayadev.kulesavasi.core.gun.Gun;
import com.cayadev.kulesavasi.core.gun.GunState;
import com.cayadev.kulesavasi.item.ModComponents;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/** v0.9.0 FPS Silah Eşyası: sol tık ateş, sağ tık ADS, [Z] Eklenti, [B] Ateş Modu, [Y] İncele. */
public final class GunItem extends Item {
    private final Gun gun;

    public GunItem(Gun gun, Properties properties) {
        super(properties);
        this.gun = gun;
    }

    public Gun gun() {
        return gun;
    }

    public static Gun of(ItemStack stack) {
        return stack.getItem() instanceof GunItem item ? item.gun : null;
    }

    /** Silahın tam durumunu okur (yoksa varsayılan + eski LOADED bileşeniyle uyumlu oluşturur). */
    public static GunState state(ItemStack stack) {
        Gun gun = of(stack);
        if (gun == null) {
            return null;
        }
        GunState st = stack.get(ModComponents.GUN_STATE.get());
        if (st != null) {
            return st;
        }
        Integer legacy = stack.get(ModComponents.LOADED.get());
        GunState def = GunState.defaultFor(gun);
        if (legacy != null) {
            return def.withAmmo(Math.max(0, legacy), false);
        }
        return def;
    }

    /** Silahın durumunu günceller ve geriye dönük LOADED bileşenini senkronlar. */
    public static void setState(ItemStack stack, GunState state) {
        stack.set(ModComponents.GUN_STATE.get(), state);
        stack.set(ModComponents.LOADED.get(), state.totalRounds());
    }

    public static int loaded(ItemStack stack) {
        GunState st = state(stack);
        return st == null ? stack.getOrDefault(ModComponents.LOADED.get(), 0) : st.totalRounds();
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        return InteractionResult.PASS;
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack old, ItemStack next, boolean slotChanged) {
        return slotChanged || !old.is(next.getItem());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        GunState st = state(stack);
        int cap = st.effectiveClip(gun);
        String ammoText = st.chambered() ? (st.loaded() + "+1") : String.valueOf(st.loaded());
        lines.accept(Component.translatable("kulesavasi.gun.loaded", ammoText, cap).withStyle(ChatFormatting.GRAY));
        lines.accept(Component.translatable("kulesavasi.gun.caliber_mode",
                gun.caliber(), Component.translatable("kulesavasi.firemode." + st.fireMode().key())).withStyle(ChatFormatting.GOLD));
        lines.accept(Component.translatable("kulesavasi.gun.controls_hint").withStyle(ChatFormatting.DARK_AQUA));
    }
}
