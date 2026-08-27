package com.bingbaihanji.cube;

import com.bingbaihanji.camera.ViewPreset;
import com.bingbaihanji.cube.engine.MoveEngine;
import com.bingbaihanji.cube.model.CubeModel;
import com.bingbaihanji.cube.model.Face;
import com.bingbaihanji.cube.model.Move;
import com.bingbaihanji.cube.view2d.ConcentricCirclesView;
import com.bingbaihanji.cube.view2d.CrossNetView;
import com.bingbaihanji.cube.view3d.Cube3DView;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.control.RadioMenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.SplitPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.ToolBar;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 魔方应用主控制器.
 * <p>
 * 作为整个应用程序的核心协调者,负责:
 * <ul>
 *   <li>构建完整的 UI 布局(菜单栏,3D 视口,2D 视图,控制面板,状态栏)</li>
 *   <li>协调 3D 视图({@link Cube3DView}),2D 视图({@link CrossNetView} / {@link ConcentricCirclesView})
 *       和数据模型({@link CubeModel})之间的交互</li>
 *   <li>处理键盘快捷键和菜单操作</li>
 *   <li>管理魔方操作引擎({@link MoveEngine})的生命周期</li>
 * </ul>
 * </p>
 *
 * <h3>UI 布局结构</h3>
 * <pre>
 * BorderPane
 * ├── Top:    MenuBar (操作/编辑/视图/工具)
 * ├── Center: SplitPane
 * │   ├── Left:  3D 视口 (SubScene + 坐标轴)
 * │   └── Right: 2D 视图面板 (工具栏 + 视图 + 控制面板)
 * └── Bottom: StatusBar
 * </pre>
 *
 * <h3>键盘快捷键</h3>
 * <table border="1">
 *   <tr><th>按键</th><th>功能</th></tr>
 *   <tr><td>U/D/F/B/R/L</td><td>顺时针旋转对应面</td></tr>
 *   <tr><td>Shift + U/D/F/B/R/L</td><td>逆时针旋转对应面</td></tr>
 *   <tr><td>Ctrl+Z</td><td>撤销</td></tr>
 *   <tr><td>Ctrl+Y</td><td>重做</td></tr>
 *   <tr><td>Ctrl+S</td><td>打乱</td></tr>
 * </table>
 *
 * @author bingbaihanji
 * @see CubeApp 应用程序入口
 * @see MoveEngine 魔方操作引擎
 * @see Cube3DView 3D 视图
 * @see CrossNetView 十字展开 2D 视图
 * @see ConcentricCirclesView 同心圆 2D 视图
 */
public class CubeController {

    /**
     * JavaFX 主舞台窗口.
     * <p>
     * 用于显示对话框(文件选择器)和截图操作.
     * </p>
     */
    private final Stage stage;

    /**
     * 魔方数据模型.
     * <p>
     * 存储魔方的当前状态,所有视图和操作引擎共享此模型.
     * </p>
     */
    private final CubeModel model;

    /**
     * 3D 魔方视图.
     * <p>
     * 使用 JavaFX 3D 渲染的魔方立体视图.
     * </p>
     */
    private final Cube3DView cube3DView;

    /**
     * 十字展开 2D 视图.
     * <p>
     * 以经典十字形布局展示魔方六个面的状态.
     * </p>
     */
    private final CrossNetView crossNetView;

    /**
     * 同心圆 2D 视图.
     * <p>
     * 以同心圆布局展示魔方六个面的状态,支持旋转动画.
     * </p>
     */
    private final ConcentricCirclesView circlesView;

    /**
     * 魔方操作引擎.
     * <p>
     * 负责执行魔方操作,管理操作历史(撤销/重做),
     * 协调动画播放和模型更新.
     * </p>
     */
    private final MoveEngine engine;

    /**
     * 2D 视图容器.
     * <p>
     * 使用 {@link StackPane} 切换显示十字展开或同心圆视图.
     * </p>
     */
    private StackPane view2DContainer;

