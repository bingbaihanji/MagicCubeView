package com.bingbaihanji.camera;

import com.bingbaihanji.cube.view3d.Cube3DView;
import com.bingbaihanji.interaction.InteractionConfig;
import com.bingbaihanji.rotation.RotationStrategy;
import com.bingbaihanji.world.GroupTransform;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.scene.Group;
import javafx.scene.ParallelCamera;
import javafx.scene.PerspectiveCamera;
import javafx.scene.SubScene;
import javafx.scene.transform.Scale;

/**
 * 3D 相机系统管理器.
 * <p>
 * 封装相机的层次结构,变换链和旋转策略,提供完整的相机控制能力.
 * 采用三层 {@link GroupTransform} 结构支持复杂的相机控制:
 * <ul>
 *   <li><b>第一层 (cameraTransform1)</b> — 旋转变换,包含旋转策略提供的 Affine 变换</li>
 *   <li><b>第二层 (cameraTransform2)</b> — 平移变换,控制相机在 XY 平面上的位置</li>
 *   <li><b>第三层 (cameraTransform3)</b> — 相机容器,包含相机本体并提供 Z 轴 180° 翻转</li>
 * </ul>
 * </p>
 *
 * <h3>投影模式</h3>
 * <p>
 * 支持两种投影模式的动态切换:
 * <ul>
 *   <li><b>透视投影</b> ({@link PerspectiveCamera}) — 默认模式,具有近大远小的视觉效果</li>
 *   <li><b>正交投影</b> ({@link ParallelCamera}) — 无透视效果,通过 {@link Scale} 控制可见范围</li>
 * </ul>
 * </p>
 *
 * <h3>使用场景</h3>
 * <ul>
 *   <li>在 {@link Cube3DView} 中作为核心相机管理组件</li>
 *   <li>由 {@link com.bingbaihanji.interaction.MouseInteraction} 驱动旋转,平移和缩放</li>
 *   <li>支持运行时切换旋转策略和投影模式</li>
 * </ul>
 *
 * @author bingbaihanji
 * @see RotationStrategy 旋转策略接口,提供不同的旋转算法实现
 * @see GroupTransform 变换组,构建相机的层次变换链
 * @see CameraConfig 相机配置常量
 */
public class CameraSystem {

    /**
     * 透视相机.
     * <p>
     * 使用透视投影,具有近大远小的视觉效果.
     * 使用 {@link PerspectiveCamera#setFieldOfView(double)} 控制视场角.
     * </p>
     */
    private final PerspectiveCamera camera;

    /**
     * 正交相机.
     * <p>
     * 使用平行投影,无透视效果.通过 {@link Scale} 变换控制可见范围.
     * 仅在切换到正交投影模式时使用.
     * </p>
     */
    private final ParallelCamera orthoCamera;

    /**
     * 是否为正交投影模式(可观察属性).
     * <p>
     * {@code false} 表示透视投影(默认), {@code true} 表示正交投影.
     * 外部可通过 {@link #orthographicProperty()} 观察此属性变化.
     * </p>
     */
    private final BooleanProperty orthographic = new SimpleBooleanProperty(false);

    /**
     * 正交缩放组.
     * <p>
     * 位于 cameraTransform3 和 orthoCamera 之间,
     * 通过 {@link Scale} 变换控制正交投影的可见范围.
     * </p>
     */
    private final Group orthoScaleGroup = new Group();

    /**
     * 正交模式缩放变换.
     * <p>
     * 通过调整 X,Y 缩放因子控制正交投影的可见世界高度.
     * 可见世界高度 = 屏幕高度 * scale.
     * 默认值为 (1, 1).
     * </p>
     */
    private final Scale orthoScale = new Scale(1, 1);

    /**
     * 第一层变换组(旋转).
     * <p>
     * 根节点,包含旋转策略提供的 {@link javafx.scene.transform.Affine} 变换.
     * 旋转顺序为 {@link GroupTransform.RotateOrder#YZX}.
     * </p>
     */
    private final GroupTransform cameraTransform1;

    /**
     * 第二层变换组(平移).
     * <p>
     * 控制相机在 XY 平面上的平移位置.
     * 通过 {@link GroupTransform#setTx(double)} 和 {@link GroupTransform#setTy(double)} 调整.
     * </p>
     */
    private final GroupTransform cameraTransform2;

