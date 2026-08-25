package com.bingbaihanji.cube.model;

import com.bingbaihanji.matrix.Matrix3;
import java.util.HashMap;
import java.util.Map;

public class Cubie {
    public int[] pos;
    public Matrix3 orient;
    public Map<String, Face> paint;

    public Cubie(int x, int y, int z) {
        this.pos = new int[]{x, y, z};
        this.orient = new Matrix3();
        this.paint = new HashMap<>();
        initPaint();
    }

    private void initPaint() {
        if (pos[0] ==  1) paint.put("x+", Face.R);
        if (pos[0] == -1) paint.put("x-", Face.L);
        if (pos[1] ==  1) paint.put("y+", Face.U);
        if (pos[1] == -1) paint.put("y-", Face.D);
        if (pos[2] ==  1) paint.put("z+", Face.F);
        if (pos[2] == -1) paint.put("z-", Face.B);
    }

    public Cubie copy() {
        Cubie c = new Cubie(pos[0], pos[1], pos[2]);
        c.orient = new Matrix3(
            orient.m00, orient.m01, orient.m02,
            orient.m10, orient.m11, orient.m12,
            orient.m20, orient.m21, orient.m22
        );
        c.paint = new HashMap<>(this.paint);
        return c;
    }
}
