package com.bingbaihanji.interaction;

/**
 * 交互配置常量类.
 * <p>
 * 集中管理鼠标,键盘等用户交互相关的所有配置参数.
 * 采用不可实例化的工具类设计,所有常量均为 {@code public static final},
 * 便于全局统一调整交互行为.
 * </p>
 *
 * <h3>参数分类</h3>
 * <ul>
 *   <li><b>速度控制</b> — {@link #MOUSE_SPEED},{@link #TRACK_SPEED},{@link #FOV_SPEED}</li>
 *   <li><b>修饰键倍率</b> — {@link #CONTROL_MULTIPLIER},{@link #SHIFT_MULTIPLIER}</li>
 *   <li><b>旋转参数</b> — {@link #ROTATION_DAMPING},{@link #AUTO_ROTATION_SPEED}</li>
 *   <li><b>FOV 范围</b> — {@link #FOV_MIN},{@link #FOV_MAX}</li>
 * </ul>
 *
 * @author bingbaihanji
 * @see MouseInteraction 鼠标交互处理器,使用本类中的常量控制交互行为
 * @see com.bingbaihanji.camera.CameraSystem 相机系统,使用 FOV 相关常量
 */
public final class InteractionConfig {

    /**
     * 鼠标移动速度系数.
     * <p>
     * 用于缩放鼠标拖拽时的位移量.值越大,鼠标拖拽响应越灵敏.
     * </p>
     * <b>取值范围:</b> (0, +Infinity), 默认值: {@code 0.1}
     */
    public static final double MOUSE_SPEED = 0.1;

    /**
     * 平移(Track)速度系数.
     * <p>
     * 右键拖拽平移时的速度缩放因子,与 {@link #MOUSE_SPEED} 乘积决定最终平移速度.
     * </p>
     * <b>取值范围:</b> (0, +Infinity), 默认值: {@code 0.3}
     */
    public static final double TRACK_SPEED = 0.3;

    /**
     * 控制键(Ctrl)修饰系数.
     * <p>
     * 按住 Ctrl 键时应用的减速倍率.用于精确控制旋转和平移.
     * 实际速度 = 基础速度 * 此系数.
     * </p>
     * <b>取值范围:</b> (0, 1), 默认值: {@code 0.1}(即减速到 10%)
     */
    public static final double CONTROL_MULTIPLIER = 0.1;

    /**
     * Shift 键修饰系数.
     * <p>
     * 按住 Shift 键时应用的加速倍率.用于快速平移或缩放.
     * 实际速度 = 基础速度 * 此系数.
     * </p>
     * <b>取值范围:</b> (1, +Infinity), 默认值: {@code 10.0}(即加速 10 倍)
     */
    public static final double SHIFT_MULTIPLIER = 10.0;

    /**
     * 旋转阻尼系数.
     * <p>
     * 用于平滑旋转动画,值越接近 1.0 阻尼越小(惯性越大).
     * 仅在带惯性旋转的策略中使用.
     * </p>
     * <b>取值范围:</b> [0, 1), 默认值: {@code 0.95}
     */
    public static final double ROTATION_DAMPING = 0.95;

    /**
     * 自动旋转速度.
     * <p>
     * 自动旋转模式下每秒旋转的角度(单位:度/秒).
     * </p>
     * <b>取值范围:</b> (0, +Infinity), 默认值: {@code 7.5}
     */
    public static final double AUTO_ROTATION_SPEED = 7.5;

    /**
     * FOV(视场角)调节速度系数.
     * <p>
     * Ctrl+滚轮调节 FOV 时,滚轮 delta 值的缩放因子.
     * 实际 FOV 变化量 = 滚轮 delta * 此系数.
     * </p>
     * <b>取值范围:</b> (0, +Infinity), 默认值: {@code 0.15}
     */
    public static final double FOV_SPEED = 0.15;

    /**
     * FOV 最小值(单位:度).
     * <p>
     * 限制用户通过 Ctrl+滚轮缩小 FOV 的下限,防止过度缩放.
     * </p>
     * <b>取值范围:</b> 大于 0 的值, 默认值: {@code 1.0}
     */
    public static final double FOV_MIN = 1.0;

    /**
     * FOV 最大值(单位:度).
     * <p>
     * 限制用户通过 Ctrl+滚轮放大 FOV 的上限,防止过度广角.
     * </p>
     * <b>取值范围:</b> 小于 180 的值, 默认值: {@code 120.0}
     */
    public static final double FOV_MAX = 120.0;

    /**
     * 私有构造函数,防止实例化工具类.
     *
     * @throws AssertionError 始终抛出,表示此类不应被实例化
     */
    private InteractionConfig() {
        throw new AssertionError("工具类不应该被实例化");
    }
}
