package com.bingbaihanji.matrix;

/**
 * ArcBall(弧球)旋转算法实现,用于将二维鼠标拖拽映射为三维旋转.
 * <p>
 * ArcBall 算法的核心思想是将屏幕上的二维坐标映射到一个虚拟的单位球面上,
 * 通过球面上两点之间的旋转轴和旋转角度来计算三维旋转.
 * <p>
 * 算法流程:
 * <ol>
 *   <li>将屏幕坐标归一化到 [-1, 1] 范围</li>
 *   <li>将归一化坐标映射到单位球面上({@link #mapToSphere})</li>
 *   <li>通过叉积计算旋转轴({@link #computeRotationAxis})</li>
 *   <li>通过点积计算旋转角度({@link #computeRotationAngle})</li>
 *   <li>生成旋转矩阵({@link #generateRotationMatrix})</li>
 * </ol>
 * <p>
 * 使用场景:3D 模型的鼠标交互旋转,触控板手势旋转等.
 * <p>
 * 子类 {@link com.bingbaihanji.quaternion.QuaternionArcBall} 扩展了四元数旋转支持.
 *
 * @author bingbaihanji
 * @see com.bingbaihanji.quaternion.QuaternionArcBall
 */
public class ArcBall {

    /**
     * 极小值常量,用于防止浮点数精度问题导致的除零异常.
     * <p>
     * 用于判断向量是否过小,坐标是否超出单位圆等场景.
     */
    protected static final double EPS = 1e-8;

    /**
     * 视口宽度(像素).
     * <p>
     * 用于将屏幕坐标归一化到 [-1, 1] 范围.
     */
    public final int width;

    /**
     * 视口高度(像素).
     * <p>
     * 用于将屏幕坐标归一化到 [-1, 1] 范围.
     */
    public final int height;

    /**
     * 复用临时向量对象 1,用于减少 GC 压力.
     * <p>
     * 子类 {@link com.bingbaihanji.quaternion.QuaternionArcBall} 也可复用.
     */
    protected final Vector3 tempVec1 = new Vector3(0, 0, 0);

    /**
     * 复用临时向量对象 2,用于减少 GC 压力.
     */
    protected final Vector3 tempVec2 = new Vector3(0, 0, 0);

    /**
     * 复用临时旋转轴向量,用于减少 GC 压力.
     */
    protected final Vector3 tempAxis = new Vector3(0, 0, 0);

    /**
     * 构造函数,初始化窗口尺寸.
     *
     * @param width  视口宽度(像素),必须大于 0
     * @param height 视口高度(像素),必须大于 0
     * @throws IllegalArgumentException 如果 {@code width} 或 {@code height} 小于等于 0
     */
    public ArcBall(int width, int height) {
        if (width <= 0 || height <= 0) {
            throw new IllegalArgumentException("width 和 height 必须为正数.");
        }
        this.width = width;
        this.height = height;
    }

    /**
     * 将屏幕坐标映射到单位球面(返回新向量).
     * <p>
     * 映射规则:
     * <ul>
     *   <li>将屏幕坐标归一化到 [-1, 1] 范围</li>
     *   <li>如果归一化坐标在单位圆内,计算 Z 分量使向量位于单位球面上</li>
     *   <li>如果归一化坐标在单位圆外,将向量投影到单位球面的边缘</li>
     * </ul>
     *
     * @param x 屏幕 X 坐标(像素)
     * @param y 屏幕 Y 坐标(像素)
     * @return 映射到单位球面上的三维向量(新实例)
     */
    public Vector3 mapToSphere(double x, double y) {
        // 将屏幕坐标归一化到[-1, 1]范围
        double xNorm = (2.0 * x - width) / width;
        double yNorm = -((2.0 * y - height) / height);

        // 计算归一化坐标的平方长度
        double lengthSquared = xNorm * xNorm + yNorm * yNorm;

        // 根据平方长度判断是否在单位圆内
        if (lengthSquared > 1.0 - EPS) {
            // 超出单位圆时,将向量投影到单位球面上
            double length = Math.sqrt(lengthSquared);
            return new Vector3(xNorm / length, yNorm / length, EPS);
        } else {
            // 在单位圆内时,计算z坐标使向量位于单位球面上
            double z = Math.sqrt(Math.max(EPS, 1.0 - lengthSquared));
            return new Vector3(xNorm, yNorm, z);
        }
    }


