package com.bingbaihanji.rotation;

import javafx.scene.transform.Affine;

/**
 * 旋转策略接口,定义 3D 旋转的核心操作.
 * <p>
 * 通过策略模式实现旋转算法的可插拔替换,支持多种旋转算法实现(四元数,旋转矩阵等).
 * <p>
 * 策略模式的优势:
 * <ul>
 *   <li>可以在运行时切换旋转算法</li>
 *   <li>新增旋转算法只需实现此接口,无需修改客户端代码</li>
 *   <li>每个策略实例独立持有状态,线程安全</li>
 * </ul>
 * <p>
 * 已有实现:
 * <ul>
 *   <li>{@link QuaternionRotation} — 基于四元数的旋转实现,避免万向节锁</li>
 * </ul>
 * <p>
 * 使用场景:3D 魔方的鼠标交互旋转,自动旋转演示,初始视角设置等.
 *
 * @author bingbaihanji
 * @see QuaternionRotation
 */
public interface RotationStrategy {

    /**
     * 根据鼠标拖拽应用增量旋转(ArcBall 旋转).
     * <p>
     * 将屏幕上的鼠标移动转换为 3D 旋转,并累积到当前旋转状态上.
     * 实现类应处理阻尼效果以提供平滑的旋转体验.
     *
     * @param width  视口宽度(像素)
     * @param height 视口高度(像素)
     * @param prevX  上一次鼠标 X 坐标(像素)
     * @param prevY  上一次鼠标 Y 坐标(像素)
     * @param currX  当前鼠标 X 坐标(像素)
     * @param currY  当前鼠标 Y 坐标(像素)
     * @param factor 速度因子,用于控制旋转速度(支持 Ctrl/Shift 修饰键调整);
     *               值越大旋转越快
     */
    void applyDragRotation(int width, int height,
                           double prevX, double prevY,
                           double currX, double currY,
                           double factor);

    /**
     * 应用自动旋转(绕固定轴旋转).
     * <p>
     * 通常绕 Y 轴(屏幕竖直方向)旋转,用于演示效果.
     *
     * @param angleRad 旋转角度(弧度);正值为逆时针方向
     */
    void applyAutoRotation(double angleRad);

    /**
     * 重置到初始旋转状态.
     * <p>
     * 根据指定的初始 X/Y 轴角度设置魔方的初始朝向.
     * 通常在魔方重置或应用启动时调用.
     *
     * @param initXAngle 初始 X 轴旋转角度(度)
     * @param initYAngle 初始 Y 轴旋转角度(度)
     */
    void reset(double initXAngle, double initYAngle);

    /**
     * 获取当前旋转的 Affine 变换.
     * <p>
     * 返回的 Affine 对象包含当前的旋转状态,
     * 可直接应用到 JavaFX 场景图的变换链中.
     *
     * @return 旋转变换的 Affine 对象,不会返回 {@code null}
     */
    Affine getRotationAffine();

    /**
     * 获取策略名称.
     * <p>
     * 用于 UI 显示和日志记录,如 "四元数","旋转矩阵".
     *
     * @return 策略名称字符串,不会返回 {@code null}
     */
    String getStrategyName();

    /**
     * 应用随机旋转(UI 层演示功能).
     * <p>
     * 生成随机旋转轴和角度进行演示,通常通过快捷键触发.
     * 具体的随机角度范围由实现类决定.
     */
    void applyRandomRotation();

    /**
     * 从当前 Affine 变换中同步内部旋转状态.
     * <p>
     * 用于鼠标按下时保存当前旋转状态,确保后续增量旋转在正确的基准上进行.
     * 实现类应从 Affine 中提取旋转信息并更新内部状态缓存.
     */
    void updateFromAffine();
}
