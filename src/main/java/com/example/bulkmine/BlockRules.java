package com.example.bulkmine;

import net.minecraft.block.BlockState;
import net.minecraft.block.FluidBlock;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** サーバーの破壊処理とクライアントのハイライトで共通の判定。 */
public final class BlockRules {
    private BlockRules() {
    }

    /** 最初に掘ったブロックで一括破壊が発動するか。 */
    public static boolean canActivate(PlayerEntity player, BlockState origin) {
        if (player.isSpectator() || !player.getAbilities().allowModifyWorld) return false;
        return player.isCreative() || !origin.isToolRequired() || player.canHarvest(origin);
    }

    /** 追加で壊してよいブロックか。 */
    public static boolean canBreak(World world, PlayerEntity player, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        if (state.isAir() || state.getBlock() instanceof FluidBlock) return false;
        if (state.hasBlockEntity()) return false; // チェストやかまどは守る
        if (player.isCreative()) return true;
        if (state.getHardness(world, pos) < 0) return false; // 岩盤など
        return !state.isToolRequired() || player.canHarvest(state);
    }
}
