package com.bingbaihanji.quaternion;

import com.bingbaihanji.matrix.ArcBall;
import com.bingbaihanji.matrix.Vector3;

/**
 * 基于四元数的 ArcBall 旋转控制器,继承 {@link ArcBall} 复用球面映射和旋转轴/角度计算.
 * <p>
 * 与父类 {@link ArcBall} 的区别:
 * <ul>
 *   <li>父类生成 {@link com.bingbaihanji.matrix.Matrix3} 旋转矩阵</li>
 *   <li>本类生成 {@link Quaternion} 旋转四元数</li>
 * </ul>
 * <p>
 * 特性:
 * <ul>
 *   <li>使用四元数进行旋转计算,避免万向节锁问题</li>
 *   <li>继承父类的 mapToSphere / computeRotationAxis / computeRotationAngle</li>
 *   <li>提供原地操作方法减少 GC 压力</li>
 * </ul>
 * <p>
 * 使用场景:3D 鼠标拖拽旋转的四元数版本,适用于需要平滑旋转和避免万向节锁的场景.
 *
 * @author bingbaihanji
 * @see ArcBall
 * @see Quaternion
 * @see QuaternionArcBallUtils
 */
public class QuaternionArcBall extends ArcBall {

    /**
     * 构造函数,初始化视口尺寸.
     *
     * @param width  视口宽度(像素),必须大于 0
     * @param height 视口高度(像素),必须大于 0
     * @throws IllegalArgumentException 如果 {@code width} 或 {@code height} 小于等于 0
     */
    public QuaternionArcBall(int width, int height) {
        super(width, height);
    }

    /**
     * 根据旋转轴和角度生成旋转四元数(返回新四元数).
     *
     * @param axis  旋转轴向量(需要已归一化),不能为 {@code null}
     * @param angle 旋转角度(弧度);正值表示从轴的正方向看为逆时针旋转
     * @return 对应的旋转四元数(新实例,已归一化)
     */
    public Quaternion generateRotationQuaternion(Vector3 axis, double angle) {
        return Quaternion.fromAxisAngle(axis.x, axis.y, axis.z, angle);
    }

    /**
     * 根据旋转轴和角度生成旋转四元数(原地操作,不分配新对象).
     * <p>
     * 直接修改 {@code result} 的分量值,适合高频调用场景.
     *
     * @param axis   旋转轴向量(需要已归一化),不能为 {@code null}
     * @param angle  旋转角度(弧度)
     * @param result 存储结果的四元数,不能为 {@code null}
     * @throws NullPointerException 如果 {@code axis} 或 {@code result} 为 {@code null}
     */
    public void generateRotationQuaternion(Vector3 axis, double angle, Quaternion result) {
        double halfAngle = angle * 0.5;
        double sinHalf = Math.sin(halfAngle);
        double cosHalf = Math.cos(halfAngle);
        result.set(axis.x * sinHalf, axis.y * sinHalf, axis.z * sinHalf, cosHalf);
        result.normalize();
    }

    /**
     * 计算两点之间的旋转四元数(原地操作).
     * <p>
     * 完整的计算流程:
     * <ol>
     *   <li>继承父类的 {@link ArcBall#mapToSphere} 将屏幕坐标映射到球面</li>
     *   <li>继承父类的 {@link ArcBall#computeRotationAxis} 计算旋转轴</li>
     *   <li>继承父类的 {@link ArcBall#computeRotationAngle} 计算旋转角度</li>
     *   <li>使用 {@link #generateRotationQuaternion} 生成旋转四元数</li>
     * </ol>
     * <p>
     * 注意:旋转角度取反,以实现自然的拖拽旋转方向.
     *
     * @param x1     第一个点的屏幕 X 坐标(像素)
     * @param y1     第一个点的屏幕 Y 坐标(像素)
     * @param x2     第二个点的屏幕 X 坐标(像素)
     * @param y2     第二个点的屏幕 Y 坐标(像素)
     * @param result 存储计算结果的四元数对象,不能为 {@code null}
     * @throws NullPointerException 如果 {@code result} 为 {@code null}
     */
    public void computeRotationQuaternion(double x1, double y1, double x2, double y2, Quaternion result) {
        // 映射到球面坐标(继承自父类)
        mapToSphere(x1, y1, tempVec1);
        mapToSphere(x2, y2, tempVec2);

        // 计算旋转轴和角度(继承自父类)
        computeRotationAxis(tempVec1, tempVec2, tempAxis);
        double angle = -computeRotationAngle(tempVec1, tempVec2);

        // 生成旋转四元数
        generateRotationQuaternion(tempAxis, angle, result);
    }

    /**
     * 从旋转四元数中提取欧拉角.
     * <p>
     * 使用 XYZ 旋转顺序,返回角度制.
     *
     * @param quat 旋转四元数,不能为 {@code null}
     * @return 欧拉角数组 {@code [横滚(X), 俯仰(Y), 偏航(Z)]},单位为度
     * @throws NullPointerException 如果 {@code quat} 为 {@code null}
     */
    public double[] extractEulerAngles(Quaternion quat) {
        double[] angles = new double[3];
        quat.toAngles(angles);
        return angles;
    }
}
