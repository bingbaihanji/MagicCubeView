package com.bingbaihanji.cube.view2d;

import com.bingbaihanji.cube.model.CubeModel;
import com.bingbaihanji.cube.model.Cubie;
import com.bingbaihanji.cube.model.Face;
import com.bingbaihanji.cube.model.Move;
import com.bingbaihanji.matrix.Vector3;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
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

    private final javafx.beans.property.DoubleProperty progressProperty =
            new javafx.beans.property.SimpleDoubleProperty(this, "animationProgress", 0.0);

    private Consumer<Face> onFaceClicked;

    private Timeline moveAnimation;

    private List<Flight> flights = List.of();

    private Set<Slot> hiddenSlots = Set.of();

    private double animationProgress;

    public ConcentricCirclesView(CubeModel model) {
        this.model = model;
        this.canvas = new Canvas();
        progressProperty.addListener((obs, oldValue, newValue) -> {
            animationProgress = newValue.doubleValue();
            draw();
        });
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
        if (w <= 0 || h <= 0) {
            return;
        }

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

        drawStaticStickers(gc, centers);
        drawFlyingStickers(gc);

        gc.restore();
    }

    /** Animate only the concentric ring that corresponds to the moved face layer. */
    public void animateMove(Move move) {
        if (moveAnimation != null) {
            moveAnimation.stop();
        }

        CubeModel target = model.copy();
        target.applyMove(move);
        flights = buildRingFlights(move, target, computeCenters());
        hiddenSlots = buildHiddenSlots(flights);
        animationProgress = 0.0;
        progressProperty.set(0.0);

        moveAnimation = new Timeline(
                new KeyFrame(Duration.ZERO, new KeyValue(progressProperty, 0.0)),
                new KeyFrame(Duration.millis(400), new KeyValue(progressProperty, 1.0))
        );
        // Don't finalize here — let finalizeAnimation() handle it after model update
        moveAnimation.setOnFinished(e -> {});
        moveAnimation.play();
    }

    /** Finalize animation after model has been updated. Clears flight data and redraws. */
    public void finalizeAnimation() {
        if (moveAnimation != null) {
            moveAnimation.stop();
            moveAnimation = null;
        }
        flights = List.of();
        hiddenSlots = Set.of();
        animationProgress = 0.0;
        draw();
    }

    private double[][] computeCenters() {
        double[][] centers = new double[3][2];
        for (int i = 0; i < 3; i++) {
            double angle = Math.toRadians(BUNDLE_ANGLES[i]);
            centers[i][0] = BUNDLE_DIST * Math.cos(angle);
            centers[i][1] = BUNDLE_DIST * Math.sin(angle);
        }
        return centers;
    }

    /** Compute the centroid of each face's 9 sticker positions (for same-face pivot). */
    private Map<Face, double[]> computeFaceCentroids(double[][] centers) {
        Map<Face, double[]> centroids = new HashMap<>();
        for (Face face : Face.values()) {
            double sx = 0, sy = 0;
            int count = 0;
            for (int row = 0; row < 3; row++) {
                for (int col = 0; col < 3; col++) {
                    double[] pt = slotPoint(new Slot(face, row, col), centers);
                    if (pt != null) {
                        sx += pt[0];
                        sy += pt[1];
                        count++;
                    }
                }
            }
            if (count > 0) {
                centroids.put(face, new double[]{sx / count, sy / count});
            }
        }
        return centroids;
    }

    private List<Flight> buildRingFlights(Move move, CubeModel target, double[][] centers) {
        Map<Integer, Cubie> targetById = new HashMap<>();
        for (Cubie cubie : target.getCubies()) {
            targetById.put(cubie.id, cubie);
        }

        Map<Face, double[]> centroids = computeFaceCentroids(centers);

        List<Flight> result = new ArrayList<>();
        int sign = move.ccw ? -1 : 1;
        for (Cubie cubie : model.getCubiesOnFace(move.face)) {
            Cubie targetCubie = targetById.get(cubie.id);
            if (targetCubie == null) {
                continue;
            }

            for (Map.Entry<String, Face> sticker : cubie.paint.entrySet()) {
                Slot from = findStickerSlot(cubie, sticker.getKey());
                Slot to = findStickerSlot(targetCubie, sticker.getKey());
                if (from == null || to == null || from.equals(to)) {
                    continue;
                }

                double[] fromPoint = slotPoint(from, centers);
                double[] toPoint = slotPoint(to, centers);
                if (fromPoint == null || toPoint == null) {
                    continue;
                }

                // planarFlightPath logic from HTML prototype:
                // Same-face stickers: pivot = face centroid, trackRadius = -1 (no ring-locking)
                // Cross-face stickers: pivot = rotating face's bundle center, trackRadius = specific ring
                double[] pivot;
                double sweep;
                double trackRadius;

                if (from.face == move.face && to.face == move.face) {
                    // Same-face sticker: pivot = centroid of the rotating face
                    pivot = centroids.get(move.face);
                    sweep = signedSweep(fromPoint, toPoint, pivot, sign);
                    trackRadius = -1; // No ring-locking
                } else {
                    // Cross-face sticker: pivot = rotating face's bundle center
                    int crossSign = move.face.value * sign;
                    pivot = centers[move.face.axis];
                    trackRadius = move.face.value > 0 ? RADII[0] : RADII[2];
                    sweep = signedSweep(fromPoint, toPoint, pivot, crossSign);
                }

                result.add(new Flight(from, to, fromPoint, toPoint, pivot, sweep,
                        trackRadius, sticker.getValue().color));
            }
        }
        return result;
    }

    private Set<Slot> buildHiddenSlots(List<Flight> flights) {
        Set<Slot> result = new HashSet<>();
        for (Flight flight : flights) {
            result.add(flight.fromSlot);
            result.add(flight.toSlot);
        }
        return result;
    }

    private Slot findStickerSlot(Cubie cubie, String localFaceKey) {
        Vector3 localNormal = switch (localFaceKey) {
            case "x+" -> new Vector3(1, 0, 0);
            case "x-" -> new Vector3(-1, 0, 0);
            case "y+" -> new Vector3(0, 1, 0);
            case "y-" -> new Vector3(0, -1, 0);
            case "z+" -> new Vector3(0, 0, 1);
            case "z-" -> new Vector3(0, 0, -1);
            default -> null;
        };
        if (localNormal == null) {
            return null;
        }

        Vector3 worldNormal = cubie.orient.applyTo(localNormal);
        Face face = faceFromNormal(worldNormal);
        if (face == null) {
            return null;
        }

        int[] tangentAxes = face.tangentAxes();
        int row = cubie.pos[tangentAxes[0]] + 1;
        int col = cubie.pos[tangentAxes[1]] + 1;
        if (row < 0 || row > 2 || col < 0 || col > 2) {
            return null;
        }
        return new Slot(face, row, col);
    }

    private Face faceFromNormal(Vector3 normal) {
        double ax = Math.abs(normal.x);
        double ay = Math.abs(normal.y);
        double az = Math.abs(normal.z);
        if (ax >= ay && ax >= az) {
            return normal.x > 0 ? Face.R : Face.L;
        }
        if (ay >= ax && ay >= az) {
            return normal.y > 0 ? Face.U : Face.D;
        }
        return normal.z > 0 ? Face.F : Face.B;
    }

    private double[] slotPoint(Slot slot, double[][] centers) {
        Face face = slot.face;
        int[] tangentAxes = face.tangentAxes();
        int pos1 = getPosOnAxis(face, slot.row, slot.col, tangentAxes[0]);
        int pos2 = getPosOnAxis(face, slot.row, slot.col, tangentAxes[1]);

        int[] otherAxes = otherAxes(face.axis);
        return circleIntersection(
                centers[otherAxes[0]][0], centers[otherAxes[0]][1], RADII[1 - pos1],
                centers[otherAxes[1]][0], centers[otherAxes[1]][1], RADII[1 - pos2],
                face.value > 0);
    }

    private double signedSweep(double[] from, double[] to, double[] center, int sign) {
        double start = Math.atan2(from[1] - center[1], from[0] - center[0]);
        double end = Math.atan2(to[1] - center[1], to[0] - center[0]);
        double sweep = end - start;
        while (sweep > Math.PI) {
            sweep -= Math.PI * 2.0;
        }
        while (sweep < -Math.PI) {
            sweep += Math.PI * 2.0;
        }
        if (sign > 0 && sweep <= 0) {
            sweep += Math.PI * 2.0;
        } else if (sign < 0 && sweep >= 0) {
            sweep -= Math.PI * 2.0;
        }
        return sweep;
    }

    private double[] polarLerp(Flight flight, double t) {
        double ox = flight.pivot[0];
        double oy = flight.pivot[1];
        double r0 = Math.hypot(flight.from[0] - ox, flight.from[1] - oy);
        double r1 = Math.hypot(flight.to[0] - ox, flight.to[1] - oy);
        double angle = Math.atan2(flight.from[1] - oy, flight.from[0] - ox) + flight.sweep * t;

        double trackRadius = flight.ringRadius;
        double radius;

        if (trackRadius < 0) {
            // No ring-locking (same-face stickers): simple linear interpolation
            radius = r0 + (r1 - r0) * t;
        } else {
            // Ring-locking (cross-face stickers): 3-phase docking
            // 前14%径向移动到轨道，中间72%沿弧旋转，后14%径向移动到目标
            if (t < 0.14) {
                double dt = t / 0.14;
                radius = r0 + (trackRadius - r0) * dt;
            } else if (t < 0.86) {
                radius = trackRadius;
            } else {
                double dt = (t - 0.86) / 0.14;
                radius = trackRadius + (r1 - trackRadius) * dt;
            }
        }

        return new double[]{ox + radius * Math.cos(angle), oy + radius * Math.sin(angle)};
    }

    private double ease(double t) {
        return t < 0.5 ? 2.0 * t * t : 1.0 - Math.pow(-2.0 * t + 2.0, 2.0) / 2.0;
    }

    private void drawStaticStickers(GraphicsContext gc, double[][] centers) {
        for (Face face : Face.values()) {
            drawFaceStickers(gc, face, centers);
        }
    }

    private void drawFlyingStickers(GraphicsContext gc) {
        if (flights.isEmpty()) {
            return;
        }
        double t = ease(animationProgress);
        for (Flight flight : flights) {
            double[] pt = polarLerp(flight, t);
            drawSticker(gc, pt[0], pt[1], flight.color);
        }
    }

    private void drawFaceStickers(GraphicsContext gc, Face face, double[][] centers) {
        int axis = face.axis;
        int sign = face.value;

        int[] otherAxes = otherAxes(axis);
        int ax1 = otherAxes[0], ax2 = otherAxes[1];

        Face[][] grid = model.getFaceGrid(face);
        int[] tangentAxes = face.tangentAxes();

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                int pos1 = getPosOnAxis(face, row, col, tangentAxes[0]);
                int pos2 = getPosOnAxis(face, row, col, tangentAxes[1]);

                double r1 = RADII[1 - pos1];
                double r2 = RADII[1 - pos2];

                double[] pt = circleIntersection(
                        centers[ax1][0], centers[ax1][1], r1,
                        centers[ax2][0], centers[ax2][1], r2,
                        sign > 0);

                if (pt != null && !hiddenSlots.contains(new Slot(face, row, col))) {
                    Face sticker = grid[row][col];
                    Color color = sticker != null ? sticker.color : Face.CORE_COLOR;
                    drawSticker(gc, pt[0], pt[1], color);
                }
            }
        }
    }

    private void drawSticker(GraphicsContext gc, double x, double y, Color color) {
        gc.setFill(color);
        gc.fillOval(x - STICKER_R, y - STICKER_R, 2 * STICKER_R, 2 * STICKER_R);
        gc.setStroke(Color.gray(0.3));
        gc.setLineWidth(0.8);
        gc.strokeOval(x - STICKER_R, y - STICKER_R, 2 * STICKER_R, 2 * STICKER_R);
    }

    private int[] otherAxes(int axis) {
        int[] axes = new int[2];
        int idx = 0;
        for (int a = 0; a < 3; a++) {
            if (a != axis) {
                axes[idx++] = a;
            }
        }
        return axes;
    }

    private int getPosOnAxis(Face face, int row, int col, int axis) {
        int[] tangentAxes = face.tangentAxes();
        if (axis == tangentAxes[0]) {
            return row - 1;
        }
        if (axis == tangentAxes[1]) {
            return col - 1;
        }
        return face.value;
    }

    private double[] circleIntersection(double x1, double y1, double r1,
                                        double x2, double y2, double r2,
                                        boolean closerToOrigin) {
        double dx = x2 - x1, dy = y2 - y1;
        double d = Math.sqrt(dx * dx + dy * dy);
        if (d > r1 + r2 || d < Math.abs(r1 - r2) || d == 0) {
            return null;
        }

        double a = (r1 * r1 - r2 * r2 + d * d) / (2 * d);
        double h2 = r1 * r1 - a * a;
        if (h2 < 0) {
            return null;
        }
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

    private record Slot(Face face, int row, int col) {}

    private record Flight(
            Slot fromSlot,
            Slot toSlot,
            double[] from,
            double[] to,
            double[] pivot,
            double sweep,
            double ringRadius,
            Color color
    ) {}
}
