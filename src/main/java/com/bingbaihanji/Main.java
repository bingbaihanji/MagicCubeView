package com.bingbaihanji;

import com.bingbaihanji.cube.CubeApp;
import javafx.application.Application;

/**
 * 应用程序启动入口.
 * <p>
 * 通过 {@link Application#launch(Class, String...)} 启动 JavaFX 应用程序.
 * 实际的应用初始化逻辑在 {@link CubeApp#start(javafx.stage.Stage)} 中完成.
 * </p>
 *
 * @author 冰白寒祭
 * @see CubeApp JavaFX 应用主类
 */
public class Main {

    /**
     * 程序主入口方法.
     *
     * @param args 命令行参数(传递给 JavaFX 框架)
     */
    public static void main(String[] args) {
        Application.launch(CubeApp.class, args);
    }
}
