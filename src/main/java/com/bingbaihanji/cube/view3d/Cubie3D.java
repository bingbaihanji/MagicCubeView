package com.bingbaihanji.cube.view3d;

import com.bingbaihanji.cube.model.Cubie;
import com.bingbaihanji.cube.model.Face;
import javafx.scene.Group;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.Box;
import javafx.scene.transform.Affine;

public class Cubie3D extends Group {

    private static final double SIZE = 0.9;

    private static final double HALF = SIZE / 2.0;

    private static final Color CORE_COLOR = Face.CORE_COLOR;

    private final Box[] faceBoxes = new Box[6];

    private final Cubie cubie;

    public Cubie3D(Cubie cubie) {
        this.cubie = cubie;
        setAutoSizeChildren(false);
        rebuild();
    }

    public void rebuild() {
        getChildren().clear();
        for (int i = 0; i < 6; i++) {
            faceBoxes[i] = null;
        }

        for (Face face : Face.values()) {
            Color color = cubie.paint.containsKey(face.localFaceKey())
                    ? cubie.paint.get(face.localFaceKey()).color
                    : CORE_COLOR;

            Box box = createFaceBox(face, color);
            faceBoxes[face.ordinal()] = box;
            getChildren().add(box);
        }

        updateTransform();
    }

    public void updateTransform() {
        double jx = cubie.pos[0];
        double jy = -cubie.pos[1];
        double jz = -cubie.pos[2];
        setTranslateX(jx);
        setTranslateY(jy);
        setTranslateZ(jz);

        Affine affine = orientToAffine(cubie.orient);
        getTransforms().setAll(affine);
    }

    private Affine orientToAffine(com.bingbaihanji.matrix.Matrix3 m) {
        double a00 = m.m00, a01 = -m.m01, a02 = -m.m02;
        double a10 = -m.m10, a11 = m.m11, a12 = m.m12;
        double a20 = -m.m20, a21 = m.m21, a22 = m.m22;

        Affine affine = new Affine();
        affine.setMxx(a00);
        affine.setMxy(a01);
        affine.setMxz(a02);
        affine.setMyx(a10);
        affine.setMyy(a11);
        affine.setMyz(a12);
        affine.setMzx(a20);
        affine.setMzy(a21);
        affine.setMzz(a22);
        return affine;
    }

    private Box createFaceBox(Face face, Color color) {
        Box box;
        switch (face) {
            case U -> {
                box = new Box(SIZE, 0.02, SIZE);
                box.setTranslateY(-HALF);
            }
            case D -> {
                box = new Box(SIZE, 0.02, SIZE);
                box.setTranslateY(HALF);
            }
            case F -> {
                box = new Box(SIZE, SIZE, 0.02);
                box.setTranslateZ(HALF);
            }
            case B -> {
                box = new Box(SIZE, SIZE, 0.02);
                box.setTranslateZ(-HALF);
            }
            case R -> {
                box = new Box(0.02, SIZE, SIZE);
                box.setTranslateX(HALF);
            }
            case L -> {
                box = new Box(0.02, SIZE, SIZE);
                box.setTranslateX(-HALF);
            }
            default -> throw new IllegalStateException();
        }

        PhongMaterial mat = new PhongMaterial(color);
        mat.setSelfIlluminationMap(new javafx.scene.image.WritableImage(1, 1));
        box.setMaterial(mat);
        box.setUserData(face);
        return box;
    }

    public void updateFaceColor(Face face, Color color) {
        Box box = faceBoxes[face.ordinal()];
        if (box != null) {
            PhongMaterial mat = new PhongMaterial(color);
            mat.setSelfIlluminationMap(new javafx.scene.image.WritableImage(1, 1));
            box.setMaterial(mat);
        }
    }

    public Cubie getCubie() {return cubie;}

    public Box getFaceBox(Face face) {return faceBoxes[face.ordinal()];}
}
