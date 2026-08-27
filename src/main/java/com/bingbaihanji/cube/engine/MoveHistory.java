package com.bingbaihanji.cube.engine;

import com.bingbaihanji.cube.model.Move;

import java.util.ArrayList;
import java.util.List;

/**
 * 操作历史管理器:维护撤销栈与重做栈,支持多步撤销/重做.
 * <p>
 * 数据结构:
 * <ul>
 *   <li>撤销栈(undoStack)— 已执行的操作序列,每批操作作为一个元素</li>
 *   <li>重做栈(redoStack)— 被撤销的操作序列,撤销时压入,重做时弹出</li>
 *   <li>全量记录(allMoves)— 所有已执行操作的平铺列表,用于导出步骤</li>
 * </ul>
 * <p>
 * 新操作会清空重做栈(标准 undo/redo 行为).
 * <p>
 * 使用场景:
 * <ul>
 *   <li>魔方操作的撤销/重做功能</li>
 *   <li>操作步骤的导出与回放</li>
 *   <li>将操作序列转换为标准魔方记号(如 "R U R' U'")</li>
 * </ul>
 *
 * @author bingbaihanji
 * @see Move
 */
public class MoveHistory {

    /** 撤销栈:每个元素是一批连续操作(如单步或多步序列) */
    private final List<List<Move>> undoStack = new ArrayList<>();

    /** 重做栈:撤销时压入的操作,重做时弹出 */
    private final List<List<Move>> redoStack = new ArrayList<>();

    /** 全量操作记录(平铺列表),用于导出步骤和显示 */
    private final List<Move> allMoves = new ArrayList<>();

    /**
     * 记录单步操作到历史(内部转为列表委托处理).
     * <p>
     * 调用此方法等价于 {@code record(List.of(move))}.
     *
     * @param move 单个操作,不能为 {@code null}
     */
    public void record(Move move) {
        record(List.of(move));
    }

    /**
     * 记录一批操作到历史.
     * <p>
     * 新操作会清空重做栈(执行新操作后不能再重做之前的撤销).
     * 内部会复制一份存储,不受外部修改影响.
     *
     * @param moves 操作列表,不能为 {@code null}
     */
    public void record(List<Move> moves) {
        undoStack.add(List.copyOf(moves));
        redoStack.clear();
        allMoves.addAll(moves);
    }

    /**
     * 撤销最近一批操作.
     * <p>
     * 从撤销栈弹出并压入重做栈,同时从全量记录中移除,
     * 返回反向操作序列供引擎播放撤销动画.
     * 反向操作的生成规则:逆序 + 每个操作取反.
     *
     * @return 反向操作列表,如果无可撤销操作则返回 {@code null}
     */
    public List<Move> undo() {
        if (undoStack.isEmpty()) {
            return null;
        }
        // 从撤销栈弹出,压入重做栈
        List<Move> step = undoStack.removeLast();
        redoStack.add(step);
        // 从全量记录中移除这批操作
        for (int i = 0; i < step.size(); i++) {
            allMoves.removeLast();
        }
        // 生成反向操作序列(逆序 + 每个操作取反)
        List<Move> reversed = new ArrayList<>();
        for (int i = step.size() - 1; i >= 0; i--) {
            reversed.add(step.get(i).reverse());
        }
        return reversed;
    }

    /**
     * 重做上一步被撤销的操作.
     * <p>
     * 从重做栈弹出并压回撤销栈,返回原始操作序列供引擎播放重做动画.
     *
     * @return 原始操作列表(副本),如果无可重做操作则返回 {@code null}
     */
    public List<Move> redo() {
        if (redoStack.isEmpty()) {
            return null;
        }
        List<Move> step = redoStack.removeLast();
        undoStack.add(step);
        allMoves.addAll(step);
        return List.copyOf(step);
    }

    /**
     * 判断是否可以撤销(撤销栈非空).
     *
     * @return {@code true} 表示有可撤销的操作,{@code false} 表示历史为空
     */
    public boolean canUndo() {return !undoStack.isEmpty();}

    /**
     * 判断是否可以重做(重做栈非空).
     *
     * @return {@code true} 表示有可重做的操作,{@code false} 表示重做栈为空
     */
    public boolean canRedo() {return !redoStack.isEmpty();}

    /**
     * 获取所有已执行的操作(副本),用于导出步骤或显示.
     *
     * @return 全量操作列表的不可变副本,不会返回 {@code null}
     */
    public List<Move> getAllMoves() {
        return List.copyOf(allMoves);
    }

    /**
     * 清空所有历史记录(撤销栈,重做栈,全量记录).
     * <p>
     * 通常在魔方重置时调用.
     */
    public void clear() {
        undoStack.clear();
        redoStack.clear();
        allMoves.clear();
    }

    /**
     * 将所有操作转换为标准魔方记号字符串.
     * <p>
     * 格式示例:"R U R' U'",每个操作之间用空格分隔.
     * 遵循标准魔方记号规范:
     * <ul>
     *   <li>顺时针旋转:面字母(如 R,U,F)</li>
     *   <li>逆时针旋转:面字母加 '(如 R',U')</li>
     *   <li>180度旋转:面字母加 2(如 R2,U2)</li>
     * </ul>
     *
     * @return 记号字符串,如果无操作记录则返回空字符串
     */
    public String toNotation() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < allMoves.size(); i++) {
            if (i > 0) {
                sb.append(' ');
            }
            sb.append(allMoves.get(i).toNotation());
        }
        return sb.toString();
    }
}
