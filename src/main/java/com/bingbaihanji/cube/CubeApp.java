package com.bingbaihanji.cube;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.layout.BorderPane;
import javafx.stage.Stage;

import java.util.Objects;

/**
 * 魔方模拟器的 JavaFX 应用程序入口.
 * <p>
 * 继承自 {@link Application},负责初始化主窗口,创建控制器,
 * 加载主题样式并显示界面.启动后可通过键盘快捷键和鼠标交互操作魔方.
 * </p>
 *
 * <h3>主要职责</h3>
 * <ul>
 *   <li>创建主窗口 {@link Stage} 并设置窗口标题和尺寸</li>
 *   <li>实例化 {@link CubeController} 并委托其构建完整的 UI 布局</li>
 *   <li>加载 {@code /css/theme.css} 深色主题样式表</li>
 *   <li>将键盘快捷键绑定到场景中</li>
 * </ul>
 *
 * <h3>使用场景</h3>
 * <ul>
 *   <li>通过 {@link Main} 类的 {@code main} 方法间接启动</li>
 *   <li>可直接在 IDE 中运行此类启动应用程序</li>
 * </ul>
 *
 * @author 冰白寒祭
 * @see CubeController 控制器,负责构建 UI 和处理交互逻辑
 * @see Main 应用程序主入口
 */
public class CubeApp extends Application {

    /**
     * 默认窗口宽度(像素)
     */
    private static final double DEFAULT_WIDTH = 1200;

    /**
     * 默认窗口高度(像素)
     */
    private static final double DEFAULT_HEIGHT = 800;

    /**
     * JavaFX 应用程序入口方法.
     * <p>
     * 创建主窗口并初始化以下组件:
     * <ul>
     *   <li>{@link CubeController} — 负责构建整个 UI 布局</li>
     *   <li>主题样式表 {@code /css/theme.css} — 提供深色主题视觉效果</li>
     *   <li>键盘快捷键 — 绑定到场景中用于快速操作</li>
     * </ul>
     * </p>
     *
     * @param primaryStage JavaFX 主舞台窗口,由框架自动注入
     */
    @Override
    public void start(Stage primaryStage) {
        CubeController controller = new CubeController(primaryStage);
        BorderPane root = controller.buildUI();

        Scene scene = new Scene(root, DEFAULT_WIDTH, DEFAULT_HEIGHT);
        scene.getStylesheets().add(Objects.requireNonNull(getClass().getResource("/css/theme.css")).toExternalForm());

        controller.attachKeyboardShortcuts(scene);

        primaryStage.setTitle("魔方模拟器 - MagicCubeView");
        primaryStage.setScene(scene);
        primaryStage.show();
    }
}
