package com.bingbaihanji.cube.model;

public class Move {

    public final Face face;

    public final boolean ccw;

    public final int count;

    public Move(Face face, boolean ccw, int count) {
        this.face = face;
        this.ccw = ccw;
        this.count = count;
    }

    public Move(Face face, boolean ccw) {
        this(face, ccw, 1);
    }

    public Move reverse() {
        if (count == 2) {
            return new Move(face, ccw, 2);
        }
        return new Move(face, !ccw, count);
    }

    public String toNotation() {
        String base = face.notation;
        if (count == 2) {
            return base + "2";
        }
        if (ccw) {
            return base + "'";
        }
        return base;
    }

    @Override
    public String toString() {
        return toNotation();
    }
}
