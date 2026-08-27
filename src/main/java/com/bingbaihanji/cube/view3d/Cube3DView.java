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

/**
 * 3D 魔方视图.
 * <p>
 * 负责构建 JavaFX 3D 场景图,管理27个 {@link Cubie3D} 的创建与刷新,
 * 处理鼠标 ArcBall 旋转,缩放,并协调面旋转动画.
 * </p>
 * <p>
 * 场景图结构:sceneRoot 包含相机层级和 worldRoot;worldRoot 由 cubeGroup(静态方块)
 * 和 rotateGroup(动画中的方块)组成,并通过四元数 ArcBall 变换实现整体旋转.
 * </p>
 */
public class Cube3DView {

    /** 魔方数据模型,存储27个小方块的状态 */
    private final CubeModel model;

    /** 相机系统,管理透视相机与视角预设 */
    private final CameraSystem cameraSystem;

    /** 左上角3D坐标轴指示器,随魔方旋转同步更新 */
    private final ViewingAxes viewingAxes;

    /** 世界旋转策略,使用四元数 ArcBall 实现平滑旋转 */
    private final QuaternionRotation worldRotationStrategy = new QuaternionRotation();

    /** 3D 子场景,承载整个3D渲染管线 */
    private SubScene subScene;

    /** 场景根节点,包含相机层级和世界根节点 */
    private Group sceneRoot;

    /** 世界根节点,所有3D内容的父节点,ArcBall 变换应用于此 */
    private Group worldRoot;

    /** 方块容器组,存放静态(非动画中)的27个 Cubie3D */
    private Group cubeGroup;

    /** 旋转容器组,面旋转动画期间临时存放受影响的 Cubie3D */
    private Group rotateGroup;

    /** Cubie 数据对象到 Cubie3D 渲染节点的映射表 */
    private Map<Cubie, Cubie3D> cubieMap = new HashMap<>();

    /** 是否正在播放面旋转动画,防止重复触发动画 */
    private boolean animating = false;

    /** Ctrl+拖拽面旋转处理器 */
    private FaceDragHandler faceDragHandler;

    /** 上一帧鼠标屏幕坐标,用于计算拖拽增量 */
    private double mousePosX, mousePosY;

    /**
     * 构造3D视图,初始化场景图,光照,相机和鼠标交互.
     *
     * @param model 魔方数据模型
     */
    public Cube3DView(CubeModel model) {
        this.model = model;
        this.cameraSystem = new CameraSystem(new QuaternionRotation());
        this.viewingAxes = new ViewingAxes(100);
        init();
    }

    /**
     * 初始化场景图:创建节点层级,配置光照,设置相机,绑定鼠标事件.
     */
    private void init() {
        // 构建世界根节点:cubeGroup 存放静态方块,rotateGroup 存放动画中方块
        worldRoot = new Group();
        cubeGroup = new Group();
        rotateGroup = new Group();
        worldRoot.getChildren().addAll(cubeGroup, rotateGroup);

        // 将四元数 ArcBall 旋转变换应用到世界根节点
        worldRoot.getTransforms().add(worldRotationStrategy.getRotationAffine());

        buildCubies();

        // 光照配置:环境光 + 两盏对向点光源,确保六个面均匀照亮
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

        // 初始视角:俯仰-24°,偏航-35°,FOV 30°
        cameraSystem.getRotationStrategy().reset(-24, -35);
        cameraSystem.getCamera().setTranslateZ(-8);
        cameraSystem.getCamera().setFieldOfView(30);

        // 场景根节点同时包含相机层级和世界节点
        sceneRoot = new Group();
        sceneRoot.getChildren().addAll(cameraSystem.getCameraRootTransform(), worldRoot);

        // 创建3D子场景,开启抗锯齿
        subScene = new SubScene(sceneRoot, 600, 500, true, SceneAntialiasing.BALANCED);
        subScene.setCamera(cameraSystem.getCamera());
        subScene.setFill(Color.web("#2a2a2a"));

        // 先绑定面拖拽事件过滤器(Ctrl+拖拽保留给面旋转)
        faceDragHandler = new FaceDragHandler(this, model);
        faceDragHandler.attachToSubScene(subScene);

        // 绑定 ArcBall 旋转和缩放的鼠标事件
        attachMouseHandlers();
    }

