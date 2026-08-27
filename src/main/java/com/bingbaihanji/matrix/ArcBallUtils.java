package com.bingbaihanji.matrix;

import javafx.scene.transform.Affine;

/**
 * ArcBall 工具类(实例模式),提供基于矩阵的 ArcBall 旋转计算与 JavaFX Affine 变换集成.
 * <p>
 * 采用实例模式而非静态方法,每个 {@link com.bingbaihanji.rotation.RotationStrategy} 实例
 * 持有自己的 ArcBallUtils,避免静态可变缓存导致的线程安全问题.
 * <p>
 * 功能分层:
 * <ul>
 *   <li>静态工具方法:无状态的数据转换(Affine 与 Matrix3 之间的转换)</li>
 *   <li>实例方法:持有 ArcBall 状态,执行完整的 ArcBall 旋转计算</li>
 * </ul>
 * <p>
 * 使用场景:3D 模型的鼠标拖拽旋转,将屏幕上的鼠标移动转换为 3D 旋转矩阵.
 *
 * @author bingbaihanji
 * @see ArcBall
 * @see com.bingbaihanji.quaternion.QuaternionArcBallUtils
 */
public class ArcBallUtils {

    /**
     * 缓存的 ArcBall 实例(实例级,非 static,线程安全).
     * <p>
     * 当视口尺寸变化时会自动重建.
     */
    private ArcBall arcBall;

    /**
     * 构造函数,创建 ArcBallUtils 实例并初始化 ArcBall.
     *
     * @param width  初始视口宽度(像素),必须大于 0
     * @param height 初始视口高度(像素),必须大于 0
     * @throws IllegalArgumentException 如果 {@code width} 或 {@code height} 小于等于 0
     */
    public ArcBallUtils(int width, int height) {
        this.arcBall = new ArcBall(width, height);
    }

    // ==================== 静态工具方法(无状态,仅做数据转换) ====================

    /**
     * 从 JavaFX Affine 变换矩阵中提取 3x3 旋转矩阵部分.
     * <p>
     * Affine 变换矩阵是 3x4 矩阵,包含旋转,缩放,平移等信息,
     * 此方法仅提取左上角 3x3 的旋转部分.
     *
     * @param affine JavaFX Affine 变换矩阵,不能为 {@code null}
     * @return 3x3 旋转矩阵(新实例),仅包含旋转变换部分
     * @throws NullPointerException 如果 {@code affine} 为 {@code null}
     */
    public static Matrix3 getRotationFromAffine(Affine affine) {
        return new Matrix3(
                affine.getMxx(), affine.getMxy(), affine.getMxz(),
                affine.getMyx(), affine.getMyy(), affine.getMyz(),
                affine.getMzx(), affine.getMzy(), affine.getMzz()
        );
    }

    /**
     * 将 3x3 旋转矩阵的值设置到 JavaFX Affine 变换对象中.
     * <p>
     * 仅修改 Affine 的旋转部分(3x3 子矩阵),不影响平移部分.
     *
     * @param affine         JavaFX Affine 变换对象,用于接收旋转矩阵的值,不能为 {@code null}
     * @param rotationMatrix 3x3 旋转矩阵,包含旋转变换的数据,不能为 {@code null}
     * @throws NullPointerException 如果任一参数为 {@code null}
     */
    public static void setRotationToAffine(Affine affine, Matrix3 rotationMatrix) {
        affine.setMxx(rotationMatrix.m00);
        affine.setMxy(rotationMatrix.m01);
        affine.setMxz(rotationMatrix.m02);
        affine.setMyx(rotationMatrix.m10);
        affine.setMyy(rotationMatrix.m11);
        affine.setMyz(rotationMatrix.m12);
        affine.setMzx(rotationMatrix.m20);
        affine.setMzy(rotationMatrix.m21);
        affine.setMzz(rotationMatrix.m22);
    }

    // ==================== 实例方法(持有 ArcBall 状态) ====================

    /**
     * 计算 ArcBall 旋转矩阵(返回新矩阵).
     * <p>
     * 根据两个屏幕坐标点,通过 ArcBall 算法计算 3D 旋转矩阵.
     * 如果视口尺寸发生变化,会自动重建 ArcBall 实例.
     *
     * @param width  当前视口宽度(像素)
     * @param height 当前视口高度(像素)
     * @param x1     起始点屏幕 X 坐标(像素)
     * @param y1     起始点屏幕 Y 坐标(像素)
     * @param x2     终点屏幕 X 坐标(像素)
     * @param y2     终点屏幕 Y 坐标(像素)
     * @return 表示旋转变换的 3x3 矩阵(新实例)
     */
    public Matrix3 getArcBallRotationMatrix(int width, int height,
                                            double x1, double y1,
                                            double x2, double y2) {
        ensureArcBallSize(width, height);
        Vector3 v1 = arcBall.mapToSphere(x1, y1);
        Vector3 v2 = arcBall.mapToSphere(x2, y2);

        Vector3 axis = arcBall.computeRotationAxis(v1, v2);
        double angle = -arcBall.computeRotationAngle(v1, v2);

        return arcBall.generateRotationMatrix(axis, angle);
    }

    /**
     * 计算 ArcBall 旋转矩阵(原地操作,结果填充到已有矩阵).
     * <p>
     * 不创建新矩阵对象,适合高频调用场景以减少 GC 压力.
     *
     * @param width  当前视口宽度(像素)
     * @param height 当前视口高度(像素)
     * @param x1     起始点屏幕 X 坐标(像素)
     * @param y1     起始点屏幕 Y 坐标(像素)
     * @param x2     终止点屏幕 X 坐标(像素)
     * @param y2     终止点屏幕 Y 坐标(像素)
     * @param result 存储计算结果的 3x3 矩阵,不能为 {@code null}
     * @throws NullPointerException 如果 {@code result} 为 {@code null}
     */
    public void getArcBallRotationMatrix(int width, int height,
                                         double x1, double y1,
                                         double x2, double y2,
                                         Matrix3 result) {
        ensureArcBallSize(width, height);
        arcBall.computeRotationMatrix(x1, y1, x2, y2, result);
    }

    /**
     * 当窗口尺寸变化时重建 ArcBall 实例.
     * <p>
     * 仅在尺寸确实发生变化时才重建,避免不必要的对象创建.
     *
     * @param width  新的视口宽度(像素)
     * @param height 新的视口高度(像素)
     */
    private void ensureArcBallSize(int width, int height) {
        if (arcBall.width != width || arcBall.height != height) {
            arcBall = new ArcBall(width, height);
        }
    }
}
