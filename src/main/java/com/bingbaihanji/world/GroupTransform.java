package com.bingbaihanji.world;

import javafx.scene.Group;
import javafx.scene.transform.Rotate;
import javafx.scene.transform.Scale;
import javafx.scene.transform.Translate;

/**
 * 带有预配置变换链的 Group 节点.
 * <p>
 * 继承自 {@link Group},封装了 JavaFX 节点的平移,旋转,缩放及旋转中心点变换操作.
 * 在构造时按指定旋转顺序预填充 transforms 列表,提供链式的 translate / rotate / scale / pivot
 * 设置与重置方法.
 * </p>
 *
 * <h3>变换组件</h3>
 * <ul>
 *   <li><b>平移</b> — {@link #translate} 控制节点在 XYZ 轴上的位置</li>
 *   <li><b>旋转</b> — {@link #rx},{@link #ry},{@link #rz} 分别控制绕 XYZ 轴的旋转</li>
 *   <li><b>缩放</b> — {@link #s} 控制节点在 XYZ 轴上的缩放比例</li>
 *   <li><b>旋转中心</b> — {@link #pivot} 和 {@link #inversePivot} 配合实现任意中心点旋转</li>
 * </ul>
 *
 * <h3>旋转顺序</h3>
 * <p>
 * 通过 {@link RotateOrder} 枚举指定旋转应用顺序,不同顺序会产生不同的旋转效果.
 * 常用的 {@link RotateOrder#YZX} 顺序用于相机变换.
 * </p>
 *
 * <h3>使用场景</h3>
 * <ul>
 *   <li>在 {@link com.bingbaihanji.camera.CameraSystem} 中构建相机的三层变换结构</li>
 *   <li>在 3D 场景图中作为变换容器节点</li>
 * </ul>
 *
 * @author bingbaihanji
 * @see com.bingbaihanji.camera.CameraSystem 使用本类构建相机变换层次
 */
public class GroupTransform extends Group {

    /**
     * 平移变换.
     * <p>
     * 控制节点在世界坐标系中的 XYZ 位置.
     * 通过 {@link #setTx(double)},{@link #setTy(double)},{@link #setTz(double)} 设置.
     * </p>
     */
    public Translate translate = new Translate();

    /**
     * 旋转中心点平移.
     * <p>
     * 将旋转中心偏移到指定位置.配合 {@link #inversePivot} 实现任意点旋转.
     * 通过 {@link #setPivot(double, double, double)} 设置.
     * </p>
     */
    public Translate pivot = new Translate();

    /**
     * 旋转中心点的逆平移.
     * <p>
     * 与 {@link #pivot} 配对使用,在旋转后将坐标系恢复.
     * 设置 pivot 时自动设置为 pivot 的负值.
     * </p>
     */
    public Translate inversePivot = new Translate();

    /**
     * 绕 X 轴的旋转变换.
     * <p>
     * 旋转轴固定为 {@link Rotate#X_AXIS}.
     * 通过 {@link #setRotateX(double)} 设置角度(单位:度).
     * </p>
     */
    public Rotate rx = new Rotate();

    /**
     * 绕 Y 轴的旋转变换.
     * <p>
     * 旋转轴固定为 {@link Rotate#Y_AXIS}.
     * 通过 {@link #setRotateY(double)} 设置角度(单位:度).
     * </p>
     */
    public Rotate ry = new Rotate();

    /**
     * 绕 Z 轴的旋转变换.
     * <p>
     * 旋转轴固定为 {@link Rotate#Z_AXIS}.
     * 通过 {@link #setRotateZ(double)} 设置角度(单位:度).
     * </p>
     */
    public Rotate rz = new Rotate();

    /**
     * 缩放变换.
     * <p>
     * 控制节点在 XYZ 轴上的缩放比例.
     * 默认值为 (1, 1, 1)(无缩放).
     * 通过 {@link #setScale(double)} 或 {@link #setSx(double)} 等方法设置.
     * </p>
     */
    public Scale s = new Scale();

    {
        rx.setAxis(Rotate.X_AXIS);
        ry.setAxis(Rotate.Y_AXIS);
        rz.setAxis(Rotate.Z_AXIS);
    }

    /**
     * 默认构造函数.
     * <p>
     * 按固定的 ZYX 顺序添加所有变换:translate → rz → ry → rx → scale.
     * 不包含旋转中心点变换.
     * </p>
     */
    public GroupTransform() {
        super();
        getTransforms().addAll(translate, rz, ry, rx, s);
    }

