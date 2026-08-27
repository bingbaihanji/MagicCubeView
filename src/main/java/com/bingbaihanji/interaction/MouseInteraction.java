package com.bingbaihanji.interaction;

import com.bingbaihanji.camera.CameraConfig;
import com.bingbaihanji.camera.CameraSystem;
import com.bingbaihanji.view.ViewingAxes;
import com.bingbaihanji.world.GroupTransform;
import javafx.scene.Node;
import javafx.scene.SubScene;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.PickResult;
import javafx.scene.input.ScrollEvent;
import javafx.scene.shape.MeshView;

/**
 * 鼠标交互处理器.
 * <p>
 * 统一处理 3D 子场景中的所有鼠标交互事件,包括:
 * <ul>
 *   <li><b>左键拖拽</b> — ArcBall 旋转,通过 {@link com.bingbaihanji.rotation.RotationStrategy} 实现</li>
 *   <li><b>右键拖拽</b> — 平移(Track),在 XY 平面上移动相机</li>
 *   <li><b>滚轮</b> — 缩放(Zoom),调整相机与模型的距离</li>
 *   <li><b>Ctrl+滚轮</b> — 调节视场角(FOV)或正交缩放</li>
 *   <li><b>左键点击</b> — 3D 对象拾取,委托给 {@link PickingController}</li>
 * </ul>
 * </p>
 *
 * <h3>修饰键行为</h3>
 * <table border="1">
 *   <tr><th>操作</th><th>修饰键</th><th>效果</th></tr>
 *   <tr><td>左键拖拽</td><td>Ctrl</td><td>减速旋转({@link InteractionConfig#CONTROL_MULTIPLIER})</td></tr>
 *   <tr><td>右键拖拽</td><td>Ctrl</td><td>减速平移</td></tr>
 *   <tr><td>右键拖拽</td><td>Shift</td><td>加速平移({@link InteractionConfig#SHIFT_MULTIPLIER})</td></tr>
 *   <tr><td>滚轮</td><td>Ctrl</td><td>调节 FOV / 正交缩放</td></tr>
 *   <tr><td>滚轮</td><td>Shift</td><td>加速缩放</td></tr>
 *   <tr><td>左键点击</td><td>Shift</td><td>切换线框模式</td></tr>
 *   <tr><td>左键点击</td><td>Ctrl</td><td>切换选中对象</td></tr>
 * </table>
 *
 * <h3>使用场景</h3>
 * <ul>
 *   <li>在 {@link com.bingbaihanji.cube.Cube3DView} 中绑定到 3D SubScene</li>
 *   <li>作为 3D 视口的鼠标事件统一入口</li>
 * </ul>
 *
 * @author bingbaihanji
 * @see CameraSystem 相机系统,由本类驱动其旋转,平移和缩放
 * @see PickingController 拾取控制器,由本类委托点击事件
 * @see InteractionConfig 交互配置常量
 */
public class MouseInteraction {

    /**
     * 相机系统引用.
     * <p>
     * 用于驱动相机的旋转,平移,缩放和 FOV 调节.
     * </p>
     */
    private final CameraSystem cameraSystem;

    /**
     * 辅助坐标轴视图引用.
     * <p>
     * 在旋转操作后同步更新辅助坐标轴的显示方向.
     * 可以为 {@code null}(在无辅助轴视图时).
     * </p>
     */
    private final ViewingAxes viewingAxes;

    /**
     * 拾取控制器引用.
     * <p>
     * 处理鼠标点击事件时委托给此控制器进行 3D 对象的拾取与高亮.
     * 可以为 {@code null}(在无拾取功能时).
     * </p>
     */
    private final PickingController pickingController;

    /**
     * 当前鼠标 X 坐标(场景坐标系).
     */
    private double mousePosX;

    /**
     * 当前鼠标 Y 坐标(场景坐标系).
     */
    private double mousePosY;

    /**
     * 上一帧鼠标 X 坐标.
     * <p>
     * 用于计算拖拽过程中的鼠标增量.
     * </p>
     */
    private double mouseOldX;

    /**
     * 上一帧鼠标 Y 坐标.
     * <p>
     * 用于计算拖拽过程中的鼠标增量.
     * </p>
     */
    private double mouseOldY;

    /**
     * 鼠标 X 方向增量(像素).
     * <p>
     * 值为当前帧与上一帧鼠标 X 坐标之差.
     * </p>
     */
    private double mouseDeltaX;

    /**
     * 鼠标 Y 方向增量(像素).
     * <p>
     * 值为当前帧与上一帧鼠标 Y 坐标之差.
     * </p>
     */
    private double mouseDeltaY;

    /**
     * 旋转更新后的回调函数.
     * <p>
     * 每次拖拽旋转操作完成后触发,用于多视口迷你轴同步等场景.
     * </p>
     */
    private Runnable onRotationUpdated;

