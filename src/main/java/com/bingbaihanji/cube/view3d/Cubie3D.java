package com.bingbaihanji.cube.view3d;

import com.bingbaihanji.cube.model.Cubie;
import com.bingbaihanji.cube.model.Face;
import javafx.scene.Group;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.Box;
import javafx.scene.transform.Affine;

/**
 * 魔方单个小方块(Cubie)的3D渲染节点.
 * <p>
 * 继承自 JavaFX {@link Group},对应模型中的一个 {@link Cubie},
 * 内部包含6个薄 {@link Box} 分别表示小方块的局部面.每个面的颜色由底层
 * {@link Cubie} 数据模型的 {@code paint} 映射决定,未涂色的面使用
 * {@link #CORE_COLOR}(深灰色)表示魔方内核.
 * </p>
 * <p>
 * 主要职责:
 * <ul>
 *   <li>根据 {@link Cubie} 的位置和朝向矩阵,在3D空间中正确定位自身</li>
 *   <li>为每个可见面创建带颜色材质的薄板(Box),并留出黑色边框间隙</li>
 *   <li>提供 {@link #rebuild()} 方法在面旋转后重新同步颜色和朝向</li>
 * </ul>
 * </p>
 *
 * @see Cubie 魔方小方块的数据模型
 * @see Cube3DView 管理所有 Cubie3D 的3D视图容器
 * @see Face 魔方面的方向枚举
 */
public class Cubie3D extends Group {

    private static final double SIZE = 0.9;

    private static final double HALF = SIZE / 2.0;

    private static final double THICKNESS = 0.02;

    private static final Color CORE_COLOR = Face.CORE_COLOR;

    /**
     * 底层数据模型,存储此小方块的位置,朝向和各面颜色信息.
     * <p>
     * {@link Cubie#pos} 数组包含3个整数坐标(-1, 0, +1),表示在3x3魔方中的位置.
     * {@link Cubie#orient} 是3x3旋转矩阵,表示魔方转动后的朝向.
     * {@link Cubie#paint} 是面键(如 "x+", "y-")到颜色的映射表.
     * </p>
     */
    private final Cubie cubie;

    /**
     * 六个面的贴纸 Box 节点数组.
     * <p>
     * 索引对应 {@link Face#ordinal()}:0=U, 1=D, 2=F, 3=B, 4=R, 5=L.
     * 在 {@link #rebuild()} 中重新创建并填充.
     * 可用于光线拾取(picking)后获取被点击的面节点.
     * </p>
     */
    private final Box[] faceBoxes = new Box[6];

    /**
     * 构造小方块3D节点,根据模型数据生成6个面并着色.
     * <p>
     * 初始化时调用 {@link #rebuild()} 构建初始的面贴纸和变换.
     * </p>
     *
     * @param cubie 对应的模型数据对象,包含位置,朝向和颜色信息,不能为 {@code null}
     */
    public Cubie3D(Cubie cubie) {
        this.cubie = cubie;
        setAutoSizeChildren(false);
        rebuild();
    }

    /**
     * 根据当前模型数据完全重建此节点的所有面贴纸和空间变换.
     * <p>
     * 执行流程:
     * <ol>
     *   <li>清除所有子节点和面引用</li>
     *   <li>遍历 {@link Face} 枚举的六个面</li>
     *   <li>获取该面在模型空间中的法向量</li>
     *   <li>通过 {@code orient^T} 将世界法向量反转到局部坐标系</li>
     *   <li>将局部法向量转换为面键(如 "x+", "y-")</li>
     *   <li>从 {@link Cubie#paint} 映射中查找对应颜色,未找到则使用 {@link #CORE_COLOR}</li>
     *   <li>为每个面创建带材质的 {@link Box} 贴纸</li>
     *   <li>调用 {@link #updateTransform()} 更新位置和朝向</li>
     * </ol>
     * </p>
     * <p>
     * <b>关键算法</b>:{@code localKey = vectorToLocalFaceKey(orient^T · worldNormal)}
     * 其中 worldNormal 由 Face 枚举定义,orient^T 将世界方向反转到局部坐标系.
     * </p>
     * <p>
     * 典型调用时机:面旋转动画完成后,{@link Cube3DView#refreshFromModel()} 会
     * 对所有 Cubie3D 调用此方法以同步最新状态.
     * </p>
     */
    public void rebuild() {
        getChildren().clear();
        for (int i = 0; i < 6; i++) {
            faceBoxes[i] = null;
        }

        for (Face localFace : Face.values()) {
            Color color = cubie.paint.containsKey(localFace.localFaceKey())
                    ? cubie.paint.get(localFace.localFaceKey()).color
                    : CORE_COLOR;

            Box box = createFaceBox(localFace, color);
            faceBoxes[localFace.ordinal()] = box;
            getChildren().add(box);
        }

        // 应用位置和朝向变换
        updateTransform();
    }

