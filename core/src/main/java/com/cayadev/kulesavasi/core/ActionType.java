package com.cayadev.kulesavasi.core;

public enum ActionType {
    BREAK,
    PLACE,
    FLUID_PLACE,
    FLUID_TAKE,
    IGNITE,
    /** Eldeki bir eşyayı bloğa kullanmak (kemik tozu, çapa, yumurta gibi). */
    ITEM_ON_BLOCK,
    /** Sandık, kapı, şalter, düğme. */
    INTERACT,
    /** Tablo, çerçeve, zırh askısı, vagon gibi varlıklara vurmak. */
    BREAK_ENTITY,
    /** Oyuncu dışındaki bir nedenle blok değişmesi. */
    CHANGE
}
