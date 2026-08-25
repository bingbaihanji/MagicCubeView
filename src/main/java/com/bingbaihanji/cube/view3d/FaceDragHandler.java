package com.bingbaihanji.cube.view3d;

import com.bingbaihanji.cube.model.CubeModel;
import com.bingbaihanji.cube.model.Face;
import com.bingbaihanji.cube.model.Move;
import javafx.geometry.Point2D;
import javafx.geometry.Point3D;
import javafx.scene.Node;
import javafx.scene.SubScene;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.shape.Box;
import javafx.scene.transform.Transform;

import java.util.function.Consumer;

public class FaceDragHandler {
    private static final double DRAG_THRESHOLD = 30.0;

    private final Cube3DView cube3DView;
    private final CubeModel model;

    private boolean dragging = false;
    private Face hitFace = null;
    private Point2D dragStart = null;
    private boolean moveTriggered = false;

    private Consumer<Move> onMoveTriggered;

    public FaceDragHandler(Cube3DView cube3DView, CubeModel model) {
        this.cube3DView = cube3DView;
        this.model = model;
        attachHandlers();
    }

    public void setOnMoveTriggered(Consumer<Move> callback) {
        this.onMoveTriggered = callback;
    }

    private void attachHandlers() {
        SubScene subScene = cube3DView.getSubScene();
        subScene.addEventFilter(MouseEvent.MOUSE_PRESSED, this::handlePressed);
        subScene.addEventFilter(MouseEvent.MOUSE_DRAGGED, this::handleDragged);
        subScene.addEventFilter(MouseEvent.MOUSE_RELEASED, this::handleReleased);
    }

    private void handlePressed(MouseEvent e) {
        if (e.getButton() != MouseButton.PRIMARY) return;
        if (cube3DView.isAnimating()) return;

        Node hitNode = e.getPickResult().getIntersectedNode();

        if (hitNode instanceof Box box && box.getUserData() instanceof Face face) {
            Node parent = hitNode.getParent();
            if (parent instanceof Cubie3D) {
                hitFace = face;
                dragStart = new Point2D(e.getX(), e.getY());
                moveTriggered = false;
                dragging = true;
                e.consume();
            }
        }
    }

    private void handleDragged(MouseEvent e) {
        if (!dragging || moveTriggered) return;

        Point2D current = new Point2D(e.getX(), e.getY());
        Point2D delta = current.subtract(dragStart);
        double dist = delta.magnitude();

        if (dist > DRAG_THRESHOLD) {
            Move move = determineMove(delta);
            if (move != null && onMoveTriggered != null) {
                moveTriggered = true;
                onMoveTriggered.accept(move);
            }
        }

        e.consume();
    }

    private void handleReleased(MouseEvent e) {
        if (dragging) {
            dragging = false;
            hitFace = null;
            dragStart = null;
            moveTriggered = false;
        }
    }

    private Move determineMove(Point2D delta) {
        if (hitFace == null) return null;

        int[] tangentAxes = hitFace.tangentAxes();

        Point2D axis1Screen = projectAxisToScreen(tangentAxes[0]);
        Point2D axis2Screen = projectAxisToScreen(tangentAxes[1]);

        if (axis1Screen == null || axis2Screen == null) return null;

        Point2D norm1 = axis1Screen.normalize();
        Point2D norm2 = axis2Screen.normalize();
        double proj1 = delta.getX() * norm1.getX() + delta.getY() * norm1.getY();
        double proj2 = delta.getX() * norm2.getX() + delta.getY() * norm2.getY();

        int rotAxis;
        boolean ccw;
        if (Math.abs(proj1) > Math.abs(proj2)) {
            rotAxis = tangentAxes[1];
            ccw = proj1 > 0;
        } else {
            rotAxis = tangentAxes[0];
            ccw = proj2 > 0;
        }

        ccw = adjustDirection(hitFace, rotAxis, ccw);

        return new Move(hitFace, ccw);
    }

    private Point2D projectAxisToScreen(int axis) {
        double[] dir = new double[]{0, 0, 0};
        dir[axis] = 1;

        Transform cameraTransform = cube3DView.getCameraSystem()
            .getCameraRootTransform().getLocalToSceneTransform();

        Point3D p0 = cameraTransform.transform(0, 0, 0);
        Point3D p1 = cameraTransform.transform(dir[0], dir[1], dir[2]);

        if (p0 == null || p1 == null) return null;

        return new Point2D(p1.getX() - p0.getX(), p1.getY() - p0.getY());
    }

    private boolean adjustDirection(Face face, int rotAxis, boolean ccw) {
        boolean flip = false;
        if (face.value < 0) flip = !flip;
        if (rotAxis == 1) flip = !flip;
        return ccw ^ flip;
    }
}
