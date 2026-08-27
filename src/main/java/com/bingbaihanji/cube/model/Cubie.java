package com.bingbaihanji.cube.model;

import com.bingbaihanji.matrix.Matrix3;

import java.util.HashMap;
import java.util.Map;

/**
 * 魔方中的一个小方块(cubie).
 * <p>
 * 三阶魔方由 27 个小方块组成,每个 cubie 是其中一个基本单元.
 * 每个 cubie 包含以下核心信息:
 * <ul>
 *   <li>{@link #id} — 全局唯一标识,用于在旋转动画前后追踪同一个物理方块</li>
 *   <li>{@link #pos} — 当前在 3x3x3 网格中的整数坐标 {@code [x, y, z]},取值范围 {-1, 0, 1}</li>
 *   <li>{@link #orient} — 当前朝向的 3x3 旋转矩阵,记录该方块经历的所有旋转的累积效果</li>
 *   <li>{@link #paint} — 贴纸映射表,记录该方块各局部面当前显示的颜色</li>
 * </ul>
 * </p>
 * <p>
 * 主要职责:
 * <ul>
 *   <li>维护单个方块的位置和朝向状态</li>
 *   <li>管理方块的贴纸颜色映射</li>
 *   <li>提供深拷贝功能用于状态快照和动画预览</li>
 * </ul>
 * </p>
 * <p>
 * 坐标系说明:
 * <ul>
 *   <li>X 轴:右方为正(R 面),左方为负(L 面)</li>
 *   <li>Y 轴:上方为正(U 面),下方为负(D 面)</li>
 *   <li>Z 轴:前方为正(F 面),后方为负(B 面)</li>
 *   <li>原点 (0,0,0) 为魔方中心的内层方块</li>
 * </ul>
 * </p>
 *
 * @see Face
 * @see CubeModel
 */
public class Cubie {

    /**
     * 全局自增 ID 计数器.
     * <p>每次创建新 cubie 时自动递增,确保每个方块拥有唯一标识.初始值为 1.</p>
     */
    private static int nextId = 1;

    /**
     * 该方块的唯一标识 ID.
     * <p>
     * 在构造时自动分配,创建后不可修改.
     * 主要用途:
     * <ul>
     *   <li>在旋转动画前后追踪同一个物理方块</li>
     *   <li>通过 {@link #copy()} 创建深拷贝时保留相同的 ID</li>
     * </ul>
     * </p>
     */
    public final int id;

    /**
     * 当前在 3x3x3 网格中的整数坐标.
     * <p>
     * 格式为 {@code [x, y, z]},每个分量的取值范围为 {-1, 0, 1}:
     * <ul>
     *   <li>{@code -1} — 负轴方向的外层</li>
     *   <li>{@code  0} — 中间层</li>
     *   <li>{@code +1} — 正轴方向的外层</li>
     * </ul>
     * 旋转操作会修改此数组,将方块移动到新的位置.
     * </p>
     */
    public int[] pos;

    /**
     * 当前朝向的 3x3 旋转矩阵.
     * <p>
     * 初始值为单位矩阵(无旋转).每次该方块所在层被旋转时,
     * 旋转矩阵会左乘到此矩阵上,记录所有旋转的累积效果.
     * 用于将世界坐标系的法向量转换到方块的局部坐标系,
     * 从而正确读取贴纸颜色.
     * </p>
     *
     * @see Matrix3
     */
    public Matrix3 orient;

    /**
     * 贴纸颜色映射表.
     * <p>
     * 键为局部面名,标识方块的六个局部面:
     * <ul>
     *   <li>"x+" — 方块局部坐标系的 X 正方向面</li>
     *   <li>"x-" — 方块局部坐标系的 X 负方向面</li>
     *   <li>"y+" — 方块局部坐标系的 Y 正方向面</li>
     *   <li>"y-" — 方块局部坐标系的 Y 负方向面</li>
     *   <li>"z+" — 方块局部坐标系的 Z 正方向面</li>
     *   <li>"z-" — 方块局部坐标系的 Z 负方向面</li>
     * </ul>
     * 值为该面当前显示的 {@link Face} 颜色.
     * </p>
     * <p>
     * 注意:仅位于魔方最外层的面才有贴纸.内层方块的 {@code paint} 为空映射.
     * 例如坐标为 (1, 0, 0) 的棱块只有 "x+" 面有贴纸(红色/R).
     * </p>
     */
    public Map<String, Face> paint;

