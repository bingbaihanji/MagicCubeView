package com.bingbaihanji.matrix;

import java.util.Objects;

/**
 * 高性能 3x3 三维旋转矩阵实现,支持原地操作以减少 GC 压力.
 * <p>
 * 矩阵采用列主序存储,与 OpenGL / JavaFX Affine 兼容.矩阵元素含义:
 * <pre>
 * [ m00  m01  m02 ]     第0列 (m00, m10, m20) 代表变换后新X轴的单位向量
 * [ m10  m11  m12 ]     第1列 (m01, m11, m21) 代表变换后新Y轴的单位向量
 * [ m20  m21  m22 ]     第2列 (m02, m12, m22) 代表变换后新Z轴的单位向量
 * </pre>
 * <p>
 * 对于一个 3D 向量 {@code (x, y, z)},与本矩阵相乘得到新向量:
 * <pre>
 * x' = m00 * x + m01 * y + m02 * z
 * y' = m10 * x + m11 * y + m12 * z
 * z' = m20 * x + m21 * y + m22 * z
 * </pre>
 * <p>
 * 主要功能:
 * <ul>
 *   <li>绕任意轴或坐标轴旋转(罗德里格斯公式)</li>
 *   <li>欧拉角转换(Y-X-Z 顺序)</li>
 *   <li>矩阵乘法,转置,求逆</li>
 *   <li>线性插值(LERP)与球面线性插值(SLERP)</li>
 *   <li>轴-角表示提取</li>
 *   <li>向量变换</li>
 * </ul>
 * <p>
 * 两种操作模式:
 * <ul>
 *   <li>非原地操作:返回新矩阵实例,保持原矩阵不变(如 {@link #multiply(Matrix3)})</li>
 *   <li>原地操作:修改当前矩阵实例,提高性能(如 {@link #mulSelf(Matrix3)})</li>
 * </ul>
 *
 * @author bingbaihanji
 * @see Vector3
 */
public final class Matrix3 {

    /**
     * 向量归一化的误差阈值,用于判断轴向量是否为单位向量.
     * 当向量长度平方与 1.0 的差值大于此阈值时,执行归一化操作.
     */
    private static final double NORMALIZE_THRESHOLD = 1e-6;

    /**
     * 行列式的极小值阈值,用于判断矩阵是否可逆.
     * 当行列式绝对值小于此阈值时,认为矩阵奇异(不可逆).
     */
    private static final double DETERMINANT_THRESHOLD = 1e-12;

    /**
     * SLERP 中复用的临时矩阵,避免每次创建新对象.
     * 仅在静态方法 {@link #slerp(Matrix3, Matrix3, double, Matrix3)} 中使用.
     */
    private static final Matrix3 tempMatrix = new Matrix3();

    /**
     * 矩阵元素:第0行的三个分量.
     * <p>
     * m00: 第0列第0行元素;m01: 第1列第0行元素;m02: 第2列第0行元素.
     */
    public double m00, m01, m02;

    /**
     * 矩阵元素:第1行的三个分量.
     * <p>
     * m10: 第0列第1行元素;m11: 第1列第1行元素;m12: 第2列第1行元素.
     */
    public double m10, m11, m12;

    /**
     * 矩阵元素:第2行的三个分量.
     * <p>
     * m20: 第0列第2行元素;m21: 第1列第2行元素;m22: 第2列第2行元素.
     */
    public double m20, m21, m22;

    /**
     * 默认构造函数,初始化为单位矩阵.
     * <p>
     * 单位矩阵是对角线为 1,其余为 0 的矩阵,与任何矩阵相乘结果不变.
     */
    public Matrix3() {
        identity();
    }