    /**
     * 当前是否显示十字展开视图.
     * <p>
     * {@code true} 显示十字展开,{@code false} 显示同心圆.
     * 默认值为 {@code true}.
     * </p>
     */
    private boolean showCrossNet = true;

    /**
     * 状态栏左侧标签.
     * <p>
     * 显示当前操作状态信息(如旋转方向,导出结果等).
     * </p>
     */
    private Label statusLeft;

    /**
     * 状态栏右侧标签.
     * <p>
     * 显示快捷键提示或步数统计信息.
     * </p>
     */
    private Label statusRight;

    /**
     * 构造魔方控制器.
     * <p>
     * 初始化所有组件(模型,3D 视图,2D 视图,操作引擎)
     * 并建立组件之间的交互绑定.
     * </p>
     *
     * @param stage JavaFX 主舞台窗口,用于对话框显示和截图
     */
    public CubeController(Stage stage) {
        this.stage = stage;
        this.model = new CubeModel();
        this.cube3DView = new Cube3DView(model);
        this.crossNetView = new CrossNetView(model);
        this.circlesView = new ConcentricCirclesView(model);
        this.engine = new MoveEngine(model, cube3DView);
        init();
    }

    /**
     * 初始化组件之间的交互绑定.
     * <p>
     * 建立操作引擎与视图之间的回调关系:
     * <ul>
     *   <li>操作引擎完成移动后刷新十字展开视图</li>
     *   <li>操作开始时播放同心圆动画</li>
     *   <li>操作完成时完成同心圆动画并清理状态</li>
     *   <li>2D 视图点击事件转发给操作引擎执行面旋转</li>
     *   <li>3D 视图拖拽事件转发给操作引擎执行面旋转</li>
     * </ul>
     * </p>
     */
    private void init() {
        engine.setOnViewRefreshNeeded(() -> {
            crossNetView.draw();
        });
        engine.setOnMoveStarted(circlesView::animateMove);
        engine.setOnMoveCompleted(circlesView::finalizeAnimation);

        crossNetView.setOnFaceClicked(face -> engine.executeMove(new Move(face, false)));
        circlesView.setOnFaceClicked(face -> engine.executeMove(new Move(face, false)));

        cube3DView.getFaceDragHandler().setOnMoveTriggered(move -> engine.executeMove(move));
    }

    /**
     * 构建完整的 UI 布局.
     * <p>
     * 创建并组装以下 UI 组件:
     * <ul>
     *   <li>菜单栏(操作/编辑/视图/工具)</li>
     *   <li>分割面板(左侧 3D 视口 + 右侧 2D 视图面板)</li>
     *   <li>状态栏</li>
     * </ul>
     * 3D 视口包含 SubScene 和辅助坐标轴叠加层.
     * </p>
     *
     * @return 构建完成的 {@link BorderPane} 根节点,可直接设置为 Scene 的根
     */
    public BorderPane buildUI() {
        BorderPane root = new BorderPane();
        root.setTop(buildMenuBar());

        SplitPane splitPane = new SplitPane();
        splitPane.setDividerPositions(0.45);

        StackPane viewport3D = new StackPane(cube3DView.getSubScene(), cube3DView.getViewingAxes().getCanvas());
        StackPane.setAlignment(cube3DView.getViewingAxes().getCanvas(), javafx.geometry.Pos.TOP_LEFT);
        StackPane.setMargin(cube3DView.getViewingAxes().getCanvas(), new javafx.geometry.Insets(5));
        viewport3D.getStyleClass().add("viewport-3d");
        viewport3D.setMinWidth(400);

        VBox viewport2D = build2DPanel();
        viewport2D.setMinWidth(300);

        splitPane.getItems().addAll(viewport3D, viewport2D);
        root.setCenter(splitPane);
        root.setBottom(buildStatusBar());

        return root;
    }

