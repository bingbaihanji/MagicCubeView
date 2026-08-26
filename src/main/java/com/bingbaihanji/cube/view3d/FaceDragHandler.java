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

/**
 * 处理 Ctrl+鼠标左键 拖拽魔方面进行旋转。
 * 普通鼠标左键拖拽由 MouseInteraction 处理弧球旋转。
 */
public class FaceDragHandler {

    private final Cube3DView cube3DView;

    private final CubeModel model;

    private Consumer<Move> onMoveTriggered;

    // Drag state — only active when Ctrl is held
    private boolean dragging = false;

    private Face hitFace = null;

    private Point2D pressScreen = null;

    public FaceDragHandler(Cube3DView cube3DView, CubeModel model) {
        this.cube3DView = cube3DView;
        this.model = model;
    }

    public void setOnMoveTriggered(Consumer<Move> callback) {
        this.onMoveTriggered = callback;
    }

    /**
     * Attach event filters to the SubScene. Only Ctrl+Left-press starts face drag;
     * all other events pass through to MouseInteraction for arcball rotation.
     */
    public void attachToSubScene(SubScene subScene) {
        subScene.addEventFilter(MouseEvent.MOUSE_PRESSED, this::handlePress);
        subScene.addEventFilter(MouseEvent.MOUSE_DRAGGED, this::handleDrag);
        subScene.addEventFilter(MouseEvent.MOUSE_RELEASED, this::handleRelease);
    }

    private void handlePress(MouseEvent e) {
        // Only start face drag on Ctrl + Left mouse button
        if (e.getButton() != MouseButton.PRIMARY || !e.isControlDown()) {
            return; // Let MouseInteraction handle arcball rotation
        }

        Node hit = pickCubieFace(e);
        if (hit == null) {
            return;
        }

        Cubie3D cubie3D = findParentCubie3D(hit);
        if (cubie3D == null) {
            return;
        }

        hitFace = (Face) hit.getUserData();
        if (hitFace == null) {
            return;
        }

        dragging = true;
        pressScreen = new Point2D(e.getScreenX(), e.getScreenY());
        e.consume();
    }

    private void handleDrag(MouseEvent e) {
        if (!dragging) {
            return; // Not our drag — pass through
        }

        Point2D current = new Point2D(e.getScreenX(), e.getScreenY());
        Point2D delta = current.subtract(pressScreen);

        if (delta.magnitude() > 8) {
            Move move = determineMove(hitFace, delta);
            if (move != null && onMoveTriggered != null) {
                onMoveTriggered.accept(move);
            }
            dragging = false;
            hitFace = null;
            pressScreen = null;
        }
        e.consume();
    }

    private void handleRelease(MouseEvent e) {
        if (!dragging) {
            return; // Not our drag — pass through
        }
        dragging = false;
        hitFace = null;
        pressScreen = null;
        e.consume();
    }

    private Node pickCubieFace(MouseEvent e) {
        javafx.scene.input.PickResult pr = e.getPickResult();
        if (pr == null) {
            return null;
        }
        Node node = pr.getIntersectedNode();
        if (!(node instanceof Box)) {
            return null;
        }

        // Verify parent is a Cubie3D
        if (!(node.getParent() instanceof Cubie3D)) {
            return null;
        }

        return node;
    }

    private Cubie3D findParentCubie3D(Node node) {
        javafx.scene.Parent parent = node.getParent();
        if (parent instanceof Cubie3D cubie3D) {
            return cubie3D;
        }
        return null;
    }

    /**
     * Determine the Move from a face hit and a screen-space drag direction.
     */
    private Move determineMove(Face face, Point2D delta) {
        // Get tangent axes in model space
        int[] tangentAxes = face.tangentAxes();
        int axis0 = tangentAxes[0];
        int axis1 = tangentAxes[1];

        // Project model tangent axes to screen space
        Point3D tan0Model = axisToVector(axis0);
        Point3D tan1Model = axisToVector(axis1);

        Transform localToScene = cube3DView.getCubeGroup().getLocalToSceneTransform();
        // A tangent is a direction, so do not apply the transform translation.
        Point3D tan0Scene = localToScene.deltaTransform(tan0Model);
        Point3D tan1Scene = localToScene.deltaTransform(tan1Model);

        // Project to 2D (ignore Z)
        Point2D tan0Projected = new Point2D(tan0Scene.getX(), tan0Scene.getY());
        Point2D tan1Projected = new Point2D(tan1Scene.getX(), tan1Scene.getY());
        if (tan0Projected.magnitude() < 1e-6 || tan1Projected.magnitude() < 1e-6) {
            return null;
        }
        Point2D tan0Screen = tan0Projected.normalize();
        Point2D tan1Screen = tan1Projected.normalize();

        // Compare drag direction with projected axes
        double dot0 = delta.getX() * tan0Screen.getX() + delta.getY() * tan0Screen.getY();
        double dot1 = delta.getX() * tan1Screen.getX() + delta.getY() * tan1Screen.getY();

        boolean alongAxis0 = Math.abs(dot0) > Math.abs(dot1);
        int rotationAxis;
        boolean positive;

        if (alongAxis0) {
            rotationAxis = axis1;
            positive = dot0 > 0;
        } else {
            rotationAxis = axis0;
            positive = dot1 < 0;
        }

        boolean ccw = adjustDirection(face, rotationAxis, positive);
        return new Move(face, ccw);
    }

    private Point3D axisToVector(int axis) {
        return switch (axis) {
            case 0 -> new Point3D(1, 0, 0);
            case 1 -> new Point3D(0, 1, 0);
            case 2 -> new Point3D(0, 0, 1);
            default -> Point3D.ZERO;
        };
    }

    /**
     * Adjust CW/CCW based on face orientation.
     * The positive drag direction maps to CCW when face.value > 0,
     * and CW when face.value < 0 (standard Rubik's convention).
     */
    private boolean adjustDirection(Face face, int rotationAxis, boolean positive) {
        if (face.value > 0) {
            return !positive;
        } else {
            return positive;
        }
    }

    public boolean isDragging() {return dragging;}
}