    /**
     * 通过指定的 9 个元素构造 3x3 矩阵.
     *
     * @param m00 第0列第0行元素
     * @param m01 第1列第0行元素
     * @param m02 第2列第0行元素
     * @param m10 第0列第1行元素
     * @param m11 第1列第1行元素
     * @param m12 第2列第1行元素
     * @param m20 第0列第2行元素
     * @param m21 第1列第2行元素
     * @param m22 第2列第2行元素
     */
    public Matrix3(
            double m00, double m01, double m02,
            double m10, double m11, double m12,
            double m20, double m21, double m22
    ) {
        this.m00 = m00;
        this.m01 = m01;
        this.m02 = m02;
        this.m10 = m10;
        this.m11 = m11;
        this.m12 = m12;
        this.m20 = m20;
        this.m21 = m21;
        this.m22 = m22;
    }

    /**
     * 创建单位矩阵(静态工厂方法).
     * <p>
     * 单位矩阵所有对角线元素为 1,其余为 0.
     *
     * @return 新的 3x3 单位矩阵实例
     */
    public static Matrix3 identityMatrix() {
        return new Matrix3(
                1, 0, 0,
                0, 1, 0,
                0, 0, 1);
    }

    /**
     * 根据罗德里格斯旋转公式,生成绕指定轴旋转指定角度的 3x3 旋转矩阵.
     * <p>
     * 该方法使用罗德里格斯旋转公式(Rodrigues' Rotation Formula)计算旋转矩阵:
     * <pre>
     * R = I + sin(theta)*K + (1 - cos(theta))*K^2
     * </pre>
     * 其中:
     * <ul>
     *   <li>I: 3x3 单位矩阵</li>
     *   <li>theta: 旋转角度(弧度)</li>
     *   <li>K: 旋转轴向量 k 的反对称矩阵:
     *     <pre>
     *     K = [ 0   -kz   ky ]
     *         [ kz   0   -kx ]
     *         [ -ky  kx   0  ]
     *     </pre>
     *   </li>
     * </ul>
     * <p>
     * 如果输入的旋转轴向量未归一化,方法内部会自动进行归一化处理.
     *
     * @param axis  旋转轴向量,不能为 {@code null},支持非单位向量(内部自动归一化)
     * @param angle 旋转角度,以弧度为单位;正值表示从轴的正方向看为逆时针旋转
     * @return 绕指定轴旋转指定角度的 3x3 旋转矩阵(新实例)
     * @throws NullPointerException 如果 {@code axis} 参数为 {@code null}
     */
    public static Matrix3 rotation(Vector3 axis, double angle) {
        Objects.requireNonNull(axis, "旋转轴向量axis不能为空");
        double x = axis.x, y = axis.y, z = axis.z;
        double lenSq = x * x + y * y + z * z;

        // 若轴向量未归一化,执行归一化操作
        if (Math.abs(lenSq - 1.0) > NORMALIZE_THRESHOLD) {
            double invLen = 1.0 / Math.sqrt(lenSq);
            x *= invLen;
            y *= invLen;
            z *= invLen;
        }

        double sin = Math.sin(angle);
        double cos = Math.cos(angle);
        double oneMinusCos = 1.0 - cos;

        // 按罗德里格斯公式构造旋转矩阵

        return new Matrix3(
                cos + x * x * oneMinusCos,
                x * y * oneMinusCos - z * sin,
                x * z * oneMinusCos + y * sin,
                y * x * oneMinusCos + z * sin,
                cos + y * y * oneMinusCos,
                y * z * oneMinusCos - x * sin,
                z * x * oneMinusCos - y * sin,
                z * y * oneMinusCos + x * sin,
                cos + z * z * oneMinusCos
        );
    }

