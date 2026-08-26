package com.bingbaihanji.cube;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.layout.BorderPane;
import javafx.stage.Stage;

import java.util.Objects;

public class CubeApp extends Application {

    @Override
    public void start(Stage primaryStage) {
        CubeController controller = new CubeController(primaryStage);
        BorderPane root = controller.buildUI();

        Scene scene = new Scene(root, 1200, 800);
        scene.getStylesheets().add(Objects.requireNonNull(getClass().getResource("/css/theme.css")).toExternalForm());

        controller.attachKeyboardShortcuts(scene);

        primaryStage.setTitle("魔方模拟器 - MagicCubeView");
        primaryStage.setScene(scene);
        primaryStage.show();
    }
}