    /**
     * 将二维平面坐标映射到三维单位球面上(复用向量对象,原地操作).
     * <p>
     * 与 {@link #mapToSphere(double, double)} 功能相同,但将结果写入已有的
     * {@code result} 向量,避免分配新对象以减少 GC 压力.
     *
     * @param x      平面 X 坐标(像素)
     * @param y      平面 Y 坐标(像素)
     * @param result 存储映射结果的三维向量,不能为 {@code null}
     * @throws NullPointerException 如果 {@code result} 为 {@code null}
     */
    public void mapToSphere(double x, double y, Vector3 result) {
        // 将平面坐标归一化到[-1, 1]范围
        double xNorm = (2.0 * x - width) / width;
        double yNorm = -((2.0 * y - height) / height);

        // 计算归一化坐标的平方长度并计算Z坐标(确保在单位球面上)
        double lengthSquared = xNorm * xNorm + yNorm * yNorm;

        // 如果点在单位圆外,则进行球面投影
        if (lengthSquared > 1.0 - EPS) {
            double length = Math.sqrt(lengthSquared);
            result.x = xNorm / length;
            result.y = yNorm / length;
            result.z = EPS;
        } else {
            // 如果点在单位圆内,则计算对应的z坐标
            result.x = xNorm;
            result.y = yNorm;
            result.z = Math.sqrt(Math.max(EPS, 1.0 - lengthSquared));
        }
    }


    /**
     * 计算旋转轴:通过两个球面向量的叉积得到旋转轴,并归一化.
     * <p>
     * 旋转轴垂直于两个输入向量构成的平面,方向遵循右手定则.
     * 如果叉积结果接近零向量(两向量近似平行),默认返回 X 轴方向.
     *
     * @param v1 第一个球面向量,不能为 {@code null}
     * @param v2 第二个球面向量,不能为 {@code null}
     * @return 归一化后的旋转轴向量(新实例)
     */
    public Vector3 computeRotationAxis(Vector3 v1, Vector3 v2) {
        // 计算两个向量的叉积作为旋转轴
        Vector3 cross = v1.cross(v2);
        if (cross.lengthSquared() < EPS) {
            cross = new Vector3(EPS, 0, 0);
        }
        return cross.normalize();
    }

    /**
     * 计算旋转轴(复用向量对象,原地操作).
     * <p>
     * 与 {@link #computeRotationAxis(Vector3, Vector3)} 功能相同,
     * 但将结果写入已有的 {@code result} 向量.
     *
     * @param v1     第一个球面向量,不能为 {@code null}
     * @param v2     第二个球面向量,不能为 {@code null}
     * @param result 存储结果的向量,不能为 {@code null}
     * @throws NullPointerException 如果任一参数为 {@code null}
     */
    public void computeRotationAxis(Vector3 v1, Vector3 v2, Vector3 result) {
        v1.cross(v2, result);

        if (result.lengthSquared() < EPS) {
            result.x = EPS;
            result.y = 0;
            result.z = 0;
        }
        result.normalizeLocal();
    }


    /**
     * 通过点积计算两个三维向量之间的夹角.
     * <p>
     * 计算公式:{@code angle = acos(dot(v1, v2))}
     * 点积值会被限制在 [-1, 1] 范围内,避免浮点精度问题导致 acos 异常.
     *
     * @param v1 第一个向量,不能为 {@code null}
     * @param v2 第二个向量,不能为 {@code null}
     * @return 两个向量之间的夹角(弧度),取值范围 [0, pi]
     * @throws NullPointerException 如果任一参数为 {@code null}
     */
    public double computeRotationAngle(Vector3 v1, Vector3 v2) {
        // 计算两个向量的点积
        double dotProduct = v1.dot(v2);
        // 将点积限制在[-1, 1]范围内,避免由于浮点数精度问题导致Math.acos函数异常
        dotProduct = Math.max(-1.0, Math.min(1.0, dotProduct));
        // 使用反余弦函数计算夹角
        return Math.acos(dotProduct);
    }


