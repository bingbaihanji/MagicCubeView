package com.bingbaihanji.cube.view3d;

import com.bingbaihanji.camera.CameraSystem;
import com.bingbaihanji.camera.ViewPreset;
import com.bingbaihanji.cube.model.CubeModel;
import com.bingbaihanji.cube.model.Cubie;
import com.bingbaihanji.cube.model.Face;
import com.bingbaihanji.cube.model.Move;
import com.bingbaihanji.rotation.QuaternionRotation;
import com.bingbaihanji.view.ViewingAxes;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.geometry.Point3D;
import javafx.scene.AmbientLight;
import javafx.scene.Group;
import javafx.scene.PointLight;
import javafx.scene.SceneAntialiasing;
import javafx.scene.SubScene;
import javafx.scene.input.MouseEvent;
import javafx.scene.paint.Color;
import javafx.scene.transform.Rotate;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Cube3DView {

    private final CubeModel model;

    private final CameraSystem cameraSystem;

    private final ViewingAxes viewingAxes;

    // World rotation is handled by the same quaternion-based ArcBall strategy used by the rest of the app.
    private final QuaternionRotation worldRotationStrategy = new QuaternionRotation();

    private SubScene subScene;

    private Group sceneRoot;

    private Group worldRoot;

    private Group cubeGroup;

    private Group rotateGroup;

    private Map<Cubie, Cubie3D> cubieMap = new HashMap<>();

    private boolean animating = false;

    private FaceDragHandler faceDragHandler;

    private double mousePosX, mousePosY;

    public Cube3DView(CubeModel model) {
        this.model = model;
        this.cameraSystem = new CameraSystem(new QuaternionRotation());
        this.viewingAxes = new ViewingAxes(100);
        init();
    }

    private void init() {
        worldRoot = new Group();
        cubeGroup = new Group();
        rotateGroup = new Group();
        worldRoot.getChildren().addAll(cubeGroup, rotateGroup);

        // Apply quaternion ArcBall rotation to worldRoot
        worldRoot.getTransforms().add(worldRotationStrategy.getRotationAffine());

        buildCubies();

        AmbientLight ambient = new AmbientLight(Color.color(0.9, 0.9, 0.9));
        PointLight point1 = new PointLight(Color.color(0.5, 0.5, 0.5));
        point1.setTranslateX(8);
        point1.setTranslateY(-10);
        point1.setTranslateZ(-12);
        PointLight point2 = new PointLight(Color.color(0.3, 0.3, 0.3));
        point2.setTranslateX(-8);
        point2.setTranslateY(10);
        point2.setTranslateZ(12);
        worldRoot.getChildren().addAll(ambient, point1, point2);

        // Set initial viewing angle via rotation strategy
        cameraSystem.getRotationStrategy().reset(-24, -35);
        cameraSystem.getCamera().setTranslateZ(-8);
        cameraSystem.getCamera().setFieldOfView(30);

        // Scene graph: sceneRoot contains both camera hierarchy and world
        sceneRoot = new Group();
        sceneRoot.getChildren().addAll(cameraSystem.getCameraRootTransform(), worldRoot);

        subScene = new SubScene(sceneRoot, 600, 500, true, SceneAntialiasing.BALANCED);
        subScene.setCamera(cameraSystem.getCamera());
        subScene.setFill(Color.web("#2a2a2a"));

        // Attach face-drag filters first so Ctrl+drag is reserved for layer turns.
        faceDragHandler = new FaceDragHandler(this, model);
        faceDragHandler.attachToSubScene(subScene);

        // Attach mouse handlers for ArcBall rotation on worldRoot
        attachMouseHandlers();
    }

    /**
     * Attach mouse handlers for ArcBall rotation.
     * Left drag = rotate cube (ArcBall), Ctrl+Left drag = rotate face (FaceDragHandler).
     */
    private void attachMouseHandlers() {
        subScene.setOnMousePressed(this::handleMousePressed);
        subScene.setOnMouseDragged(this::handleMouseDragged);
        subScene.setOnScroll(e -> {
            // Scroll to zoom
            cameraSystem.getCamera().setTranslateZ(
                    cameraSystem.getCamera().getTranslateZ() + e.getDeltaY() * 0.01);
            e.consume();
        });
    }

    private void handleMousePressed(MouseEvent e) {
        if (e.isControlDown()) {
            return;
        }
        mousePosX = e.getX();
        mousePosY = e.getY();
        worldRotationStrategy.updateFromAffine();
    }

    private void handleMouseDragged(MouseEvent e) {
        if (e.isControlDown()) {
            return; // Ctrl+drag is for FaceDragHandler
        }
        if (!e.isPrimaryButtonDown()) {
            return;
        }

        double currX = e.getX();
        double currY = e.getY();

        int width = (int) subScene.getWidth();
        int height = (int) subScene.getHeight();

        worldRotationStrategy.applyDragRotation(
                width, height, currX, currY, mousePosX, mousePosY, 1.0);

        // Update mini axes
        viewingAxes.updateAxes(worldRotationStrategy.getRotationAffine());

        mousePosX = currX;
        mousePosY = currY;
    }

    public void buildCubies() {
        cubeGroup.getChildren().clear();
        cubieMap.clear();
        for (Cubie cubie : model.getCubies()) {
            Cubie3D cubie3D = new Cubie3D(cubie);
            cubieMap.put(cubie, cubie3D);
            cubeGroup.getChildren().add(cubie3D);
        }
    }

    public void refreshFromModel() {
        for (Map.Entry<Cubie, Cubie3D> entry : cubieMap.entrySet()) {
            entry.getValue().rebuild();
        }
    }

    /** Rebuild the scene nodes after CubeModel creates a new cubie collection. */
    public void rebuildFromModel() {
        buildCubies();
    }

    public void animateMove(Move move, Runnable onFinished) {
        if (animating) {
            return;
        }
        animating = true;

        Face face = move.face;
        double angleDeg = move.ccw ? 90.0 : -90.0;
        if (move.count == 2) {
            angleDeg *= 2;
        }

        List<Cubie3D> affected = new ArrayList<>();
        for (Cubie cubie : model.getCubiesOnFace(face)) {
            Cubie3D cubie3D = cubieMap.get(cubie);
            if (cubie3D != null) {
                affected.add(cubie3D);
            }
        }

        for (Cubie3D c : affected) {
            cubeGroup.getChildren().remove(c);
            rotateGroup.getChildren().add(c);
        }

        // Cubies retain their world coordinates inside this group. Rotating around
        // the group's origin therefore already uses the cube center as the pivot.

        Rotate rotate = new Rotate(0, Point3D.ZERO);
        switch (face.axis) {
            case 0 -> rotate.setAxis(Rotate.X_AXIS);
            case 1 -> rotate.setAxis(Rotate.Y_AXIS);
            case 2 -> rotate.setAxis(Rotate.Z_AXIS);
        }
        rotateGroup.getTransforms().setAll(rotate);

        Timeline timeline = new Timeline();
        KeyValue kv = new KeyValue(rotate.angleProperty(), angleDeg,
                javafx.animation.Interpolator.EASE_BOTH);
        KeyFrame kf = new KeyFrame(Duration.millis(400), kv);
        timeline.getKeyFrames().add(kf);

        timeline.setOnFinished(e -> {
            rotateGroup.getChildren().clear();
            rotateGroup.getTransforms().clear();

            for (Cubie3D c : affected) {
                cubeGroup.getChildren().add(c);
            }

            model.applyMove(move);
            refreshFromModel();

            animating = false;
            if (onFinished != null) {
                onFinished.run();
            }
        });

        timeline.play();
    }

    public void setViewPreset(ViewPreset preset) {
        cameraSystem.setPresetView(preset);
        viewingAxes.updateAxes(worldRotationStrategy.getRotationAffine());
    }

    public SubScene getSubScene() {return subScene;}

    public CameraSystem getCameraSystem() {return cameraSystem;}

    public ViewingAxes getViewingAxes() {return viewingAxes;}

    public boolean isAnimating() {return animating;}

    public Map<Cubie, Cubie3D> getCubieMap() {return cubieMap;}

    public Group getCubeGroup() {return cubeGroup;}

    public FaceDragHandler getFaceDragHandler() {return faceDragHandler;}
}