    /**
     * 计算绕任意轴旋转的旋转矩阵(原地操作,结果写入 {@code result}).
     * <p>
     * 使用罗德里格斯旋转公式计算,如果旋转轴向量不是单位向量则自动归一化.
     *
     * @param axis   旋转轴向量,不能为 {@code null}
     * @param angle  旋转角度,以弧度为单位
     * @param result 存储计算结果的 3x3 矩阵,不能为 {@code null}
     * @throws NullPointerException 如果 {@code axis} 或 {@code result} 为 {@code null}
     */
    public static void rotation(Vector3 axis, double angle, Matrix3 result) {
        Objects.requireNonNull(axis, "旋转轴向量axis不能为空");
        Objects.requireNonNull(result, "结果矩阵不能为空");

        double x = axis.x, y = axis.y, z = axis.z;
        double lenSq = x * x + y * y + z * z;
        // 如果旋转轴向量不是单位向量,则进行归一化处理
        if (Math.abs(lenSq - 1.0) > NORMALIZE_THRESHOLD) {
            double invLen = 1.0 / Math.sqrt(lenSq);
            x *= invLen;
            y *= invLen;
            z *= invLen;
        }

        double sin = Math.sin(angle);
        double cos = Math.cos(angle);
        double oneMinusCos = 1.0 - cos;
        // 使用罗德里格斯公式(Rodrigues' rotation formula)计算旋转矩阵
        result.m00 = cos + x * x * oneMinusCos;
        result.m01 = x * y * oneMinusCos - z * sin;
        result.m02 = x * z * oneMinusCos + y * sin;

        result.m10 = y * x * oneMinusCos + z * sin;
        result.m11 = cos + y * y * oneMinusCos;
        result.m12 = y * z * oneMinusCos - x * sin;

        result.m20 = z * x * oneMinusCos - y * sin;
        result.m21 = z * y * oneMinusCos + x * sin;
        result.m22 = cos + z * z * oneMinusCos;
    }

    /**
     * 静态矩阵乘法,计算两个 3x3 矩阵的乘积 {@code a * b}.
     * <p>
     * 矩阵乘法不满足交换律,即 {@code a * b != b * a}.
     * 该方法不修改输入矩阵,返回新实例.
     *
     * @param a 左乘矩阵,不能为 {@code null}
     * @param b 右乘矩阵,不能为 {@code null}
     * @return 矩阵乘积 {@code a * b}(新实例)
     * @throws NullPointerException 如果 {@code a} 或 {@code b} 为 {@code null}
     */
    public static Matrix3 multiply(Matrix3 a, Matrix3 b) {
        Objects.requireNonNull(a, "左乘矩阵a不能为空");
        Objects.requireNonNull(b, "右乘矩阵b不能为空");
        return new Matrix3(
                a.m00 * b.m00 + a.m01 * b.m10 + a.m02 * b.m20,
                a.m00 * b.m01 + a.m01 * b.m11 + a.m02 * b.m21,
                a.m00 * b.m02 + a.m01 * b.m12 + a.m02 * b.m22,
                a.m10 * b.m00 + a.m11 * b.m10 + a.m12 * b.m20,
                a.m10 * b.m01 + a.m11 * b.m11 + a.m12 * b.m21,
                a.m10 * b.m02 + a.m11 * b.m12 + a.m12 * b.m22,
                a.m20 * b.m00 + a.m21 * b.m10 + a.m22 * b.m20,
                a.m20 * b.m01 + a.m21 * b.m11 + a.m22 * b.m21,
                a.m20 * b.m02 + a.m21 * b.m12 + a.m22 * b.m22
        );
    }

    /**
     * 创建绕 X 轴旋转的 3x3 旋转矩阵.
     * <p>
     * 矩阵构成:
     * <pre>
     * [ 1    0      0   ]
     * [ 0   cos   -sin  ]
     * [ 0   sin    cos  ]
     * </pre>
     *
     * @param angle 旋转角度(弧度制);正值表示从 X 轴正方向看为逆时针旋转
     * @return 绕 X 轴旋转的 3x3 旋转矩阵(新实例)
     */
    public static Matrix3 rotationX(double angle) {
        double sin = Math.sin(angle);
        double cos = Math.cos(angle);
        return new Matrix3(
                1, 0, 0,
                0, cos, -sin,
                0, sin, cos
        );
    }

    /**
     * 创建绕 Y 轴旋转的 3x3 旋转矩阵.
     * <p>
     * 矩阵构成:
     * <pre>
     * [  cos  0  sin ]
     * [   0   1   0  ]
     * [ -sin  0  cos ]
     * </pre>
     *
     * @param angle 旋转角度(弧度制);正值表示从 Y 轴正方向看为逆时针旋转
     * @return 绕 Y 轴旋转的 3x3 旋转矩阵(新实例)
     */
    public static Matrix3 rotationY(double angle) {
        double sin = Math.sin(angle);
        double cos = Math.cos(angle);
        return new Matrix3(
                cos, 0, sin,
                0, 1, 0,
                -sin, 0, cos);
    }

