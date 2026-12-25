package com.example.bulkmine.client;

import com.example.bulkmine.AreaSize;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/** 幅・高さ・奥行きを +/- で決める画面。 */
public class RangeScreen extends Screen {
    private static final String[] LABELS = {"bulkmine.screen.width", "bulkmine.screen.height", "bulkmine.screen.depth"};
    private final int[] values;

    public RangeScreen(AreaSize current) {
        super(Text.translatable("bulkmine.screen.title"));
        values = new int[]{current.width(), current.height(), current.depth()};
    }

    @Override
    protected void init() {
        int cx = width / 2;
        int top = height / 2 - 50;
        for (int i = 0; i < 3; i++) {
            int index = i;
            int y = top + i * 26;
            addDrawableChild(ButtonWidget.builder(Text.literal("-"), b -> change(index, -1))
                    .dimensions(cx - 10, y, 20, 20).build());
            addDrawableChild(ButtonWidget.builder(Text.literal("+"), b -> change(index, 1))
                    .dimensions(cx + 50, y, 20, 20).build());
        }
        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.done"), b -> close())
                .dimensions(cx - 60, top + 90, 120, 20).build());
    }

    private void change(int index, int amount) {
        values[index] = Math.max(1, Math.min(AreaSize.MAX, values[index] + amount));
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context);
        int cx = width / 2;
        int top = height / 2 - 50;
        context.drawCenteredTextWithShadow(textRenderer, title, cx, top - 24, 0xFFFFFF);
        for (int i = 0; i < 3; i++) {
            int y = top + i * 26 + 6;
            context.drawCenteredTextWithShadow(textRenderer, Text.translatable(LABELS[i]), cx - 45, y, 0xFFFFFF);
            context.drawCenteredTextWithShadow(textRenderer, Text.literal(Integer.toString(values[i])), cx + 30, y, 0xFFFF55);
        }
        super.render(context, mouseX, mouseY, delta);
    }

    /** 「完了」でも Esc でも保存する。 */
    @Override
    public void close() {
        BulkMineClient.setSize(new AreaSize(values[0], values[1], values[2]));
        super.close();
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
