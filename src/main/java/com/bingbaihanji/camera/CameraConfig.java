package com.bingbaihanji.camera;

/**
 * 相机系统配置常量类.
 * <p>
 * 集中管理相机相关的所有配置参数,采用不可实例化的工具类设计.
 * 所有常量均为 {@code public static final},便于全局统一调整相机行为.
 * </p>
 *
 * <h3>参数分类</h3>
 * <ul>
 *   <li><b>裁剪面</b> — {@link #NEAR_CLIP},{@link #FAR_CLIP} 控制可见深度范围</li>
 *   <li><b>初始位置</b> — {@link #INITIAL_DISTANCE},{@link #INITIAL_X_ANGLE},{@link #INITIAL_Y_ANGLE}</li>
 *   <li><b>平移限制</b> — {@link #MODEL_NEAR_CLIP} 防止相机穿过模型</li>
 * </ul>
 *
 * <h3>深度缓冲精度</h3>
 * <p>
 * 24 位深度缓冲下,near/far = 1/500 约有 15 位有效精度,
 * 远平面处步长约 0.015 单位,足以消除绝大多数模型的 Z-fighting 闪烁.
 * </p>
 *
 * @author bingbaihanji
 * @see CameraSystem 相机系统,使用本类中的常量初始化相机参数
 */
public final class CameraConfig {

    /**
     * 相机近裁剪面距离(单位:世界坐标单位).
     * <p>
     * 小于此距离的物体将被裁剪不显示.
     * 设置过小可能导致深度精度不足,设置过大会裁剪近处物体.
     * </p>
     * <b>取值范围:</b> 大于 0 的值, 默认值: {@code 1.0}
     */
    public static final double NEAR_CLIP = 1.0;

    /**
     * 相机远裁剪面距离(单位:世界坐标单位).
     * <p>
     * 大于此距离的物体将被裁剪不显示.
     * 24 位深度缓冲:near/far=1/500 约有 15 位有效精度,
     * 远平面处步长约 0.015 单位,足以消除绝大多数模型的 Z-fighting 闪烁.
     * </p>
     * <b>取值范围:</b> 大于 {@link #NEAR_CLIP} 的值, 默认值: {@code 500.0}
     */
    public static final double FAR_CLIP = 500.0;

    /**
     * 相机初始距离(Z 轴位置).
     * <p>
     * 相机在 Z 轴上的初始位置,负值表示相机位于世界原点前方(面向模型).
     * 此值的绝对值越大,相机离模型越远.
     * </p>
     * <b>默认值:</b> {@code -80.0}
     */
    public static final double INITIAL_DISTANCE = -80.0;

    /**
     * 相机初始 X 轴旋转角度(单位:度).
     * <p>
     * 应用旋转策略时的初始 X 轴旋转角度.
     * 正值表示向下看,负值表示向上看.
     * </p>
     * <b>取值范围:</b> [-180, 180], 默认值: {@code 0.0}(无旋转)
     */
    public static final double INITIAL_X_ANGLE = 0.0;

    /**
     * 相机初始 Y 轴旋转角度(单位:度).
     * <p>
     * 应用旋转策略时的初始 Y 轴旋转角度.
     * 正值表示向右旋转,负值表示向左旋转.
     * </p>
     * <b>取值范围:</b> [-180, 180], 默认值: {@code 0.0}(无旋转)
     */
    public static final double INITIAL_Y_ANGLE = 0.0;

    /**
     * 模型离相机最近的 Z 轴距离(用于限制平移范围).
     * <p>
     * 滚轮缩放时,相机的 Z 轴位置不会超过此值(取 min),
     * 防止相机穿过模型进入内部.
     * </p>
     * <b>默认值:</b> {@code -8.0}
     */
    public static final double MODEL_NEAR_CLIP = -8.0;

    /**
     * 私有构造函数,防止实例化工具类.
     *
     * @throws AssertionError 始终抛出,表示此类不应被实例化
     */
    private CameraConfig() {
        throw new AssertionError("工具类不应该被实例化");
    }
}
