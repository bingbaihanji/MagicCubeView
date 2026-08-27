package com.bingbaihanji.cube.model;

import com.bingbaihanji.matrix.Matrix3;
import com.bingbaihanji.matrix.Vector3;

import java.util.ArrayList;
import java.util.List;

/**
 * 三阶魔方的状态模型.
 * <p>
 * 内部维护 27 个 {@link Cubie} 方块,每个方块记录自身在 3x3x3 网格中的位置,
 * 朝向矩阵和贴纸颜色映射.此模型是魔方应用的核心数据层,与渲染层和交互层分离.
 * </p>
 * <p>
 * 核心功能:
 * <ul>
 *   <li>通过 {@link #applyMove(Move)} 执行旋转操作,更新受影响方块的位置和朝向</li>
 *   <li>通过 {@link #getFaceGrid(Face)} 查询每个面的当前贴纸布局(3x3 颜色网格)</li>
 *   <li>通过 {@link #scramble(int)} 随机打乱魔方</li>
 *   <li>通过 {@link #reset()} 将魔方重置为已还原状态</li>
 *   <li>通过 {@link #copy()} 创建独立的状态快照</li>
 * </ul>
 * </p>
 * <p>
 * 设计说明:
 * <ul>
 *   <li>模型采用"朝向矩阵"方案跟踪方块朝向,而非传统的"贴纸跟随"方案</li>
 *   <li>贴纸颜色在 cubie 初始化时固定,旋转只改变位置和朝向矩阵</li>
 *   <li>查询面颜色时,通过朝向矩阵的转置将世界法向量反变换到局部空间,再读取贴纸</li>
 * </ul>
 * </p>
 *
 * @see Cubie
 * @see Face
 * @see Move
 */
public class CubeModel {

    /**
     * 90° 对应的弧度值.
     * <p>等于 {@code Math.PI / 2.0},约 1.5708 弧度.用于构建旋转矩阵.</p>
     */
    private static final double DEG_90 = Math.PI / 2.0;

    /**
     * X 轴顺时针旋转 90° 的旋转矩阵.
     * <p>从 X 轴正方向看去,将 Y 轴转向 Z 轴方向.</p>
     */
    private static final Matrix3 ROT_X_CW = Matrix3.rotationX(DEG_90);

    /**
     * X 轴逆时针旋转 90° 的旋转矩阵.
     * <p>从 X 轴正方向看去,将 Z 轴转向 Y 轴方向.</p>
     */
    private static final Matrix3 ROT_X_CCW = Matrix3.rotationX(-DEG_90);

    /**
     * Y 轴顺时针旋转 90° 的旋转矩阵.
     * <p>从 Y 轴正方向看去,将 Z 轴转向 X 轴方向.</p>
     */
    private static final Matrix3 ROT_Y_CW = Matrix3.rotationY(DEG_90);

    /**
     * Y 轴逆时针旋转 90° 的旋转矩阵.
     * <p>从 Y 轴正方向看去,将 X 轴转向 Z 轴方向.</p>
     */
    private static final Matrix3 ROT_Y_CCW = Matrix3.rotationY(-DEG_90);

    /**
     * Z 轴顺时针旋转 90° 的旋转矩阵.
     * <p>从 Z 轴正方向看去,将 X 轴转向 Y 轴方向.</p>
     */
    private static final Matrix3 ROT_Z_CW = Matrix3.rotationZ(DEG_90);

    /**
     * Z 轴逆时针旋转 90° 的旋转矩阵.
     * <p>从 Z 轴正方向看去,将 Y 轴转向 X 轴方向.</p>
     */
    private static final Matrix3 ROT_Z_CCW = Matrix3.rotationZ(-DEG_90);

    /**
     * 27 个方块的列表.
     * <p>
     * 包含魔方所有 27 个 cubie(包括不可见的内层方块).
     * 通过三重循环(x, y, z 各从 -1 到 1)初始化.
     * 旋转操作会修改列表中各 cubie 的 {@link Cubie#pos} 和 {@link Cubie#orient}.
     * </p>
     */
    private final List<Cubie> cubies = new ArrayList<>();

    /**
     * 状态变更监听器列表.
     * <p>
     * 当魔方状态发生变化(执行旋转,重置,打乱)时,所有注册的监听器会被依次调用.
     * 通常由视图层注册监听器以响应模型变化并刷新渲染.
     * </p>
     */
    private final List<Runnable> listeners = new ArrayList<>();

    /**
     * 创建魔方模型并初始化为已还原状态.
     * <p>构造时调用 {@link #reset()} 创建 27 个方块,每个方块位于其初始坐标.</p>
     */
    public CubeModel() {
        reset();
    }

    /**
     * 创建当前状态的独立快照,用于动画预览或状态保存.
     * <p>
     * 快照包含所有 27 个方块的深拷贝,修改快照不会影响原始模型,反之亦然.
     * 注意:快照不继承原始模型的监听器.
     * </p>
     *
     * @return 与当前状态完全相同的新 {@code CubeModel} 实例
     */
    public CubeModel copy() {
        CubeModel copy = new CubeModel();
        copy.cubies.clear();
        for (Cubie cubie : cubies) {
            copy.cubies.add(cubie.copy());
        }
        return copy;
    }

