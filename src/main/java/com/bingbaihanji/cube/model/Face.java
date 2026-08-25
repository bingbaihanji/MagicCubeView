package com.bingbaihanji.cube.model;

import javafx.scene.paint.Color;

public enum Face {
    U(1,  1, "#f7d000", "U"),
    D(1, -1, "#f5f5f5", "D"),
    F(2,  1, "#1e6fd6", "F"),
    B(2, -1, "#1faa4a", "B"),
    R(0,  1, "#d92121", "R"),
    L(0, -1, "#ff7a1a", "L");

    public final int axis;
    public final int value;
    public final String colorHex;
    public final String notation;
    public final Color color;

    public static final Color CORE_COLOR = Color.web("#2a2a2a");

    Face(int axis, int value, String colorHex, String notation) {
        this.axis = axis;
        this.value = value;
        this.colorHex = colorHex;
        this.notation = notation;
        this.color = Color.web(colorHex);
    }

    public double[] modelNormal() {
        double[] n = new double[3];
        n[axis] = value;
        return n;
    }

    public double[] javafxNormal() {
        double[] n = modelNormal();
        n[1] = -n[1];
        n[2] = -n[2];
        return n;
    }

    public int rotationAxis() {
        return axis;
    }

    public int[] tangentAxes() {
        return switch (axis) {
            case 0 -> new int[]{1, 2};
            case 1 -> new int[]{0, 2};
            case 2 -> new int[]{0, 1};
            default -> throw new IllegalStateException();
        };
    }

    public String localFaceKey() {
        return switch (axis) {
            case 0 -> value > 0 ? "x+" : "x-";
            case 1 -> value > 0 ? "y+" : "y-";
            case 2 -> value > 0 ? "z+" : "z-";
            default -> throw new IllegalStateException();
        };
    }
}
