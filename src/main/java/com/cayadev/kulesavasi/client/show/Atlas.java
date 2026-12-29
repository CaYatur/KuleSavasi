package com.cayadev.kulesavasi.client.show;

/** Gösteri dokularının bölmeleri. Dokuları {@code tools/gosteri/doku.py} üretir. */
final class Atlas {
    /** Işık ve işaret dokusu 4x4 bölmedir. */
    static final int GLOW = 0;
    static final int BEAM = 1;
    static final int TREFOIL = 2;
    static final int STAR = 3;
    static final int HAZARD = 4;
    static final int RING = 5;
    static final int CROWN = 6;
    static final int NOTE = 7;
    /** Aşağıdan yukarı sönen şerit: ışın bölmesinin ortasındaki sütun. */
    static final float[] FADE = {.375F, .003F, .375F, .247F};

    private Atlas() {
    }

    static float[] puff(int variant) {
        int cell = Math.floorMod(variant, 8);
        float inset = .004F;
        return new float[] {cell % 4 / 4F + inset, cell / 4 / 2F + inset, (cell % 4 + 1) / 4F - inset, (cell / 4 + 1) / 2F - inset};
    }

    static float[] cell(int index) {
        float inset = .003F;
        return new float[] {index % 4 / 4F + inset, index / 4 / 4F + inset, (index % 4 + 1) / 4F - inset, (index / 4 + 1) / 4F - inset};
    }
}