    /**
     * 将魔方重置为已还原状态.
     * <p>
     * 清除所有现有方块,重新创建 27 个方块并放置到初始坐标.
     * 重置后所有方块的朝向矩阵为单位矩阵,贴纸颜色为标准配色.
     * 操作完成后会通知所有监听器.
     * </p>
     */
    public void reset() {
        cubies.clear();
        for (int x = -1; x <= 1; x++) {
            for (int y = -1; y <= 1; y++) {
                for (int z = -1; z <= 1; z++) {
                    cubies.add(new Cubie(x, y, z));
                }
            }
        }
        notifyListeners();
    }

    /**
     * 添加状态变更监听器.
     * <p>
     * 当魔方状态发生变化时(包括 {@link #applyMove(Move)},{@link #reset()},
     * {@link #scramble(int)} 等操作),监听器的 {@link Runnable#run()} 方法会被调用.
     * </p>
     *
     * @param listener 状态变更时的回调函数,不能为 {@code null}
     */
    public void addListener(Runnable listener) {
        listeners.add(listener);
    }

    /**
     * 通知所有监听器魔方状态已变更.
     * <p>遍历监听器列表并依次调用每个监听器的 {@link Runnable#run()} 方法.</p>
     */
    private void notifyListeners() {
        for (Runnable r : listeners) {
            r.run();
        }
    }

    /**
     * 执行一次旋转操作.
     * <p>
     * 如果 {@link Move#count} 大于 1(如 180° 旋转),则连续执行多次单步 90° 旋转.
     * 操作完成后会通知所有监听器.
     * </p>
     *
     * @param move 要执行的旋转操作,不能为 {@code null}
     * @see Move
     * @see #applySingleMove(Face, boolean)
     */
    public void applyMove(Move move) {
        for (int i = 0; i < move.count; i++) {
            applySingleMove(move.face, move.ccw);
        }
        notifyListeners();
    }

    /**
     * 执行一次单步 90° 旋转.
     * <p>
     * 算法流程:
     * <ol>
     *   <li>根据旋转轴和方向获取对应的旋转矩阵</li>
     *   <li>遍历所有方块,筛选出位于目标层的方块(对应轴坐标等于 face.value)</li>
     *   <li>对每个目标方块,用旋转矩阵变换其位置坐标</li>
     *   <li>左乘旋转矩阵到方块的朝向矩阵上,更新其朝向</li>
     * </ol>
     * </p>
     * <p>
     * 注意:此方法不通知监听器,由调用方({@link #applyMove(Move)} 或 {@link #scramble(int)})
     * 在批量操作完成后统一通知.
     * </p>
     *
     * @param face 旋转的面,用于确定目标层和旋转轴
     * @param ccw  是否逆时针旋转(从该面外侧向魔方中心看去)
     */
    private void applySingleMove(Face face, boolean ccw) {
        Matrix3 rot = getRotationMatrix(face.axis, ccw, face.value);
        for (Cubie cubie : cubies) {
            if (cubie.pos[face.axis] == face.value) {
                int[] oldPos = cubie.pos.clone();
                Vector3 posVec = new Vector3(oldPos[0], oldPos[1], oldPos[2]);
                Vector3 newPos = rot.applyTo(posVec);
                cubie.pos[0] = (int) Math.round(newPos.x);
                cubie.pos[1] = (int) Math.round(newPos.y);
                cubie.pos[2] = (int) Math.round(newPos.z);
                // 层旋转在世界坐标系中表达,左乘保持贴纸法向量与旋转一致
                cubie.orient = Matrix3.multiply(rot, cubie.orient);
            }
        }
    }

    /**
     * 根据旋转轴,方向和层值获取对应的 90° 旋转矩阵.
     * <p>
     * 对于负轴面({@code layerValue < 0}),其"顺时针"的定义与正轴面相反
     * (因为从外侧看进去的方向不同),因此需要翻转 ccw 标志.
     * </p>
     *
     * @param axis       旋转轴索引,0 表示 X 轴,1 表示 Y 轴,2 表示 Z 轴
     * @param ccw        是否逆时针旋转
     * @param layerValue 层的轴坐标值(+1 或 -1),用于判断是否需要翻转方向
     * @return 对应的 90° 旋转矩阵
     * @throws IllegalStateException 当 axis 值不在 {0, 1, 2} 范围内时抛出
     */
    private Matrix3 getRotationMatrix(int axis, boolean ccw, int layerValue) {
        boolean effectiveCcw = (layerValue > 0) ? ccw : !ccw;
        return switch (axis) {
            case 0 -> effectiveCcw ? ROT_X_CCW : ROT_X_CW;
            case 1 -> effectiveCcw ? ROT_Y_CCW : ROT_Y_CW;
            case 2 -> effectiveCcw ? ROT_Z_CCW : ROT_Z_CW;
            default -> throw new IllegalStateException();
        };
    }