    /**
     * 构建菜单栏.
     * <p>
     * 包含四个菜单:
     * <ul>
     *   <li><b>操作(O)</b> — 打乱(Ctrl+S),重置(Ctrl+R),退出</li>
     *   <li><b>编辑(E)</b> — 撤销(Ctrl+Z),重做(Ctrl+Y)</li>
     *   <li><b>视图(V)</b> — 3D 视角预设(前/后/左/右/上/下),2D 视图切换(十字展开/同心圆)</li>
     *   <li><b>工具(T)</b> — 导出步骤到文本文件,截取窗口截图</li>
     * </ul>
     * </p>
     *
     * @return 构建完成的 {@link MenuBar} 实例
     */
    private MenuBar buildMenuBar() {
        MenuBar menuBar = new MenuBar();

        Menu opMenu = new Menu("操作(O)");
        MenuItem scramble = new MenuItem("打乱    Ctrl+S");
        scramble.setOnAction(e -> engine.scramble(16));
        MenuItem resetItem = new MenuItem("重置    Ctrl+R");
        resetItem.setOnAction(e -> engine.reset());
        MenuItem exit = new MenuItem("退出");
        exit.setOnAction(e -> stage.close());
        opMenu.getItems().addAll(scramble, resetItem, new SeparatorMenuItem(), exit);

        Menu editMenu = new Menu("编辑(E)");
        MenuItem undo = new MenuItem("撤销    Ctrl+Z");
        undo.setOnAction(e -> engine.undo());
        MenuItem redo = new MenuItem("重做    Ctrl+Y");
        redo.setOnAction(e -> engine.redo());
        editMenu.getItems().addAll(undo, redo);

        Menu viewMenu = new Menu("视图(V)");
        Menu presets = new Menu("3D视角");
        for (ViewPreset preset : ViewPreset.values()) {
            MenuItem item = new MenuItem(preset.name());
            item.setOnAction(e -> cube3DView.setViewPreset(preset));
            presets.getItems().add(item);
        }
        RadioMenuItem crossItem = new RadioMenuItem("十字展开");
        RadioMenuItem circlesItem = new RadioMenuItem("同心圆");
        crossItem.setSelected(true);
        ToggleGroup tg2d = new ToggleGroup();
        crossItem.setToggleGroup(tg2d);
        circlesItem.setToggleGroup(tg2d);
        crossItem.setOnAction(e -> switch2DView(true));
        circlesItem.setOnAction(e -> switch2DView(false));
        viewMenu.getItems().addAll(presets, new SeparatorMenuItem(), crossItem, circlesItem);

        Menu toolsMenu = new Menu("工具(T)");
        MenuItem export = new MenuItem("导出步骤");
        export.setOnAction(e -> exportSteps());
        MenuItem screenshot = new MenuItem("截图");
        screenshot.setOnAction(e -> takeScreenshot());
        toolsMenu.getItems().addAll(export, screenshot);

        menuBar.getMenus().addAll(opMenu, editMenu, viewMenu, toolsMenu);
        return menuBar;
    }

    /**
     * 构建 2D 视图面板.
     * <p>
     * 包含工具栏(十字展开/同心圆切换按钮),2D 视图容器和面旋转控制面板.
     * 视图容器使用 {@link StackPane} 在两种 2D 视图之间切换.
     * </p>
     *
     * @return 构建完成的 {@link VBox} 面板
     */
    private VBox build2DPanel() {
        VBox box = new VBox(4);
        ToolBar toolbar = new ToolBar();
        ToggleButton crossBtn = new ToggleButton("十字展开");
        ToggleButton circlesBtn = new ToggleButton("同心圆");
        crossBtn.setSelected(true);
        ToggleGroup tg = new ToggleGroup();
        crossBtn.setToggleGroup(tg);
        circlesBtn.setToggleGroup(tg);
        crossBtn.setOnAction(e -> switch2DView(true));
        circlesBtn.setOnAction(e -> switch2DView(false));
        toolbar.getItems().addAll(crossBtn, circlesBtn);

        view2DContainer = new StackPane(crossNetView);
        view2DContainer.getStyleClass().add("viewport-2d");
        VBox.setVgrow(view2DContainer, Priority.ALWAYS);

        VBox controlPanel = buildFaceControlPanel();

        HBox content = new HBox(4);
        HBox.setHgrow(view2DContainer, Priority.ALWAYS);
        content.getChildren().addAll(view2DContainer, controlPanel);

        box.getChildren().addAll(toolbar, content);
        VBox.setVgrow(content, Priority.ALWAYS);
        return box;
    }