    /**
     * 第三层变换组(相机容器).
     * <p>
     * 包含相机本体,默认设置 Z 轴 180° 旋转以补偿 JavaFX 坐标系.
     * </p>
     */
    private final GroupTransform cameraTransform3;

    /**
     * 当前使用的旋转策略.
     * <p>
     * 提供具体的旋转算法实现(如四元数,矩阵等).
     * 可在运行时通过 {@link #setRotationStrategy(RotationStrategy)} 切换.
     * </p>
     */
    private RotationStrategy rotationStrategy;

    /**
     * 构造相机系统.
     * <p>
     * 初始化三层变换结构,透视/正交相机,并设置初始相机参数.
     * </p>
     *
     * @param rotationStrategy 旋转策略实现,提供具体的旋转算法(如四元数 ArcBall)
     */
    public CameraSystem(RotationStrategy rotationStrategy) {
        this.rotationStrategy = rotationStrategy;
        this.camera = new PerspectiveCamera(true);
        this.orthoCamera = new ParallelCamera();
        this.cameraTransform1 = new GroupTransform(GroupTransform.RotateOrder.YZX);
        this.cameraTransform2 = new GroupTransform(GroupTransform.RotateOrder.YZX);
        this.cameraTransform3 = new GroupTransform(GroupTransform.RotateOrder.YZX);

        orthoScaleGroup.getTransforms().add(orthoScale);

        buildCameraHierarchy();
        configureCameraTransforms();
        initializeCameraParameters();
    }

    /**
     * 构建相机层次结构.
     * <p>
     * 建立 cameraTransform1 → cameraTransform2 → cameraTransform3 → camera 的父子关系.
     * </p>
     */
    private void buildCameraHierarchy() {
        cameraTransform1.getChildren().add(cameraTransform2);
        cameraTransform2.getChildren().add(cameraTransform3);
        cameraTransform3.getChildren().add(camera);
    }

    /**
     * 配置相机变换链.
     * <p>
     * 将旋转策略提供的 Affine 变换插入到第一层变换组的变换链中,
     * 变换顺序为: translate → pivot → rotationAffine → scale → inversePivot.
     * </p>
     */
    private void configureCameraTransforms() {
        cameraTransform1.getTransforms().clear();
        cameraTransform1.getTransforms().addAll(
                cameraTransform1.translate,
                cameraTransform1.pivot,
                rotationStrategy.getRotationAffine(),  // 策略提供旋转
                cameraTransform1.s,
                cameraTransform1.inversePivot
        );
    }

    /**
     * 初始化相机参数.
     * <p>
     * 设置近裁剪面,远裁剪面,初始距离和初始旋转角度,
     * 并将第三层变换组的 Z 轴旋转设为 180° 以调整相机朝向.
     * </p>
     */
    private void initializeCameraParameters() {
        camera.setNearClip(CameraConfig.NEAR_CLIP);
        camera.setFarClip(CameraConfig.FAR_CLIP);
        camera.setTranslateZ(CameraConfig.INITIAL_DISTANCE);
        cameraTransform3.setRotateZ(180); // 相机朝向调整

        rotationStrategy.reset(
                CameraConfig.INITIAL_X_ANGLE,
                CameraConfig.INITIAL_Y_ANGLE
        );
    }

    /**
     * 重置相机到初始状态.
     * <p>
     * 将平移归零,距离恢复到 {@link CameraConfig#INITIAL_DISTANCE},
     * 并使用 {@link CameraConfig#INITIAL_X_ANGLE} 和 {@link CameraConfig#INITIAL_Y_ANGLE}
     * 重置旋转角度.
     * </p>
     */
    public void resetCamera() {
        cameraTransform2.translate.setX(0.0);
        cameraTransform2.translate.setY(0.0);
        camera.setTranslateZ(CameraConfig.INITIAL_DISTANCE);
        rotationStrategy.reset(
                CameraConfig.INITIAL_X_ANGLE,
                CameraConfig.INITIAL_Y_ANGLE
        );
    }

    /**
     * 切换到指定的预设视角.
     * <p>
     * 重置平移并将旋转设为预设的 X/Y 轴角度.
     * </p>
     *
     * @param preset 预设视角枚举值,包含 X 和 Y 轴旋转角度
     * @see ViewPreset 预设视角定义
     */
    public void setPresetView(ViewPreset preset) {
        cameraTransform2.translate.setX(0.0);
        cameraTransform2.translate.setY(0.0);
        rotationStrategy.reset(preset.xAngle, preset.yAngle);
    }