    /**
     * 绑定鼠标事件:左键拖拽旋转整体(ArcBall),滚轮缩放.
     * Ctrl+左键拖拽由 {@link FaceDragHandler} 处理面旋转.
     */
    private void attachMouseHandlers() {
        subScene.setOnMousePressed(this::handleMousePressed);
        subScene.setOnMouseDragged(this::handleMouseDragged);
        subScene.setOnScroll(e -> {
            // 滚轮缩放:调整相机Z轴距离
            cameraSystem.getCamera().setTranslateZ(
                    cameraSystem.getCamera().getTranslateZ() + e.getDeltaY() * 0.01);
            e.consume();
        });
    }

    /**
     * 鼠标按下事件:记录起始位置并同步 ArcBall 状态.
     * Ctrl 按下时跳过,交给 FaceDragHandler 处理.
     */
    private void handleMousePressed(MouseEvent e) {
        if (e.isControlDown()) {
            return;
        }
        mousePosX = e.getX();
        mousePosY = e.getY();
        worldRotationStrategy.updateFromAffine();
    }

    /**
     * 鼠标拖拽事件:计算拖拽增量并应用 ArcBall 旋转,同步更新坐标轴指示器.
     */
    private void handleMouseDragged(MouseEvent e) {
        if (e.isControlDown()) {
            return; // Ctrl+拖拽留给 FaceDragHandler
        }
        if (!e.isPrimaryButtonDown()) {
            return;
        }

        double currX = e.getX();
        double currY = e.getY();

        int width = (int) subScene.getWidth();
        int height = (int) subScene.getHeight();

        // QuaternionArcBall already inverts the screen-space rotation angle for
        // natural dragging, so feed it the drag delta in the established app order.
        worldRotationStrategy.applyDragRotation(
                width, height, currX, currY, mousePosX, mousePosY, 1.0);

        // 同步更新左上角坐标轴指示器
        viewingAxes.updateAxes(worldRotationStrategy.getRotationAffine());

        mousePosX = currX;
        mousePosY = currY;
    }

    /**
     * 从模型数据构建所有 Cubie3D 节点.
     * 遍历模型中的27个 Cubie,为每个创建对应的 Cubie3D 渲染节点.
     */
    public void buildCubies() {
        cubeGroup.getChildren().clear();
        cubieMap.clear();
        for (Cubie cubie : model.getCubies()) {
            Cubie3D cubie3D = new Cubie3D(cubie);
            cubieMap.put(cubie, cubie3D);
            cubeGroup.getChildren().add(cubie3D);
        }
    }

    /**
     * 根据当前模型状态刷新所有 Cubie3D 的贴纸颜色和朝向.
     * 面旋转完成后调用,使3D视图与模型同步.
     */
    public void refreshFromModel() {
        for (Map.Entry<Cubie, Cubie3D> entry : cubieMap.entrySet()) {
            entry.getValue().rebuild();
        }
    }

    /**
     * 重建场景节点,当 CubeModel 重新创建 Cubie 集合时调用(如重置操作).
     */
    public void rebuildFromModel() {
        buildCubies();
    }

