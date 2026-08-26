package com.bingbaihanji.cube.engine;

import com.bingbaihanji.cube.model.Move;

import java.util.ArrayList;
import java.util.List;

public class MoveHistory {

    private final List<List<Move>> undoStack = new ArrayList<>();

    private final List<List<Move>> redoStack = new ArrayList<>();

    private final List<Move> allMoves = new ArrayList<>();

    public void record(Move move) {
        record(List.of(move));
    }

    public void record(List<Move> moves) {
        undoStack.add(List.copyOf(moves));
        redoStack.clear();
        allMoves.addAll(moves);
    }

    public List<Move> undo() {
        if (undoStack.isEmpty()) {
            return null;
        }
        List<Move> step = undoStack.removeLast();
        redoStack.add(step);
        for (int i = 0; i < step.size(); i++) {
            allMoves.removeLast();
        }
        List<Move> reversed = new ArrayList<>();
        for (int i = step.size() - 1; i >= 0; i--) {
            reversed.add(step.get(i).reverse());
        }
        return reversed;
    }

    public List<Move> redo() {
        if (redoStack.isEmpty()) {
            return null;
        }
        List<Move> step = redoStack.removeLast();
        undoStack.add(step);
        allMoves.addAll(step);
        return List.copyOf(step);
    }

    public boolean canUndo() {return !undoStack.isEmpty();}

    public boolean canRedo() {return !redoStack.isEmpty();}

    public List<Move> getAllMoves() {
        return List.copyOf(allMoves);
    }

    public void clear() {
        undoStack.clear();
        redoStack.clear();
        allMoves.clear();
    }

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
