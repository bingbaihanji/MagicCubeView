package com.bingbaihanji.cube.view3d;

import com.bingbaihanji.cube.model.CubeModel;
import com.bingbaihanji.cube.model.Cubie;
import com.bingbaihanji.cube.model.Face;
import com.bingbaihanji.cube.model.Move;
import com.bingbaihanji.matrix.Vector3;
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
 * 魔方面拖拽旋转处理器.
 * <p>
 * 处理 Ctrl+鼠标左键 拖拽魔方面进行旋转操作.
 * 普通鼠标左键拖拽由 {@link com.bingbaihanji.interaction.MouseInteraction} 处理弧球旋转.
 * <p>
 * <b>工作流程</b>:
 * <ol>
 *   <li>Ctrl+左键按下:通过3D拾取确定被点击的面和方块</li>
 *   <li>拖拽:根据鼠标拖拽方向与面的切线方向的关系,确定旋转轴和方向</li>
 *   <li>释放:触发 {@link Move} 操作回调</li>
 * </ol>
 */
public class FaceDragHandler {

    /** 3D视图引用(用于获取变换矩阵) */
    private final Cube3DView cube3DView;

    /** 魔方状态模型 */
    private final CubeModel model;

    /** 操作触发回调 */
    private Consumer<Move> onMoveTriggered;

    /** 是否正在拖拽(仅在 Ctrl 按住时激活) */
    private boolean dragging = false;

    /** 被点击的面 */
    private Face hitFace = null;

    /** 按下时的屏幕坐标 */
    private Point2D pressScreen = null;

    /**
     * 创建面拖拽处理器.
     *
     * @param cube3DView 3D视图
     * @param model      魔方模型
     */
    public FaceDragHandler(Cube3DView cube3DView, CubeModel model) {
        this.cube3DView = cube3DView;
        this.model = model;
    }

    /**
     * 设置操作触发回调.
     *
     * @param callback 当拖拽确定旋转方向后调用,接收 Move 对象
     */
    public void setOnMoveTriggered(Consumer<Move> callback) {
        this.onMoveTriggered = callback;
    }

    /**
     * 将事件过滤器绑定到 SubScene.
     * 仅 Ctrl+左键按下启动面拖拽,其他事件传递给 MouseInteraction 处理弧球旋转.
     *
     * @param subScene 3D子场景
     */
    public void attachToSubScene(SubScene subScene) {
        subScene.addEventFilter(MouseEvent.MOUSE_PRESSED, this::handlePress);
        subScene.addEventFilter(MouseEvent.MOUSE_DRAGGED, this::handleDrag);
        subScene.addEventFilter(MouseEvent.MOUSE_RELEASED, this::handleRelease);
    }

    /**
     * 处理鼠标按下事件.
     * 仅响应 Ctrl+左键,通过3D拾取确定被点击的面.
     */
    private void handlePress(MouseEvent e) {
        // 仅在 Ctrl + 左键时启动面拖拽
        if (e.getButton() != MouseButton.PRIMARY || !e.isControlDown()) {
            return; // 让 MouseInteraction 处理弧球旋转
        }

        Node hit = pickCubieFace(e);
        if (hit == null) {
            return;
        }

        Cubie3D cubie3D = findParentCubie3D(hit);
        if (cubie3D == null) {
            return;
        }

        Face localFace = (Face) hit.getUserData();
        hitFace = toWorldFace(cubie3D.getCubie(), localFace);
        if (hitFace == null) {
            return;
        }

        dragging = true;
        pressScreen = new Point2D(e.getScreenX(), e.getScreenY());
        e.consume();
    }

