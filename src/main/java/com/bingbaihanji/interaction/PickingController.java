package com.bingbaihanji.interaction;

import javafx.scene.paint.Color;
import javafx.scene.paint.Material;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.CullFace;
import javafx.scene.shape.DrawMode;
import javafx.scene.shape.MeshView;

/**
 * 3D 场景中 MeshView 对象的拾取与高亮控制器.
 * <p>
 * 管理 3D 场景中 {@link MeshView} 的选中状态,提供以下核心功能:
 * <ul>
 *   <li><b>选中高亮</b> — 点击 Mesh 时使用橙色 {@link PhongMaterial} 替换原始材质进行高亮显示</li>
 *   <li><b>线框模式切换</b> — 通过 Shift+左键 在实体模式和线框模式之间切换</li>
 *   <li><b>选中恢复</b> — 再次点击同一 Mesh 或点击空白处时还原原始材质和绘制模式</li>
 * </ul>
 * </p>
 *
 * <h3>状态管理</h3>
 * <p>
 * 同一时间仅允许选中一个 MeshView 对象.当点击新的 Mesh 时,
 * 先自动还原之前选中的 Mesh,再高亮新选中的对象.
 * </p>
 *
 * <h3>使用场景</h3>
 * <ul>
 *   <li>在 3D 魔方视图中选中并高亮显示单个 Cubie</li>
 *   <li>切换选中对象的线框/实体渲染模式以查看内部结构</li>
 *   <li>配合 {@link MouseInteraction} 处理鼠标点击事件实现拾取逻辑</li>
 * </ul>
 *
 * @author bingbaihanji
 * @see MouseInteraction 鼠标交互处理器,调用本类进行拾取操作
 */
public class PickingController {

    /**
     * 当前选中的 MeshView 引用.
     * <p>
     * 为 {@code null} 表示当前没有选中任何对象.
     * 同一时间仅有一个 Mesh 处于选中状态.
     * </p>
     */
    private MeshView pickedMesh;

    /**
     * 选中前保存的原始材质.
     * <p>
     * 用于在取消选中时还原 Mesh 的原始外观.
     * 在选中新 Mesh 时保存其当前材质引用.
     * </p>
     */
    private Material pickedOldMaterial;

    /**
     * 当前是否处于线框模式.
     * <p>
     * 仅对当前选中的 Mesh 生效.
     * 默认值为 {@code false}(实体模式).
     * </p>
     */
    private boolean pickedWireframe = false;

    /**
     * 选中前保存的原始绘制模式.
     * <p>
     * 记录 Mesh 在选中前是 {@link DrawMode#FILL}(实体)
     * 还是 {@link DrawMode#LINE}(线框),用于取消选中时还原.
     * </p>
     */
    private DrawMode pickedOldDrawMode;

    /**
     * 高亮显示被点击的 MeshView,或取消已选中 Mesh 的高亮.
     * <p>
     * 处理逻辑:
     * <ol>
     *   <li>如果点击的是当前已选中的 Mesh,则还原其原始状态(取消选中)</li>
     *   <li>如果点击的是新的 Mesh,先还原之前选中的 Mesh,再高亮新 Mesh</li>
     * </ol>
     * </p>
     *
     * <p>
     * 高亮效果使用 {@link Color#DARKORANGE} 橙色 {@link PhongMaterial},
     * 配合低反光和钝高光参数,避免产生刺眼的亮斑.
     * </p>
     *
     * @param mesh 被点击的目标 {@link MeshView} 对象,不能为 {@code null}
     */
    public void highlightPickedMesh(MeshView mesh) {

        // === 情况 1:再次点击同一个 Mesh → 还原 ===
        if (mesh == pickedMesh) {
            restorePickedMesh();
            return;
        }

        // === 情况 2:点了新的 Mesh,先还原旧的 ===
        restorePickedMesh();

        pickedMesh = mesh;
        pickedOldMaterial = mesh.getMaterial();
        pickedOldDrawMode = mesh.getDrawMode();
        pickedWireframe = false;

        // ===== 构建"选中态材质" =====
        PhongMaterial selectedMat = new PhongMaterial();

        // ① 纯选中色:完全去掉原有贴图与固有色
        selectedMat.setDiffuseColor(Color.DARKORANGE);

        // ② 极弱反光:只保留"轮廓存在感"
        selectedMat.setSpecularColor(Color.DARKORANGE.deriveColor(
                0,      // hue
                1.0,    // saturation
                0.6,    // brightness(刻意压暗)
                1.0     // opacity
        ));

        // ③ 钝高光,避免"亮斑"
        selectedMat.setSpecularPower(8);
        mesh.setMaterial(selectedMat);
    }