    /**
     * 创建绕 Z 轴旋转的 3x3 旋转矩阵.
     * <p>
     * 矩阵构成:
     * <pre>
     * [ cos  -sin  0 ]
     * [ sin   cos  0 ]
     * [  0     0   1 ]
     * </pre>
     *
     * @param angle 旋转角度(弧度制);正值表示从 Z 轴正方向看为逆时针旋转
     * @return 绕 Z 轴旋转的 3x3 旋转矩阵(新实例)
     */
    public static Matrix3 rotationZ(double angle) {
        double sin = Math.sin(angle);
        double cos = Math.cos(angle);
        return new Matrix3(
                cos, -sin, 0,
                sin, cos, 0,
                0, 0, 1
        );
    }

    /**
     * 从欧拉角创建 3x3 旋转矩阵,旋转顺序为 Y-X-Z.
     * <p>
     * 组合方式:{@code R = Ry * Rx * Rz},即先绕 Z 轴旋转,再绕 X 轴旋转,最后绕 Y 轴旋转.
     *
     * @param xAngle 绕 X 轴的旋转角度(弧度)
     * @param yAngle 绕 Y 轴的旋转角度(弧度)
     * @param zAngle 绕 Z 轴的旋转角度(弧度)
     * @return 表示组合旋转的 3x3 矩阵(新实例)
     */
    public static Matrix3 fromEulerAngles(double xAngle, double yAngle, double zAngle) {
        // 创建绕各轴的旋转矩阵
        Matrix3 rx = rotationX(xAngle);
        Matrix3 ry = rotationY(yAngle);
        Matrix3 rz = rotationZ(zAngle);

        // 按Y-X-Z顺序组合旋转矩阵
        return multiply(multiply(ry, rx), rz);
    }

    /**
     * 矩阵元素的线性插值(LERP,非球面插值).
     * <p>
     * <b>注意:</b>线性插值不保持正交性,多次插值后矩阵会退化.
     * 仅适用于小幅度的阻尼/平滑操作,此时误差可忽略.
     * 需要保持旋转矩阵正交性时请使用 {@link #slerp(Matrix3, Matrix3, double)}.
     * <p>
     * 计算公式:{@code result = a + (b - a) * t}
     *
     * @param a 插值起始矩阵,不能为 {@code null}
     * @param b 插值结束矩阵,不能为 {@code null}
     * @param t 插值参数,取值范围 [0, 1];{@code t=0} 返回 {@code a},{@code t=1} 返回 {@code b}
     * @return 线性插值结果矩阵(新实例)
     * @throws NullPointerException 如果 {@code a} 或 {@code b} 为 {@code null}
     */
    public static Matrix3 lerp(Matrix3 a, Matrix3 b, double t) {
        Objects.requireNonNull(a, "插值起始矩阵a不能为空");
        Objects.requireNonNull(b, "插值结束矩阵b不能为空");
        if (t <= 0.0) {
            return a;
        }
        if (t >= 1.0) {
            return b;
        }

        return new Matrix3(
                a.m00 + (b.m00 - a.m00) * t,
                a.m01 + (b.m01 - a.m01) * t,
                a.m02 + (b.m02 - a.m02) * t,
                a.m10 + (b.m10 - a.m10) * t,
                a.m11 + (b.m11 - a.m11) * t,
                a.m12 + (b.m12 - a.m12) * t,
                a.m20 + (b.m20 - a.m20) * t,
                a.m21 + (b.m21 - a.m21) * t,
                a.m22 + (b.m22 - a.m22) * t);
    }

