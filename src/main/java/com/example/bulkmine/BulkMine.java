package com.example.bulkmine;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.world.GameRules;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class BulkMine implements ModInitializer {
    public static final Identifier STATE_PACKET = new Identifier("bulkmine", "state");
    public static final Item RANGE_TOOL = new RangeToolItem(new Item.Settings().maxCount(1));

    private static final class PlayerState {
        boolean active;
        Shape shape = Shape.VEIN;
        AreaSize size = AreaSize.DEFAULT;
        BlockPos facePos;
        Direction face;
    }

    /** 最初の1個のドロップを、あとで足元へ移動するための予約。 */
    private record Pickup(ServerWorld world, BlockPos origin, ServerPlayerEntity player) {
    }

    private final Map<UUID, PlayerState> states = new HashMap<>();
    private final List<Pickup> pickups = new ArrayList<>();

    @Override
    public void onInitialize() {
        Registry.register(Registries.ITEM, new Identifier("bulkmine", "range_tool"), RANGE_TOOL);
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(entries -> entries.add(RANGE_TOOL));

        // クライアントから「キーを押しているか」「形」「範囲の大きさ」を受け取る
        ServerPlayNetworking.registerGlobalReceiver(STATE_PACKET, (server, player, handler, buf, sender) -> {
            boolean active = buf.readBoolean();
            int shape = buf.readVarInt();
            AreaSize size = new AreaSize(buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
            server.execute(() -> {
                PlayerState s = states.computeIfAbsent(player.getUuid(), id -> new PlayerState());
                s.active = active;
                s.shape = Shape.byIndex(shape);
                s.size = size;
            });
        });

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                states.remove(handler.player.getUuid()));

        // 壊す前: どの面を掘っているかを覚える(範囲の向きに使う)
        PlayerBlockBreakEvents.BEFORE.register((world, player, pos, state, blockEntity) -> {
            PlayerState s = states.get(player.getUuid());
            if (s != null && s.active) {
                HitResult hit = player.raycast(6.0, 1.0f, false);
                if (hit instanceof BlockHitResult blockHit && blockHit.getBlockPos().equals(pos)) {
                    s.facePos = pos.toImmutable();
                    s.face = blockHit.getSide();
                }
            }
            return true;
        });

        // 壊した後: 残りのブロックをまとめて壊す
        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, blockEntity) -> {
            if (!(world instanceof ServerWorld serverWorld)) return;
            if (!(player instanceof ServerPlayerEntity serverPlayer)) return;
            PlayerState s = states.get(player.getUuid());
            if (s == null || !s.active) return;
            if (!BlockRules.canActivate(serverPlayer, state)) return;

            Direction face = pos.equals(s.facePos) ? s.face : fallbackFace(serverPlayer);
            List<BlockPos> targets = Shapes.collect(s.shape, world, pos, state, face,
                    serverPlayer.getHorizontalFacing(), s.size);

            // この時点ではまだ道具の耐久が減っていないので、コピーを使ってドロップを計算する
            ItemStack tool = serverPlayer.getMainHandStack().copy();
            List<ItemStack> drops = new ArrayList<>();
            for (BlockPos target : targets) {
                breakExtra(serverWorld, serverPlayer, target, tool, drops);
            }
            dropAtPlayer(serverWorld, serverPlayer, drops);
            // 最初の1個のドロップはこの後に出るので、ティックの終わりに移動する
            pickups.add(new Pickup(serverWorld, pos.toImmutable(), serverPlayer));
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (Pickup pickup : pickups) {
                ServerPlayerEntity player = pickup.player();
                if (player.getServerWorld() != pickup.world()) continue;
                Box box = new Box(pickup.origin()).expand(0.5);
                for (ItemEntity item : pickup.world().getEntitiesByClass(
                        ItemEntity.class, box, entity -> entity.getItemAge() <= 2)) {
                    item.refreshPositionAndAngles(player.getX(), player.getY(), player.getZ(), 0, 0);
                    item.setVelocity(0, 0, 0);
                    item.setPickupDelay(0);
                }
            }
            pickups.clear();
        });
    }

    private static Direction fallbackFace(ServerPlayerEntity player) {
        if (player.getPitch() > 50) return Direction.UP;
        if (player.getPitch() < -50) return Direction.DOWN;
        return player.getHorizontalFacing().getOpposite();
    }

    /**
     * 追加分の破壊。通常の採掘処理(tryBreakBlock)を通さないので、
     * 耐久は減らず、空腹ゲージも消費しない。
     */
    private static void breakExtra(ServerWorld world, ServerPlayerEntity player, BlockPos pos,
                                   ItemStack tool, List<ItemStack> drops) {
        if (!BlockRules.canBreak(world, player, pos)) return;
        if (!world.canPlayerModifyAt(player, pos)) return; // スポーン地点の保護など

        BlockState state = world.getBlockState(pos);
        BlockEntity blockEntity = world.getBlockEntity(pos);
        // ほかのModの土地保護などを尊重する
        if (!PlayerBlockBreakEvents.BEFORE.invoker()
                .beforeBlockBreak(world, player, pos, state, blockEntity)) return;

        if (!player.isCreative()) {
            for (ItemStack stack : Block.getDroppedStacks(state, world, pos, blockEntity, player, tool)) {
                merge(drops, stack);
            }
            state.onStacksDropped(world, pos, tool, true); // 鉱石の経験値など
        }
        world.breakBlock(pos, false, player);
    }

    /** 同じアイテムは1つの山にまとめる。 */
    private static void merge(List<ItemStack> drops, ItemStack added) {
        for (ItemStack stack : drops) {
            if (added.isEmpty()) return;
            if (ItemStack.canCombine(stack, added)) {
                int moved = Math.min(added.getCount(), stack.getMaxCount() - stack.getCount());
                stack.increment(moved);
                added.decrement(moved);
            }
        }
        if (!added.isEmpty()) drops.add(added);
    }

    private static void dropAtPlayer(ServerWorld world, ServerPlayerEntity player, List<ItemStack> drops) {
        if (!world.getGameRules().getBoolean(GameRules.DO_TILE_DROPS)) return;
        for (ItemStack stack : drops) {
            ItemEntity item = new ItemEntity(world, player.getX(), player.getY(), player.getZ(),
                    stack, 0, 0, 0);
            item.setPickupDelay(0);
            world.spawnEntity(item);
        }
    }
}