    /**
     * 构造鼠标交互处理器.
     *
     * @param cameraSystem      相机系统,用于驱动相机变换
     * @param viewingAxes       辅助坐标轴视图,用于同步旋转方向;可以为 {@code null}
     * @param pickingController 拾取控制器,用于处理点击拾取;可以为 {@code null}
     */
    public MouseInteraction(CameraSystem cameraSystem, ViewingAxes viewingAxes, PickingController pickingController) {
        this.cameraSystem = cameraSystem;
        this.viewingAxes = viewingAxes;
        this.pickingController = pickingController;
    }

    /**
     * 设置旋转更新回调函数.
     * <p>
     * 当拖拽旋转操作完成后调用此回调,通常用于:
     * <ul>
     *   <li>同步多视口的迷你坐标轴方向</li>
     *   <li>通知其他组件相机姿态已变化</li>
     * </ul>
     * </p>
     *
     * @param callback 旋转更新后的回调函数;可以为 {@code null}
     */
    public void setOnRotationUpdated(Runnable callback) {
        this.onRotationUpdated = callback;
    }

    /**
     * 将鼠标事件处理器绑定到指定的 3D 子场景.
     * <p>
     * 绑定以下四个事件处理器:
     * <ul>
     *   <li>{@code onMousePressed} — 记录初始鼠标位置并保存旋转状态</li>
     *   <li>{@code onMouseDragged} — 处理旋转(左键)和平移(右键)</li>
     *   <li>{@code onMouseClicked} — 处理 3D 对象拾取</li>
     *   <li>{@code onScroll} — 处理缩放和 FOV 调节</li>
     * </ul>
     * </p>
     *
     * @param subScene 目标 3D 子场景节点
     */
    public void attachToSubScene(SubScene subScene) {
        subScene.setOnMousePressed(this::handleMousePressed);
        subScene.setOnMouseDragged(this::handleMouseDragged);
        subScene.setOnMouseClicked(this::handleMouseClicked);
        subScene.setOnScroll(this::handleScroll);
    }

    /**
     * 处理鼠标按下事件.
     * <p>
     * 记录当前鼠标位置并保存旋转策略的当前状态,
     * 作为后续拖拽操作的起始参考点.
     * </p>
     *
     * @param me 鼠标按下事件对象
     */
    private void handleMousePressed(MouseEvent me) {
        mousePosX = me.getSceneX();
        mousePosY = me.getSceneY();

        // 保存当前旋转状态
        cameraSystem.getRotationStrategy().updateFromAffine();
    }

    /**
     * 处理鼠标拖拽事件.
     * <p>
     * 根据按下的鼠标按键分发到不同的处理逻辑:
     * <ul>
     *   <li>左键({@link MouseButton#PRIMARY}) — 旋转操作</li>
     *   <li>右键({@link MouseButton#SECONDARY}) — 平移操作</li>
     * </ul>
     * </p>
     *
     * @param me 鼠标拖拽事件对象
     */
    private void handleMouseDragged(MouseEvent me) {
        mouseOldX = mousePosX;
        mouseOldY = mousePosY;
        mousePosX = me.getSceneX();
        mousePosY = me.getSceneY();

        mouseDeltaX = mousePosX - mouseOldX;
        mouseDeltaY = mousePosY - mouseOldY;

        if (me.isPrimaryButtonDown()) {
            // 左键旋转
            handleRotation(me);
        } else if (me.isSecondaryButtonDown()) {
            // 右键平移
            handleTranslation(me);
        }
    }

    /**
     * 处理左键拖拽旋转操作.
     * <p>
     * 通过 {@link com.bingbaihanji.rotation.RotationStrategy#applyDragRotation} 应用 ArcBall 旋转,
     * 并同步更新辅助坐标轴视图和触发旋转回调.
     * 按住 Ctrl 时使用 {@link InteractionConfig#CONTROL_MULTIPLIER} 减速.
     * </p>
     *
     * @param me 鼠标拖拽事件对象,用于获取 SubScene 尺寸和修饰键状态
     */
    private void handleRotation(MouseEvent me) {
        SubScene subScene = (SubScene) me.getSource();
        int width = (int) subScene.getWidth();
        int height = (int) subScene.getHeight();

        double factor = me.isControlDown() ? InteractionConfig.CONTROL_MULTIPLIER : 1.0;

        cameraSystem.getRotationStrategy().applyDragRotation(
                width, height, mouseOldX, mouseOldY, mousePosX, mousePosY, factor
        );

        if (viewingAxes != null) {
            viewingAxes.updateAxes(cameraSystem.getRotationStrategy().getRotationAffine());
        }

        if (onRotationUpdated != null) {
            onRotationUpdated.run();
        }
    }