    /**
     * 播放面旋转动画.
     * <p>
     * 流程:将受影响的 Cubie3D 从 cubeGroup 移到 rotateGroup →
     * 创建绕对应轴的旋转动画 → 动画完成后更新模型状态 →
     * 将 Cubie3D 移回 cubeGroup → 刷新贴纸颜色.
     * </p>
     *
     * @param move       要执行的操作(面,方向,次数)
     * @param onFinished 动画完成后的回调,通常用于触发2D视图同步
     */
    public void animateMove(Move move, Runnable onFinished) {
        if (animating) {
            return;
        }
        animating = true;

        Face face = move.face;
        // 逆时针(ccw)为+90°,顺时针为-90°;180°转动翻倍
        double angleDeg = move.ccw ? 90.0 : -90.0;
        if (move.count == 2) {
            angleDeg *= 2;
        }

        // 收集受影响的 Cubie3D 节点
        List<Cubie3D> affected = new ArrayList<>();
        for (Cubie cubie : model.getCubiesOnFace(face)) {
            Cubie3D cubie3D = cubieMap.get(cubie);
            if (cubie3D != null) {
                affected.add(cubie3D);
            }
        }

        // 将受影响的方块移到旋转组(保持世界坐标不变,以魔方中心为旋转枢轴)
        for (Cubie3D c : affected) {
            cubeGroup.getChildren().remove(c);
            rotateGroup.getChildren().add(c);
        }

        // 创建绕对应轴的旋转动画
        Rotate rotate = new Rotate(0, Point3D.ZERO);
        switch (face.axis) {
            case 0 -> rotate.setAxis(Rotate.X_AXIS);
            case 1 -> rotate.setAxis(new Point3D(0, -1, 0));
            case 2 -> rotate.setAxis(new Point3D(0, 0, -1));
        }
        rotateGroup.getTransforms().setAll(rotate);

        // 400ms 缓动动画
        Timeline timeline = new Timeline();
        KeyValue kv = new KeyValue(rotate.angleProperty(), angleDeg,
                javafx.animation.Interpolator.EASE_BOTH);
        KeyFrame kf = new KeyFrame(Duration.millis(400), kv);
        timeline.getKeyFrames().add(kf);

        // 动画完成回调:清理旋转组,更新模型,刷新视图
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

    /**
     * 设置3D视角预设(如正视,俯视,侧视等),并同步更新坐标轴指示器.
     *
     * @param preset 视角预设枚举
     */
    public void setViewPreset(ViewPreset preset) {
        cameraSystem.setPresetView(preset);
        viewingAxes.updateAxes(worldRotationStrategy.getRotationAffine());
    }

    /**
     * 获取3D子场景,用于嵌入主窗口布局.
     *
     * @return 承载整个3D渲染管线的 {@link SubScene} 实例,不会返回 {@code null}
     */
    public SubScene getSubScene() {return subScene;}

    /**
     * 获取相机系统.
     *
     * @return 管理透视相机与视角预设的 {@link CameraSystem} 实例,不会返回 {@code null}
     */
    public CameraSystem getCameraSystem() {return cameraSystem;}

    /**
     * 获取坐标轴指示器.
     *
     * @return 左上角3D坐标轴指示器 {@link ViewingAxes},随魔方旋转同步更新,不会返回 {@code null}
     */
    public ViewingAxes getViewingAxes() {return viewingAxes;}

    /**
     * 判断是否正在播放面旋转动画.
     * <p>
     * 动画播放期间返回 {@code true},此时新的动画请求会被忽略以防止冲突.
     * </p>
     *
     * @return {@code true} 表示正在播放动画,{@code false} 表示空闲状态
     */
    public boolean isAnimating() {return animating;}

    /**
     * 获取 Cubie 数据对象到 Cubie3D 渲染节点的映射表.
     * <p>
     * 该映射在 {@link #buildCubies()} 中构建,可用于根据模型数据查找对应的3D节点.
     * </p>
     *
     * @return 不可变语义的映射表,键为 {@link Cubie} 数据对象,值为对应的 {@link Cubie3D} 渲染节点
     */
    public Map<Cubie, Cubie3D> getCubieMap() {return cubieMap;}

    /**
     * 获取方块容器组.
     * <p>
     * 该组存放静态(非动画中)的27个 {@link Cubie3D} 节点.
     * 面旋转动画期间,受影响的节点会被临时移到 {@code rotateGroup}.
     * </p>
     *
     * @return 存放静态方块的 JavaFX {@link Group} 节点,不会返回 {@code null}
     */
    public Group getCubeGroup() {return cubeGroup;}

    /**
     * 获取面拖拽旋转处理器.
     * <p>
     * 该处理器负责处理 Ctrl+鼠标左键 拖拽魔方面进行旋转的交互逻辑.
     * </p>
     *
     * @return {@link FaceDragHandler} 实例,不会返回 {@code null}
     */
    public FaceDragHandler getFaceDragHandler() {return faceDragHandler;}
}
