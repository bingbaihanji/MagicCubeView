package com.bingbaihanji.cube.engine;

import com.bingbaihanji.cube.model.CubeModel;
import com.bingbaihanji.cube.model.Move;
import com.bingbaihanji.cube.view3d.Cube3DView;
import javafx.application.Platform;

import java.util.List;
import java.util.function.Consumer;

/**
 * 操作引擎:协调魔方模型,3D 视图与操作历史之间的联动.
 * <p>
 * 职责:
 * <ul>
 *   <li>接收外部操作请求(面旋转,打乱,撤销,重置等)</li>
 *   <li>驱动 3D 动画播放,等待动画完成后更新模型状态</li>
 *   <li>通过回调通知 2D 视图刷新(同心圆/十字展开)</li>
 *   <li>管理操作历史(撤销/重做)</li>
 * </ul>
 * <p>
 * 事件回调:
 * <ul>
 *   <li>{@code onMoveStarted} — 动画开始前触发,用于启动 2D 同心圆飞行动画</li>
 *   <li>{@code onMoveCompleted} — 模型更新 + 动画完成后触发,用于结束 2D 动画</li>
 *   <li>{@code onViewRefreshNeeded} — 模型状态变更后触发,用于重绘十字展开图</li>
 * </ul>
 *
 * @author bingbaihanji
 * @see CubeModel
 * @see Cube3DView
 * @see MoveHistory
 */
public class MoveEngine {

    /** 魔方状态模型(27 个 cubie 的位置,朝向,贴纸) */
    private final CubeModel model;

    /** 3D 视图,负责渲染与动画播放 */
    private final Cube3DView cube3DView;

    /** 操作历史栈,支持撤销与重做 */
    private final MoveHistory history;

    /** 视图刷新回调(模型更新后重绘十字展开图) */
    private Runnable onViewRefreshNeeded;

    /** 操作开始回调(动画播放前触发,用于启动 2D 飞行动画) */
    private Consumer<Move> onMoveStarted;

    /** 操作完成回调(模型更新 + 动画结束后触发,用于结束 2D 动画) */
    private Runnable onMoveCompleted;

    /**
     * 创建操作引擎,绑定魔方模型与 3D 视图.
     *
     * @param model      魔方状态模型,不能为 {@code null}
     * @param cube3DView 3D 视图,负责渲染与动画播放,不能为 {@code null}
     * @throws IllegalArgumentException 如果任一参数为 {@code null}
     */
    public MoveEngine(CubeModel model, Cube3DView cube3DView) {
        this.model = model;
        this.cube3DView = cube3DView;
        this.history = new MoveHistory();
    }

    /**
     * 设置视图刷新回调,模型状态变更后调用(用于重绘十字展开图).
     *
     * @param callback 刷新回调,可为 {@code null} 表示取消回调
     */
    public void setOnViewRefreshNeeded(Runnable callback) {
        this.onViewRefreshNeeded = callback;
    }

    /**
     * 设置操作开始回调,3D 动画播放前调用(用于启动 2D 同心圆飞行动画).
     *
     * @param callback 操作开始回调,接收当前操作的 Move 对象,可为 {@code null}
     */
    public void setOnMoveStarted(Consumer<Move> callback) {
        this.onMoveStarted = callback;
    }

    /**
     * 设置操作完成回调,模型更新 + 动画结束后调用(用于结束 2D 动画并重绘).
     *
     * @param callback 操作完成回调,可为 {@code null} 表示取消回调
     */
    public void setOnMoveCompleted(Runnable callback) {
        this.onMoveCompleted = callback;
    }

    /**
     * 执行单次面旋转操作(默认记录到历史).
     * <p>
     * 等价于 {@code executeMove(move, true)}.
     *
     * @param move 操作对象(包含旋转面,方向,次数),不能为 {@code null}
     */
    public void executeMove(Move move) {
        executeMove(move, true);
    }

    /**
     * 执行单次面旋转操作.
     * <p>
     * 执行流程:触发动画 → 动画完成后更新模型 → 记录历史 → 刷新视图.
     * 如果当前正在播放动画,则忽略本次请求.
     *
     * @param move   操作对象(包含旋转面,方向,次数),不能为 {@code null}
     * @param record 是否记录到操作历史;{@code true} 表示记录(可用于撤销),
     *               {@code false} 表示不记录(如撤销操作的反向回放)
     */
    public void executeMove(Move move, boolean record) {
        if (cube3DView.isAnimating()) {
            return;
        }

        // 通知 2D 视图开始飞行动画
        if (onMoveStarted != null) {
            onMoveStarted.accept(move);
        }

        // 播放 3D 动画,完成后更新模型并刷新视图
        cube3DView.animateMove(move, () -> {
            if (record) {
                history.record(move);
            }
            refreshViews();
            if (onMoveCompleted != null) {
                onMoveCompleted.run();
            }
        });
    }

