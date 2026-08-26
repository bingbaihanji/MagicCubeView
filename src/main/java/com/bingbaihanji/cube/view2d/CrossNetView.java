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
 * Traditional cross-shaped net:
 *        [U]
 *   [L]  [F]  [R]  [B]
 *        [D]
 */
public class CrossNetView extends Pane {

    private static final double CELL = 38;

    private static final double GAP = 2;

    private static final double CORNER_R = 3;

    private static final double FACE_W = 3 * CELL + 2 * GAP;

    private static final double FACE_GAP = 6;

    private final CubeModel model;

    private final Canvas canvas;

    private Consumer<Face> onFaceClicked;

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

    public void setOnFaceClicked(Consumer<Face> callback) {
        this.onFaceClicked = callback;
    }

    public void draw() {
        double w = canvas.getWidth();
        double h = canvas.getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }

        GraphicsContext gc = canvas.getGraphicsContext2D();
        gc.clearRect(0, 0, w, h);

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

        for (Face face : Face.values()) {
            drawFace(gc, face, positions[face.ordinal()][0], positions[face.ordinal()][1]);
        }
    }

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

        gc.setFill(Color.gray(0.2));
        gc.setFont(javafx.scene.text.Font.font(12));
        gc.fillText(face.notation, x + FACE_W / 2 - 4, y - 4);
    }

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
