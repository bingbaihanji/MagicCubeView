package com.bingbaihanji.rotation;

import com.bingbaihanji.interaction.InteractionConfig;
import com.bingbaihanji.quaternion.Quaternion;
import com.bingbaihanji.quaternion.QuaternionArcBallUtils;
import javafx.scene.transform.Affine;
import lombok.extern.slf4j.Slf4j;

/**
 * 基于四元数的旋转策略实现,实现了 {@link RotationStrategy} 接口.
 * <p>
 * 使用四元数表示和计算旋转,具有以下优势:
 * <ul>
 *   <li>避免万向节锁问题(Gimbal Lock)</li>
 *   <li>平滑的旋转插值(NLERP 归一化线性插值)</li>
 *   <li>更好的数值稳定性</li>
 *   <li>高效的旋转累积</li>
 *   <li>统一使用 double 精度计算</li>
 * </ul>
 * <p>
 * 实现细节:
 * <ul>
 *   <li>使用 {@link QuaternionArcBallUtils} 进行 ArcBall 旋转计算</li>
 *   <li>使用 {@link Quaternion#interpolate} 实现阻尼效果</li>
 *   <li>通过引用交换避免频繁的对象分配</li>
 *   <li>缓存旋转 Affine 变换对象,供 JavaFX 场景图使用</li>
 * </ul>
 *
 * @author bingbaihanji
 * @see RotationStrategy
 * @see Quaternion
 * @see QuaternionArcBallUtils
 */
@Slf4j
public class QuaternionRotation implements RotationStrategy {

    /**
     * 旋转变换的 Affine 对象,用于应用到 JavaFX 场景图的变换链中.
     * <p>
     * 该对象在旋转操作时被更新,外部通过 {@link #getRotationAffine()} 获取.
     */
    private final Affine rotationAffine = new Affine();

    /**
     * ArcBall 工具实例(实例模式,线程安全).
     * <p>
     * 每个 QuaternionRotation 实例持有独立的 ArcBallUtils,
     * 避免静态缓存的竞态条件.
     */
    private final QuaternionArcBallUtils arcBallUtils = new QuaternionArcBallUtils(1, 1);

    /**
     * 临时四元数 1(复用减少 GC,非 final 以支持引用交换).
     * <p>
     * 在自动旋转中用于引用交换优化.
     */
    private Quaternion tempQuat1 = new Quaternion();

    /**
     * 临时四元数 2(复用减少 GC).
     * <p>
     * 用于阻尼插值的中间结果.
     */
    private Quaternion tempQuat2 = new Quaternion();

    /**
     * 临时四元数 3(复用减少 GC).
     * <p>
     * 用于存储 ArcBall 计算的增量旋转.
     */
    private Quaternion tempQuat3 = new Quaternion();

    /**
     * 当前累积的旋转四元数,表示魔方的整体朝向.
     * <p>
     * 每次拖拽旋转或自动旋转都会累积到此四元数上.
     * 初始值为单位四元数(无旋转).
     */
    private Quaternion lastRotationQuaternion = Quaternion.identity();

    /**
     * 应用鼠标拖拽旋转(ArcBall 旋转).
     * <p>
     * 计算流程:
     * <ol>
     *   <li>根据速度因子调整终点坐标</li>
     *   <li>通过 ArcBall 计算增量旋转四元数</li>
     *   <li>应用阻尼效果(NLERP 平滑)</li>
     *   <li>将增量旋转累积到总旋转上(前乘:在世界坐标系中旋转)</li>
     *   <li>更新 Affine 变换</li>
     * </ol>
     *
     * @param width  视口宽度(像素)
     * @param height 视口高度(像素)
     * @param prevX  上一次鼠标 X 坐标(像素)
     * @param prevY  上一次鼠标 Y 坐标(像素)
     * @param currX  当前鼠标 X 坐标(像素)
     * @param currY  当前鼠标 Y 坐标(像素)
     * @param factor 速度因子,用于控制旋转速度(支持 Ctrl/Shift 修饰键调整)
     */
    @Override
    public void applyDragRotation(int width, int height,
                                  double prevX, double prevY,
                                  double currX, double currY,
                                  double factor) {
        // 应用速度因子调整
        double adjX = prevX + (currX - prevX) * factor;
        double adjY = prevY - (currY - prevY) * factor;

        // 使用原地重载计算增量旋转(避免分配新Quaternion)
        arcBallUtils.getArcBallRotationQuaternion(
                width, height, prevX, prevY, adjX, adjY, tempQuat3);

        // 应用阻尼效果(使用NLERP进行平滑)
        double damping = InteractionConfig.ROTATION_DAMPING;
        tempQuat1.set(0, 0, 0, 1); // 单位四元数
        Quaternion.interpolate(tempQuat2, tempQuat1, tempQuat3, damping);

        // The delta is expressed in the ArcBall/world frame, so pre-multiply it.
        Quaternion newRot = Quaternion.multiply(tempQuat2, lastRotationQuaternion);
        newRot.normalize();
        lastRotationQuaternion = newRot;

        // 应用到Affine变换
        QuaternionArcBallUtils.setRotationToAffine(rotationAffine, lastRotationQuaternion);
    }