    /**
     * 原地矩阵元素线性插值(LERP).
     * <p>
     * 结果直接写入 {@code result} 矩阵,避免分配新对象.
     *
     * @param a      插值起始矩阵,不能为 {@code null}
     * @param b      插值结束矩阵,不能为 {@code null}
     * @param t      插值参数,取值范围 [0, 1]
     * @param result 存储结果的矩阵,不能为 {@code null}
     * @throws NullPointerException 如果任一参数为 {@code null}
     */
    public static void lerp(Matrix3 a, Matrix3 b, double t, Matrix3 result) {
        Objects.requireNonNull(a, "插值起始矩阵a不能为空");
        Objects.requireNonNull(b, "插值结束矩阵b不能为空");
        Objects.requireNonNull(result, "结果矩阵不能为空");

        if (t <= 0.0) {
            result.set(a);
            return;
        }
        if (t >= 1.0) {
            result.set(b);
            return;
        }

        result.m00 = a.m00 + (b.m00 - a.m00) * t;
        result.m01 = a.m01 + (b.m01 - a.m01) * t;
        result.m02 = a.m02 + (b.m02 - a.m02) * t;
        result.m10 = a.m10 + (b.m10 - a.m10) * t;
        result.m11 = a.m11 + (b.m11 - a.m11) * t;
        result.m12 = a.m12 + (b.m12 - a.m12) * t;
        result.m20 = a.m20 + (b.m20 - a.m20) * t;
        result.m21 = a.m21 + (b.m21 - a.m21) * t;
        result.m22 = a.m22 + (b.m22 - a.m22) * t;
    }

    /**
     * 球面线性插值(SLERP)——在 SO(3) 流形上对两个旋转矩阵进行插值.
     * <p>
     * 算法:计算相对旋转 {@code R_rel = A^T * B},提取其轴-角表示,
     * 对角度进行线性插值 {@code t * theta},再由插值后的轴角构造旋转矩阵,
     * 最终结果为 {@code A * R_interpolated}.
     * 这保证了插值结果始终是合法的旋转矩阵(正交且行列式为 1).
     *
     * @param a 起始旋转矩阵,不能为 {@code null}
     * @param b 结束旋转矩阵,不能为 {@code null}
     * @param t 插值参数,取值范围 [0, 1];{@code t=0} 返回 {@code a},{@code t=1} 返回 {@code b}
     * @return SO(3) 球面线性插值结果(新实例)
     * @throws NullPointerException 如果 {@code a} 或 {@code b} 为 {@code null}
     */
    public static Matrix3 slerp(Matrix3 a, Matrix3 b, double t) {
        Objects.requireNonNull(a, "插值起始矩阵a不能为空");
        Objects.requireNonNull(b, "插值结束矩阵b不能为空");

        if (t <= 0.0) {
            return new Matrix3().set(a);
        }
        if (t >= 1.0) {
            return new Matrix3().set(b);
        }

        // 计算相对旋转:R_rel = A^T * B
        Matrix3 aInv = a.transpose(); // 旋转矩阵的逆 = 转置
        Matrix3 rRel = multiply(aInv, b);

        // 从相对旋转中提取轴角
        Vector3 axis = new Vector3();
        double angle = rRel.toAxisAngle(axis);

        // 对角度进行线性插值
        double interpAngle = t * angle;

        // 由插值后的轴角构造旋转矩阵
        Matrix3 rInterp = rotation(axis, interpAngle);

        // 最终结果:A * R_interpolated
        return multiply(a, rInterp);
    }

    /**
     * 原地球面线性插值(SLERP),结果直接写入 {@code result}.
     *
     * @param a      起始旋转矩阵,不能为 {@code null}
     * @param b      结束旋转矩阵,不能为 {@code null}
     * @param t      插值参数,取值范围 [0, 1]
     * @param result 存储结果的矩阵,不能为 {@code null}
     * @throws NullPointerException 如果任一参数为 {@code null}
     */
    public static void slerp(Matrix3 a, Matrix3 b, double t, Matrix3 result) {
        Objects.requireNonNull(a, "插值起始矩阵a不能为空");
        Objects.requireNonNull(b, "插值结束矩阵b不能为空");
        Objects.requireNonNull(result, "结果矩阵不能为空");

        if (t <= 0.0) {
            result.set(a);
            return;
        }
        if (t >= 1.0) {
            result.set(b);
            return;
        }

        Matrix3 aInv = a.transpose();
        Matrix3 rRel = multiply(aInv, b);
        Vector3 axis = new Vector3();
        double angle = rRel.toAxisAngle(axis);
        double interpAngle = t * angle;

        // 原地构造插值旋转矩阵
        rotation(axis, interpAngle, tempMatrix);
        Matrix3 finalResult = multiply(a, tempMatrix);
        result.set(finalResult);
    }

