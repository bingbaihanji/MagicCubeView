package com.bingbaihanji.matrix;

import java.util.Objects;

/**
 * 三维向量类,用于表示和操作三维空间中的向量.
 * <p>
 * 该类提供了向量运算的基本操作,包括:
 * <ul>
 *   <li>向量加法,减法</li>
 *   <li>向量缩放(数乘)</li>
 *   <li>向量点积(数量积)</li>
 *   <li>向量叉积(向量积)</li>
 *   <li>向量归一化(单位化)</li>
 *   <li>向量长度计算</li>
 * </ul>
 * <p>
 * 该类支持两种操作模式:
 * <ul>
 *   <li>非原地操作:返回新的向量实例,保持原向量不变(如 {@link #add(Vector3)})</li>
 *   <li>原地操作:修改当前向量实例,提高性能(如 {@link #addLocal(Vector3)})</li>
 * </ul>
 * <p>
 * 使用场景:3D 图形变换,物理计算,ArcBall 旋转等需要向量运算的场景.
 *
 * @author bingbaihanji
 * @version 1.0
 * @see Matrix3
 */
public final class Vector3 {

    /**
     * 零向量常量(所有分量为 0).
     * <p>
     * 该常量为共享实例,不应被修改.
     */
    public static final Vector3 ZERO = new Vector3(0.0, 0.0, 0.0);

    /**
     * X 轴单位向量常量 {@code (1, 0, 0)}.
     * <p>
     * 该常量为共享实例,不应被修改.
     */
    public static final Vector3 UNIT_X = new Vector3(1.0, 0.0, 0.0);

    /**
     * Y 轴单位向量常量 {@code (0, 1, 0)}.
     * <p>
     * 该常量为共享实例,不应被修改.
     */
    public static final Vector3 UNIT_Y = new Vector3(0.0, 1.0, 0.0);

    /**
     * Z 轴单位向量常量 {@code (0, 0, 1)}.
     * <p>
     * 该常量为共享实例,不应被修改.
     */
    public static final Vector3 UNIT_Z = new Vector3(0.0, 0.0, 1.0);

    /**
     * 归一化的最小长度阈值,避免除以零或生成 NaN 值.
     * <p>
     * 当向量长度小于此值时,归一化操作将返回零向量.
     */
    private static final double MIN_NORMALIZE_LENGTH = 1e-12;

    /**
     * 向量的 X 分量.
     */
    public double x;

    /**
     * 向量的 Y 分量.
     */
    public double y;

    /**
     * 向量的 Z 分量.
     */
    public double z;

