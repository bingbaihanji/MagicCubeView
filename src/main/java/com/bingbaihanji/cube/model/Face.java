package com.bingbaihanji.cube.model;

import javafx.scene.paint.Color;

public enum Face {
    U(1, 1, "#F5F5F5", "U"),   // 国际标准: 上面白色
    D(1, -1, "#F7D000", "D"),   // 国际标准: 下面黄色
    F(2, 1, "#1FAA4A", "F"),   // 国际标准: 前面绿色
    B(2, -1, "#1E6FD6", "B"),   // 国际标准: 后面蓝色
    R(0, 1, "#D92121", "R"),   // 右面红色
    L(0, -1, "#FF7A1A", "L");  // 左面橙色

    public static final Color CORE_COLOR = Color.web("#2A2A2A");

    public final int axis;

    public final int value;

    public final String colorHex;

    public final String notation;

    public final Color color;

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