    /**
     * 从旋转矩阵中提取轴-角表示(用于 SLERP 等需要轴角插值的场景).
     * <p>
     * 旋转角度计算:{@code theta = acos((trace(R) - 1) / 2)}
     * 旋转轴由 {@code R - R^T} 的反对称部分提取.
     * <p>
     * 特殊情况处理:
     * <ul>
     *   <li>当角度接近 0 时,旋转轴默认取 Y 轴</li>
     *   <li>当角度接近 180 度时,从对角线元素推导轴分量</li>
     * </ul>
     *
     * @param outAxis 输出的旋转轴向量(单位向量),不能为 {@code null};调用后会被修改为旋转轴
     * @return 旋转角度(弧度),若矩阵接近单位矩阵则返回 0
     * @throws NullPointerException 如果 {@code outAxis} 为 {@code null}
     */
    public double toAxisAngle(Vector3 outAxis) {
        Objects.requireNonNull(outAxis, "输出轴向量不能为空");

        double cos = (m00 + m11 + m22 - 1.0) / 2.0;
        cos = Math.max(-1.0, Math.min(1.0, cos)); // 防止浮点误差越界
        double angle = Math.acos(cos);

        // 角度接近0时,旋转轴可任意取(默认为Y轴)
        if (Math.abs(angle) < 1e-10) {
            outAxis.set(0, 1, 0);
            return 0.0;
        }

        double sin = Math.sin(angle);
        if (Math.abs(sin) < 1e-10) {
            // 角度接近180°,从对角线元素推导轴分量
            double x = Math.sqrt(Math.max(0, (m00 - cos) / (1 - cos)));
            double y = Math.sqrt(Math.max(0, (m11 - cos) / (1 - cos)));
            double z = Math.sqrt(Math.max(0, (m22 - cos) / (1 - cos)));
            // 通过反对称部分的符号确定方向
            if (m21 - m12 < 0) {
                x = -x;
            }
            if (m02 - m20 < 0) {
                y = -y;
            }
            if (m10 - m01 < 0) {
                z = -z;
            }
            double len = Math.sqrt(x * x + y * y + z * z);
            outAxis.set(x / len, y / len, z / len);
        } else {
            double inv2sin = 1.0 / (2.0 * sin);
            outAxis.set(
                    (m21 - m12) * inv2sin,
                    (m02 - m20) * inv2sin,
                    (m10 - m01) * inv2sin
            );
        }
        return angle;
    }

    /**
     * 设置当前矩阵为单位矩阵(原地操作).
     * <p>
     * 单位矩阵是对角线为 1,其余为 0 的矩阵.
     *
     * @return 当前矩阵实例(支持链式调用)
     */
    public Matrix3 identity() {
        this.m00 = 1;
        this.m01 = 0;
        this.m02 = 0;
        this.m10 = 0;
        this.m11 = 1;
        this.m12 = 0;
        this.m20 = 0;
        this.m21 = 0;
        this.m22 = 1;
        return this;
    }

    /**
     * 设置矩阵为单位矩阵(原地操作).
     * <p>
     * 功能与 {@link #identity()} 相同,提供别名以增加代码可读性.
     *
     * @return 当前矩阵实例(支持链式调用)
     */
    public Matrix3 setIdentity() {
        this.m00 = 1;
        this.m01 = 0;
        this.m02 = 0;
        this.m10 = 0;
        this.m11 = 1;
        this.m12 = 0;
        this.m20 = 0;
        this.m21 = 0;
        this.m22 = 1;
        return this;
    }