    /**
     * 在指定坐标处创建一个新的 cubie,自动分配唯一 ID 并初始化贴纸.
     * <p>
     * 构造时会根据坐标自动判断哪些面位于魔方外层,并为这些面分配
     * 对应的标准颜色贴纸.朝向矩阵初始化为单位矩阵.
     * </p>
     *
     * @param x X 轴坐标,取值范围 {-1, 0, 1},-1 为左层,0 为中层,1 为右层
     * @param y Y 轴坐标,取值范围 {-1, 0, 1},-1 为下层,0 为中层,1 为上层
     * @param z Z 轴坐标,取值范围 {-1, 0, 1},-1 为后层,0 为中层,1 为前层
     */
    public Cubie(int x, int y, int z) {
        this(nextId++, x, y, z);
    }

    /**
     * 内部构造方法,用于 {@link #copy()} 时保留原始 ID.
     * <p>此构造方法不会递增全局 ID 计数器,确保深拷贝的方块与原始方块共享同一 ID.</p>
     *
     * @param id 方块的唯一标识(保留原始 ID)
     * @param x  X 轴坐标
     * @param y  Y 轴坐标
     * @param z  Z 轴坐标
     */
    private Cubie(int id, int x, int y, int z) {
        this.id = id;
        this.pos = new int[]{x, y, z};
        this.orient = new Matrix3();
        this.paint = new HashMap<>();
        initPaint();
    }

    /**
     * 根据方块在网格中的初始位置初始化贴纸颜色.
     * <p>
     * 只有位于魔方最外层(对应轴坐标绝对值为 1)的面才会被赋予贴纸颜色.
     * 颜色映射遵循国际标准配色:
     * <ul>
     *   <li>x 坐标为 +1 的面 → 红色({@link Face#R})</li>
     *   <li>x 坐标为 -1 的面 → 橙色({@link Face#L})</li>
     *   <li>y 坐标为 +1 的面 → 白色({@link Face#U})</li>
     *   <li>y 坐标为 -1 的面 → 黄色({@link Face#D})</li>
     *   <li>z 坐标为 +1 的面 → 绿色({@link Face#F})</li>
     *   <li>z 坐标为 -1 的面 → 蓝色({@link Face#B})</li>
     * </ul>
     * 位于中心 (0,0,0) 的方块不会有任何贴纸.
     * </p>
     */
    private void initPaint() {
        if (pos[0] == 1) {
            paint.put("x+", Face.R);
        }
        if (pos[0] == -1) {
            paint.put("x-", Face.L);
        }
        if (pos[1] == 1) {
            paint.put("y+", Face.U);
        }
        if (pos[1] == -1) {
            paint.put("y-", Face.D);
        }
        if (pos[2] == 1) {
            paint.put("z+", Face.F);
        }
        if (pos[2] == -1) {
            paint.put("z-", Face.B);
        }
    }

    /**
     * 创建该方块的深拷贝,保留相同的 ID.
     * <p>
     * 拷贝的内容包括:
     * <ul>
     *   <li>位置坐标 {@link #pos}(独立副本,修改互不影响)</li>
     *   <li>朝向矩阵 {@link #orient}(独立副本)</li>
     *   <li>贴纸映射 {@link #paint}(独立副本)</li>
     * </ul>
     * ID 与原始方块相同,用于在动画系统中追踪同一个物理方块.
     * </p>
     * <p>
     * 典型用途:
     * <ul>
     *   <li>动画预览:在执行旋转前拷贝状态,动画结束后与目标状态比较</li>
     *   <li>状态快照:保存当前状态用于撤销或回放</li>
     * </ul>
     * </p>
     *
     * @return 该方块的深拷贝,与原始方块共享相同 ID 但数据完全独立
     */
    public Cubie copy() {
        Cubie c = new Cubie(id, pos[0], pos[1], pos[2]);
        c.orient = new Matrix3(
                orient.m00, orient.m01, orient.m02,
                orient.m10, orient.m11, orient.m12,
                orient.m20, orient.m21, orient.m22
        );
        c.paint = new HashMap<>(this.paint);
        return c;
    }
}