    /**
     * 按顺序执行一组操作(默认记录到历史).
     * <p>
     * 每个操作依次播放动画,前一个完成后才开始下一个.
     * 等价于 {@code executeSequence(moves, true)}.
     *
     * @param moves 操作列表,不能为 {@code null}
     */
    public void executeSequence(List<Move> moves) {
        executeSequence(moves, true);
    }

    /**
     * 按顺序执行一组操作.
     * <p>
     * 采用递归方式实现串行动画:当前操作动画完成后,在回调中递归执行下一个操作.
     * 全部完成后将整批操作记录到历史.
     *
     * @param moves  操作列表,不能为 {@code null}
     * @param record 是否记录到操作历史;{@code true} 表示记录,
     *               {@code false} 表示不记录(如撤销的反向操作)
     */
    public void executeSequence(List<Move> moves, boolean record) {
        if (moves.isEmpty()) {
            return;
        }
        executeSequenceRecursive(moves, 0, record ? moves : null);
    }

    /**
     * 递归执行操作序列中的第 index 个操作.
     * <p>
     * 当前操作动画完成后,在回调中递归调用自身执行下一个操作,
     * 实现"串行动画"效果.全部完成后将整批操作记录到历史.
     *
     * @param moves        操作列表,不能为 {@code null}
     * @param index        当前执行到的索引,从 {@code 0} 开始
     * @param recordMoves  非 {@code null} 时记录到历史;
     *                     {@code null} 表示不记录(如撤销的反向操作)
     */
    private void executeSequenceRecursive(List<Move> moves, int index, List<Move> recordMoves) {
        if (index >= moves.size()) {
            if (recordMoves != null) {
                history.record(recordMoves);
            }
            refreshViews();
            return;
        }
        Move move = moves.get(index);
        // 通知 2D 视图开始飞行动画
        if (onMoveStarted != null) {
            onMoveStarted.accept(move);
        }
        // 当前操作动画完成后,递归执行下一个
        cube3DView.animateMove(move, () ->
                executeSequenceRecursive(moves, index + 1, recordMoves));
    }

    /**
     * 打乱魔方:生成随机操作序列,直接应用到模型(无动画),记录到历史.
     *
     * @param moveCount 随机操作次数,必须为正数
     */
    public void scramble(int moveCount) {
        List<Move> moves = model.scramble(moveCount);
        history.record(moves);
        cube3DView.refreshFromModel();
        refreshViews();
    }

    /**
     * 撤销上一步操作.
     * <p>
     * 从历史栈弹出最近一批操作,生成反向操作序列并播放动画.
     * 如果正在播放动画或没有可撤销的操作,则忽略.
     */
    public void undo() {
        if (!history.canUndo() || cube3DView.isAnimating()) {
            return;
        }
        List<Move> reversed = history.undo();
        if (reversed != null) {
            // 反向操作不记录到历史(避免重复撤销)
            executeSequenceRecursive(reversed, 0, null);
        }
    }

    /**
     * 重做上一步被撤销的操作.
     * <p>
     * 从重做栈弹出操作并播放动画.
     * 如果正在播放动画或没有可重做的操作,则忽略.
     */
    public void redo() {
        if (!history.canRedo() || cube3DView.isAnimating()) {
            return;
        }
        List<Move> moves = history.redo();
        if (moves != null) {
            // 重做操作不记录到历史(已经在 redo 时恢复了)
            executeSequenceRecursive(moves, 0, null);
        }
    }

    /**
     * 重置魔方到初始状态:清空模型,清空历史,重建 3D 视图,刷新 2D 视图.
     */
    public void reset() {
        model.reset();
        history.clear();
        cube3DView.rebuildFromModel();
        refreshViews();
    }

    /**
     * 刷新 2D 视图(在 JavaFX 应用线程中执行).
     * <p>
     * 使用 Platform.runLater 确保在 FX 线程中回调,
     * 避免在动画回调线程中直接操作 UI.
     */
    public void refreshViews() {
        if (onViewRefreshNeeded != null) {
            Platform.runLater(onViewRefreshNeeded);
        }
    }

    /**
     * 获取操作历史(用于导出步骤等场景).
     *
     * @return 操作历史管理器实例,不会返回 {@code null}
     */
    public MoveHistory getHistory() {return history;}

    /**
     * 获取魔方状态模型.
     *
     * @return 魔方状态模型实例,不会返回 {@code null}
     */
    public CubeModel getModel() {return model;}
}
