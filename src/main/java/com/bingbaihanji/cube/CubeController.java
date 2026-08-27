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
import javafx.scene.layout.GridPane;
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

public class CubeController {

    private final Stage stage;

    private final CubeModel model;

    private final Cube3DView cube3DView;

    private final CrossNetView crossNetView;

    private final ConcentricCirclesView circlesView;

    private final MoveEngine engine;

    private StackPane view2DContainer;

    private boolean showCrossNet = true;

    private Label statusLeft;

    private Label statusRight;

    public CubeController(Stage stage) {
        this.stage = stage;
        this.model = new CubeModel();
        this.cube3DView = new Cube3DView(model);
        this.crossNetView = new CrossNetView(model);
        this.circlesView = new ConcentricCirclesView(model);
        this.engine = new MoveEngine(model, cube3DView);
        init();
    }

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

    private HBox buildStatusBar() {
        statusLeft = new Label("就绪");
        statusRight = new Label("U/D/F/B/L/R 旋转面 | Shift=逆时针");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox bar = new HBox(10, statusLeft, spacer, statusRight);
        bar.getStyleClass().add("status-bar");
        return bar;
    }

    private void switch2DView(boolean showCross) {
        this.showCrossNet = showCross;
        view2DContainer.getChildren().clear();
        view2DContainer.getChildren().add(showCross ? crossNetView : circlesView);
    }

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
