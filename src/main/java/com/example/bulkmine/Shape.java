package com.example.bulkmine;

/** 一括破壊の形。 */
public enum Shape {
    VEIN("vein"),
    AREA("area"),
    STAIRS_DOWN("stairs_down"),
    STAIRS_UP("stairs_up"),
    TUNNEL("tunnel");

    private final String key;

    Shape(String key) {
        this.key = key;
    }

    public String translationKey() {
        return "bulkmine.shape." + key;
    }

    public static Shape byIndex(int index) {
        Shape[] all = values();
        return all[Math.floorMod(index, all.length)];
    }
}
