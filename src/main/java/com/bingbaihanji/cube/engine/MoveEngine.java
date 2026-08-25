package com.bingbaihanji.cube.engine;

import com.bingbaihanji.cube.model.CubeModel;
import com.bingbaihanji.cube.model.Move;
import com.bingbaihanji.cube.view3d.Cube3DView;
import javafx.application.Platform;

import java.util.List;

public class MoveEngine {
    private final CubeModel model;
    private final Cube3DView cube3DView;
    private final MoveHistory history;
    private Runnable onViewRefreshNeeded;

    public MoveEngine(CubeModel model, Cube3DView cube3DView) {
        this.model = model;
        this.cube3DView = cube3DView;
        this.history = new MoveHistory();
    }

    public void setOnViewRefreshNeeded(Runnable callback) {
        this.onViewRefreshNeeded = callback;
    }

    public void executeMove(Move move) {
        executeMove(move, true);
    }

    public void executeMove(Move move, boolean record) {
        if (cube3DView.isAnimating()) return;

        cube3DView.animateMove(move, () -> {
            if (record) history.record(move);
            refreshViews();
        });
    }

    public void executeSequence(List<Move> moves) {
        executeSequence(moves, true);
    }

    public void executeSequence(List<Move> moves, boolean record) {
        if (moves.isEmpty()) return;
        executeSequenceRecursive(moves, 0, record ? moves : null);
    }

    private void executeSequenceRecursive(List<Move> moves, int index, List<Move> recordMoves) {
        if (index >= moves.size()) {
            if (recordMoves != null) history.record(recordMoves);
            refreshViews();
            return;
        }
        cube3DView.animateMove(moves.get(index), () ->
            executeSequenceRecursive(moves, index + 1, recordMoves));
    }

    public void scramble(int moveCount) {
        List<Move> moves = model.scramble(moveCount);
        history.record(moves);
        cube3DView.refreshFromModel();
        refreshViews();
    }

    public void undo() {
        if (!history.canUndo() || cube3DView.isAnimating()) return;
        List<Move> reversed = history.undo();
        if (reversed != null) {
            executeSequenceRecursive(reversed, 0, null);
        }
    }

    public void redo() {
        if (!history.canRedo() || cube3DView.isAnimating()) return;
        List<Move> moves = history.redo();
        if (moves != null) {
            executeSequenceRecursive(moves, 0, null);
        }
    }

    public void reset() {
        model.reset();
        history.clear();
        cube3DView.refreshFromModel();
        refreshViews();
    }

    private void refreshViews() {
        if (onViewRefreshNeeded != null) Platform.runLater(onViewRefreshNeeded);
    }

    public MoveHistory getHistory() { return history; }
    public CubeModel getModel() { return model; }
}