    /**
     * 构建面旋转控制面板.
     * <p>
     * 为每个面提供顺时针({@code ↻})和逆时针({@code ↺})旋转按钮,
     * 按 U/D,F/B,L/R 分组显示,并用对应颜色标注面名称:
     * <ul>
     *   <li>U(白色) / D(黄色)</li>
     *   <li>F(绿色) / B(蓝色)</li>
     *   <li>L(橙色) / R(红色)</li>
     * </ul>
     * </p>
     *
     * @return 构建完成的 {@link VBox} 控制面板
     */
    private VBox buildFaceControlPanel() {
        VBox panel = new VBox(8);
        panel.setPadding(new Insets(8));
        panel.setStyle("-fx-background-color: #333333; -fx-background-radius: 4;");
        panel.setMinWidth(130);
        panel.setMaxWidth(130);

        Label title = new Label("面旋转控制");
        title.setStyle("-fx-text-fill: white; -fx-font-weight: bold; -fx-font-size: 13;");
        panel.getChildren().add(title);

        Face[][] rows = {{Face.U, Face.D}, {Face.F, Face.B}, {Face.L, Face.R}};
        String[][] rowColors = {{"#F5F5F5", "#F7D000"}, {"#1FAA4A", "#1E6FD6"}, {"#FF7A1A", "#D92121"}};

        for (int r = 0; r < rows.length; r++) {
            for (int f = 0; f < 2; f++) {
                Face face = rows[r][f];
                String color = rowColors[r][f];

                javafx.scene.layout.HBox row = new javafx.scene.layout.HBox(4);
                row.setAlignment(javafx.geometry.Pos.CENTER_LEFT);

                Label faceLabel = new Label(face.notation);
                faceLabel.setStyle("-fx-text-fill: " + color + "; -fx-font-weight: bold; -fx-font-size: 14;");
                faceLabel.setMinWidth(22);

                Button ccwBtn = new Button("↺");
                ccwBtn.setStyle("-fx-font-size: 14; -fx-padding: 1 6; -fx-background-color: #4a4a4a; -fx-text-fill: white; -fx-background-radius: 3;");
                ccwBtn.setOnAction(e -> engine.executeMove(new Move(face, true)));

                Button cwBtn = new Button("↻");
                cwBtn.setStyle("-fx-font-size: 14; -fx-padding: 1 6; -fx-background-color: #4a4a4a; -fx-text-fill: white; -fx-background-radius: 3;");
                cwBtn.setOnAction(e -> engine.executeMove(new Move(face, false)));

                row.getChildren().addAll(faceLabel, ccwBtn, cwBtn);
                panel.getChildren().add(row);
            }
        }

        return panel;
    }

    /**
     * 构建状态栏.
     * <p>
     * 左侧显示当前操作状态(如旋转方向,导出结果等),
     * 右侧显示快捷键提示信息.
     * </p>
     *
     * @return 构建完成的 {@link HBox} 状态栏
     */
    private HBox buildStatusBar() {
        statusLeft = new Label("就绪");
        statusRight = new Label("U/D/F/B/L/R 旋转面 | Shift=逆时针");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox bar = new HBox(10, statusLeft, spacer, statusRight);
        bar.getStyleClass().add("status-bar");
        return bar;
    }

    /**
     * 切换 2D 视图类型.
     * <p>
     * 清空视图容器并添加对应的视图节点.
     * </p>
     *
     * @param showCross {@code true} 显示十字展开视图;{@code false} 显示同心圆视图
     */
    private void switch2DView(boolean showCross) {
        this.showCrossNet = showCross;
        view2DContainer.getChildren().clear();
        view2DContainer.getChildren().add(showCross ? crossNetView : circlesView);
    }