    /**
     * 通过指定的 X,Y,Z 分量构造三维向量.
     *
     * @param x X 分量
     * @param y Y 分量
     * @param z Z 分量
     */
    public Vector3(double x, double y, double z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    /**
     * 默认构造函数,创建零向量 {@code (0, 0, 0)}.
     */
    public Vector3() {
        this(0, 0, 0);
    }

    /**
     * 拷贝构造函数,从已有的 Vector3 实例创建副本.
     *
     * @param other 要拷贝的向量,不能为 {@code null}
     * @throws NullPointerException 如果 {@code other} 为 {@code null}
     */
    public Vector3(Vector3 other) {
        Objects.requireNonNull(other, "源向量不能为空");
        this.x = other.x;
        this.y = other.y;
        this.z = other.z;
    }

    /**
     * 工厂方法,创建 3D 向量实例.
     * <p>
     * 优化:如果三个分量全为 0,返回共享的 {@link #ZERO} 常量.
     *
     * @param x X 分量
     * @param y Y 分量
     * @param z Z 分量
     * @return 向量实例;如果全为零则返回共享的 {@link #ZERO} 常量
     */
    public static Vector3 of(double x, double y, double z) {
        if (x == 0.0 && y == 0.0 && z == 0.0) {
            return ZERO;
        }
        return new Vector3(x, y, z);
    }

    /**
     * 向量加法:当前向量与另一个向量相加,返回新向量.
     * <p>
     * 计算公式:{@code result = (x+other.x, y+other.y, z+other.z)}
     *
     * @param other 待相加的向量,不能为 {@code null}
     * @return 相加结果的新向量
     * @throws NullPointerException 如果 {@code other} 为 {@code null}
     */
    public Vector3 add(Vector3 other) {
        Objects.requireNonNull(other, "待相加的向量other不能为空");
        return new Vector3(x + other.x, y + other.y, z + other.z);
    }

    /**
     * 原地加法,将当前向量与另一个向量相加,结果存储在当前向量中.
     * <p>
     * 不创建新对象,适合高频调用场景.
     *
     * @param other 待相加的向量,不能为 {@code null}
     * @return 当前向量实例(支持链式调用)
     * @throws NullPointerException 如果 {@code other} 为 {@code null}
     */
    public Vector3 addLocal(Vector3 other) {
        Objects.requireNonNull(other, "待相加的向量other不能为空");
        this.x += other.x;
        this.y += other.y;
        this.z += other.z;
        return this;
    }

    /**
     * 向量减法:当前向量与另一个向量相减,返回新向量.
     * <p>
     * 计算公式:{@code result = (x-other.x, y-other.y, z-other.z)}
     *
     * @param other 待相减的向量,不能为 {@code null}
     * @return 相减结果的新向量
     * @throws NullPointerException 如果 {@code other} 为 {@code null}
     */
    public Vector3 sub(Vector3 other) {
        Objects.requireNonNull(other, "待相减的向量other不能为空");
        return new Vector3(x - other.x, y - other.y, z - other.z);
    }

    /**
     * 原地减法,将当前向量与另一个向量相减,结果存储在当前向量中.
     *
     * @param other 待相减的向量,不能为 {@code null}
     * @return 当前向量实例(支持链式调用)
     * @throws NullPointerException 如果 {@code other} 为 {@code null}
     */
    public Vector3 subLocal(Vector3 other) {
        Objects.requireNonNull(other, "待相减的向量other不能为空");
        this.x -= other.x;
        this.y -= other.y;
        this.z -= other.z;
        return this;
    }

    /**
     * 向量缩放:当前向量的所有分量乘以标量,返回新向量.
     * <p>
     * 计算公式:{@code result = (x*s, y*s, z*s)}
     *
     * @param s 缩放因子
     * @return 缩放后的新向量
     */
    public Vector3 scale(double s) {
        return new Vector3(x * s, y * s, z * s);
    }

    /**
     * 原地缩放,将当前向量的所有分量乘以标量.
     *
     * @param s 缩放因子
     * @return 当前向量实例(支持链式调用)
     */
    public Vector3 scaleLocal(double s) {
        this.x *= s;
        this.y *= s;
        this.z *= s;
        return this;
    }

    /**
     * 向量点积(数量积):计算当前向量与另一个向量的点积.
     * <p>
     * 计算公式:{@code result = x*other.x + y*other.y + z*other.z}
     * 几何意义:等于两向量长度之积乘以夹角的余弦值.
     *
     * @param other 另一个向量,不能为 {@code null}
     * @return 点积结果(标量)
     * @throws NullPointerException 如果 {@code other} 为 {@code null}
     */
    public double dot(Vector3 other) {
        Objects.requireNonNull(other, "点积计算的向量other不能为空");
        return x * other.x + y * other.y + z * other.z;
    }

    /**
     * 向量叉积(向量积):计算当前向量与另一个向量的叉积,返回新向量.
     * <p>
     * 计算公式:
     * <pre>
     * result.x = y*other.z - z*other.y
     * result.y = z*other.x - x*other.z
     * result.z = x*other.y - y*other.x
     * </pre>
     * 几何意义:结果向量垂直于两个输入向量构成的平面,方向遵循右手定则.
     *
     * @param other 另一个向量,不能为 {@code null}
     * @return 叉积结果的新向量
     * @throws NullPointerException 如果 {@code other} 为 {@code null}
     */
    public Vector3 cross(Vector3 other) {
        Objects.requireNonNull(other, "叉积计算的向量other不能为空");
        return new Vector3(
                y * other.z - z * other.y,
                z * other.x - x * other.z,
                x * other.y - y * other.x
        );
    }

    /**
     * 原地叉积计算,结果存储在当前向量中.
     * <p>
     * 通过临时变量保存中间结果,确保在 {@code this == other} 时也能正确计算.
     *
     * @param other 另一个向量,不能为 {@code null}
     * @return 当前向量实例(支持链式调用)
     * @throws NullPointerException 如果 {@code other} 为 {@code null}
     */
    public Vector3 crossLocal(Vector3 other) {
        Objects.requireNonNull(other, "叉积计算的向量other不能为空");
        double newX = y * other.z - z * other.y;
        double newY = z * other.x - x * other.z;
        double newZ = x * other.y - y * other.x;
        this.x = newX;
        this.y = newY;
        this.z = newZ;
        return this;
    }

    /**
     * 叉积计算,结果写入指定的目标向量.
     * <p>
     * 不创建新对象,适合高频调用场景.
     *
     * @param other  另一个向量,不能为 {@code null}
     * @param result 存储结果的目标向量,不能为 {@code null}
     * @throws NullPointerException 如果 {@code other} 或 {@code result} 为 {@code null}
     */
    public void cross(Vector3 other, Vector3 result) {
        Objects.requireNonNull(other, "叉积计算的向量other不能为空");
        Objects.requireNonNull(result, "结果向量不能为空");
        result.x = this.y * other.z - this.z * other.y;
        result.y = this.z * other.x - this.x * other.z;
        result.z = this.x * other.y - this.y * other.x;
    }

    /**
     * 计算向量的长度平方(模的平方).
     * <p>
     * 计算公式:{@code x*x + y*y + z*z}
     * <p>
     * 与 {@link #length()} 相比,此方法不涉及开方运算,性能更高,
     * 适用于只需要比较大小而不需要精确长度的场景.
     *
     * @return 向量长度的平方值,始终非负
     */
    public double lengthSquared() {
        return x * x + y * y + z * z;
    }

    /**
     * 计算向量的长度(模).
     * <p>
     * 计算公式:{@code sqrt(x*x + y*y + z*z)}
     *
     * @return 向量长度,始终非负
     */
    public double length() {
        return Math.sqrt(lengthSquared());
    }

    /**
     * 向量归一化(单位化):将向量转换为长度为 1 的单位向量,返回新向量.
     * <p>
     * 如果向量长度过小(小于 {@link #MIN_NORMALIZE_LENGTH}),返回 {@link #ZERO}.
     *
     * @return 归一化后的新向量;零向量或近零向量返回 {@link #ZERO}
     */
    public Vector3 normalize() {
        double len = length();
        if (len < MIN_NORMALIZE_LENGTH) {
            return ZERO;
        }
        return scale(1.0 / len);
    }

    /**
     * 原地归一化,将当前向量转换为单位向量.
     * <p>
     * 如果向量长度过小,所有分量设置为 0.
     *
     * @return 当前向量实例(支持链式调用)
     */
    public Vector3 normalizeLocal() {
        double len = length();
        if (len < MIN_NORMALIZE_LENGTH) {
            this.x = this.y = this.z = 0;
        } else {
            double invLen = 1.0 / len;
            this.x *= invLen;
            this.y *= invLen;
            this.z *= invLen;
        }
        return this;
    }

    /**
     * 设置向量的分量值.
     *
     * @param x X 分量
     * @param y Y 分量
     * @param z Z 分量
     * @return 当前向量实例(支持链式调用)
     */
    public Vector3 set(double x, double y, double z) {
        this.x = x;
        this.y = y;
        this.z = z;
        return this;
    }

    /**
     * 从另一个向量复制分量值到当前向量.
     *
     * @param other 源向量,不能为 {@code null}
     * @return 当前向量实例(支持链式调用)
     * @throws NullPointerException 如果 {@code other} 为 {@code null}
     */
    public Vector3 set(Vector3 other) {
        Objects.requireNonNull(other, "源向量不能为空");
        this.x = other.x;
        this.y = other.y;
        this.z = other.z;
        return this;
    }

    /**
     * 判断向量是否为零向量(所有分量的绝对值均小于阈值).
     *
     * @return {@code true} 表示是零向量,{@code false} 表示非零向量
     */
    public boolean isZero() {
        return Math.abs(x) < MIN_NORMALIZE_LENGTH &&
                Math.abs(y) < MIN_NORMALIZE_LENGTH &&
                Math.abs(z) < MIN_NORMALIZE_LENGTH;
    }

    /**
     * 返回向量的字符串表示,格式为 {@code Vector3[x, y, z]}.
     *
     * @return 格式化的向量字符串
     */
    @Override
    public String toString() {
        return String.format("Vector3[%.6f, %.6f, %.6f]", x, y, z);
    }

    /**
     * 判断两个向量是否相等(基于 double 的位级比较).
     *
     * @param o 待比较的对象
     * @return {@code true} 表示相等,{@code false} 表示不相等
     */
    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        Vector3 vector3 = (Vector3) o;
        return Double.doubleToLongBits(x) == Double.doubleToLongBits(vector3.x) &&
                Double.doubleToLongBits(y) == Double.doubleToLongBits(vector3.y) &&
                Double.doubleToLongBits(z) == Double.doubleToLongBits(vector3.z);
    }

    /**
     * 返回向量的哈希码.
     *
     * @return 哈希码值
     */
    @Override
    public int hashCode() {
        return Objects.hash(x, y, z);
    }
}
