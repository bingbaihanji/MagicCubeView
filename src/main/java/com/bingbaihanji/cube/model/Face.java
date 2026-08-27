package com.bingbaihanji.cube.model;

import javafx.scene.paint.Color;

/**
 * 魔方六个面的枚举类型.
 * <p>
 * 每个枚举值代表魔方的一个外表面,由旋转轴({@code axis})和轴方向值({@code value})唯一确定:
 * <ul>
 *   <li>{@code axis=0} 对应 X 轴,包含右面(R)和左面(L)</li>
 *   <li>{@code axis=1} 对应 Y 轴,包含上面(U)和下面(D)</li>
 *   <li>{@code axis=2} 对应 Z 轴,包含前面(F)和后面(B)</li>
 * </ul>
 * {@code value=+1} 表示正轴面,{@code value=-1} 表示负轴面.
 * </p>
 * <p>
 * 采用国际标准配色方案:上白(U),下黄(D),前绿(F),后蓝(B),右红(R),左橙(L).
 * </p>
 * <p>
 * 主要职责:
 * <ul>
 *   <li>定义魔方六个面的颜色,旋转轴和方向</li>
 *   <li>提供面法向量的计算(模型坐标系和 JavaFX 坐标系)</li>
 *   <li>提供切向轴和局部面键名等几何辅助方法</li>
 * </ul>
 * </p>
 *
 * @see Cubie
 * @see Move
 * @see CubeModel
 */
public enum Face {

    /**
     * 上面(U)—— 白色,Y 轴正方向.
     * <p>旋转轴为 Y 轴(axis=1),方向值为 +1,颜色为 #F5F5F5.</p>
     */
    U(1, 1, "#F5F5F5", "U"),

    /**
     * 下面(D)—— 黄色,Y 轴负方向.
     * <p>旋转轴为 Y 轴(axis=1),方向值为 -1,颜色为 #F7D000.</p>
     */
    D(1, -1, "#F7D000", "D"),

    /**
     * 前面(F)—— 绿色,Z 轴正方向.
     * <p>旋转轴为 Z 轴(axis=2),方向值为 +1,颜色为 #1FAA4A.</p>
     */
    F(2, 1, "#1FAA4A", "F"),

    /**
     * 后面(B)—— 蓝色,Z 轴负方向.
     * <p>旋转轴为 Z 轴(axis=2),方向值为 -1,颜色为 #1E6FD6.</p>
     */
    B(2, -1, "#1E6FD6", "B"),

    /**
     * 右面(R)—— 红色,X 轴正方向.
     * <p>旋转轴为 X 轴(axis=0),方向值为 +1,颜色为 #D92121.</p>
     */
    R(0, 1, "#D92121", "R"),

    /**
     * 左面(L)—— 橙色,X 轴负方向.
     * <p>旋转轴为 X 轴(axis=0),方向值为 -1,颜色为 #FF7A1A.</p>
     */
    L(0, -1, "#FF7A1A", "L");

    /**
     * 内部面(无贴纸)的深灰色.
     * <p>用于渲染魔方内部不可见的面,颜色为 #2A2A2A.</p>
     */
    public static final Color CORE_COLOR = Color.web("#2A2A2A");

    /**
     * 该面所属的旋转轴索引.
     * <p>
     * 取值范围:
     * <ul>
     *   <li>{@code 0} — X 轴(对应 R/L 面)</li>
     *   <li>{@code 1} — Y 轴(对应 U/D 面)</li>
     *   <li>{@code 2} — Z 轴(对应 F/B 面)</li>
     * </ul>
     * </p>
     */
    public final int axis;

    /**
     * 轴方向值,标识该面在旋转轴的哪一侧.
     * <p>
     * 取值范围:
     * <ul>
     *   <li>{@code +1} — 正轴面(R,U,F)</li>
     *   <li>{@code -1} — 负轴面(L,D,B)</li>
     * </ul>
     * 同时也用于判断 cubie 是否位于该面所在的层(cubie 的对应轴坐标等于此值).
     * </p>
     */
    public final int value;

    /**
     * 颜色的十六进制字符串表示.
     * <p>格式为 "#RRGGBB",例如 R 面为 "#D92121".用于 JavaFX 的 {@link Color#web(String)} 解析.</p>
     */
    public final String colorHex;

    /**
     * 面的标准 WCA 记号.
     * <p>取值为单个大写字母:"U"(上),"D"(下),"F"(前),"B"(后),"R"(右),"L"(左).用于生成标准魔方记号字符串.</p>
     */
    public final String notation;