    /**
     * 复制另一个矩阵的值到当前矩阵(原地操作).
     *
     * @param other 源矩阵,不能为 {@code null}
     * @return 当前矩阵实例(支持链式调用)
     * @throws NullPointerException 如果 {@code other} 为 {@code null}
     */
    public Matrix3 set(Matrix3 other) {
        Objects.requireNonNull(other, "源矩阵不能为空");
        this.m00 = other.m00;
        this.m01 = other.m01;
        this.m02 = other.m02;
        this.m10 = other.m10;
        this.m11 = other.m11;
        this.m12 = other.m12;
        this.m20 = other.m20;
        this.m21 = other.m21;
        this.m22 = other.m22;
        return this;
    }

    /**
     * 矩阵乘法,计算 {@code this * other}(返回新实例).
     *
     * @param other 右乘矩阵,不能为 {@code null}
     * @return 矩阵乘积 {@code this * other}(新实例)
     * @throws NullPointerException 如果 {@code other} 为 {@code null}
     */
    public Matrix3 multiply(Matrix3 other) {
        return multiply(this, other);
    }

    /**
     * 就地矩阵乘法,直接修改当前矩阵为 {@code this * other} 的结果.
     * <p>
     * 与 {@link #multiply(Matrix3)} 不同,此方法不创建新对象,
     * 直接修改当前矩阵内容,适合高频调用场景以减少 GC 压力.
     *
     * @param other 右乘矩阵,不能为 {@code null}
     * @return 当前矩阵实例(支持链式调用)
     * @throws NullPointerException 如果 {@code other} 为 {@code null}
     */
    public Matrix3 mulSelf(Matrix3 other) {
        Objects.requireNonNull(other, "右乘矩阵other不能为空");
        double nm00 = m00 * other.m00 + m01 * other.m10 + m02 * other.m20;
        double nm01 = m00 * other.m01 + m01 * other.m11 + m02 * other.m21;
        double nm02 = m00 * other.m02 + m01 * other.m12 + m02 * other.m22;
        double nm10 = m10 * other.m00 + m11 * other.m10 + m12 * other.m20;
        double nm11 = m10 * other.m01 + m11 * other.m11 + m12 * other.m21;
        double nm12 = m10 * other.m02 + m11 * other.m12 + m12 * other.m22;
        double nm20 = m20 * other.m00 + m21 * other.m10 + m22 * other.m20;
        double nm21 = m20 * other.m01 + m21 * other.m11 + m22 * other.m21;
        double nm22 = m20 * other.m02 + m21 * other.m12 + m22 * other.m22;
        m00 = nm00;
        m01 = nm01;
        m02 = nm02;
        m10 = nm10;
        m11 = nm11;
        m12 = nm12;
        m20 = nm20;
        m21 = nm21;
        m22 = nm22;
        return this;
    }

    /**
     * 计算当前矩阵的转置矩阵(返回新实例).
     * <p>
     * 转置操作将矩阵的行与列互换.对于旋转矩阵,转置等于逆矩阵.
     *
     * @return 转置矩阵(新实例)
     */
    public Matrix3 transpose() {
        return new Matrix3(m00, m10, m20, m01, m11, m21, m02, m12, m22);
    }

    /**
     * 原地转置当前矩阵.
     * <p>
     * 直接修改当前矩阵内容,不创建新对象.
     *
     * @return 当前矩阵实例(支持链式调用)
     */
    public Matrix3 transposeSelf() {
        double t01 = m01, t02 = m02, t12 = m12;
        m01 = m10;
        m02 = m20;
        m10 = t01;
        m12 = m21;
        m20 = t02;
        m21 = t12;
        return this;
    }

