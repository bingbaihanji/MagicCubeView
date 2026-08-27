package com.bingbaihanji.cube.model;

/**
 * 魔方的一次旋转操作.
 * <p>
 * 记录旋转的面({@link #face}),旋转方向({@link #ccw})以及旋转次数({@link #count}).
 * 一次旋转操作可以表示以下标准魔方记号:
 * <ul>
 *   <li>{@code U} — 上面顺时针旋转 90°(从上方向下看)</li>
 *   <li>{@code U'} — 上面逆时针旋转 90°(从上方向下看)</li>
 *   <li>{@code U2} — 上面旋转 180°(顺逆时针等价)</li>
 * </ul>
 * </p>
 * <p>
 * 主要职责:
 * <ul>
 *   <li>封装魔方单次旋转的完整信息(面,方向,次数)</li>
 *   <li>生成旋转的逆操作(用于撤销)</li>
 *   <li>转换为标准 WCA 魔方记号字符串</li>
 * </ul>
 * </p>
 * <p>
 * 使用场景:
 * <ul>
 *   <li>作为 {@link CubeModel#applyMove(Move)} 的参数执行旋转</li>
 *   <li>作为 {@link CubeModel#scramble(int)} 的返回值记录打乱序列</li>
 *   <li>用于动画系统中表示待执行的旋转操作</li>
 * </ul>
 * </p>
 *
 * @see Face
 * @see CubeModel#applyMove(Move)
 */
public class Move {

    /**
     * 旋转的面.
     * <p>标识对魔方的哪个面执行旋转操作,取值为 {@link Face} 枚举的六个面之一.</p>
     */
    public final Face face;

    /**
     * 是否逆时针旋转(从该面外侧向魔方中心看去).
     * <p>
     * 取值说明:
     * <ul>
     *   <li>{@code true} — 逆时针旋转(对应记号中的撇号 {@code '},如 U')</li>
     *   <li>{@code false} — 顺时针旋转(标准记号,如 U)</li>
     * </ul>
     * 注意:当 {@link #count} 为 2 时,此字段的值不影响最终结果(180° 旋转顺逆等价).
     * </p>
     */
    public final boolean ccw;

    /**
     * 旋转次数.
     * <p>
     * 取值范围:
     * <ul>
     *   <li>{@code 1} — 旋转 90°(默认值,最常见)</li>
     *   <li>{@code 2} — 旋转 180°(对应记号中的 2,如 U2)</li>
     * </ul>
     * 每次旋转 90°,因此 count=2 等价于连续执行两次单步旋转.
     * </p>
     */
    public final int count;

    /**
     * 完整构造一次旋转操作.
     *
     * @param face  旋转的面,取值为 {@link Face} 枚举之一
     * @param ccw   是否逆时针旋转,{@code true} 表示逆时针,{@code false} 表示顺时针
     * @param count 旋转次数,1 表示 90°,2 表示 180°
     */
    public Move(Face face, boolean ccw, int count) {
        this.face = face;
        this.ccw = ccw;
        this.count = count;
    }

    /**
     * 构造一次单步旋转(旋转次数默认为 1,即 90°).
     * <p>等价于 {@code new Move(face, ccw, 1)}.</p>
     *
     * @param face 旋转的面,取值为 {@link Face} 枚举之一
     * @param ccw  是否逆时针旋转,{@code true} 表示逆时针,{@code false} 表示顺时针
     */
    public Move(Face face, boolean ccw) {
        this(face, ccw, 1);
    }

    /**
     * 生成此次旋转的逆操作.
     * <p>
     * 逆操作规则:
     * <ul>
     *   <li>180° 旋转(count=2)的逆操作仍是 180°(因为转两圈回到原位)</li>
     *   <li>90° 旋转(count=1)的逆操作是反方向的 90° 旋转</li>
     * </ul>
     * 例如:{@code U} 的逆操作为 {@code U'},{@code U2} 的逆操作仍为 {@code U2}.
     * </p>
     *
     * @return 此旋转的逆操作,一个新的 {@code Move} 实例
     */
    public Move reverse() {
        if (count == 2) {
            return new Move(face, ccw, 2);
        }
        return new Move(face, !ccw, count);
    }

    /**
     * 将此次旋转转换为标准 WCA 魔方记号字符串.
     * <p>
     * 转换规则:
     * <ul>
     *   <li>顺时针 90°:面记号,如 {@code "U"}</li>
     *   <li>逆时针 90°:面记号 + 撇号,如 {@code "U'"}</li>
     *   <li>180°:面记号 + "2",如 {@code "U2"}</li>
     * </ul>
     * </p>
     *
     * @return 标准记号字符串,如 "U","U'","U2" 等
     */
    public String toNotation() {
        String base = face.notation;
        if (count == 2) {
            return base + "2";
        }
        if (ccw) {
            return base + "'";
        }
        return base;
    }

    /**
     * 返回此旋转的字符串表示,等价于 {@link #toNotation()}.
     *
     * @return 标准记号字符串
     */
    @Override
    public String toString() {
        return toNotation();
    }
}
