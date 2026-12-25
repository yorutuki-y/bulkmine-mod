package com.example.bulkmine.client;

import com.example.bulkmine.AreaSize;
import com.example.bulkmine.BlockRules;
import com.example.bulkmine.Shape;
import com.example.bulkmine.Shapes;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

/** 壊れる予定のブロックを枠線で表示する(壁の向こうも見える)。 */
final class Highlight {
    private static List<BlockPos> blocks = List.of();

    private Highlight() {
    }

    static void clear() {
        blocks = List.of();
    }

    /** 毎ティック、照準の先から対象を計算し直す。 */
    static void update(MinecraftClient client, Shape shape, AreaSize size) {
        clear();
        if (client.player == null || client.world == null) return;
        if (!(client.crosshairTarget instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;

        BlockPos origin = hit.getBlockPos();
        BlockState state = client.world.getBlockState(origin);
        if (!BlockRules.canActivate(client.player, state)) return;

        List<BlockPos> result = new ArrayList<>();
        result.add(origin);
        for (BlockPos pos : Shapes.collect(shape, client.world, origin, state, hit.getSide(),
                client.player.getHorizontalFacing(), size)) {
            if (BlockRules.canBreak(client.world, client.player, pos)) result.add(pos);
        }
        blocks = result;
    }

    static void render(WorldRenderContext context) {
        if (blocks.isEmpty()) return;

        Vec3d camera = context.camera().getPos();
        MatrixStack matrices = context.matrixStack();
        matrices.push();
        matrices.translate(-camera.x, -camera.y, -camera.z);

        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        RenderSystem.disableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuffer();
        buffer.begin(VertexFormat.DrawMode.DEBUG_LINES, VertexFormats.POSITION_COLOR);
        for (BlockPos pos : blocks) {
            WorldRenderer.drawBox(matrices, buffer, new Box(pos), 1.0f, 1.0f, 1.0f, 0.7f);
        }
        tessellator.draw();

        RenderSystem.disableBlend();
        RenderSystem.enableDepthTest();
        matrices.pop();
    }
}
