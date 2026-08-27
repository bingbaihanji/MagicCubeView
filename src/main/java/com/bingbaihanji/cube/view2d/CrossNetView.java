package com.bingbaihanji.cube.view2d;

import com.bingbaihanji.cube.model.CubeModel;
import com.bingbaihanji.cube.model.Face;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;

import java.util.function.Consumer;

/**
 * 十字展开图视图.
 * <p>
 * 以经典十字形布局展示魔方6个面的贴纸状态:
 * <pre>
 *        [U]
 *   [L]  [F]  [R]  [B]
 *        [D]
 * </pre>
 * <p>
 * 每个面由3×3的圆角矩形网格组成,颜色从模型的 {@link CubeModel#getFaceGrid(Face)} 查询.
 * 支持鼠标点击面触发旋转操作.
 */
public class CrossNetView extends Pane {

    /** 单个贴纸格子的边长(像素) */
    private static final double CELL = 38;

    /** 格子之间的间隙(像素) */
    private static final double GAP = 2;

    /** 圆角矩形的圆角半径 */
    private static final double CORNER_R = 3;

    /** 单个面的总宽度(3个格子 + 2个间隙) */
    private static final double FACE_W = 3 * CELL + 2 * GAP;

    /** 面与面之间的间距 */
    private static final double FACE_GAP = 6;

    /** 魔方状态模型 */
    private final CubeModel model;

    /** 绘图画布 */
    private final Canvas canvas;

    /** 面点击回调 */
    private Consumer<Face> onFaceClicked;

    /**
     * 创建十字展开图视图.
     *
     * @param model 魔方状态模型
     */
    public CrossNetView(CubeModel model) {
        this.model = model;
        this.canvas = new Canvas();
        getChildren().add(canvas);
        canvas.widthProperty().bind(widthProperty());
        canvas.heightProperty().bind(heightProperty());
        widthProperty().addListener((o, a, b) -> draw());
        heightProperty().addListener((o, a, b) -> draw());
        canvas.setOnMouseClicked(this::handleClick);
        draw();
    }

    /**
     * 设置面点击回调.
     *
     * @param callback 点击时接收被点击的 Face 枚举
     */
    public void setOnFaceClicked(Consumer<Face> callback) {
        this.onFaceClicked = callback;
    }

    /**
     * 主绘制方法,清空画布后重绘十字展开图.
     * <p>
     * 计算6个面在画布上的位置,依次绘制每个面的3×3贴纸网格.
     */
    public void draw() {
        double w = canvas.getWidth();
        double h = canvas.getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }

        GraphicsContext gc = canvas.getGraphicsContext2D();
        gc.clearRect(0, 0, w, h);

        // 计算整体布局的起始偏移(居中)
        double totalW = 4 * (FACE_W + FACE_GAP);
        double totalH = 3 * (FACE_W + FACE_GAP);
        double startX = (w - totalW) / 2;
        double startY = (h - totalH) / 2;

        double row1Y = startY + FACE_W + FACE_GAP;

        // 6个面的位置:U在上中,L/F/R/B在中间行,D在下中
        double[][] positions = new double[6][2];
        positions[Face.U.ordinal()] = new double[]{startX + (FACE_W + FACE_GAP), startY};
        positions[Face.L.ordinal()] = new double[]{startX, row1Y};
        positions[Face.F.ordinal()] = new double[]{startX + (FACE_W + FACE_GAP), row1Y};
        positions[Face.R.ordinal()] = new double[]{startX + 2 * (FACE_W + FACE_GAP), row1Y};
        positions[Face.B.ordinal()] = new double[]{startX + 3 * (FACE_W + FACE_GAP), row1Y};
        positions[Face.D.ordinal()] = new double[]{startX + (FACE_W + FACE_GAP), startY + 2 * (FACE_W + FACE_GAP)};

        for (Face face : Face.values()) {
            drawFace(gc, face, positions[face.ordinal()][0], positions[face.ordinal()][1]);
        }
    }

    /**
     * 绘制单个面的3×3贴纸网格.
     *
     * @param gc   绘图上下文
     * @param face 要绘制的面
     * @param x    面的左上角X坐标
     * @param y    面的左上角Y坐标
     */
    private void drawFace(GraphicsContext gc, Face face, double x, double y) {
        Face[][] grid = model.getFaceGrid(face);

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                double cx = x + col * (CELL + GAP);
                double cy = y + row * (CELL + GAP);

                Face sticker = grid[row][col];
                Color color = sticker != null ? sticker.color : Face.CORE_COLOR;

                gc.setFill(color);
                gc.fillRoundRect(cx, cy, CELL, CELL, CORNER_R, CORNER_R);

                gc.setStroke(Color.gray(0.3));
                gc.setLineWidth(1);
                gc.strokeRoundRect(cx, cy, CELL, CELL, CORNER_R, CORNER_R);
            }
        }

        // 绘制面标签(如 U,D,F 等)
        gc.setFill(Color.gray(0.2));
        gc.setFont(javafx.scene.text.Font.font(12));
        gc.fillText(face.notation, x + FACE_W / 2 - 4, y - 4);
    }

    /**
     * 计算6个面在画布上的位置坐标.
     *
     * @return 6×2 数组,索引对应 Face.ordinal(),值为 [x, y]
     */
    private double[][] computePositions() {
        double w = canvas.getWidth();
        double h = canvas.getHeight();
        double totalW = 4 * (FACE_W + FACE_GAP);
        double totalH = 3 * (FACE_W + FACE_GAP);
        double startX = (w - totalW) / 2;
        double startY = (h - totalH) / 2;
        double row1Y = startY + FACE_W + FACE_GAP;

        double[][] positions = new double[6][2];
        positions[Face.U.ordinal()] = new double[]{startX + (FACE_W + FACE_GAP), startY};
        positions[Face.L.ordinal()] = new double[]{startX, row1Y};
        positions[Face.F.ordinal()] = new double[]{startX + (FACE_W + FACE_GAP), row1Y};
        positions[Face.R.ordinal()] = new double[]{startX + 2 * (FACE_W + FACE_GAP), row1Y};
        positions[Face.B.ordinal()] = new double[]{startX + 3 * (FACE_W + FACE_GAP), row1Y};
        positions[Face.D.ordinal()] = new double[]{startX + (FACE_W + FACE_GAP), startY + 2 * (FACE_W + FACE_GAP)};
        return positions;
    }

    /**
     * 处理鼠标点击事件,判断点击位置属于哪个面并触发回调.
     *
     * @param e 鼠标事件
     */
    private void handleClick(MouseEvent e) {
        if (e.getButton() != MouseButton.PRIMARY || onFaceClicked == null) {
            return;
        }

        double mx = e.getX();
        double my = e.getY();

        double[][] positions = computePositions();

        for (Face face : Face.values()) {
            double fx = positions[face.ordinal()][0];
            double fy = positions[face.ordinal()][1];
            if (mx >= fx && mx <= fx + FACE_W && my >= fy && my <= fy + FACE_W) {
                onFaceClicked.accept(face);
                return;
            }
        }
    }
}
