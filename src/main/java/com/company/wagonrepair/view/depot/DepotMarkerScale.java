package com.company.wagonrepair.view.depot;

/**
 * Шкала маркера депо: радиус и цвет зависят от числа ремонтов.
 * До 25 — зелёный, 25–31 — оранжевый, от 32 — красный.
 */
public final class DepotMarkerScale {

    public static final int WARNING_THRESHOLD = 25;
    public static final int CRITICAL_THRESHOLD = 32;

    public static final String GREEN = "#2E7D32";
    public static final String ORANGE = "#EF6C00";
    public static final String RED = "#C62828";

    private final int radius;
    private final String color;

    private DepotMarkerScale(int radius, String color) {
        this.radius = radius;
        this.color = color;
    }

    public static DepotMarkerScale of(int repairs) {
        if (repairs >= CRITICAL_THRESHOLD) {
            return new DepotMarkerScale(16, RED);
        }
        if (repairs >= WARNING_THRESHOLD) {
            return new DepotMarkerScale(12, ORANGE);
        }
        return new DepotMarkerScale(8, GREEN);
    }

    public int getRadius() {
        return radius;
    }

    public String getColor() {
        return color;
    }
}