    /**
     * 调节视场角(FOV)或正交缩放.
     * <p>
     * 在透视模式下调整 {@link PerspectiveCamera} 的 FOV,
     * 在正交模式下调整 {@link Scale} 的缩放因子.
     * FOV 值会被钳位到 [{@link InteractionConfig#FOV_MIN}, {@link InteractionConfig#FOV_MAX}] 范围内.
     * </p>
     *
     * @param delta FOV 变化量.正值放大(增大 FOV),负值缩小(减小 FOV);
     *              正交模式下通过 {@code 1.0 - delta * 0.01} 计算缩放因子
     */
    public void adjustFieldOfView(double delta) {
        if (orthographic.get()) {
            // 正交模式:调整缩放比例
            double factor = 1.0 - delta * 0.01;
            orthoScale.setX(orthoScale.getX() * factor);
            orthoScale.setY(orthoScale.getY() * factor);
            return;
        }
        double newFov = camera.getFieldOfView() + delta;
        newFov = Math.max(InteractionConfig.FOV_MIN, Math.min(InteractionConfig.FOV_MAX, newFov));
        camera.setFieldOfView(newFov);
    }

    /**
     * 正交模式下的滚轮缩放.
     * <p>
     * 仅在正交投影模式下生效,通过调整 {@link Scale} 的 X,Y 因子实现缩放.
     * 非正交模式下调用此方法不执行任何操作.
     * </p>
     *
     * @param factor 缩放因子.大于 1.0 表示放大,小于 1.0 表示缩小
     */
    public void zoomOrtho(double factor) {
        if (orthographic.get()) {
            orthoScale.setX(orthoScale.getX() * factor);
            orthoScale.setY(orthoScale.getY() * factor);
        }
    }

    /**
     * 获取当前透视相机的视场角.
     *
     * @return 当前 FOV 值(单位:度).在正交模式下仍返回透视相机的 FOV 值
     */
    public double getFieldOfView() {
        return camera.getFieldOfView();
    }

    /**
     * 切换透视/正交投影模式.
     * <p>
     * 正交投影没有 FOV 概念,通过 Scale(s, s, 1) 控制可见范围:
     * 可见世界高度 = 屏幕高度 * scale.
     * 切换到正交模式时,会根据当前 FOV 和相机距离自动计算缩放比例,
     * 使正交视图与透视视图的可见范围匹配.
     * </p>
     *
     * <p>
     * 例如:FOV=30° 在 80 单位距离可见约 43 单位高,
     * scale = 43/600 ≈ 0.071 使正交与透视匹配.
     * </p>
     *
     * @param subScene 当前 SubScene,用于获取视口尺寸和设置相机
     */
    public void toggleProjection(SubScene subScene) {
        orthographic.set(!orthographic.get());
        cameraTransform3.getChildren().removeAll(camera, orthoScaleGroup);
        orthoScaleGroup.getChildren().remove(orthoCamera);
        if (orthographic.get()) {
            orthoCamera.setNearClip(0.01);
            orthoCamera.setFarClip(CameraConfig.FAR_CLIP);
            // ParallelCamera 坐标系原点在视口左上角,需要偏移半个视口使世界原点居中
            orthoCamera.setTranslateX(-subScene.getWidth() / 2);
            orthoCamera.setTranslateY(-subScene.getHeight() / 2);
            orthoCamera.setTranslateZ(camera.getTranslateZ());
            updateOrthoScale(subScene);
            orthoScaleGroup.getChildren().add(orthoCamera);
            cameraTransform3.getChildren().add(orthoScaleGroup);
            subScene.setCamera(orthoCamera);
        } else {
            orthoScale.setX(1.0);
            orthoScale.setY(1.0);
            cameraTransform3.getChildren().add(camera);
            subScene.setCamera(camera);
        }
    }

