package com.bingbaihanji.quaternion;

import javafx.scene.transform.Affine;

/**
 * 四元数 ArcBall 工具类(实例模式),提供基于四元数的 ArcBall 旋转计算与 JavaFX Affine 变换集成.
 * <p>
 * 采用实例模式而非静态方法,每个 {@link com.bingbaihanji.rotation.RotationStrategy} 实例
 * 持有自己的 QuaternionArcBallUtils,避免静态可变缓存导致的线程安全问题.
 * <p>
 * 功能分层:
 * <ul>
 *   <li>静态工具方法:无状态的数据转换(Affine 与 Quaternion 之间的转换)</li>
 *   <li>实例方法:持有 QuaternionArcBall 状态,执行完整的 ArcBall 旋转计算</li>
 * </ul>
 * <p>
 * 与 {@link com.bingbaihanji.matrix.ArcBallUtils} 的区别:
 * <ul>
 *   <li>ArcBallUtils 使用 Matrix3 旋转矩阵</li>
 *   <li>本类使用 Quaternion 四元数,避免万向节锁问题</li>
 * </ul>
 * <p>
 * 使用场景:3D 模型的鼠标拖拽旋转(四元数版本),提供更平滑的旋转体验.
 *
 * @author bingbaihanji
 * @see QuaternionArcBall
 * @see com.bingbaihanji.matrix.ArcBallUtils
 */
public class QuaternionArcBallUtils {

    /**
     * 缓存的 QuaternionArcBall 实例(实例级,非 static,线程安全).
     * <p>
     * 当视口尺寸变化时会自动重建.
     */
    private QuaternionArcBall arcBall;

    /**
     * 构造函数,创建 QuaternionArcBallUtils 实例并初始化 ArcBall.
     *
     * @param width  初始视口宽度(像素),必须大于 0
     * @param height 初始视口高度(像素),必须大于 0
     * @throws IllegalArgumentException 如果 {@code width} 或 {@code height} 小于等于 0
     */
    public QuaternionArcBallUtils(int width, int height) {
        this.arcBall = new QuaternionArcBall(width, height);
    }

    // ==================== 静态工具方法(无状态,仅做数据转换) ====================

    /**
     * 从 JavaFX Affine 变换矩阵中提取旋转四元数.
     * <p>
     * 从 Affine 的 3x3 旋转子矩阵中提取四元数表示.
     * 如果 Affine 为 {@code null},返回单位四元数.
     *
     * @param affine JavaFX Affine 变换矩阵,可以为 {@code null}
     * @return 对应的旋转四元数(已归一化);如果输入为 {@code null} 则返回单位四元数
     */
    public static Quaternion getRotationFromAffine(Affine affine) {
        if (affine == null) {
            return Quaternion.identity();
        }

        double[][] matrix = new double[][]{
                {affine.getMxx(), affine.getMxy(), affine.getMxz()},
                {affine.getMyx(), affine.getMyy(), affine.getMyz()},
                {affine.getMzx(), affine.getMzy(), affine.getMzz()}
        };

        return Quaternion.fromMatrix3x3(matrix);
    }

    /**
     * 将四元数旋转设置到 JavaFX Affine 变换对象中.
     * <p>
     * 将四元数转换为 3x3 旋转矩阵后写入 Affine 的旋转部分.
     * 不影响 Affine 的平移部分.
     *
     * @param affine   JavaFX Affine 变换对象,不能为 {@code null}
     * @param rotation 旋转四元数,不能为 {@code null}
     * @throws NullPointerException 如果任一参数为 {@code null}
     */
    public static void setRotationToAffine(Affine affine, Quaternion rotation) {
        if (affine == null || rotation == null) {
            return;
        }

        double[][] matrix = rotation.getMatrix3x3();
        affine.setMxx(matrix[0][0]);
        affine.setMxy(matrix[0][1]);
        affine.setMxz(matrix[0][2]);

        affine.setMyx(matrix[1][0]);
        affine.setMyy(matrix[1][1]);
        affine.setMyz(matrix[1][2]);

        affine.setMzx(matrix[2][0]);
        affine.setMzy(matrix[2][1]);
        affine.setMzz(matrix[2][2]);
    }

    // ==================== 实例方法(持有 ArcBall 状态) ====================

    /**
     * 计算 ArcBall 旋转四元数(返回新四元数).
     * <p>
     * 根据两个屏幕坐标点,通过 ArcBall 算法计算 3D 旋转四元数.
     * 如果视口尺寸发生变化,会自动重建 ArcBall 实例.
     *
     * @param width  当前视口宽度(像素)
     * @param height 当前视口高度(像素)
     * @param x1     起始点屏幕 X 坐标(像素)
     * @param y1     起始点屏幕 Y 坐标(像素)
     * @param x2     终点屏幕 X 坐标(像素)
     * @param y2     终点屏幕 Y 坐标(像素)
     * @return 表示旋转变换的四元数(新实例,已归一化)
     */
    public Quaternion getArcBallRotationQuaternion(int width, int height,
                                                   double x1, double y1,
                                                   double x2, double y2) {
        ensureArcBallSize(width, height);

        Quaternion result = new Quaternion();
        arcBall.computeRotationQuaternion(x1, y1, x2, y2, result);
        return result;
    }

    /**
     * 计算 ArcBall 旋转四元数(原地操作,避免分配新对象).
     * <p>
     * 将结果直接写入已有的 {@code result} 四元数,适合高频调用场景.
     *
     * @param width  当前视口宽度(像素)
     * @param height 当前视口高度(像素)
     * @param x1     起始点屏幕 X 坐标(像素)
     * @param y1     起始点屏幕 Y 坐标(像素)
     * @param x2     终点屏幕 X 坐标(像素)
     * @param y2     终点屏幕 Y 坐标(像素)
     * @param result 存储结果的四元数,不能为 {@code null}
     * @throws NullPointerException 如果 {@code result} 为 {@code null}
     */
    public void getArcBallRotationQuaternion(int width, int height,
                                             double x1, double y1,
                                             double x2, double y2,
                                             Quaternion result) {
        ensureArcBallSize(width, height);
        arcBall.computeRotationQuaternion(x1, y1, x2, y2, result);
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
            arcBall = new QuaternionArcBall(width, height);
        }
    }
}
