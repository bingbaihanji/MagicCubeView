package com.bingbaihanji.cube.model;

import com.bingbaihanji.matrix.Matrix3;
import com.bingbaihanji.matrix.Vector3;

import java.util.ArrayList;
import java.util.List;

public class CubeModel {

    private static final double DEG_90 = Math.PI / 2.0;

    private static final Matrix3 ROT_X_CW = Matrix3.rotationX(DEG_90);

    private static final Matrix3 ROT_X_CCW = Matrix3.rotationX(-DEG_90);

    private static final Matrix3 ROT_Y_CW = Matrix3.rotationY(DEG_90);

    private static final Matrix3 ROT_Y_CCW = Matrix3.rotationY(-DEG_90);

    private static final Matrix3 ROT_Z_CW = Matrix3.rotationZ(DEG_90);

    private static final Matrix3 ROT_Z_CCW = Matrix3.rotationZ(-DEG_90);

    private final List<Cubie> cubies = new ArrayList<>();

    private final List<Runnable> listeners = new ArrayList<>();

    public CubeModel() {
        reset();
    }

    /** Create an independent model snapshot for visual previews and animations. */
    public CubeModel copy() {
        CubeModel copy = new CubeModel();
        copy.cubies.clear();
        for (Cubie cubie : cubies) {
            copy.cubies.add(cubie.copy());
        }
        return copy;
    }

    public void reset() {
        cubies.clear();
        for (int x = -1; x <= 1; x++) {
            for (int y = -1; y <= 1; y++) {
                for (int z = -1; z <= 1; z++) {
                    cubies.add(new Cubie(x, y, z));
                }
            }
        }
        notifyListeners();
    }

    public void addListener(Runnable listener) {
        listeners.add(listener);
    }

    private void notifyListeners() {
        for (Runnable r : listeners) {
            r.run();
        }
    }

    public void applyMove(Move move) {
        for (int i = 0; i < move.count; i++) {
            applySingleMove(move.face, move.ccw);
        }
        notifyListeners();
    }

    private void applySingleMove(Face face, boolean ccw) {
        Matrix3 rot = getRotationMatrix(face.axis, ccw, face.value);
        for (Cubie cubie : cubies) {
            if (cubie.pos[face.axis] == face.value) {
                int[] oldPos = cubie.pos.clone();
                Vector3 posVec = new Vector3(oldPos[0], oldPos[1], oldPos[2]);
                Vector3 newPos = rot.applyTo(posVec);
                cubie.pos[0] = (int) Math.round(newPos.x);
                cubie.pos[1] = (int) Math.round(newPos.y);
                cubie.pos[2] = (int) Math.round(newPos.z);
                // The layer rotation is expressed in world space, just like the
                // position update above. Pre-multiplying keeps each local sticker
                // aligned with its rotated world-facing normal.
                cubie.orient = Matrix3.multiply(rot, cubie.orient);
            }
        }
    }

    private Matrix3 getRotationMatrix(int axis, boolean ccw, int layerValue) {
        boolean effectiveCcw = (layerValue > 0) ? ccw : !ccw;
        return switch (axis) {
            case 0 -> effectiveCcw ? ROT_X_CCW : ROT_X_CW;
            case 1 -> effectiveCcw ? ROT_Y_CCW : ROT_Y_CW;
            case 2 -> effectiveCcw ? ROT_Z_CCW : ROT_Z_CW;
            default -> throw new IllegalStateException();
        };
    }

    public Face[][] getFaceGrid(Face face) {
        Face[][] grid = new Face[3][3];
        int[] tangentAxes = face.tangentAxes();
        int ta1 = tangentAxes[0];
        int ta2 = tangentAxes[1];

        for (Cubie cubie : cubies) {
            if (cubie.pos[face.axis] != face.value) {
                continue;
            }

            int row = cubie.pos[ta1] + 1;
            int col = cubie.pos[ta2] + 1;

            double[] normal = face.modelNormal();
            Vector3 normalVec = new Vector3(normal[0], normal[1], normal[2]);

            Matrix3 orientT = cubie.orient.transpose();
            Vector3 localNormal = orientT.applyTo(normalVec);

            String localKey = vectorToLocalFaceKey(localNormal);
            grid[row][col] = cubie.paint.getOrDefault(localKey, null);
        }
        return grid;
    }

    private String vectorToLocalFaceKey(Vector3 v) {
        double ax = Math.abs(v.x), ay = Math.abs(v.y), az = Math.abs(v.z);
        if (ax > ay && ax > az) {
            return v.x > 0 ? "x+" : "x-";
        }
        if (ay > ax && ay > az) {
            return v.y > 0 ? "y+" : "y-";
        }
        return v.z > 0 ? "z+" : "z-";
    }

    public List<Cubie> getCubies() {
        return List.copyOf(cubies);
    }

    public List<Cubie> getCubiesOnFace(Face face) {
        return cubies.stream()
                .filter(c -> c.pos[face.axis] == face.value)
                .toList();
    }

    public List<Move> scramble(int moveCount) {
        List<Move> moves = new ArrayList<>();
        Face lastFace = null;
        java.util.Random rng = new java.util.Random();
        Face[] faces = Face.values();

        for (int i = 0; i < moveCount; i++) {
            Face face;
            do {
                face = faces[rng.nextInt(6)];
            } while (face == lastFace);
            lastFace = face;

            boolean ccw = rng.nextBoolean();
            Move move = new Move(face, ccw);
            applySingleMove(face, ccw);
            moves.add(move);
        }
        notifyListeners();
        return moves;
    }
}
