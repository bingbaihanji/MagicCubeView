package com.bingbaihanji.view;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.transform.Affine;
import javafx.scene.transform.NonInvertibleTransformException;

/**
 * 迷你坐标轴指示器.
 * <p>
 * 用于多视口右下角显示世界坐标轴方向.
 * 在小型 {@link Canvas} 上绘制 RGB 三色短线:
 * <ul>
 *   <li>X 轴 — {@link Color#ORANGERED} 红色</li>
 *   <li>Y 轴 — {@link Color#LIME} 绿色</li>
 *   <li>Z 轴 — {@link Color#DODGERBLUE} 蓝色</li>
 * </ul>
 * 通过相机变换的逆矩阵将世界坐标轴方向映射到屏幕空间.
 * </p>
 *
 * <h3>使用场景</h3>
 * <ul>
 *   <li>主视口(视口 0)通过 {@link #updateFromAffine(Affine)} 同步相机旋转</li>
 *   <li>辅助视口(视口 1-3)通过 {@link #setFixedAngles(double, double)} 设置固定视角</li>
 * </ul>
 *
 * @author bingbaihanji
 * @see ViewingAxes 完整版坐标轴指示器,带有椭圆轮廓和标签
 */
public class MiniAxes {

    /**
     * 坐标轴线段长度(像素).
     * <p>
     * 从中心点到轴端点的长度.
     * </p>
     */
    private static final double AXIS_LEN = 16.0;

    /**
     * 画布尺寸(正方形边长,像素).
     */
    private static final double SIZE = 40.0;

    /**
     * 画布中心 X 坐标.
     */
    private static final double CX = SIZE / 2.0;

    /**
     * 画布中心 Y 坐标.
     */
    private static final double CY = SIZE / 2.0;

    /**
     * 绘制用画布.
     */
    private final Canvas canvas;

    /**
     * 当前视图变换矩阵.
     * <p>
     * 存储世界坐标到屏幕坐标的仿射变换,
     * 中心已平移到画布中心 ({@link #CX}, {@link #CY}).
     * 通过 {@link #updateFromAffine(Affine)} 或 {@link #setFixedAngles(double, double)} 更新.
     * </p>
     */
    private final Affine viewTransform = new Affine();

    /**
     * 构造迷你坐标轴实例.
     * <p>
     * 初始化画布并设置鼠标事件穿透(不影响下层交互).
     * </p>
     */
    public MiniAxes() {
        canvas = new Canvas(SIZE, SIZE);
        canvas.setMouseTransparent(true);
        drawAxes();
    }

    /**
     * 获取坐标轴画布节点.
     *
     * @return 用于绘制迷你坐标轴的 {@link Canvas} 节点
     */
    public Canvas getCanvas() {
        return canvas;
    }

    /**
     * 根据相机旋转 Affine 更新迷你轴方向(主视口使用).
     * <p>
     * 传入的 affine 是旋转策略的旋转矩阵(世界到模型旋转).
     * 对其取逆得到视图变换,将世界坐标轴映射到屏幕空间.
     * 平移部分被替换为画布中心坐标,仅保留旋转分量.
     * </p>
     *
     * @param affine 旋转策略提供的旋转矩阵(世界到模型变换)
     */
    public void updateFromAffine(Affine affine) {
        try {
            viewTransform.setToTransform(affine.createInverse());
        } catch (NonInvertibleTransformException e) {
            return;
        }
        // 去掉平移部分,仅保留旋转(迷你轴只需方向)
        viewTransform.setTx(CX);
        viewTransform.setTy(CY);
        viewTransform.setTz(0);
        drawAxes();
    }

    /**
     * 设置固定旋转角度(辅助视口使用).
     * <p>
     * 直接根据指定的 X/Y 轴旋转角度构建视图变换矩阵,
     * 变换顺序为:Y 轴旋转 → X 轴旋转 → Z 轴 180°(补偿 JavaFX 的 Y 轴向下坐标系).
     * </p>
     *
     * @param xAngleDeg 绕 X 轴旋转角度(单位:度).正值向下看,负值向上看
     * @param yAngleDeg 绕 Y 轴旋转角度(单位:度).正值向右旋转,负值向左旋转
     */
    public void setFixedAngles(double xAngleDeg, double yAngleDeg) {
        viewTransform.setToIdentity();
        // 相机变换顺序:方向旋转 → Z轴180度(补偿JavaFX的Y轴向下坐标系)
        viewTransform.appendRotation(yAngleDeg, 0, 0, 0, 0, 1, 0);
        viewTransform.appendRotation(xAngleDeg, 0, 0, 0, 1, 0, 0);
        viewTransform.appendRotation(180, 0, 0, 0, 0, 0, 1);
        viewTransform.setTx(CX);
        viewTransform.setTy(CY);
        drawAxes();
    }

    /**
     * 在 Canvas 上绘制 RGB 三色迷你坐标轴.
     * <p>
     * 先绘制半透明背景圆点,再从中心向外绘制三条彩色线段.
     * </p>
     */
    private void drawAxes() {
        GraphicsContext gc = canvas.getGraphicsContext2D();
        gc.clearRect(0, 0, SIZE, SIZE);

        // 绘制半透明背景圆点
        gc.setFill(Color.rgb(255, 255, 255, 0.3));
        gc.fillOval(CX - 3, CY - 3, 6, 6);

        // 投影三个世界坐标轴方向到屏幕并绘制
        drawAxisLine(gc, AXIS_LEN, 0, 0, Color.ORANGERED);   // X 轴 → 红
        drawAxisLine(gc, 0, AXIS_LEN, 0, Color.LIME);         // Y 轴 → 绿
        drawAxisLine(gc, 0, 0, AXIS_LEN, Color.DODGERBLUE);   // Z 轴 → 蓝
    }

    /**
     * 将世界坐标方向向量通过视图变换投影到屏幕,绘制从中心出发的线段.
     * <p>
     * 使用手动矩阵乘法避免 {@link javafx.geometry.Point3D} 分配.
     * 如果投影后的方向向量长度过小(近乎垂直于屏幕),则跳过绘制.
     * 线段长度被归一化到 {@link #AXIS_LEN}.
     * </p>
     *
     * @param gc    绘图上下文
     * @param wx    世界坐标 X 分量
     * @param wy    世界坐标 Y 分量
     * @param wz    世界坐标 Z 分量
     * @param color 线条颜色
     */
    private void drawAxisLine(GraphicsContext gc, double wx, double wy, double wz, Color color) {
        // 手动矩阵乘法,避免 Point3D 分配
        double sx = viewTransform.getMxx() * wx + viewTransform.getMxy() * wy
                + viewTransform.getMxz() * wz + viewTransform.getTx();
        double sy = viewTransform.getMyx() * wx + viewTransform.getMyy() * wy
                + viewTransform.getMyz() * wz + viewTransform.getTy();

        // 计算从中心到投影点的方向,限制长度
        double dx = sx - CX;
        double dy = sy - CY;
        double len = Math.sqrt(dx * dx + dy * dy);
        if (len < 0.5) {
            return; // 近乎垂直于屏幕,不可见
        }

        double scale = AXIS_LEN / len;
        double ex = CX + dx * scale;
        double ey = CY + dy * scale;

        gc.setStroke(color);
        gc.setLineWidth(2.0);
        gc.strokeLine(CX, CY, ex, ey);
    }
}
