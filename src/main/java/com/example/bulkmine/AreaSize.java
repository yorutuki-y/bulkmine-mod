package com.example.bulkmine;

/** 範囲指定の大きさ(幅・高さ・奥行き)。 */
public record AreaSize(int width, int height, int depth) {
    public static final int MAX = 10;
    public static final AreaSize DEFAULT = new AreaSize(3, 3, 1);

    public AreaSize {
        width = clamp(width);
        height = clamp(height);
        depth = clamp(depth);
    }

    private static int clamp(int value) {
        return Math.max(1, Math.min(MAX, value));
    }

    @Override
    public String toString() {
        return width + "×" + height + "×" + depth;
    }
}
