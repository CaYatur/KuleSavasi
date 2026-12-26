package com.cayadev.kulesavasi.block;

import com.cayadev.kulesavasi.core.PostKind;
import net.minecraft.world.level.block.Block;

/** Üste bir tane konan görev bloğu. Yerini {@link com.cayadev.kulesavasi.game.Posts} izler. */
public class PostBlock extends Block implements Post {
    private final PostKind kind;

    public PostBlock(PostKind kind, Properties properties) {
        super(properties);
        this.kind = kind;
    }

    @Override
    public PostKind kind() {
        return kind;
    }
}