    /**
     * 带旋转顺序的构造函数.
     * <p>
     * 根据指定的旋转顺序添加变换,变换链包含旋转中心点:
     * translate → pivot → [旋转] → scale → inversePivot.
     * </p>
     *
     * @param rotateOrder 旋转的顺序,决定三个轴旋转变换的应用顺序
     * @see RotateOrder 旋转顺序枚举
     */
    public GroupTransform(RotateOrder rotateOrder) {
        super();
        switch (rotateOrder) {
            case XYZ:
                getTransforms().addAll(translate, pivot, rz, ry, rx, s, inversePivot);
                break;
            case YXZ:
                getTransforms().addAll(translate, pivot, rz, rx, ry, s, inversePivot);
                break;
            case YZX:
                getTransforms().addAll(translate, pivot, rx, rz, ry, s, inversePivot); // 用于相机的变换
                break;
            case ZXY:
                getTransforms().addAll(translate, pivot, ry, rx, rz, s, inversePivot);
                break;
            case ZYX:
                getTransforms().addAll(translate, pivot, rx, ry, rz, s, inversePivot);
                break;
        }
    }

    /**
     * 设置平移的 XYZ 值.
     *
     * @param x 平移的 X 坐标(世界坐标单位)
     * @param y 平移的 Y 坐标(世界坐标单位)
     * @param z 平移的 Z 坐标(世界坐标单位)
     */
    public void setTranslate(double x, double y, double z) {
        translate.setX(x);
        translate.setY(y);
        translate.setZ(z);
    }

    /**
     * 设置平移的 XY 值(Z 不变).
     *
     * @param x 平移的 X 坐标(世界坐标单位)
     * @param y 平移的 Y 坐标(世界坐标单位)
     */
    public void setTranslate(double x, double y) {
        translate.setX(x);
        translate.setY(y);
    }

    /**
     * 设置平移的 X 值.
     *
     * @param x 平移的 X 坐标(世界坐标单位)
     */
    public void setTx(double x) {
        translate.setX(x);
    }

    /**
     * 设置平移的 Y 值.
     *
     * @param y 平移的 Y 坐标(世界坐标单位)
     */
    public void setTy(double y) {
        translate.setY(y);
    }

    /**
     * 设置平移的 Z 值.
     *
     * @param z 平移的 Z 坐标(世界坐标单位)
     */
    public void setTz(double z) {
        translate.setZ(z);
    }

    /**
     * 设置三个轴的旋转角度.
     *
     * @param x 绕 X 轴的旋转角度(单位:度)
     * @param y 绕 Y 轴的旋转角度(单位:度)
     * @param z 绕 Z 轴的旋转角度(单位:度)
     */
    public void setRotate(double x, double y, double z) {
        rx.setAngle(x);
        ry.setAngle(y);
        rz.setAngle(z);
    }

    /**
     * 设置绕 X 轴的旋转角度.
     *
     * @param x 绕 X 轴的旋转角度(单位:度)
     */
    public void setRotateX(double x) {
        rx.setAngle(x);
    }

    /**
     * 设置绕 Y 轴的旋转角度.
     *
     * @param y 绕 Y 轴的旋转角度(单位:度)
     */
    public void setRotateY(double y) {
        ry.setAngle(y);
    }

    /**
     * 设置绕 Z 轴的旋转角度.
     *
     * @param z 绕 Z 轴的旋转角度(单位:度)
     */
    public void setRotateZ(double z) {
        rz.setAngle(z);
    }

    /**
     * 设置绕 Y 轴的旋转角度(简写方法).
     *
     * @param y 绕 Y 轴的旋转角度(单位:度)
     */
    public void setRy(double y) {
        ry.setAngle(y);
    }

    /**
     * 设置绕 Z 轴的旋转角度(简写方法).
     *
     * @param z 绕 Z 轴的旋转角度(单位:度)
     */
    public void setRz(double z) {
        rz.setAngle(z);
    }

    /**
     * 设置等比缩放因子.
     * <p>
     * 将 XYZ 三个轴的缩放因子同时设为相同的值.
     * </p>
     *
     * @param scaleFactor 缩放因子.1.0 表示原始大小,大于 1.0 放大,小于 1.0 缩小
     */
    public void setScale(double scaleFactor) {
        s.setX(scaleFactor);
        s.setY(scaleFactor);
        s.setZ(scaleFactor);
    }