    /**
     * 恢复当前选中 Mesh 到选中前的原始状态.
     * <p>
     * 执行以下还原操作:
     * <ul>
     *   <li>还原原始材质 ({@link Material})</li>
     *   <li>还原原始绘制模式 ({@link DrawMode})</li>
     *   <li>重置缩放比例为 1.0</li>
     *   <li>恢复背面剔除为 {@link CullFace#BACK}</li>
     *   <li>清空所有选中状态字段</li>
     * </ul>
     * </p>
     *
     * <p>
     * 如果当前没有选中任何 Mesh(即 {@link #pickedMesh} 为 {@code null}),
     * 则此方法不执行任何操作.
     * </p>
     */
    public void restorePickedMesh() {

        if (pickedMesh == null) {
            return;
        }

        if (pickedOldMaterial != null) {
            pickedMesh.setMaterial(pickedOldMaterial);
        }

        if (pickedOldDrawMode != null) {
            pickedMesh.setDrawMode(pickedOldDrawMode);
        }

        // 恢复缩放
        pickedMesh.setScaleX(1.0);
        pickedMesh.setScaleY(1.0);
        pickedMesh.setScaleZ(1.0);

        // 恢复背面剔除
        pickedMesh.setCullFace(CullFace.BACK);

        pickedMesh = null;
        pickedOldMaterial = null;
        pickedOldDrawMode = null;
        pickedWireframe = false;
    }

    /**
     * 切换当前选中 Mesh 的线框/实体渲染模式.
     * <p>
     * 由 Shift+左键 触发.模式切换逻辑:
     * <ul>
     *   <li><b>实体 → 线框</b>:设置 {@link DrawMode#LINE} 并使用青色纯色材质,
     *       同时轻微放大(1.001 倍)以避免深度冲突(Z-fighting)</li>
     *   <li><b>线框 → 实体</b>:恢复原始 {@link DrawMode} 并重新应用高亮橙色材质</li>
     * </ul>
     * </p>
     *
     * <p>
     * 如果当前没有选中任何 Mesh,则此方法不执行任何操作.
     * </p>
     */
    public void togglePickedWireframe() {

        if (pickedMesh == null) {
            return;
        }

        if (!pickedWireframe) {

            // 进入线框模式
            pickedMesh.setDrawMode(DrawMode.LINE);
            pickedMesh.setCullFace(CullFace.NONE);

            // 用纯色材质,避免高光干扰
            pickedMesh.setMaterial(new PhongMaterial(Color.CYAN));

            // 轻微放大,避免深度冲突
            pickedMesh.setScaleX(1.001);
            pickedMesh.setScaleY(1.001);
            pickedMesh.setScaleZ(1.001);

            pickedWireframe = true;

        } else {

            // 还原实体模式,但保持高亮状态
            pickedMesh.setDrawMode(pickedOldDrawMode);
            pickedMesh.setCullFace(CullFace.BACK);

            // 恢复高亮材质(橙色),而不是原始材质
            PhongMaterial selectedMat = new PhongMaterial();
            selectedMat.setDiffuseColor(Color.DARKORANGE);
            selectedMat.setSpecularColor(Color.DARKORANGE.deriveColor(
                    0,      // hue
                    1.0,    // saturation
                    0.6,    // brightness
                    1.0     // opacity
            ));
            selectedMat.setSpecularPower(8);
            pickedMesh.setMaterial(selectedMat);

            pickedMesh.setScaleX(1.0);
            pickedMesh.setScaleY(1.0);
            pickedMesh.setScaleZ(1.0);

            pickedWireframe = false;
        }
    }

}