    /**
     * 应用自动旋转(绕 Y 轴持续旋转).
     * <p>
     * 绕 Y 轴(屏幕竖直方向)旋转指定角度,并累积到总旋转上.
     * 使用引用交换优化避免对象分配.
     *
     * @param angleRad 旋转角度(弧度);正值为逆时针方向
     */
    @Override
    public void applyAutoRotation(double angleRad) {
        // 绕Y轴旋转(屏幕竖直方向)
        Quaternion rotation = Quaternion.fromAxisAngle(0, 1, 0, angleRad);

        // 原地累积旋转(避免multiply分配新Quaternion)
        Quaternion.multiply(lastRotationQuaternion, rotation, tempQuat1);
        tempQuat1.normalize();
        // 交换引用:tempQuat1成为新累积旋转,旧lastRotationQuaternion变成可复用temp
        Quaternion swap = lastRotationQuaternion;
        lastRotationQuaternion = tempQuat1;
        tempQuat1 = swap;

        // 应用到Affine
        QuaternionArcBallUtils.setRotationToAffine(rotationAffine, lastRotationQuaternion);
    }

    /**
     * 应用随机旋转(UI 层演示功能).
     * <p>
     * 生成随机的旋转轴和旋转角度(90-270 度),累积到总旋转上.
     * 通常通过快捷键触发,用于演示效果.
     */
    @Override
    public void applyRandomRotation() {
        double axisX = Math.random() * 2 - 1;
        double axisY = Math.random() * 2 - 1;
        double axisZ = Math.random() * 2 - 1;

        double length = Math.sqrt(axisX * axisX + axisY * axisY + axisZ * axisZ);
        if (length > 0) {
            axisX /= length;
            axisY /= length;
            axisZ /= length;
        } else {
            axisX = 0;
            axisY = 1;
            axisZ = 0;
        }

        double angle = Math.toRadians(90 + Math.random() * 180);
        Quaternion randomRot = Quaternion.fromAxisAngle(axisX, axisY, axisZ, angle);

        lastRotationQuaternion = Quaternion.multiply(lastRotationQuaternion, randomRot);
        lastRotationQuaternion.normalize();
        QuaternionArcBallUtils.setRotationToAffine(rotationAffine, lastRotationQuaternion);

        log.info("应用随机旋转: 轴=[{},{},{}], 角度={}°",
                String.format("%.2f", axisX), String.format("%.2f", axisY),
                String.format("%.2f", axisZ), String.format("%.1f", Math.toDegrees(angle)));
    }

    /**
     * 重置到初始旋转状态.
     * <p>
     * 根据指定的初始 X/Y 轴角度创建初始旋转四元数,
     * 顺序为先 Y 轴旋转再 X 轴旋转({@code Ry * Rx}).
     *
     * @param initXAngle 初始 X 轴旋转角度(度)
     * @param initYAngle 初始 Y 轴旋转角度(度)
     */
    @Override
    public void reset(double initXAngle, double initYAngle) {
        // 重置旋转(使用四元数)
        double initXRad = Math.toRadians(initXAngle);
        double initYRad = Math.toRadians(initYAngle);
        Quaternion qx = Quaternion.fromEuler(initXRad, 0, 0);
        Quaternion qy = Quaternion.fromEuler(0, initYRad, 0);
        Quaternion initRot = Quaternion.multiply(qy, qx);

        QuaternionArcBallUtils.setRotationToAffine(rotationAffine, initRot);
        lastRotationQuaternion = initRot;
    }

    /**
     * 获取当前旋转的 Affine 变换对象.
     * <p>
     * 返回的 Affine 对象包含当前的旋转状态,
     * 可直接应用到 JavaFX 场景图的变换链中.
     *
     * @return 旋转变换的 Affine 对象,不会返回 {@code null}
     */
    @Override
    public Affine getRotationAffine() {
        return rotationAffine;
    }

    /**
     * 获取策略名称.
     * <p>
     * 返回中文名称 "四元数",用于 UI 显示和日志记录.
     *
     * @return 策略名称字符串 "四元数"
     */
    @Override
    public String getStrategyName() {
        return "四元数";
    }

    /**
     * 从当前 Affine 变换中同步内部旋转状态.
     * <p>
     * 从 Affine 的 3x3 旋转子矩阵中提取四元数,
     * 更新 {@link #lastRotationQuaternion} 缓存.
     * 通常在鼠标按下时调用,确保后续增量旋转在正确的基准上进行.
     */
    @Override
    public void updateFromAffine() {
        lastRotationQuaternion = QuaternionArcBallUtils.getRotationFromAffine(rotationAffine);
    }
}