    /**
     * 为指定面创建 Box 节点.
     * <p>
     * Box 的宽/高 = 1 - 2*{@link #GAP}(留出边框),深度 = {@link #THICKNESS}.
     * 通过 {@link Translate} 将 Box 偏移到小方块对应面的位置(偏移量为0.5,即小方块半径).
     * </p>
     * <p>
     * 不同面的 Box 方向不同:
     * <ul>
     *   <li>F/B:宽x高x深 = size x size x THICKNESS,沿 Z 轴偏移 +/-0.5</li>
     *   <li>U/D:宽x高x深 = size x THICKNESS x size,沿 Y 轴偏移 +/-0.5</li>
     *   <li>R/L:宽x高x深 = THICKNESS x size x size,沿 X 轴偏移 +/-0.5</li>
     * </ul>
     * </p>
     *
     * @param face  面枚举值,指定要创建哪个方向的贴纸,不能为 {@code null}
     * @param color 贴纸颜色,通常来自 {@link Cubie#paint} 或 {@link #CORE_COLOR}
     * @return 配置好的 Box 节点,已设置好尺寸,位置和材质
     */
    private Box createFaceBox(Face face, Color color) {
        Box box;
        switch (face) {
            case U -> {
                box = new Box(SIZE, THICKNESS, SIZE);
                box.setTranslateY(-HALF);
            }
            case D -> {
                box = new Box(SIZE, THICKNESS, SIZE);
                box.setTranslateY(HALF);
            }
            case F -> {
                box = new Box(SIZE, SIZE, THICKNESS);
                box.setTranslateZ(-HALF);
            }
            case B -> {
                box = new Box(SIZE, SIZE, THICKNESS);
                box.setTranslateZ(HALF);
            }
            case R -> {
                box = new Box(THICKNESS, SIZE, SIZE);
                box.setTranslateX(HALF);
            }
            case L -> {
                box = new Box(THICKNESS, SIZE, SIZE);
                box.setTranslateX(-HALF);
            }
            default -> throw new IllegalStateException();
        }

        PhongMaterial mat = new PhongMaterial(color);
        mat.setSelfIlluminationMap(new javafx.scene.image.WritableImage(1, 1));
        box.setMaterial(mat);
        box.setUserData(face);
        return box;
    }

    /**
     * 根据 Cubie 的整数坐标计算位置偏移,并应用朝向变换.
     * <p>
     * 位置变换:将 {@link Cubie#pos} 数组中的整数坐标(-1, 0, +1)
     * 乘以缩放因子(默认1.0)转换为 JavaFX 3D 坐标.
     * </p>
     * <p>
     * 朝向变换:将 {@link Cubie#orient} 中的 3x3 旋转矩阵直接转换为
     * JavaFX {@link javafx.scene.transform.Affine} 变换,
     * 使贴纸跟随方块旋转.
     * </p>
     * <p>
     * 变换顺序:先应用平移,再应用旋转({@code setAll} 按顺序应用).
     * </p>
     */
    public void updateTransform() {
        setTranslateX(cubie.pos[0]);
        setTranslateY(-cubie.pos[1]);
        setTranslateZ(-cubie.pos[2]);
        getTransforms().setAll(orientToAffine(cubie.orient));
    }

    private Affine orientToAffine(com.bingbaihanji.matrix.Matrix3 m) {
        Affine affine = new Affine();
        affine.setMxx(m.m00);
        affine.setMxy(-m.m01);
        affine.setMxz(-m.m02);
        affine.setMyx(-m.m10);
        affine.setMyy(m.m11);
        affine.setMyz(m.m12);
        affine.setMzx(-m.m20);
        affine.setMzy(m.m21);
        affine.setMzz(m.m22);
        return affine;
    }

    /**
     * 获取对应的模型数据.
     *
     * @return 关联的 {@link Cubie} 数据对象,包含位置,朝向和颜色信息,不会返回 {@code null}
     */
    public Cubie getCubie() {return cubie;}

    /**
     * 根据面枚举获取对应的 Box 节点,用于精确拾取.
     * <p>
     * 可用于光线拾取(picking)后获取被点击的面节点,
     * 进而通过 {@link Box#getUserData()} 确定面的方向.
     * </p>
     *
     * @param face 面枚举值,不能为 {@code null}
     * @return 对应的 Box 节点,如果该面尚未构建或已被清除则返回 {@code null}
     */
    public Box getFaceBox(Face face) {return faceBoxes[face.ordinal()];}
}