    /**
     * 将键盘快捷键绑定到指定场景.
     * <p>
     * 支持的快捷键:
     * <ul>
     *   <li>U/D/F/B/R/L — 顺时针旋转对应面</li>
     *   <li>Shift + 上述按键 — 逆时针旋转</li>
     *   <li>Ctrl+Z — 撤销上一步操作</li>
     *   <li>Ctrl+Y — 重做上一步撤销</li>
     *   <li>Ctrl+S — 随机打乱(16 步)</li>
     * </ul>
     * 在 3D 动画播放期间,所有键盘操作会被忽略.
     * </p>
     *
     * @param scene 目标场景,快捷键事件过滤器将添加到此场景
     */
    public void attachKeyboardShortcuts(Scene scene) {
        scene.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (cube3DView.isAnimating()) {
                return;
            }

            Face face = null;
            boolean shift = e.isShiftDown();

            if (e.getCode() == KeyCode.U) {
                face = Face.U;
            } else if (e.getCode() == KeyCode.D) {
                face = Face.D;
            } else if (e.getCode() == KeyCode.F) {
                face = Face.F;
            } else if (e.getCode() == KeyCode.B) {
                face = Face.B;
            } else if (e.getCode() == KeyCode.R) {
                face = Face.R;
            } else if (e.getCode() == KeyCode.L) {
                face = Face.L;
            }

            if (face != null) {
                engine.executeMove(new Move(face, shift));
                statusLeft.setText("旋转 " + face.notation + (shift ? " 逆时针" : " 顺时针"));
                e.consume();
                return;
            }

            if (e.getCode() == KeyCode.Z && e.isControlDown()) {
                engine.undo();
                e.consume();
            } else if (e.getCode() == KeyCode.Y && e.isControlDown()) {
                engine.redo();
                e.consume();
            } else if (e.getCode() == KeyCode.S && e.isControlDown()) {
                engine.scramble(16);
                e.consume();
            }
        });
    }

    /**
     * 导出操作步骤到文本文件.
     * <p>
     * 弹出文件选择对话框,将操作历史以标准魔方记号法导出.
     * 文件内容包含总步数和操作序列.
     * 文件名格式: {@code rubik_moves_yyyyMMdd_HHmmss.txt}
     * </p>
     *
     * <p>
     * 导出成功时在状态栏显示文件名,失败时显示错误信息.
     * </p>
     */
    private void exportSteps() {
        FileChooser fc = new FileChooser();
        fc.setTitle("导出操作步骤");
        fc.setInitialFileName("rubik_moves_" +
                LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")) + ".txt");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("文本文件", "*.txt"));
        File file = fc.showSaveDialog(stage);
        if (file != null) {
            try (FileWriter fw = new FileWriter(file)) {
                String notation = engine.getHistory().toNotation();
                int total = engine.getHistory().getAllMoves().size();
                fw.write("魔方操作步骤\n");
                fw.write("============\n");
                fw.write("总步数: " + total + "\n\n");
                fw.write(notation + "\n");
                statusLeft.setText("已导出到: " + file.getName());
            } catch (IOException ex) {
                statusLeft.setText("导出失败: " + ex.getMessage());
            }
        }
    }

    /**
     * 截取当前窗口截图并保存为 PNG 文件.
     * <p>
     * 弹出文件选择对话框,将当前场景快照保存为图片.
     * 文件名格式: {@code rubik_yyyyMMdd_HHmmss.png}
     * </p>
     *
     * <p>
     * 保存成功时在状态栏显示文件名,失败时显示错误信息.
     * </p>
     */
    private void takeScreenshot() {
        FileChooser fc = new FileChooser();
        fc.setTitle("保存截图");
        fc.setInitialFileName("rubik_" +
                LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")) + ".png");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("PNG 图片", "*.png"));
        File file = fc.showSaveDialog(stage);
        if (file != null) {
            javafx.scene.image.WritableImage img = stage.getScene().snapshot(null);
            try {
                javax.imageio.ImageIO.write(
                        javafx.embed.swing.SwingFXUtils.fromFXImage(img, null),
                        "png", file);
                statusLeft.setText("截图已保存: " + file.getName());
            } catch (IOException ex) {
                statusLeft.setText("截图失败: " + ex.getMessage());
            }
        }
    }
}
