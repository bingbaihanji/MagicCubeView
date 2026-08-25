package com.bingbaihanji.cube.view3d;

import com.bingbaihanji.camera.CameraSystem;
import com.bingbaihanji.camera.ViewPreset;
import com.bingbaihanji.cube.model.CubeModel;
import com.bingbaihanji.cube.model.Cubie;
import com.bingbaihanji.cube.model.Face;
import com.bingbaihanji.cube.model.Move;
import com.bingbaihanji.interaction.MouseInteraction;
import com.bingbaihanji.quaternion.Quaternion;
import com.bingbaihanji.quaternion.QuaternionArcBallUtils;
import com.bingbaihanji.rotation.QuaternionRotation;
import com.bingbaihanji.view.MiniAxes;
import javafx.scene.*;
import javafx.scene.paint.Color;
import javafx.scene.transform.Affine;
import javafx.scene.transform.Rotate;
import javafx.animation.Timeline;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.util.Duration;
import javafx.geometry.Point3D;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Cube3DView {
    private static final double CUBIE_SIZE = 1.0;

    private final CubeModel model;
    private final CameraSystem cameraSystem;
    private final MiniAxes miniAxes;

    private SubScene subScene;
    private Group sceneRoot;
    private Group worldRoot;
    private Group cubeGroup;
    private Group rotateGroup;
    private Map<Cubie, Cubie3D> cubieMap = new HashMap<>();
    private boolean animating = false;

    private FaceDragHandler faceDragHandler;

    // ArcBall rotation state - applied directly to worldRoot
    private final Affine cubeRotationAffine = new Affine();
    private final QuaternionArcBallUtils arcBallUtils = new QuaternionArcBallUtils(1, 1);
    private Quaternion lastRotationQuaternion = Quaternion.identity();
    private double mousePosX, mousePosY;

    public Cube3DView(CubeModel model) {
        this.model = model;
        this.cameraSystem = new CameraSystem(new QuaternionRotation());
        this.miniAxes = new MiniAxes();
        init();
    }

    private void init() {
        worldRoot = new Group();
        cubeGroup = new Group();
        rotateGroup = new Group();
        worldRoot.getChildren().addAll(cubeGroup, rotateGroup);

        // Apply ArcBall rotation affine to worldRoot
        worldRoot.getTransforms().add(cubeRotationAffine);

        buildCubies();

        AmbientLight ambient = new AmbientLight(Color.color(0.4, 0.4, 0.4));
        PointLight point = new PointLight(Color.color(0.8, 0.8, 0.8));
        point.setTranslateX(5);
        point.setTranslateY(-8);
        point.setTranslateZ(-10);
        worldRoot.getChildren().addAll(ambient, point);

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

        // Attach mouse handlers for ArcBall rotation on worldRoot
        attachMouseHandlers();

        faceDragHandler = new FaceDragHandler(this, model);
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
        mousePosX = e.getScreenX();
        mousePosY = e.getScreenY();
        // Save current rotation state
        lastRotationQuaternion = QuaternionArcBallUtils.getRotationFromAffine(cubeRotationAffine);
    }

    private void handleMouseDragged(MouseEvent e) {
        if (e.getButton() != MouseButton.PRIMARY) return;
        if (e.isControlDown()) return; // Ctrl+drag is for FaceDragHandler

        double currX = e.getScreenX();
        double currY = e.getScreenY();

        int width = (int) subScene.getWidth();
        int height = (int) subScene.getHeight();

        // Compute incremental ArcBall rotation using your QuaternionArcBallUtils
        Quaternion deltaQuat = arcBallUtils.getArcBallRotationQuaternion(
            width, height, mousePosX, mousePosY, currX, currY);

        // Accumulate rotation: new = delta * last
        Quaternion newRot = Quaternion.multiply(deltaQuat, lastRotationQuaternion);
        newRot.normalize();

        // Apply to affine
        QuaternionArcBallUtils.setRotationToAffine(cubeRotationAffine, newRot);

        // Update mini axes
        miniAxes.updateFromAffine(cubeRotationAffine);

        mousePosX = currX;
        mousePosY = currY;
        lastRotationQuaternion = newRot;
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

    public void animateMove(Move move, Runnable onFinished) {
        if (animating) return;
        animating = true;

        Face face = move.face;
        double angleDeg = move.ccw ? 90.0 : -90.0;
        if (move.count == 2) angleDeg *= 2;

        List<Cubie3D> affected = new ArrayList<>();
        for (Cubie cubie : model.getCubiesOnFace(face)) {
            Cubie3D cubie3D = cubieMap.get(cubie);
            if (cubie3D != null) affected.add(cubie3D);
        }

        for (Cubie3D c : affected) {
            cubeGroup.getChildren().remove(c);
            rotateGroup.getChildren().add(c);
        }

        double[] jn = face.javafxNormal();
        double pivotDist = CUBIE_SIZE;
        rotateGroup.setTranslateX(jn[0] * pivotDist);
        rotateGroup.setTranslateY(jn[1] * pivotDist);
        rotateGroup.setTranslateZ(jn[2] * pivotDist);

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
            rotateGroup.setTranslateX(0);
            rotateGroup.setTranslateY(0);
            rotateGroup.setTranslateZ(0);

            for (Cubie3D c : affected) {
                cubeGroup.getChildren().add(c);
            }

            model.applyMove(move);
            refreshFromModel();

            animating = false;
            if (onFinished != null) onFinished.run();
        });

        timeline.play();
    }

    public void setViewPreset(ViewPreset preset) {
        cameraSystem.setPresetView(preset);
        miniAxes.updateFromAffine(cubeRotationAffine);
    }

    public SubScene getSubScene() { return subScene; }
    public CameraSystem getCameraSystem() { return cameraSystem; }
    public MiniAxes getMiniAxes() { return miniAxes; }
    public boolean isAnimating() { return animating; }
    public Map<Cubie, Cubie3D> getCubieMap() { return cubieMap; }
    public Group getCubeGroup() { return cubeGroup; }
    public FaceDragHandler getFaceDragHandler() { return faceDragHandler; }
}
