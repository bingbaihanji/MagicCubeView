package com.bingbaihanji.cube.view2d;

import com.bingbaihanji.cube.model.CubeModel;
import com.bingbaihanji.cube.model.Cubie;
import com.bingbaihanji.cube.model.Face;
import com.bingbaihanji.cube.model.Move;
import com.bingbaihanji.matrix.Vector3;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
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
 * 同心圆展开图视图.
 * <p>
 * 由3组同心圆(每组3个圆)组成,圆的交点共54个,对应魔方的54个贴纸.
 * 移植自HTML原型项目.
 * <p>
 * <b>布局</b>:3个圆心分别位于等边三角形的三个顶点(角度30°,270°,150°),
 * 每个圆心有3个同心圆(半径分别为 RADII[0]=126, RADII[1]=164, RADII[2]=203).
 * <p>
 * <b>坐标映射</b>:每个面的9个贴纸通过 {@code slotPoint()} 定位到两组圆的交点.
 * 轴坐标 +1 → RADII[0](内圈),-1 → RADII[2](外圈),
 * 与HTML原型的 {@code coordToRadiusIndex} 一致.
 * <p>
 * <b>动画</b>:旋转动画分为两种路径:
 * <ul>
 *   <li>同面贴纸:以面中心为枢轴旋转,无轨道锁定</li>
 *   <li>跨面贴纸:以旋转面的圆心为枢轴,径向→弧→径向三阶段对接</li>
 * </ul>
 */
public class ConcentricCirclesView extends Pane {

    /** 3组圆的圆心角度(度),分别对应 X/Y/Z 轴的圆心 */
    private static final double[] BUNDLE_ANGLES = {30, 270, 150};

    /** 圆心到原点的距离(等边三角形外接圆半径) */
    private static final double BUNDLE_DIST = 150.0 / Math.sqrt(3);

    /** 3个同心圆的半径:[内圈, 中圈, 外圈] */
    private static final double[] RADII = {126, 164, 203};

    /** 贴纸圆形的半径 */
    private static final double STICKER_R = 9;

    /** 魔方状态模型 */
    private final CubeModel model;

    /** 绘图画布 */
    private final Canvas canvas;

    /** 动画进度属性(0.0 → 1.0),驱动贴纸飞行动画 */
    private final DoubleProperty progressProperty = new SimpleDoubleProperty(this, "animationProgress", 0.0);

    /** 面点击回调(点击贴纸时触发对应面的旋转) */
    private Consumer<Face> onFaceClicked;

    /** 当前播放的动画时间线 */
    private Timeline moveAnimation;

    /** 正在飞行的贴纸列表(动画期间非空) */
    private List<Flight> flights = List.of();

    /** 动画期间需要隐藏的静态贴纸位置(避免重影) */
    private Set<Slot> hiddenSlots = Set.of();

    /** 当前动画进度(0.0 → 1.0) */
    private double animationProgress;

    /**
     * 创建同心圆视图.
     *
     * @param model 魔方状态模型
     */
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

    /**
     * 设置面点击回调.
     *
     * @param callback 点击时接收被点击的 Face 枚举
     */
    public void setOnFaceClicked(Consumer<Face> callback) {
        this.onFaceClicked = callback;
    }

    /**
     * 主绘制方法,清空画布后重绘所有内容.
     * <p>
     * 绘制顺序:同心圆环 → 圆心标记 → 静态贴纸 → 飞行中的贴纸.
     * 自动缩放以适应画布尺寸.
     */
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

        // 计算缩放比例,使内容适应画布
        double maxR = RADII[2] + BUNDLE_DIST + STICKER_R;
        double scale = Math.min(w, h) / (2.2 * maxR);
        gc.save();
        gc.translate(cx, cy);
        gc.scale(scale, scale);

        // 计算3组圆的圆心坐标
        double[][] centers = new double[3][2];
        for (int i = 0; i < 3; i++) {
            double angle = Math.toRadians(BUNDLE_ANGLES[i]);
            centers[i][0] = BUNDLE_DIST * Math.cos(angle);
            centers[i][1] = BUNDLE_DIST * Math.sin(angle);
        }

        // 绘制9个同心圆(3组×3个)
        gc.setStroke(Color.gray(0.7));
        gc.setLineWidth(0.5);
        for (int bundle = 0; bundle < 3; bundle++) {
            for (double r : RADII) {
                gc.strokeOval(centers[bundle][0] - r, centers[bundle][1] - r, 2 * r, 2 * r);
            }
        }

        // 绘制圆心标记
        gc.setFill(Color.gray(0.4));
        for (int bundle = 0; bundle < 3; bundle++) {
            gc.fillOval(centers[bundle][0] - 3, centers[bundle][1] - 3, 6, 6);
        }

        drawStaticStickers(gc, centers);
        drawFlyingStickers(gc);