    /**
     * 设置 X 轴缩放因子.
     *
     * @param x X 轴缩放因子
     */
    public void setSx(double x) {
        s.setX(x);
    }

    /**
     * 设置 Y 轴缩放因子.
     *
     * @param y Y 轴缩放因子
     */
    public void setSy(double y) {
        s.setY(y);
    }

    /**
     * 设置 Z 轴缩放因子.
     *
     * @param z Z 轴缩放因子
     */
    public void setSz(double z) {
        s.setZ(z);
    }

    /**
     * 设置旋转的中心点.
     * <p>
     * 同时设置 {@link #pivot} 和 {@link #inversePivot} 的值(pivot 取负).
     * 使旋转围绕指定的点进行,而非默认的原点.
     * </p>
     *
     * @param x 中心点的 X 坐标
     * @param y 中心点的 Y 坐标
     * @param z 中心点的 Z 坐标
     */
    public void setPivot(double x, double y, double z) {
        pivot.setX(x);
        pivot.setY(y);
        pivot.setZ(z);
        inversePivot.setX(-x);
        inversePivot.setY(-y);
        inversePivot.setZ(-z);
    }

    /**
     * 重置所有变换参数为默认值.
     * <p>
     * 平移归零,旋转角度归零,缩放恢复为 1.0,旋转中心归零.
     * </p>
     */
    public void reset() {
        translate.setX(0.0);
        translate.setY(0.0);
        translate.setZ(0.0);
        rx.setAngle(0.0);
        ry.setAngle(0.0);
        rz.setAngle(0.0);
        s.setX(1.0);
        s.setY(1.0);
        s.setZ(1.0);
        pivot.setX(0.0);
        pivot.setY(0.0);
        pivot.setZ(0.0);
        inversePivot.setX(0.0);
        inversePivot.setY(0.0);
        inversePivot.setZ(0.0);
    }

    /**
     * 重置平移,缩放和旋转中心点(保留旋转角度).
     * <p>
     * 仅重置平移(归零),缩放(恢复 1.0)和旋转中心(归零),
     * 旋转角度(rx/ry/rz)保持不变.
     * </p>
     */
    public void resetTSP() {
        translate.setX(0.0);
        translate.setY(0.0);
        translate.setZ(0.0);
        s.setX(1.0);
        s.setY(1.0);
        s.setZ(1.0);
        pivot.setX(0.0);
        pivot.setY(0.0);
        pivot.setZ(0.0);
        inversePivot.setX(0.0);
        inversePivot.setY(0.0);
        inversePivot.setZ(0.0);
    }

    /**
     * 返回当前变换参数的调试字符串.
     * <p>
     * 格式:t = (x, y, z)  r = (rx, ry, rz)  s = (sx, sy, sz)  p = (px, py, pz)  ip = (ix, iy, iz)
     * </p>
     *
     * @return 包含所有变换参数的格式化字符串
     */
    @Override
    public String toString() {
        return "t = (" +
                translate.getX() + ", " +
                translate.getY() + ", " +
                translate.getZ() + ")  " +
                "r = (" +
                rx.getAngle() + ", " +
                ry.getAngle() + ", " +
                rz.getAngle() + ")  " +
                "s = (" +
                s.getX() + ", " +
                s.getY() + ", " +
                s.getZ() + ")  " +
                "p = (" +
                pivot.getX() + ", " +
                pivot.getY() + ", " +
                pivot.getZ() + ")  " +
                "ip = (" +
                inversePivot.getX() + ", " +
                inversePivot.getY() + ", " +
                inversePivot.getZ() + ")";
    }

    /**
     * 旋转顺序枚举.
     * <p>
     * 表示三个轴旋转变换在变换链中的应用顺序.
     * 不同的旋转顺序会导致不同的最终朝向(万向节锁等问题).
     * </p>
     *
     * <h3>命名规则</h3>
     * <p>
     * 例如 {@link #YZX} 表示:先应用 Z 轴旋转,再应用 X 轴旋转,最后应用 Y 轴旋转
     * (变换链中从左到右的顺序).
     * </p>
     */
    public enum RotateOrder {
        /** X → Y → Z 顺序 */
        XYZ,
        /** X → Z → Y 顺序 */
        XZY,
        /** Y → X → Z 顺序 */
        YXZ,
        /** Y → Z → X 顺序(相机默认使用) */
        YZX,
        /** Z → X → Y 顺序 */
        ZXY,
        /** Z → Y → X 顺序 */
        ZYX
    }
}
