package com.example.bulkmine;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.registry.Registries;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** 形ごとに、壊すブロックの位置を集める。 */
public final class Shapes {
    public static final int VEIN_LIMIT = 64;    // 一括破壊の最大数
    public static final int STAIR_STEPS = 8;    // 階段の段数
    public static final int TUNNEL_LENGTH = 8;  // トンネルの長さ

    private Shapes() {
    }

    public static List<BlockPos> collect(Shape shape, World world, BlockPos origin, BlockState originState,
                                         Direction face, Direction forward, AreaSize size) {
        Set<BlockPos> result = new LinkedHashSet<>();
        switch (shape) {
            case VEIN -> vein(world, origin, originState.getBlock(), result);
            case AREA -> area(origin, face, forward, size, result);
            case STAIRS_DOWN -> stairs(origin, forward, -1, result);
            case STAIRS_UP -> stairs(origin, forward, 1, result);
            case TUNNEL -> tunnel(origin, forward, result);
        }
        result.remove(origin); // 最初の1個はもう壊れている
        return new ArrayList<>(result);
    }

    /** 斜めも含めてつながっている同じ種類のブロック。 */
    private static void vein(World world, BlockPos origin, Block block, Set<BlockPos> result) {
        String group = group(block);
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        Set<BlockPos> visited = new HashSet<>();
        queue.add(origin);
        visited.add(origin);

        while (!queue.isEmpty()) {
            BlockPos current = queue.poll();
            for (BlockPos mutable : BlockPos.iterate(current.add(-1, -1, -1), current.add(1, 1, 1))) {
                BlockPos next = mutable.toImmutable();
                if (!visited.add(next)) continue;
                if (!group(world.getBlockState(next).getBlock()).equals(group)) continue;
                result.add(next);
                if (result.size() >= VEIN_LIMIT - 1) return;
                queue.add(next);
            }
        }
    }

    /** 深層岩の鉱石は、ふつうの鉱石と同じ種類として扱う。 */
    private static String group(Block block) {
        String id = Registries.BLOCK.getId(block).toString();
        if (id.endsWith("_ore")) {
            return id.replace("deepslate_", "");
        }
        return id;
    }

    /**
     * 幅×高さ×奥行きの範囲。幅と高さは掘ったブロックが中心
     * (偶数のときは右と上が1マス多い)、奥行きは掘った面から奥へ。
     */
    private static void area(BlockPos origin, Direction face, Direction forward,
                             AreaSize size, Set<BlockPos> result) {
        Direction depth = face.getOpposite();
        Direction right;
        Direction up;
        if (face.getAxis() == Direction.Axis.Y) {
            // 床や天井を掘るときは、自分の向きが「高さ」の方向
            right = forward.rotateYClockwise();
            up = forward;
        } else {
            right = face.rotateYCounterclockwise();
            up = Direction.UP;
        }
        for (int z = 0; z < size.depth(); z++) {
            for (int y = -(size.height() - 1) / 2; y <= size.height() / 2; y++) {
                for (int x = -(size.width() - 1) / 2; x <= size.width() / 2; x++) {
                    result.add(origin.offset(right, x).offset(up, y).offset(depth, z));
                }
            }
        }
    }

    /**
     * 階段掘り。origin は目の前の「頭の高さ」のブロック。
     * slope は -1 で下り、1 で上り。各段は高さ3マス。
     */
    private static void stairs(BlockPos origin, Direction forward, int slope, Set<BlockPos> result) {
        if (slope > 0) {
            // 上りは最初のジャンプ用に、自分の頭の上も空ける
            result.add(origin.offset(forward.getOpposite()).up());
        }
        for (int i = 0; i < STAIR_STEPS; i++) {
            BlockPos column = origin.offset(forward, i).up(slope * i);
            if (slope < 0) {
                result.add(column);
                result.add(column.down());
                result.add(column.down(2));
            } else {
                result.add(column);
                result.add(column.up());
                result.add(column.up(2));
            }
        }
    }

    /** 高さ2、幅1のまっすぐなトンネル。 */
    private static void tunnel(BlockPos origin, Direction forward, Set<BlockPos> result) {
        for (int i = 0; i < TUNNEL_LENGTH; i++) {
            BlockPos pos = origin.offset(forward, i);
            result.add(pos);
            result.add(pos.down());
        }
    }
}