        gc.restore();
    }

    /**
     * 启动旋转动画.
     * <p>
     * 创建目标模型副本并应用旋转,计算所有需要飞行的贴纸路径,
     * 然后播放400ms的动画.动画完成后不自动清理,等待 {@link #finalizeAnimation()} 调用.
     *
     * @param move 旋转操作
     */
    public void animateMove(Move move) {
        if (moveAnimation != null) {
            moveAnimation.stop();
        }

        // 创建目标状态快照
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
        // 不在此处清理——由 finalizeAnimation() 在模型更新后处理
        moveAnimation.setOnFinished(e -> {});
        moveAnimation.play();
    }

    /**
     * 结束动画并清理状态.
     * <p>
     * 在模型已更新后调用,清除飞行数据和隐藏槽位,重绘最终状态.
     */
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

    /**
     * 计算3组圆的圆心坐标.
     *
     * @return 3×2 数组,每行 [x, y]
     */
    private double[][] computeCenters() {
        double[][] centers = new double[3][2];
        for (int i = 0; i < 3; i++) {
            double angle = Math.toRadians(BUNDLE_ANGLES[i]);
            centers[i][0] = BUNDLE_DIST * Math.cos(angle);
            centers[i][1] = BUNDLE_DIST * Math.sin(angle);
        }
        return centers;
    }

    /**
     * 计算每个面9个贴纸位置的质心(用于同面贴纸的旋转枢轴).
     *
     * @param centers 3组圆的圆心坐标
     * @return 面 → 质心 [x, y] 的映射
     */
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

    /**
     * 构建旋转动画的飞行路径列表.
     * <p>
     * 对旋转面上的每个方块的每个贴纸,计算从旧位置到新位置的飞行路径.
     * 飞行路径分为两种:
     * <ul>
     *   <li><b>同面贴纸</b>(from.face == to.face == move.face):
     *       枢轴 = 面质心,trackRadius = -1(无轨道锁定)</li>
     *   <li><b>跨面贴纸</b>:枢轴 = 旋转面的圆心,
     *       trackRadius = 内圈或外圈半径(取决于面的正负方向)</li>
     * </ul>
     *
     * @param move    旋转操作
     * @param target  旋转后的目标模型快照
     * @param centers 3组圆的圆心坐标
     * @return 飞行路径列表
     */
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

                // planarFlightPath 逻辑(移植自HTML原型):
                // 同面贴纸:枢轴 = 面质心,trackRadius = -1(无轨道锁定)
                // 跨面贴纸:枢轴 = 旋转面的圆心,trackRadius = 特定环半径
                double[] pivot;
                double sweep;
                double trackRadius;

                if (from.face == move.face && to.face == move.face) {
                    // 同面贴纸:枢轴 = 旋转面的质心
                    pivot = centroids.get(move.face);
                    sweep = signedSweep(fromPoint, toPoint, pivot, sign);
                    trackRadius = -1; // 无轨道锁定
                } else {
                    // 跨面贴纸:枢轴 = 旋转面的圆心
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

    /**
     * 构建动画期间需要隐藏的静态贴纸位置集合.
     *
     * @param flights 飞行路径列表
     * @return 需要隐藏的 Slot 集合(包含所有起始和目标位置)
     */
    private Set<Slot> buildHiddenSlots(List<Flight> flights) {
        Set<Slot> result = new HashSet<>();
        for (Flight flight : flights) {
            result.add(flight.fromSlot);
            result.add(flight.toSlot);
        }
        return result;
    }

    /**
     * 查找方块上某个局部面对应的世界位置(面+行列).
     * <p>
     * 将局部法向量通过朝向矩阵旋转到世界空间,确定所在面,
     * 再根据方块坐标计算行列索引.
     *
     * @param cubie        方块
     * @param localFaceKey 局部面键名(如 "x+","y-")
     * @return 对应的 Slot,找不到则返回 null
     */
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

        // 通过朝向矩阵将局部法向量旋转到世界空间
        Vector3 worldNormal = cubie.orient.applyTo(localNormal);
        Face face = faceFromNormal(worldNormal);
        if (face == null) {
            return null;
        }

        // 根据方块的世界坐标计算行列
        int[] tangentAxes = face.tangentAxes();
        int row = cubie.pos[tangentAxes[0]] + 1;
        int col = cubie.pos[tangentAxes[1]] + 1;
        if (row < 0 || row > 2 || col < 0 || col > 2) {
            return null;
        }
        return new Slot(face, row, col);
    }

    /**
     * 将法向量转换为对应的面枚举.
     *
     * @param normal 世界空间法向量
     * @return 对应的 Face 枚举
     */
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

    /**
     * 计算贴纸槽位在画布上的坐标点.
     * <p>
     * 通过两个圆的交点确定位置:取与面相关的另外两轴的圆心,
     * 分别以 RADII[1-pos] 为半径求交点,根据面的正负方向选择内侧或外侧交点.
     *
     * @param slot    槽位(面+行列)
     * @param centers 3组圆的圆心坐标
     * @return [x, y] 坐标,无法计算时返回 null
     */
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

    /**
     * 计算从起点到终点的有符号扫过角度.
     * <p>
     * 根据 sign 参数确定旋转方向:正值为逆时针,负值为顺时针.
     * 结果范围为 (-2π, 2π).
     *
     * @param from   起点 [x, y]
     * @param to     终点 [x, y]
     * @param center 旋转中心 [x, y]
     * @param sign   旋转方向(+1 或 -1)
     * @return 有符号扫过角度(弧度)
     */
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

    /**
     * 极坐标插值,计算飞行贴纸在时刻 t 的位置.
     * <p>
     * <b>无轨道锁定</b>(trackRadius < 0):径向线性插值.
     * <p>
     * <b>有轨道锁定</b>(trackRadius ≥ 0):三阶段对接:
     * <ul>
     *   <li>前14%:径向移动到轨道半径</li>
     *   <li>中间72%:沿轨道弧旋转</li>
     *   <li>后14%:径向移动到目标半径</li>
     * </ul>
     *
     * @param flight 飞行路径
     * @param t      插值参数 [0, 1]
     * @return [x, y] 坐标
     */
    private double[] polarLerp(Flight flight, double t) {
        double ox = flight.pivot[0];
        double oy = flight.pivot[1];
        double r0 = Math.hypot(flight.from[0] - ox, flight.from[1] - oy);
        double r1 = Math.hypot(flight.to[0] - ox, flight.to[1] - oy);
        double angle = Math.atan2(flight.from[1] - oy, flight.from[0] - ox) + flight.sweep * t;

        double trackRadius = flight.ringRadius;
        double radius;

        if (trackRadius < 0) {
            // 无轨道锁定(同面贴纸):简单线性插值
            radius = r0 + (r1 - r0) * t;
        } else {
            // 有轨道锁定(跨面贴纸):三阶段对接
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

    /**
     * 缓动函数(ease-in-out quadratic).
     *
     * @param t 原始进度 [0, 1]
     * @return 缓动后的进度 [0, 1]
     */
    private double ease(double t) {
        return t < 0.5 ? 2.0 * t * t : 1.0 - Math.pow(-2.0 * t + 2.0, 2.0) / 2.0;
    }

    /**
     * 绘制所有面的静态贴纸.
     */
    private void drawStaticStickers(GraphicsContext gc, double[][] centers) {
        for (Face face : Face.values()) {
            drawFaceStickers(gc, face, centers);
        }
    }

    /**
     * 绘制飞行中的贴纸(动画期间).
     */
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

    /**
     * 绘制单个面的9个静态贴纸.
     *
     * @param gc      绘图上下文
     * @param face    要绘制的面
     * @param centers 圆心坐标
     */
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

    /**
     * 在指定位置绘制一个贴纸圆形.
     */
    private void drawSticker(GraphicsContext gc, double x, double y, Color color) {
        gc.setFill(color);
        gc.fillOval(x - STICKER_R, y - STICKER_R, 2 * STICKER_R, 2 * STICKER_R);
        gc.setStroke(Color.gray(0.3));
        gc.setLineWidth(0.8);
        gc.strokeOval(x - STICKER_R, y - STICKER_R, 2 * STICKER_R, 2 * STICKER_R);
    }

    /**
     * 获取除指定轴外的另外两个轴索引.
     *
     * @param axis 要排除的轴(0=X, 1=Y, 2=Z)
     * @return 包含另外两个轴索引的数组
     */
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

    /**
     * 获取贴纸在指定轴上的位置坐标(-1, 0, +1).
     *
     * @param face 面
     * @param row  行索引(0-2)
     * @param col  列索引(0-2)
     * @param axis 目标轴
     * @return 轴坐标值(-1, 0, +1)
     */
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

    /**
     * 计算两个圆的交点.
     * <p>
     * 根据 closerToOrigin 参数选择离原点更近或更远的交点,
     * 用于确定面的正负方向对应的贴纸位置.
     *
     * @param x1            第一个圆的圆心X
     * @param y1            第一个圆的圆心Y
     * @param r1            第一个圆的半径
     * @param x2            第二个圆的圆心X
     * @param y2            第二个圆的圆心Y
     * @param r2            第二个圆的半径
     * @param closerToOrigin true 选择离原点更近的交点
     * @return [x, y] 交点坐标,无交点时返回 null
     */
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

    /**
     * 贴纸槽位记录(面+行列).
     */
    private record Slot(Face face, int row, int col) {}

    /**
     * 飞行路径记录,描述一个贴纸从起始位置到目标位置的动画轨迹.
     *
     * @param fromSlot   起始槽位
     * @param toSlot     目标槽位
     * @param from       起始坐标 [x, y]
     * @param to         目标坐标 [x, y]
     * @param pivot      旋转枢轴 [x, y]
     * @param sweep      扫过角度(弧度,有符号)
     * @param ringRadius 轨道半径(-1 表示无轨道锁定)
     * @param color      贴纸颜色
     */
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