    /**
     * 面的 JavaFX 颜色对象.
     * <p>由 {@link #colorHex} 通过 {@link Color#web(String)} 转换而来,可直接用于 JavaFX 场景图的着色.</p>
     */
    public final Color color;

    /**
     * 构造一个面枚举值.
     *
     * @param axis     旋转轴索引,0 表示 X 轴,1 表示 Y 轴,2 表示 Z 轴
     * @param value    轴方向值,+1 为正轴面,-1 为负轴面
     * @param colorHex 十六进制颜色字符串,格式为 "#RRGGBB"
     * @param notation 面的标准 WCA 记号(单个大写字母)
     */
    Face(int axis, int value, String colorHex, String notation) {
        this.axis = axis;
        this.value = value;
        this.colorHex = colorHex;
        this.notation = notation;
        this.color = Color.web(colorHex);
    }

    /**
     * 获取该面在模型坐标系中的法向量(单位向量).
     * <p>
     * 法向量是一个长度为3的数组,只有对应轴的分量非零:
     * <ul>
     *   <li>U 面返回 {@code [0, 1, 0]}</li>
     *   <li>D 面返回 {@code [0, -1, 0]}</li>
     *   <li>R 面返回 {@code [1, 0, 0]}</li>
     *   <li>其他面依此类推</li>
     * </ul>
     * </p>
     *
     * @return 长度为3的法向量数组 {@code [x, y, z]},单位长度
     */
    public double[] modelNormal() {
        double[] n = new double[3];
        n[axis] = value;
        return n;
    }

    /**
     * 获取该面在 JavaFX 坐标系中的法向量.
     * <p>
     * JavaFX 坐标系与模型坐标系的差异:
     * <ul>
     *   <li>JavaFX 的 Y 轴向下(模型坐标系 Y 轴向上)</li>
     *   <li>JavaFX 的 Z 轴朝向观察者(模型坐标系 Z 轴远离观察者)</li>
     * </ul>
     * 因此需要对 Y 和 Z 分量取反.
     * </p>
     *
     * @return 长度为3的法向量数组 {@code [x, y, z]},已转换到 JavaFX 坐标系
     */
    public double[] javafxNormal() {
        double[] n = modelNormal();
        n[1] = -n[1];
        n[2] = -n[2];
        return n;
    }

    /**
     * 获取该面对应的旋转轴索引.
     * <p>
     * 等价于直接访问 {@link #axis} 字段.提供此方法是为了语义清晰.
     * </p>
     *
     * @return 旋转轴索引:0 表示 X 轴,1 表示 Y 轴,2 表示 Z 轴
     */
    public int rotationAxis() {
        return axis;
    }

    /**
     * 获取该面上的两个切向轴索引.
     * <p>
     * 切向轴是与该面法向轴正交的两个轴,用于定位面上的行列位置.
     * 返回数组的第一个元素对应行轴,第二个元素对应列轴.
     * </p>
     * <p>
     * 各面的切向轴:
     * <ul>
     *   <li>X 轴面(R/L):返回 {@code [1, 2]},即 [Y, Z]</li>
     *   <li>Y 轴面(U/D):返回 {@code [0, 2]},即 [X, Z]</li>
     *   <li>Z 轴面(F/B):返回 {@code [0, 1]},即 [X, Y]</li>
     * </ul>
     * </p>
     *
     * @return 长度为2的切向轴索引数组 {@code [行轴, 列轴]}
     * @throws IllegalStateException 当 {@link #axis} 值不在 {0, 1, 2} 范围内时抛出
     */
    public int[] tangentAxes() {
        return switch (axis) {
            case 0 -> new int[]{1, 2};
            case 1 -> new int[]{0, 2};
            case 2 -> new int[]{0, 1};
            default -> throw new IllegalStateException();
        };
    }

    /**
     * 获取该面在 cubie 贴纸映射中的局部面键名.
     * <p>
     * 局部面键名标识 cubie 的哪个局部面朝向该方向:
     * <ul>
     *   <li>正轴面返回 "x+"/"y+"/"z+"</li>
     *   <li>负轴面返回 "x-"/"y-"/"z-"</li>
     * </ul>
     * 该键名用于在 {@link Cubie#paint} 中查找对应的贴纸颜色.
     * </p>
     *
     * @return 局部面键名字符串,如 "x+","y-" 等
     * @throws IllegalStateException 当 {@link #axis} 值不在 {0, 1, 2} 范围内时抛出
     */
    public String localFaceKey() {
        return switch (axis) {
            case 0 -> value > 0 ? "x+" : "x-";
            case 1 -> value > 0 ? "y+" : "y-";
            case 2 -> value > 0 ? "z+" : "z-";
            default -> throw new IllegalStateException();
        };
    }
}
