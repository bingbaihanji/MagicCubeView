package com.bingbaihanji.cube.view2d;

import com.bingbaihanji.cube.model.CubeModel;
import com.bingbaihanji.cube.model.Face;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;

import java.util.function.Consumer;

/**
 * Concentric circles net: 3 bundles of 3 circles each.
 * 54 intersection points = 54 facelets.
 * Ported from the HTML prototype.
 */
public class ConcentricCirclesView extends Pane {
    private static final double[] BUNDLE_ANGLES = {30, 270, 150};
    private static final double BUNDLE_DIST = 150.0 / Math.sqrt(3);
    private static final double[] RADII = {126, 164, 203};
    private static final double STICKER_R = 9;

    private final CubeModel model;
    private final Canvas canvas;
    private Consumer<Face> onFaceClicked;

    public ConcentricCirclesView(CubeModel model) {
        this.model = model;
        this.canvas = new Canvas();
        getChildren().add(canvas);
        canvas.widthProperty().bind(widthProperty());
        canvas.heightProperty().bind(heightProperty());
        widthProperty().addListener((o, a, b) -> draw());
        heightProperty().addListener((o, a, b) -> draw());
        draw();
    }

    public void setOnFaceClicked(Consumer<Face> callback) {
        this.onFaceClicked = callback;
    }

    public void draw() {
        double w = canvas.getWidth();
        double h = canvas.getHeight();
        if (w <= 0 || h <= 0) return;

        GraphicsContext gc = canvas.getGraphicsContext2D();
        gc.clearRect(0, 0, w, h);

        double cx = w / 2;
        double cy = h / 2;

        double maxR = RADII[2] + BUNDLE_DIST + STICKER_R;
        double scale = Math.min(w, h) / (2.2 * maxR);
        gc.save();
        gc.translate(cx, cy);
        gc.scale(scale, scale);

        double[][] centers = new double[3][2];
        for (int i = 0; i < 3; i++) {
            double angle = Math.toRadians(BUNDLE_ANGLES[i]);
            centers[i][0] = BUNDLE_DIST * Math.cos(angle);
            centers[i][1] = BUNDLE_DIST * Math.sin(angle);
        }

        gc.setStroke(Color.gray(0.7));
        gc.setLineWidth(0.5);
        for (int bundle = 0; bundle < 3; bundle++) {
            for (double r : RADII) {
                gc.strokeOval(centers[bundle][0] - r, centers[bundle][1] - r, 2 * r, 2 * r);
            }
        }

        gc.setFill(Color.gray(0.4));
        for (int bundle = 0; bundle < 3; bundle++) {
            gc.fillOval(centers[bundle][0] - 3, centers[bundle][1] - 3, 6, 6);
        }

        for (Face face : Face.values()) {
            drawFaceStickers(gc, face, centers);
        }

        gc.restore();
    }

    private void drawFaceStickers(GraphicsContext gc, Face face, double[][] centers) {
        int axis = face.axis;
        int sign = face.value;

        int[] otherAxes = new int[2];
        int idx = 0;
        for (int a = 0; a < 3; a++) {
            if (a != axis) otherAxes[idx++] = a;
        }
        int ax1 = otherAxes[0], ax2 = otherAxes[1];

        Face[][] grid = model.getFaceGrid(face);
        int[] tangentAxes = face.tangentAxes();

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                int pos1 = getPosOnAxis(face, row, col, tangentAxes[0]);
                int pos2 = getPosOnAxis(face, row, col, tangentAxes[1]);

                double r1 = RADII[pos1 + 1];
                double r2 = RADII[pos2 + 1];

                double[] pt = circleIntersection(
                    centers[ax1][0], centers[ax1][1], r1,
                    centers[ax2][0], centers[ax2][1], r2,
                    sign > 0);

                if (pt != null) {
                    Face sticker = grid[row][col];
                    Color color = sticker != null ? sticker.color : Face.CORE_COLOR;
                    gc.setFill(color);
                    gc.fillOval(pt[0] - STICKER_R, pt[1] - STICKER_R,
                        2 * STICKER_R, 2 * STICKER_R);
                    gc.setStroke(Color.gray(0.3));
                    gc.setLineWidth(0.8);
                    gc.strokeOval(pt[0] - STICKER_R, pt[1] - STICKER_R,
                        2 * STICKER_R, 2 * STICKER_R);
                }
            }
        }
    }

    private int getPosOnAxis(Face face, int row, int col, int axis) {
        int[] tangentAxes = face.tangentAxes();
        if (axis == tangentAxes[0]) return row - 1;
        if (axis == tangentAxes[1]) return col - 1;
        return face.value;
    }

    private double[] circleIntersection(double x1, double y1, double r1,
                                        double x2, double y2, double r2,
                                        boolean closerToOrigin) {
        double dx = x2 - x1, dy = y2 - y1;
        double d = Math.sqrt(dx * dx + dy * dy);
        if (d > r1 + r2 || d < Math.abs(r1 - r2) || d == 0) return null;

        double a = (r1 * r1 - r2 * r2 + d * d) / (2 * d);
        double h2 = r1 * r1 - a * a;
        if (h2 < 0) return null;
        double h = Math.sqrt(h2);

        double mx = x1 + a * dx / d;
        double my = y1 + a * dy / d;

        double ix = mx + h * dy / d;
        double iy = my - h * dx / d;
        double jx = mx - h * dy / d;
        double jy = my + h * dx / d;

        double di = ix * ix + iy * iy;
        double dj = jx * jx + jy * jy;

        if (closerToOrigin) {
            return di <= dj ? new double[]{ix, iy} : new double[]{jx, jy};
        } else {
            return di > dj ? new double[]{ix, iy} : new double[]{jx, jy};
        }
    }
}