    /**
     * 获取指定面的 3x3 贴纸颜色网格.
     * <p>
     * 算法流程:
     * <ol>
     *   <li>筛选出位于目标面上的所有方块(对应轴坐标等于 face.value)</li>
     *   <li>根据方块在切向轴上的坐标确定其在网格中的行列位置</li>
     *   <li>将面的世界法向量通过朝向矩阵的转置反变换到方块的局部空间</li>
     *   <li>根据局部法向量确定朝外的是哪个局部面,读取贴纸颜色</li>
     * </ol>
     * </p>
     *
     * @param face 要查询的面,取值为 {@link Face} 枚举之一
     * @return 3x3 的 {@link Face} 数组,索引 {@code [row][col]} 对应面的行列位置;
     *         数组元素可能为 {@code null},表示该位置无贴纸(内部面)
     */
    public Face[][] getFaceGrid(Face face) {
        Face[][] grid = new Face[3][3];
        int[] tangentAxes = face.tangentAxes();
        int ta1 = tangentAxes[0];
        int ta2 = tangentAxes[1];

        for (Cubie cubie : cubies) {
            if (cubie.pos[face.axis] != face.value) {
                continue;
            }

            int row = cubie.pos[ta1] + 1;
            int col = cubie.pos[ta2] + 1;

            double[] normal = face.modelNormal();
            Vector3 normalVec = new Vector3(normal[0], normal[1], normal[2]);

            Matrix3 orientT = cubie.orient.transpose();
            Vector3 localNormal = orientT.applyTo(normalVec);

            String localKey = vectorToLocalFaceKey(localNormal);
            grid[row][col] = cubie.paint.getOrDefault(localKey, null);
        }
        return grid;
    }

    /**
     * 将法向量转换为 cubie 的局部面键名.
     * <p>
     * 通过比较法向量各分量的绝对值,找到最大分量对应的轴和方向:
     * <ul>
     *   <li>X 分量最大:返回 "x+" 或 "x-"</li>
     *   <li>Y 分量最大:返回 "y+" 或 "y-"</li>
     *   <li>Z 分量最大:返回 "z+" 或 "z-"</li>
     * </ul>
     * 该键名用于在 {@link Cubie#paint} 中查找贴纸颜色.
     * </p>
     *
     * @param v 法向量,通常为经过朝向矩阵反变换后的局部法向量
     * @return 局部面键名,如 "x+","y-","z+" 等
     */
    private String vectorToLocalFaceKey(Vector3 v) {
        double ax = Math.abs(v.x), ay = Math.abs(v.y), az = Math.abs(v.z);
        if (ax > ay && ax > az) {
            return v.x > 0 ? "x+" : "x-";
        }
        if (ay > ax && ay > az) {
            return v.y > 0 ? "y+" : "y-";
        }
        return v.z > 0 ? "z+" : "z-";
    }

    /**
     * 获取所有 27 个方块的只读列表副本.
     * <p>
     * 返回的列表是不可修改的({@link List#copyOf(List)}),但列表中的
     * {@link Cubie} 对象仍为原始引用.如需独立副本请使用 {@link #copy()}.
     * </p>
     *
     * @return 包含所有 27 个方块的不可修改列表
     */
    public List<Cubie> getCubies() {
        return List.copyOf(cubies);
    }

    /**
     * 获取位于指定面上的 9 个方块.
     * <p>
     * 筛选条件为方块在目标面法向轴上的坐标等于面的方向值.
     * 例如查询 U 面时,返回 y 坐标为 1 的所有 9 个方块.
     * </p>
     *
     * @param face 目标面,取值为 {@link Face} 枚举之一
     * @return 该面上的所有方块列表,长度为 9(3x3 排列)
     */
    public List<Cubie> getCubiesOnFace(Face face) {
        return cubies.stream()
                .filter(c -> c.pos[face.axis] == face.value)
                .toList();
    }

    /**
     * 随机打乱魔方.
     * <p>
     * 连续执行指定次数的随机旋转,生成一个打乱状态.
     * 打乱策略保证相邻两次旋转不会选择同一个面(避免连续旋转同一面的冗余操作).
     * </p>
     * <p>
     * 注意:此方法直接修改当前模型状态,而非创建快照.
     * 如需保留打乱前的状态,请先调用 {@link #copy()}.
     * </p>
     *
     * @param moveCount 打乱步数,推荐值为 20-25 步以获得充分打乱效果
     * @return 执行的旋转操作列表,可用于记录打乱序列或生成打乱公式
     */
    public List<Move> scramble(int moveCount) {
        List<Move> moves = new ArrayList<>();
        Face lastFace = null;
        java.util.Random rng = new java.util.Random();
        Face[] faces = Face.values();

        for (int i = 0; i < moveCount; i++) {
            Face face;
            do {
                face = faces[rng.nextInt(6)];
            } while (face == lastFace);
            lastFace = face;

            boolean ccw = rng.nextBoolean();
            Move move = new Move(face, ccw);
            applySingleMove(face, ccw);
            moves.add(move);
        }
        notifyListeners();
        return moves;
    }
}