    /**
     * 处理右键拖拽平移操作.
     * <p>
     * 在相机的第二层变换组({@link CameraSystem#getCameraTranslateTransform()})
     * 上应用平移增量,使相机在 XY 平面上移动.
     * </p>
     *
     * <p>
     * 修饰键影响:
     * <ul>
     *   <li>Ctrl — 减速平移({@link InteractionConfig#CONTROL_MULTIPLIER})</li>
     *   <li>Shift — 加速平移({@link InteractionConfig#SHIFT_MULTIPLIER})</li>
     * </ul>
     * </p>
     *
     * @param me 鼠标拖拽事件对象,用于获取修饰键状态
     */
    private void handleTranslation(MouseEvent me) {
        double factor = 1.0;
        if (me.isControlDown()) {
            factor = InteractionConfig.CONTROL_MULTIPLIER;
        }
        if (me.isShiftDown()) {
            factor = InteractionConfig.SHIFT_MULTIPLIER;
        }

        GroupTransform translateTransform = cameraSystem.getCameraTranslateTransform();
        translateTransform.setTx(
                translateTransform.translate.getX() + mouseDeltaX * InteractionConfig.MOUSE_SPEED * InteractionConfig.TRACK_SPEED * factor
        );
        translateTransform.setTy(
                translateTransform.translate.getY() + mouseDeltaY * InteractionConfig.MOUSE_SPEED * InteractionConfig.TRACK_SPEED * factor
        );
    }


    /**
     * 处理鼠标点击事件(用于 3D 对象拾取).
     * <p>
     * 仅处理左键点击,根据命中节点类型和修饰键执行不同操作:
     * <ul>
     *   <li><b>命中 MeshView + Shift</b> — 确保选中并切换线框模式</li>
     *   <li><b>命中 MeshView + Ctrl</b> — 切换选中对象</li>
     *   <li><b>命中空白处 + Ctrl</b> — 取消当前选中</li>
     * </ul>
     * </p>
     *
     * <p>
     * 如果 {@link #pickingController} 为 {@code null},则跳过拾取逻辑.
     * </p>
     *
     * @param me 鼠标点击事件对象
     */
    private void handleMouseClicked(MouseEvent me) {

        // 仅处理左键点击
        if (me.getButton() != MouseButton.PRIMARY) {
            return;
        }

        // 如果没有 pickingController,跳过拾取逻辑
        if (pickingController == null) {
            return;
        }

        PickResult pickResult = me.getPickResult();
        Node hitNode = pickResult.getIntersectedNode();

        // === 情况 1:点在 MeshView 上 ===
        if (hitNode instanceof MeshView mesh) {

            boolean shift = me.isShiftDown();
            boolean ctrl = me.isControlDown();

            // Shift 优先(操作当前对象)
            if (shift) {
                pickingController.highlightPickedMesh(mesh); // 确保选中
                pickingController.togglePickedWireframe();

            }
            // Ctrl 次之(改变选中)
            else if (ctrl) {
                pickingController.highlightPickedMesh(mesh);
            }

            me.consume();
            return;
        }

        // === 情况 2:点在空白处 ===
        if (me.isControlDown()) {
            pickingController.restorePickedMesh();
            me.consume();
        }
    }

    /**
     * 处理滚轮事件(缩放与 FOV 调节).
     * <p>
     * 根据修饰键和当前投影模式执行不同操作:
     * <ul>
     *   <li><b>Ctrl+滚轮</b> — 透视模式下调节 FOV({@link CameraSystem#adjustFieldOfView});
     *       正交模式下调节缩放比例</li>
     *   <li><b>正交模式(无Ctrl)</b> — 通过 {@link CameraSystem#zoomOrtho} 调节正交缩放</li>
     *   <li><b>透视模式(无Ctrl)</b> — 调整相机 Z 轴距离实现缩放</li>
     * </ul>
     * </p>
     *
     * <p>
     * 滚轮距离限制:相机 Z 轴位置不会超过 {@link CameraConfig#MODEL_NEAR_CLIP},
     * 防止相机穿过模型.
     * </p>
     *
     * @param se 滚轮事件对象
     */
    private void handleScroll(ScrollEvent se) {
        double delta = se.getDeltaY();
        if (se.isShiftDown() && delta == 0) {
            delta = se.getDeltaX();
        }

        // Ctrl+滚轮 → 调节视场角(FOV),正交模式下调节缩放
        if (se.isControlDown()) {
            double fovDelta = delta * InteractionConfig.FOV_SPEED;
            cameraSystem.adjustFieldOfView(fovDelta);
            return;
        }

        // 正交模式:缩放调节 Scale
        if (cameraSystem.isOrthographic()) {
            double zoomFactor = 1.0 + delta * 0.001;
            if (se.isShiftDown()) {
                zoomFactor = 1.0 + delta * 0.005;
            }
            cameraSystem.zoomOrtho(zoomFactor);
            return;
        }

        double factor = 1.0;
        if (se.isShiftDown()) {
            factor = InteractionConfig.SHIFT_MULTIPLIER;
        }

        double newZ = cameraSystem.getCamera().getTranslateZ()
                - delta * InteractionConfig.MOUSE_SPEED * 0.1 * factor;
        newZ = Math.min(newZ, CameraConfig.MODEL_NEAR_CLIP);
        cameraSystem.getCamera().setTranslateZ(newZ);
    }
}