    /**
     * 根据当前 FOV 和相机距离计算正交缩放比.
     * <p>
     * 使正交视图与透视视图的可见范围匹配:
     * visibleHeight = 2 * distance * tan(FOV/2),
     * scale = visibleHeight / 屏幕高度.
     * </p>
     *
     * @param subScene 当前 SubScene,用于获取屏幕高度
     */
    private void updateOrthoScale(SubScene subScene) {
        double fov = camera.getFieldOfView();
        double dist = Math.abs(camera.getTranslateZ());
        double visibleHeight = 2.0 * dist * Math.tan(Math.toRadians(fov / 2.0));
        // Scale 施加在包含相机的 Group 上:可见世界高度 = screenH * scale
        // 因此 scale = visibleHeight / screenH 才能使正交与透视的可见范围匹配
        double scale = visibleHeight / subScene.getHeight();
        orthoScale.setX(scale);
        orthoScale.setY(scale);
    }

    /**
     * 同步正交缩放(当 FOV 或 zoom 改变时调用).
     * <p>
     * 仅在正交投影模式下生效,重新计算正交缩放比例和相机偏移.
     * </p>
     *
     * @param subScene 当前 SubScene,用于获取视口尺寸
     */
    public void syncOrthoScale(SubScene subScene) {
        if (orthographic.get()) {
            orthoCamera.setTranslateX(-subScene.getWidth() / 2);
            orthoCamera.setTranslateY(-subScene.getHeight() / 2);
            updateOrthoScale(subScene);
        }
    }

    /**
     * 获取正交投影模式的只读属性.
     * <p>
     * 外部组件可通过此属性观察投影模式的变化.
     * </p>
     *
     * @return 正交投影模式的只读布尔属性,{@code true} 表示正交模式
     */
    public ReadOnlyBooleanProperty orthographicProperty() {
        return orthographic;
    }

    /**
     * 强制切换到透视投影模式.
     * <p>
     * 如果当前为正交投影,则调用 {@link #toggleProjection(SubScene)} 切换回透视;
     * 如果当前已是透视模式,则不执行任何操作.
     * </p>
     *
     * @param subScene 当前 SubScene,用于恢复透视相机引用
     */
    public void setPerspective(SubScene subScene) {
        if (orthographic.get()) {
            toggleProjection(subScene);
        }
    }

    /**
     * 判断当前是否为正交投影模式.
     *
     * @return {@code true} 表示正交投影模式,{@code false} 表示透视投影模式
     */
    public boolean isOrthographic() {
        return orthographic.get();
    }

    /**
     * 获取透视相机实例.
     *
     * @return 当前使用的 {@link PerspectiveCamera} 实例
     */
    public PerspectiveCamera getCamera() {
        return camera;
    }

    // ==================== Getters ====================

    /**
     * 获取第一层变换组(根节点).
     * <p>
     * 此变换组包含旋转变换,是整个相机层次结构的根.
     * </p>
     *
     * @return 第一层 {@link GroupTransform} 实例
     */
    public GroupTransform getCameraRootTransform() {
        return cameraTransform1;
    }

    /**
     * 获取第二层变换组(平移控制).
     * <p>
     * 用于控制相机在 XY 平面上的平移位置.
     * </p>
     *
     * @return 第二层 {@link GroupTransform} 实例
     */
    public GroupTransform getCameraTranslateTransform() {
        return cameraTransform2;
    }

    /**
     * 获取第三层变换组(相机容器).
     * <p>
     * 包含相机本体和正交缩放组.
     * </p>
     *
     * @return 第三层 {@link GroupTransform} 实例
     */
    public GroupTransform getCameraContainerTransform() {
        return cameraTransform3;
    }

    /**
     * 获取当前使用的旋转策略.
     *
     * @return 当前 {@link RotationStrategy} 实例
     */
    public RotationStrategy getRotationStrategy() {
        return rotationStrategy;
    }

    /**
     * 运行时切换旋转策略(保持当前视角).
     * <p>
     * 将旧策略的旋转状态复制到新策略中,然后重新配置变换链,
     * 确保切换过程中视角不会发生跳变.
     * </p>
     *
     * @param newStrategy 新的旋转策略实例
     */
    public void setRotationStrategy(RotationStrategy newStrategy) {
        // 从旧策略复制当前旋转状态到新策略
        newStrategy.getRotationAffine().setToTransform(rotationStrategy.getRotationAffine());
        newStrategy.updateFromAffine();

        this.rotationStrategy = newStrategy;
        configureCameraTransforms();
    }
}
