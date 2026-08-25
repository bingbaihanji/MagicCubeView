package com.bingbaihanji.cube.view3d;

import com.bingbaihanji.cube.model.CubeModel;
import com.bingbaihanji.cube.model.Move;

import java.util.function.Consumer;

/**
 * Stub for FaceDragHandler (Task 6).
 * Full implementation will handle mouse-drag face rotation detection and animation.
 */
public class FaceDragHandler {

    private final Cube3DView cube3DView;
    private final CubeModel model;
    private Consumer<Move> onMoveTriggered;

    public FaceDragHandler(Cube3DView cube3DView, CubeModel model) {
        this.cube3DView = cube3DView;
        this.model = model;
    }

    public void setOnMoveTriggered(Consumer<Move> callback) {
        this.onMoveTriggered = callback;
    }
}