    /**
     * 计算当前矩阵的逆矩阵(返回新实例).
     * <p>
     * 使用伴随矩阵法计算逆矩阵:{@code A^(-1) = adj(A) / det(A)}.
     * 对于旋转矩阵,逆矩阵等于转置矩阵,可使用 {@link #transpose()} 更高效地计算.
     *
     * @return 逆矩阵(新实例);如果矩阵不可逆(行列式接近零)则返回 {@code null}
     */
    public Matrix3 inverse() {
        double det = determinant();
        if (Math.abs(det) < DETERMINANT_THRESHOLD) {
            return null;
        }
        double invDet = 1.0 / det;
        double c00 = (m11 * m22 - m12 * m21) * invDet;
        double c01 = -(m01 * m22 - m02 * m21) * invDet;
        double c02 = (m01 * m12 - m02 * m11) * invDet;
        double c10 = -(m10 * m22 - m12 * m20) * invDet;
        double c11 = (m00 * m22 - m02 * m20) * invDet;
        double c12 = -(m00 * m12 - m02 * m10) * invDet;
        double c20 = (m10 * m21 - m11 * m20) * invDet;
        double c21 = -(m00 * m21 - m01 * m20) * invDet;
        double c22 = (m00 * m11 - m01 * m10) * invDet;
        return new Matrix3(c00, c01, c02, c10, c11, c12, c20, c21, c22);
    }

    /**
     * 计算 3x3 矩阵的行列式值.
     * <p>
     * 行列式的几何意义:表示矩阵变换对体积的缩放因子.
     * 对于旋转矩阵,行列式恒为 1.
     * <p>
     * 计算公式(按第一行展开):
     * <pre>
     * det = m00*(m11*m22 - m12*m21) - m01*(m10*m22 - m12*m20) + m02*(m10*m21 - m11*m20)
     * </pre>
     *
     * @return 行列式值;如果接近零,表示矩阵奇异(不可逆)
     */
    public double determinant() {
        return m00 * (m11 * m22 - m12 * m21)
                - m01 * (m10 * m22 - m12 * m20)
                + m02 * (m10 * m21 - m11 * m20);
    }

    /**
     * 将当前矩阵作为线性变换应用到 3D 向量上(返回新向量).
     * <p>
     * 计算公式:
     * <pre>
     * result.x = m00*v.x + m01*v.y + m02*v.z  (矩阵第一行与v的点积)
     * result.y = m10*v.x + m11*v.y + m12*v.z  (矩阵第二行与v的点积)
     * result.z = m20*v.x + m21*v.y + m22*v.z  (矩阵第三行与v的点积)
     * </pre>
     *
     * @param v 待变换的向量,不能为 {@code null}
     * @return 变换后的新向量
     * @throws NullPointerException 如果 {@code v} 为 {@code null}
     */
    public Vector3 applyTo(Vector3 v) {
        Objects.requireNonNull(v, "待变换的向量v不能为空");
        return new Vector3(
                m00 * v.x + m01 * v.y + m02 * v.z,   // 新x坐标 = 矩阵第一行与v的点积
                m10 * v.x + m11 * v.y + m12 * v.z,      // 新y坐标 = 矩阵第二行与v的点积
                m20 * v.x + m21 * v.y + m22 * v.z);     // 新z坐标 = 矩阵第三行与v的点积
    }

    /**
     * 原地应用变换到向量,结果写入 {@code result}.
     * <p>
     * 不创建新向量对象,适合高频调用场景.
     *
     * @param v      待变换的向量,不能为 {@code null}
     * @param result 存储变换结果的向量,不能为 {@code null};可以与 {@code v} 为同一对象
     * @throws NullPointerException 如果 {@code v} 或 {@code result} 为 {@code null}
     */
    public void applyToLocal(Vector3 v, Vector3 result) {
        Objects.requireNonNull(v, "待变换的向量v不能为空");
        Objects.requireNonNull(result, "结果向量不能为空");
        result.x = m00 * v.x + m01 * v.y + m02 * v.z;
        result.y = m10 * v.x + m11 * v.y + m12 * v.z;
        result.z = m20 * v.x + m21 * v.y + m22 * v.z;
    }

    /**
     * 返回矩阵的字符串表示,格式化为 3 行 3 列的可读形式.
     *
     * @return 矩阵的格式化字符串
     */
    @Override
    public String toString() {
        return String.format(
                "Matrix3[\n %.6f, %.6f, %.6f\n %.6f, %.6f, %.6f\n %.6f, %.6f, %.6f\n]",
                m00, m01, m02, m10, m11, m12, m20, m21, m22);
    }
}
