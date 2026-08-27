package com.bingbaihanji.cube.view3d;

import com.bingbaihanji.cube.model.Cubie;
import com.bingbaihanji.cube.model.Face;
import com.bingbaihanji.matrix.Matrix3;
import com.bingbaihanji.matrix.Vector3;
import javafx.scene.Group;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.Box;
import javafx.scene.transform.Translate;

/**
 * 魔方单个小方块(Cubie)的3D渲染节点.
 * <p>
 * 继承自 JavaFX {@link Group},对应模型中的一个 {@link Cubie},
 * 内部包含6个薄 {@link Box} 分别表示上(U),下(D),前(F),后(B),左(L),右(R)
 * 六个面的贴纸.每个面的颜色由底层 {@link Cubie} 数据模型的 {@code paint} 映射决定,
 * 未涂色的面使用 {@link #CORE_COLOR}(深灰色)表示魔方内核.
 * </p>
 * <p>
 * 主要职责:
 * <ul>
 *   <li>根据 {@link Cubie} 的位置和朝向矩阵,在3D空间中正确定位自身</li>
 *   <li>为每个可见面创建带颜色材质的薄板(Box),并留出黑色边框间隙</li>
 *   <li>通过朝向矩阵将世界法向量反转到局部坐标系,确定当前显示的颜色</li>
 *   <li>提供 {@link #rebuild()} 方法在面旋转后重新同步颜色和朝向</li>
 * </ul>
 * </p>
 * <p>
 * <b>朝向映射原理</b>:魔方转动后,每个小方块的朝向矩阵 {@code orient} 发生变化.
 * 要确定某个世界方向(如+y)当前显示哪个局部面的颜色,需要将世界法向量
 * 通过 {@code orient^T} 反转到局部坐标系,再查 paint 表.
 * </p>
 *
 * @see Cubie 魔方小方块的数据模型
 * @see Cube3DView 管理所有 Cubie3D 的3D视图容器
 * @see Face 魔方面的方向枚举
 */
public class Cubie3D extends Group {

    /**
     * 未贴纸的内核颜色(深灰色).
     * <p>
     * 当某个面在 {@link Cubie#paint} 映射中没有对应的颜色条目时,
     * 使用此颜色作为默认值,表示该面是魔方内部不可见的面.
     * 取值为 {@code #2A2A2A}(深灰色).
     * </p>
     */
    private static final Color CORE_COLOR = Color.web("#2A2A2A");

    /**
     * 贴纸与 Box 边缘之间的间隙(模型单位).
     * <p>
     * 取值为 0.01,用于模拟真实魔方的黑色边框效果.
     * 贴纸的实际尺寸为 {@code 1.0 - 2 * GAP},即 0.98.
     * </p>
     */
    private static final double GAP = 0.01;

    /**
     * 3D面贴纸的厚度(模型单位).
     * <p>
     * 取值为 0.02,远小于宽高(约0.98),形成薄片效果.
     * 这使得贴纸看起来像是贴在方块表面的一层薄片.
     * </p>
     */
    private static final double THICKNESS = 0.02;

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
    private Box[] faceBoxes = new Box[6];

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
        rebuild();
    }

    /**
     * 将局部法向量转换为面键字符串.
     * <p>
     * 选择绝对值最大的分量确定主轴,根据正负号确定方向.
     * 例如:
     * <ul>
     *   <li>(0.9, 0.1, 0.1) → "x+"</li>
     *   <li>(0, -0.7, 0.7) → "z-"(因为 |az| > |ay|)</li>
     *   <li>(0, 0.7, 0.7) → "z+"(因为 |az| > |ay|,取第一个最大分量)</li>
     * </ul>
     * </p>
     *
     * @param v 局部坐标系中的法向量,不能为 {@code null}
     * @return 面键字符串,取值为 "x+", "x-", "y+", "y-", "z+", "z-" 之一
     */
    private static String vectorToLocalFaceKey(Vector3 v) {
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

        for (Face face : Face.values()) {
            // 获取该 Face 在模型空间中的法向量(如 y+ 对应 (0,1,0))
            double[] normal = face.modelNormal();
            Vector3 normalVec = new Vector3(normal[0], normal[1], normal[2]);

            // orient^T 将世界法向量反转变换到局部坐标系
            Matrix3 orientT = cubie.orient.transpose();
            Vector3 localNormal = orientT.applyTo(normalVec);

            // 将局部法向量转换为面键(如 "y+")
            String localKey = vectorToLocalFaceKey(localNormal);

            // 查 paint 表获取颜色,无贴纸则为内核色
            Color color = cubie.paint.containsKey(localKey)
                    ? cubie.paint.get(localKey).color
                    : CORE_COLOR;

            // 创建对应面的 Box 并添加到子节点
            Box box = createFaceBox(face, color);
            faceBoxes[face.ordinal()] = box;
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
        double size = 1.0 - 2 * GAP;
        Box box = new Box(size, size, THICKNESS);
        box.setMaterial(new PhongMaterial(color));

        // 根据面方向设置偏移:深度方向偏移 0.5(小方块半径)
        double offset = 0.5;
        Translate translate = new Translate(0, 0, 0);
        switch (face) {
            case F -> translate = new Translate(0, 0, offset);
            case B -> translate = new Translate(0, 0, -offset);
            case U -> {
                box = new Box(size, THICKNESS, size);
                box.setMaterial(new PhongMaterial(color));
                translate = new Translate(0, -offset, 0);
            }
            case D -> {
                box = new Box(size, THICKNESS, size);
                box.setMaterial(new PhongMaterial(color));
                translate = new Translate(0, offset, 0);
            }
            case R -> {
                box = new Box(THICKNESS, size, size);
                box.setMaterial(new PhongMaterial(color));
                translate = new Translate(offset, 0, 0);
            }
            case L -> {
                box = new Box(THICKNESS, size, size);
                box.setMaterial(new PhongMaterial(color));
                translate = new Translate(-offset, 0, 0);
            }
        }
        box.getTransforms().add(translate);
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
    private void updateTransform() {
        double scale = 1.0;
        // 构建平移变换
        Translate posTranslate = new Translate(
                cubie.pos[0] * scale,
                cubie.pos[1] * scale,
                cubie.pos[2] * scale
        );

        // 构建朝向旋转变换(从朝向矩阵转换为 JavaFX Affine)
        javafx.scene.transform.Affine orientAffine = new javafx.scene.transform.Affine(
                cubie.orient.m00, cubie.orient.m01, cubie.orient.m02, 0,
                cubie.orient.m10, cubie.orient.m11, cubie.orient.m12, 0,
                cubie.orient.m20, cubie.orient.m21, cubie.orient.m22, 0
        );

        getTransforms().setAll(posTranslate, orientAffine);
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
