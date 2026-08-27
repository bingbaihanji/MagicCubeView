package com.bingbaihanji.camera;

/**
 * 预设视角枚举.
 * <p>
 * 定义了魔方可视化中常用的六个标准观察角度(前/后/左/右/上/下),
 * 每个预设包含绕 X 轴和 Y 轴的旋转角度.
 * </p>
 *
 * <h3>视角对应关系</h3>
 * <table border="1">
 *   <tr><th>枚举值</th><th>说明</th><th>X 轴角度</th><th>Y 轴角度</th></tr>
 *   <tr><td>{@link #FRONT}</td><td>正面视角</td><td>0°</td><td>0°</td></tr>
 *   <tr><td>{@link #BACK}</td><td>背面视角</td><td>0°</td><td>180°</td></tr>
 *   <tr><td>{@link #LEFT}</td><td>左侧视角</td><td>0°</td><td>-90°</td></tr>
 *   <tr><td>{@link #RIGHT}</td><td>右侧视角</td><td>0°</td><td>90°</td></tr>
 *   <tr><td>{@link #TOP}</td><td>顶部视角</td><td>-90°</td><td>0°</td></tr>
 *   <tr><td>{@link #BOTTOM}</td><td>底部视角</td><td>90°</td><td>0°</td></tr>
 * </table>
 *
 * <h3>使用场景</h3>
 * <ul>
 *   <li>通过 {@link CameraSystem#setPresetView(ViewPreset)} 快速切换到标准视角</li>
 *   <li>在菜单栏中提供视角切换选项</li>
 * </ul>
 *
 * @author bingbaihanji
 * @see CameraSystem#setPresetView(ViewPreset)
 */
public enum ViewPreset {

    /** 正面视角:无旋转,观察魔方的前面(F 面). */
    FRONT(0, 0),

    /** 背面视角:绕 Y 轴旋转 180°,观察魔方的后面(B 面). */
    BACK(0, 180),

    /** 左侧视角:绕 Y 轴旋转 -90°,观察魔方的左面(L 面). */
    LEFT(0, -90),

    /** 右侧视角:绕 Y 轴旋转 90°,观察魔方的右面(R 面). */
    RIGHT(0, 90),

    /** 顶部视角:绕 X 轴旋转 -90°,观察魔方的顶面(U 面). */
    TOP(-90, 0),

    /** 底部视角:绕 X 轴旋转 90°,观察魔方的底面(D 面). */
    BOTTOM(90, 0);

    /**
     * 绕 X 轴的旋转角度(单位:度).
     * <p>
     * 正值向下看,负值向上看.
     * </p>
     */
    public final double xAngle;

    /**
     * 绕 Y 轴的旋转角度(单位:度).
     * <p>
     * 正值向右旋转,负值向左旋转.
     * </p>
     */
    public final double yAngle;

    /**
     * 构造预设视角.
     *
     * @param xAngle 绕 X 轴的旋转角度(单位:度)
     * @param yAngle 绕 Y 轴的旋转角度(单位:度)
     */
    ViewPreset(double xAngle, double yAngle) {
        this.xAngle = xAngle;
        this.yAngle = yAngle;
    }
}