    /**
     * 根据旋转轴和旋转角度生成旋转矩阵(返回新矩阵).
     *
     * @param axis  旋转轴向量,应为单位向量
     * @param angle 旋转角度(弧度)
     * @return 表示旋转变换的 3x3 矩阵(新实例)
     */
    public Matrix3 generateRotationMatrix(Vector3 axis, double angle) {
        return Matrix3.rotation(axis, angle);
    }

    /**
     * 根据旋转轴和旋转角度生成旋转矩阵(原地操作,结果填充到已有矩阵).
     *
     * @param axis   旋转轴向量,应为单位向量
     * @param angle  旋转角度(弧度)
     * @param result 存储结果的 3x3 矩阵,不能为 {@code null}
     * @throws NullPointerException 如果 {@code result} 为 {@code null}
     */
    public void generateRotationMatrix(Vector3 axis, double angle, Matrix3 result) {
        Matrix3.rotation(axis, angle, result);
    }

    /**
     * 从旋转矩阵中提取欧拉角.
     * <p>
     * 使用 Y-X-Z 旋转顺序,通过 {@code asin} 和 {@code atan2} 计算各轴旋转角度.
     * 特殊处理了万向节锁(Gimbal Lock)的情况.
     *
     * @param rotationMatrix 3x3 旋转矩阵,不能为 {@code null}
     * @return 包含三个欧拉角的数组 {@code [xAngle, yAngle, zAngle]},单位为度
     * @throws NullPointerException 如果 {@code rotationMatrix} 为 {@code null}
     */
    public double[] extractEulerAngles(Matrix3 rotationMatrix) {
        double xAngle, yAngle, zAngle;

        // 计算绕Y轴的旋转角度
        yAngle = Math.asin(-rotationMatrix.m20);

        // 根据万向节锁条件分别计算绕X轴和Z轴的旋转角度
        if (Math.abs(Math.cos(yAngle)) > 1e-6) {
            xAngle = Math.atan2(rotationMatrix.m21, rotationMatrix.m22);
            zAngle = Math.atan2(rotationMatrix.m10, rotationMatrix.m00);
        } else {
            // 处理万向节锁特殊情况
            xAngle = 0;
            zAngle = Math.atan2(-rotationMatrix.m01, rotationMatrix.m11);
        }
        // 将弧度转换为角度并返回
        return new double[]{
                Math.toDegrees(xAngle),
                Math.toDegrees(yAngle),
                Math.toDegrees(zAngle)
        };
    }


    /**
     * 计算两点之间的旋转矩阵(原地操作).
     * <p>
     * 完整的 ArcBall 计算流程:
     * <ol>
     *   <li>将两个屏幕坐标映射到球面</li>
     *   <li>计算旋转轴(叉积 + 归一化)</li>
     *   <li>计算旋转角度(点积 + acos)</li>
     *   <li>生成旋转矩阵</li>
     * </ol>
     * <p>
     * 注意:旋转角度取反,以实现自然的拖拽旋转方向.
     *
     * @param x1     第一个点的屏幕 X 坐标(像素)
     * @param y1     第一个点的屏幕 Y 坐标(像素)
     * @param x2     第二个点的屏幕 X 坐标(像素)
     * @param y2     第二个点的屏幕 Y 坐标(像素)
     * @param result 存储计算结果的 3x3 旋转矩阵,不能为 {@code null}
     * @throws NullPointerException 如果 {@code result} 为 {@code null}
     */
    public void computeRotationMatrix(double x1, double y1, double x2, double y2, Matrix3 result) {
        // 将二维坐标映射到球面上获取三维向量
        mapToSphere(x1, y1, tempVec1);
        mapToSphere(x2, y2, tempVec2);

        // 计算两个向量之间的旋转轴和旋转角度
        computeRotationAxis(tempVec1, tempVec2, tempAxis);
        double angle = -computeRotationAngle(tempVec1, tempVec2);

        // 根据旋转轴和角度生成最终的旋转矩阵
        generateRotationMatrix(tempAxis, angle, result);
    }

}