    /**
     * 处理鼠标拖拽事件.
     * 当拖拽距离超过阈值时,确定旋转方向并触发操作.
     */
    private void handleDrag(MouseEvent e) {
        if (!dragging) {
            return; // 非本次拖拽,传递事件
        }

        Point2D current = new Point2D(e.getScreenX(), e.getScreenY());
        Point2D delta = current.subtract(pressScreen);

        // 拖拽距离超过阈值时确定旋转方向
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

    /**
     * 处理鼠标释放事件,重置拖拽状态.
     */
    private void handleRelease(MouseEvent e) {
        if (!dragging) {
            return; // 非本次拖拽,传递事件
        }
        dragging = false;
        hitFace = null;
        pressScreen = null;
        e.consume();
    }

    /**
     * 通过3D拾取获取被点击的方块面节点.
     *
     * @param e 鼠标事件
     * @return 被点击的 Box 节点,无效则返回 null
     */
    private Node pickCubieFace(MouseEvent e) {
        javafx.scene.input.PickResult pr = e.getPickResult();
        if (pr == null) {
            return null;
        }
        Node node = pr.getIntersectedNode();
        if (!(node instanceof Box)) {
            return null;
        }

        // 验证父节点是 Cubie3D
        if (!(node.getParent() instanceof Cubie3D)) {
            return null;
        }

        return node;
    }

    /**
     * 查找节点的 Cubie3D 父节点.
     *
     * @param node 子节点
     * @return Cubie3D 父节点,不存在则返回 null
     */
    private Cubie3D findParentCubie3D(Node node) {
        javafx.scene.Parent parent = node.getParent();
        if (parent instanceof Cubie3D cubie3D) {
            return cubie3D;
        }
        return null;
    }

    private Face toWorldFace(Cubie cubie, Face localFace) {
        if (localFace == null) {
            return null;
        }

        double[] normal = localFace.modelNormal();
        Vector3 localNormal = new Vector3(normal[0], normal[1], normal[2]);
        Vector3 worldNormal = cubie.orient.applyTo(localNormal);
        return vectorToFace(worldNormal);
    }

    private Face vectorToFace(Vector3 normal) {
        double ax = Math.abs(normal.x);
        double ay = Math.abs(normal.y);
        double az = Math.abs(normal.z);
        if (ax > ay && ax > az) {
            return normal.x > 0 ? Face.R : Face.L;
        }
        if (ay > ax && ay > az) {
            return normal.y > 0 ? Face.U : Face.D;
        }
        return normal.z > 0 ? Face.F : Face.B;
    }

    /**
     * 根据被点击的面和拖拽方向确定旋转操作.
     * <p>
     * 将面的两个切线轴投影到屏幕空间,比较拖拽方向与哪个切线轴更平行,
     * 从而确定旋转轴和旋转方向.
     *
     * @param face  被点击的面
     * @param delta 屏幕空间的拖拽向量
     * @return 确定的旋转操作,无法确定时返回 null
     */
    private Move determineMove(Face face, Point2D delta) {
        // 获取模型空间中的切线轴
        int[] tangentAxes = face.tangentAxes();
        int axis0 = tangentAxes[0];
        int axis1 = tangentAxes[1];

        // 将模型切线轴投影到屏幕空间
        Point3D tan0Model = axisToVector(axis0);
        Point3D tan1Model = axisToVector(axis1);

        Transform localToScene = cube3DView.getCubeGroup().getLocalToSceneTransform();
        // 切线是方向向量,不应用变换的平移部分
        Point3D tan0Scene = localToScene.deltaTransform(tan0Model);
        Point3D tan1Scene = localToScene.deltaTransform(tan1Model);

        // 投影到2D(忽略Z)
        Point2D tan0Projected = new Point2D(tan0Scene.getX(), tan0Scene.getY());
        Point2D tan1Projected = new Point2D(tan1Scene.getX(), tan1Scene.getY());
        if (tan0Projected.magnitude() < 1e-6 || tan1Projected.magnitude() < 1e-6) {
            return null;
        }
        Point2D tan0Screen = tan0Projected.normalize();
        Point2D tan1Screen = tan1Projected.normalize();

        // 比较拖拽方向与投影轴的点积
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

    /**
     * 将轴索引转换为单位方向向量.
     *
     * @param axis 轴索引(0=X, 1=Y, 2=Z)
     * @return 对应的单位方向向量
     */
    private Point3D axisToVector(int axis) {
        return switch (axis) {
            case 0 -> new Point3D(1, 0, 0);
            case 1 -> new Point3D(0, 1, 0);
            case 2 -> new Point3D(0, 0, 1);
            default -> Point3D.ZERO;
        };
    }

    /**
     * 根据面的方向调整旋转方向.
     * <p>
     * 正方向面(value > 0)时,正向拖拽映射为逆时针;
     * 负方向面(value < 0)时,正向拖拽映射为顺时针(标准魔方约定).
     *
     * @param face         被点击的面
     * @param rotationAxis 旋转轴
     * @param positive     拖拽方向是否为正
     * @return 是否逆时针
     */
    private boolean adjustDirection(Face face, int rotationAxis, boolean positive) {
        if (face.value > 0) {
            return !positive;
        } else {
            return positive;
        }
    }

    /** 是否正在拖拽. */
    public boolean isDragging() {return dragging;}
}
