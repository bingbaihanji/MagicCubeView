# MagicCubeView JavaFX 3D 魔方应用实现计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 构建一个 JavaFX 3D 魔方模拟器，支持 3D 面拖拽旋转、2D 展开同步、菜单/键盘/导出/截图功能。

**Architecture:** 复用现有 CameraSystem/ArcBall/数学库，在其上构建魔方模型（CubeModel）、3D 渲染（Cubie3D/Cube3DView）、2D 展开（CrossNetView/ConcentricCirclesView）。CubeModel 为唯一状态源，通过监听器模式实现 3D/2D 双向同步。

**Tech Stack:** Java 25, JavaFX 25.0.3, Maven, Lombok

---

## 文件结构总览

| 文件 | 操作 | 职责 |
|------|------|------|
| `src/main/java/com/bingbaihanji/cube/model/Face.java` | 创建 | 面枚举：U/D/F/B/L/R，含轴/颜色/法线 |
| `src/main/java/com/bingbaihanji/cube/model/Cubie.java` | 创建 | 单个 cubie：位置、方向、颜色 |
| `src/main/java/com/bingbaihanji/cube/model/Move.java` | 创建 | 操作表示：面 + 方向 + 记号 |
| `src/main/java/com/bingbaihanji/cube/model/CubeModel.java` | 创建 | 27 cubie 状态、旋转逻辑、面网格提取 |
| `src/main/java/com/bingbaihanji/cube/view3d/Cubie3D.java` | 创建 | 单个 3D cubie：6 个 Box + PhongMaterial |
| `src/main/java/com/bingbaihanji/cube/view3d/Cube3DView.java` | 创建 | 3D 魔方 SubScene，27 cubie + 相机 |
| `src/main/java/com/bingbaihanji/cube/view3d/FaceDragHandler.java` | 创建 | 面拖拽检测 + 旋转动画 |
| `src/main/java/com/bingbaihanji/cube/view2d/CrossNetView.java` | 创建 | 传统十字形展开 Canvas |
| `src/main/java/com/bingbaihanji/cube/view2d/ConcentricCirclesView.java` | 创建 | 同心圆展开 Canvas |
| `src/main/java/com/bingbaihanji/cube/engine/MoveHistory.java` | 创建 | 撤销/重做栈 |
| `src/main/java/com/bingbaihanji/cube/engine/MoveEngine.java` | 创建 | 执行操作、协调动画 |
| `src/main/java/com/bingbaihanji/cube/CubeController.java` | 创建 | 主控制器 |
| `src/main/java/com/bingbaihanji/cube/CubeApp.java` | 创建 | Application 入口 |
| `src/main/resources/css/theme.css` | 创建 | 暖黄色主题样式 |
| `src/main/java/com/bingbaihanji/Main.java` | 修改 | 改为启动 CubeApp |
| `pom.xml` | 修改 | 修正主类配置 |

---

## Task 1: Face 枚举 + Cubie + Move 数据模型

**Files:**
- Create: `src/main/java/com/bingbaihanji/cube/model/Face.java`
- Create: `src/main/java/com/bingbaihanji/cube/model/Cubie.java`
- Create: `src/main/java/com/bingbaihanji/cube/model/Move.java`

- [ ] **Step 1: 创建 Face 枚举**

```java
package com.bingbaihanji.cube.model;

import javafx.scene.paint.Color;

public enum Face {
    U(1, -1, "#f7d000", "U"),   // Y axis, model Y=-1 (JavaFX Y=-modelY → up)
    D(1,  1, "#f5f5f5", "D"),   // Y axis, model Y=+1
    F(2,  1, "#1e6fd6", "F"),   // Z axis, model Z=+1
    B(2, -1, "#1faa4a", "B"),   // Z axis, model Z=-1
    R(0,  1, "#d92121", "R"),   // X axis, model X=+1
    L(0, -1, "#ff7a1a", "L");   // X axis, model X=-1

    public final int axis;        // 0=X, 1=Y, 2=Z
    public final int value;       // -1 or +1
    public final String colorHex;
    public final String notation;
    public final Color color;

    public static final Color CORE_COLOR = Color.web("#2a2a2a");

    Face(int axis, int value, String colorHex, String notation) {
        this.axis = axis;
        this.value = value;
        this.colorHex = colorHex;
        this.notation = notation;
        this.color = Color.web(colorHex);
    }

    /** Returns the face's outward normal in model coordinates (right-handed, Y-up). */
    public double[] modelNormal() {
        double[] n = new double[3];
        n[axis] = value;
        return n;
    }

    /** Returns the face's outward normal in JavaFX coordinates (left-handed, Y-down). */
    public double[] javafxNormal() {
        double[] n = modelNormal();
        n[1] = -n[1]; // flip Y
        n[2] = -n[2]; // flip Z
        return n;
    }

    /** Returns the rotation axis for this face (the axis perpendicular to the face). */
    public int rotationAxis() {
        return axis;
    }

    /** Returns the two tangent axes (the axes lying in the face plane). */
    public int[] tangentAxes() {
        return switch (axis) {
            case 0 -> new int[]{1, 2}; // Y, Z
            case 1 -> new int[]{0, 2}; // X, Z
            case 2 -> new int[]{0, 1}; // X, Y
            default -> throw new IllegalStateException();
        };
    }

    /** Local face key for cubie paint: which side of the cubie faces outward. */
    public String localFaceKey() {
        return switch (axis) {
            case 0 -> value > 0 ? "x+" : "x-";
            case 1 -> value > 0 ? "y+" : "y-";
            case 2 -> value > 0 ? "z+" : "z-";
            default -> throw new IllegalStateException();
        };
    }
}
```

- [ ] **Step 2: 创建 Cubie 类**

```java
package com.bingbaihanji.cube.model;

import com.bingbaihanji.matrix.Matrix3;
import java.util.HashMap;
import java.util.Map;

public class Cubie {
    public int[] pos;                    // [x, y, z] each in {-1, 0, 1}
    public Matrix3 orient;               // rotation matrix, starts as identity
    public Map<String, Face> paint;      // localFaceKey -> Face color

    public Cubie(int x, int y, int z) {
        this.pos = new int[]{x, y, z};
        this.orient = new Matrix3(); // identity
        this.paint = new HashMap<>();
        initPaint();
    }

    /** Sets paint on outward-facing sides only. */
    private void initPaint() {
        if (pos[0] ==  1) paint.put("x+", Face.R);
        if (pos[0] == -1) paint.put("x-", Face.L);
        if (pos[1] ==  1) paint.put("y+", Face.U);
        if (pos[1] == -1) paint.put("y-", Face.D);
        if (pos[2] ==  1) paint.put("z+", Face.F);
        if (pos[2] == -1) paint.put("z-", Face.B);
    }

    /** Deep copy for state snapshots. */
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
```

- [ ] **Step 3: 创建 Move 类**

```java
package com.bingbaihanji.cube.model;

public class Move {
    public final Face face;
    public final boolean ccw;    // true = counterclockwise
    public final int count;      // 1 = 90°, 2 = 180°

    public Move(Face face, boolean ccw, int count) {
        this.face = face;
        this.ccw = ccw;
        this.count = count;
    }

    public Move(Face face, boolean ccw) {
        this(face, ccw, 1);
    }

    /** Returns the reversed move for undo. */
    public Move reverse() {
        if (count == 2) return new Move(face, ccw, 2); // 180° is self-inverse
        return new Move(face, !ccw, count);
    }

    /** Standard Rubik's notation: R, R', R2, U, U', U2, etc. */
    public String toNotation() {
        String base = face.notation;
        if (count == 2) return base + "2";
        if (ccw) return base + "'";
        return base;
    }

    @Override
    public String toString() {
        return toNotation();
    }
}
```

- [ ] **Step 4: 编译验证**

Run: `mvn compile -pl . -q`
Expected: BUILD SUCCESS

- [ ] **Step 5: 提交**

```bash
git add src/main/java/com/bingbaihanji/cube/model/Face.java \
        src/main/java/com/bingbaihanji/cube/model/Cubie.java \
        src/main/java/com/bingbaihanji/cube/model/Move.java
git commit -m "feat: add Face enum, Cubie, and Move data model classes"
```

---

## Task 2: CubeModel — 状态管理与旋转逻辑

**Files:**
- Create: `src/main/java/com/bingbaihanji/cube/model/CubeModel.java`

- [ ] **Step 1: 创建 CubeModel 类**

```java
package com.bingbaihanji.cube.model;

import com.bingbaihanji.matrix.Matrix3;
import com.bingbaihanji.matrix.Vector3;
import java.util.ArrayList;
import java.util.List;

public class CubeModel {
    private static final double DEG_90 = Math.PI / 2.0;

    private final List<Cubie> cubies = new ArrayList<>();
    private final List<Runnable> listeners = new ArrayList<>();

    // Rotation matrices for each face (CW and CCW), in model coordinates
    private static final Matrix3 ROT_X_CW  = Matrix3.rotationX(DEG_90);
    private static final Matrix3 ROT_X_CCW = Matrix3.rotationX(-DEG_90);
    private static final Matrix3 ROT_Y_CW  = Matrix3.rotationY(DEG_90);
    private static final Matrix3 ROT_Y_CCW = Matrix3.rotationY(-DEG_90);
    private static final Matrix3 ROT_Z_CW  = Matrix3.rotationZ(DEG_90);
    private static final Matrix3 ROT_Z_CCW = Matrix3.rotationZ(-DEG_90);

    public CubeModel() {
        reset();
    }

    /** Resets to solved state. */
    public void reset() {
        cubies.clear();
        for (int x = -1; x <= 1; x++)
            for (int y = -1; y <= 1; y++)
                for (int z = -1; z <= 1; z++)
                    cubies.add(new Cubie(x, y, z));
        notifyListeners();
    }

    /** Register a listener for state changes. */
    public void addListener(Runnable listener) {
        listeners.add(listener);
    }

    private void notifyListeners() {
        for (Runnable r : listeners) r.run();
    }

    /** Apply a move and notify listeners. */
    public void applyMove(Move move) {
        for (int i = 0; i < move.count; i++) {
            applySingleMove(move.face, move.ccw);
        }
        notifyListeners();
    }

    /** Apply a single 90° rotation to the given face. */
    private void applySingleMove(Face face, boolean ccw) {
        Matrix3 rot = getRotationMatrix(face.axis, ccw, face.value);
        for (Cubie cubie : cubies) {
            if (cubie.pos[face.axis] == face.value) {
                // Rotate position
                int[] oldPos = cubie.pos.clone();
                Vector3 posVec = new Vector3(oldPos[0], oldPos[1], oldPos[2]);
                Vector3 newPos = rot.applyTo(posVec);
                cubie.pos[0] = (int) Math.round(newPos.x);
                cubie.pos[1] = (int) Math.round(newPos.y);
                cubie.pos[2] = (int) Math.round(newPos.z);

                // Rotate orientation
                cubie.orient.mulSelf(rot);
            }
        }
    }

    /** Returns the rotation matrix for a given axis and direction.
     *  CW/CCW is from the perspective of the positive face on that axis. */
    private Matrix3 getRotationMatrix(int axis, boolean ccw, int layerValue) {
        // For negative layers, CW/CCW is reversed
        boolean effectiveCcw = (layerValue > 0) ? ccw : !ccw;
        return switch (axis) {
            case 0 -> effectiveCcw ? ROT_X_CCW : ROT_X_CW;
            case 1 -> effectiveCcw ? ROT_Y_CCW : ROT_Y_CW;
            case 2 -> effectiveCcw ? ROT_Z_CCW : ROT_Z_CW;
            default -> throw new IllegalStateException();
        };
    }

    /** Returns the 3x3 color grid for a face. grid[row][col] = Face. */
    public Face[][] getFaceGrid(Face face) {
        Face[][] grid = new Face[3][3];
        int[] tangentAxes = face.tangentAxes();
        int ta1 = tangentAxes[0]; // maps to row
        int ta2 = tangentAxes[1]; // maps to col

        for (Cubie cubie : cubies) {
            if (cubie.pos[face.axis] != face.value) continue;

            // Compute row/col from tangent axis positions
            int row = cubie.pos[ta1] + 1; // map -1,0,1 to 0,1,2
            int col = cubie.pos[ta2] + 1;

            // Find which local face is now pointing outward
            // The outward normal in model coords
            double[] normal = face.modelNormal();
            Vector3 normalVec = new Vector3(normal[0], normal[1], normal[2]);

            // Transform normal to local coords: local = orient^T * world
            Matrix3 orientT = cubie.orient.transpose();
            Vector3 localNormal = orientT.applyTo(normalVec);

            // Determine local face key
            String localKey = vectorToLocalFaceKey(localNormal);
            grid[row][col] = cubie.paint.getOrDefault(localKey, null);
        }
        return grid;
    }

    /** Maps a direction vector to a local face key. */
    private String vectorToLocalFaceKey(Vector3 v) {
        double ax = Math.abs(v.x), ay = Math.abs(v.y), az = Math.abs(v.z);
        if (ax > ay && ax > az) return v.x > 0 ? "x+" : "x-";
        if (ay > ax && ay > az) return v.y > 0 ? "y+" : "y-";
        return v.z > 0 ? "z+" : "z-";
    }

    /** Returns all 27 cubies (read-only view). */
    public List<Cubie> getCubies() {
        return List.copyOf(cubies);
    }

    /** Returns cubies on a specific face layer. */
    public List<Cubie> getCubiesOnFace(Face face) {
        return cubies.stream()
            .filter(c -> c.pos[face.axis] == face.value)
            .toList();
    }

    /** Scrambles with random moves. Returns the list of moves applied. */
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
```

- [ ] **Step 2: 编译验证**

Run: `mvn compile -pl . -q`
Expected: BUILD SUCCESS

- [ ] **Step 3: 提交**

```bash
git add src/main/java/com/bingbaihanji/cube/model/CubeModel.java
git commit -m "feat: add CubeModel with rotation logic and face grid extraction"
```

---

## Task 3: CubeModel 单元测试

**Files:**
- Create: `src/test/java/com/bingbaihanji/cube/model/CubeModelTest.java`

- [ ] **Step 1: 创建测试类**

```java
package com.bingbaihanji.cube.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import static org.junit.jupiter.api.Assertions.*;

class CubeModelTest {
    private CubeModel model;

    @BeforeEach
    void setUp() {
        model = new CubeModel();
    }

    @Test
    void initialState_has27Cubies() {
        assertEquals(27, model.getCubies().size());
    }

    @Test
    void reset_producesSolvedState() {
        model.applyMove(new Move(Face.U, false));
        model.reset();
        Face[][] grid = model.getFaceGrid(Face.U);
        Face color = grid[0][0];
        for (int r = 0; r < 3; r++)
            for (int c = 0; c < 3; c++)
                assertEquals(color, grid[r][c], "All U stickers should be same color after reset");
    }

    @Test
    void applyMove_U_cw_rotatesTopLayer() {
        model.applyMove(new Move(Face.U, false));
        Face[][] uGrid = model.getFaceGrid(Face.U);
        // After U cw, the U face should still be all the same color
        Face color = uGrid[0][0];
        for (int r = 0; r < 3; r++)
            for (int c = 0; c < 3; c++)
                assertEquals(color, uGrid[r][c]);
    }

    @Test
    void applyMove_fourTimes_returnsToSolved() {
        for (int i = 0; i < 4; i++) {
            model.applyMove(new Move(Face.R, false));
        }
        // After 4x R cw, cube should be solved
        for (Face face : Face.values()) {
            Face[][] grid = model.getFaceGrid(face);
            Face color = grid[0][0];
            for (int r = 0; r < 3; r++)
                for (int c = 0; c < 3; c++)
                    assertEquals(color, grid[r][c],
                        "Face " + face + " should be uniform after 4x R");
        }
    }

    @Test
    void applyMove_reverse_undoesMove() {
        model.applyMove(new Move(Face.R, false));
        model.applyMove(new Move(Face.R, true));
        for (Face face : Face.values()) {
            Face[][] grid = model.getFaceGrid(face);
            Face color = grid[0][0];
            for (int r = 0; r < 3; r++)
                for (int c = 0; c < 3; c++)
                    assertEquals(color, grid[r][c],
                        "Face " + face + " should be solved after R + R'");
        }
    }

    @Test
    void applyMove_180_isSelfInverse() {
        model.applyMove(new Move(Face.F, false, 2));
        model.applyMove(new Move(Face.F, false, 2));
        for (Face face : Face.values()) {
            Face[][] grid = model.getFaceGrid(face);
            Face color = grid[0][0];
            for (int r = 0; r < 3; r++)
                for (int c = 0; c < 3; c++)
                    assertEquals(color, grid[r][c],
                        "Face " + face + " should be solved after F2 + F2");
        }
    }

    @Test
    void scramble_changesState() {
        Face[][] before = model.getFaceGrid(Face.U);
        model.scramble(10);
        Face[][] after = model.getFaceGrid(Face.U);
        boolean changed = false;
        for (int r = 0; r < 3 && !changed; r++)
            for (int c = 0; c < 3 && !changed; c++)
                if (before[r][c] != after[r][c]) changed = true;
        assertTrue(changed, "Scramble should change the cube state");
    }

    @Test
    void getFaceGrid_returnsCorrectColors() {
        Face[][] grid = model.getFaceGrid(Face.U);
        for (int r = 0; r < 3; r++)
            for (int c = 0; c < 3; c++)
                assertEquals(Face.U, grid[r][c], "U face should be all U color");
        grid = model.getFaceGrid(Face.F);
        for (int r = 0; r < 3; r++)
            for (int c = 0; c < 3; c++)
                assertEquals(Face.F, grid[r][c], "F face should be all F color");
    }
}
```

- [ ] **Step 2: 添加 JUnit 依赖到 pom.xml**

在 pom.xml 的 `<dependencies>` 中添加：
```xml
<dependency>
    <groupId>org.junit.jupiter</groupId>
    <artifactId>junit-jupiter</artifactId>
    <version>5.11.0</version>
    <scope>test</scope>
</dependency>
```

- [ ] **Step 3: 运行测试**

Run: `mvn test -pl . -Dtest=CubeModelTest -q`
Expected: All 8 tests PASS

- [ ] **Step 4: 修复失败的测试（如有）**

检查测试失败原因，修复 CubeModel 中的逻辑错误，重新运行直到全部通过。

- [ ] **Step 5: 提交**

```bash
git add src/test/java/com/bingbaihanji/cube/model/CubeModelTest.java pom.xml
git commit -m "test: add CubeModel unit tests for rotation and grid extraction"
```

---

## Task 4: Cubie3D — 单个 3D 小方块渲染

**Files:**
- Create: `src/main/java/com/bingbaihanji/cube/view3d/Cubie3D.java`

- [ ] **Step 1: 创建 Cubie3D 类**

```java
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

    private final Box[] faceBoxes = new Box[6]; // indexed by Face.ordinal()
    private final Cubie cubie;

    public Cubie3D(Cubie cubie) {
        this.cubie = cubie;
        setAutoSizeChildren(false);
        rebuild();
    }

    /** Rebuilds all face boxes from cubie paint data. */
    public void rebuild() {
        getChildren().clear();
        for (int i = 0; i < 6; i++) faceBoxes[i] = null;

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

    /** Updates position and orientation from cubie state. */
    public void updateTransform() {
        // Position: model coords → JavaFX coords
        double jx = cubie.pos[0];
        double jy = -cubie.pos[1]; // flip Y
        double jz = -cubie.pos[2]; // flip Z
        setTranslateX(jx);
        setTranslateY(jy);
        setTranslateZ(jz);

        // Orientation: model orient → JavaFX Affine (with coord flip)
        // JavaFX = flip Y and Z from model
        // Affine = S * orient * S^(-1) where S = diag(1, -1, -1)
        Affine affine = orientToAffine(cubie.orient);
        getTransforms().setAll(affine);
    }

    /** Converts a model orientation matrix to a JavaFX Affine with coordinate flip. */
    private Affine orientToAffine(com.bingbaihanji.matrix.Matrix3 m) {
        // Model → JavaFX: flip Y and Z
        // javafxM = S * m * S where S = diag(1, -1, -1)
        // This negates m01, m02, m10, m20 (rows/cols involving Y or Z once)
        double a00 =  m.m00, a01 = -m.m01, a02 = -m.m02;
        double a10 = -m.m10, a11 =  m.m11, a12 =  m.m12;
        double a20 = -m.m20, a21 =  m.m21, a22 =  m.m22;

        Affine affine = new Affine();
        affine.setMxx(a00); affine.setMxy(a01); affine.setMxz(a02);
        affine.setMyx(a10); affine.setMyy(a11); affine.setMyz(a12);
        affine.setMzx(a20); affine.setMzy(a21); affine.setMzz(a22);
        return affine;
    }

    /** Creates a single face box positioned and oriented correctly. */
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

        // Tag for ray-casting: store face ordinal in userData
        box.setUserData(face);

        return box;
    }

    /** Updates the color of a specific face. */
    public void updateFaceColor(Face face, Color color) {
        Box box = faceBoxes[face.ordinal()];
        if (box != null) {
            PhongMaterial mat = new PhongMaterial(color);
            mat.setSelfIlluminationMap(new javafx.scene.image.WritableImage(1, 1));
            box.setMaterial(mat);
        }
    }

    public Cubie getCubie() {
        return cubie;
    }

    /** Returns the Box for a given face, or null if not rendered. */
    public Box getFaceBox(Face face) {
        return faceBoxes[face.ordinal()];
    }
}
```

- [ ] **Step 2: 编译验证**

Run: `mvn compile -pl . -q`
Expected: BUILD SUCCESS

- [ ] **Step 3: 提交**

```bash
git add src/main/java/com/bingbaihanji/cube/view3d/Cubie3D.java
git commit -m "feat: add Cubie3D for rendering individual cube pieces in 3D"
```

---

## Task 5: Cube3DView — 3D 魔方场景

**Files:**
- Create: `src/main/java/com/bingbaihanji/cube/view3d/Cube3DView.java`

- [ ] **Step 1: 创建 Cube3DView 类**

```java
package com.bingbaihanji.cube.view3d;

import com.bingbaihanji.camera.CameraSystem;
import com.bingbaihanji.camera.ViewPreset;
import com.bingbaihanji.cube.model.CubeModel;
import com.bingbaihanji.cube.model.Cubie;
import com.bingbaihanji.cube.model.Face;
import com.bingbaihanji.cube.model.Move;
import com.bingbaihanji.interaction.MouseInteraction;
import com.bingbaihanji.matrix.Matrix3;
import com.bingbaihanji.rotation.QuaternionRotation;
import com.bingbaihanji.view.MiniAxes;
import javafx.scene.*;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.Box;
import javafx.scene.transform.Rotate;
import javafx.animation.Timeline;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.util.Duration;
import javafx.geometry.Point3D;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Cube3DView {
    private static final double CUBIE_SIZE = 1.0;

    private final CubeModel model;
    private final CameraSystem cameraSystem;
    private final MouseInteraction mouseInteraction;
    private final MiniAxes miniAxes;

    private SubScene subScene;
    private Group worldRoot;
    private Group cubeGroup;    // static cubies
    private Group rotateGroup;  // animated face rotation
    private Map<Cubie, Cubie3D> cubieMap = new HashMap<>();
    private boolean animating = false;

    private FaceDragHandler faceDragHandler;

    public Cube3DView(CubeModel model) {
        this.model = model;
        this.cameraSystem = new CameraSystem(new QuaternionRotation());
        this.miniAxes = new MiniAxes();
        this.mouseInteraction = new MouseInteraction(cameraSystem, null, null);
        init();
    }

    private void init() {
        // World root
        worldRoot = new Group();
        cubeGroup = new Group();
        rotateGroup = new Group();
        worldRoot.getChildren().addAll(cubeGroup, rotateGroup);

        // Build cubies
        buildCubies();

        // Ambient + point light
        AmbientLight ambient = new AmbientLight(Color.color(0.4, 0.4, 0.4));
        PointLight point = new PointLight(Color.color(0.8, 0.8, 0.8));
        point.setTranslateX(5);
        point.setTranslateY(-8);
        point.setTranslateZ(-10);
        worldRoot.getChildren().addAll(ambient, point);

        // Camera setup
        cameraSystem.getCameraRootTransform().setRotate(-24, -35, 0);
        cameraSystem.getCamera().setTranslateZ(-8);
        cameraSystem.getCamera().setFieldOfView(30);

        // Build scene graph: camera transforms → world root
        Group cameraRoot = cameraSystem.getCameraRootTransform();
        cameraRoot.getChildren().add(worldRoot);

        subScene = new SubScene(cameraRoot, 600, 500, true, SceneAntialiasing.BALANCED);
        subScene.setCamera(cameraSystem.getCamera());
        subScene.setFill(Color.web("#2a2a2a"));

        // Attach mouse interaction
        mouseInteraction.attachToSubScene(subScene);
        mouseInteraction.setOnRotationUpdated(() -> miniAxes.updateFromAffine(
            cameraSystem.getRotationStrategy().getRotationAffine()));

        // Face drag handler
        faceDragHandler = new FaceDragHandler(this, model);
    }

    /** Builds Cubie3D nodes for all 27 cubies. */
    public void buildCubies() {
        cubeGroup.getChildren().clear();
        cubieMap.clear();
        for (Cubie cubie : model.getCubies()) {
            Cubie3D cubie3D = new Cubie3D(cubie);
            cubieMap.put(cubie, cubie3D);
            cubeGroup.getChildren().add(cubie3D);
        }
    }

    /** Refreshes all cubies from current model state. */
    public void refreshFromModel() {
        for (Map.Entry<Cubie, Cubie3D> entry : cubieMap.entrySet()) {
            entry.getValue().rebuild();
        }
    }

    /** Animates a face rotation, then updates model and refreshes views. */
    public void animateMove(Move move, Runnable onFinished) {
        if (animating) return;
        animating = true;

        Face face = move.face;
        double angleDeg = move.ccw ? 90.0 : -90.0;
        if (move.count == 2) angleDeg *= 2;

        // Gather affected cubies
        List<Cubie3D> affected = new ArrayList<>();
        for (Cubie cubie : model.getCubiesOnFace(face)) {
            Cubie3D cubie3D = cubieMap.get(cubie);
            if (cubie3D != null) affected.add(cubie3D);
        }

        // Move affected cubies to rotateGroup
        for (Cubie3D c : affected) {
            cubeGroup.getChildren().remove(c);
            rotateGroup.getChildren().add(c);
        }

        // Set pivot (face center in JavaFX coords)
        double[] jn = face.javafxNormal();
        double pivotDist = CUBIE_SIZE; // distance from origin to face center
        rotateGroup.setTranslateX(jn[0] * pivotDist);
        rotateGroup.setTranslateY(jn[1] * pivotDist);
        rotateGroup.setTranslateZ(jn[2] * pivotDist);

        // Create rotation
        Rotate rotate = new Rotate(0, Point3D.ZERO);
        switch (face.axis) {
            case 0 -> rotate.setAxis(Rotate.X_AXIS);
            case 1 -> rotate.setAxis(Rotate.Y_AXIS);
            case 2 -> rotate.setAxis(Rotate.Z_AXIS);
        }
        rotateGroup.getTransforms().setAll(rotate);

        // Animate
        Timeline timeline = new Timeline();
        KeyValue kv = new KeyValue(rotate.angleProperty(), angleDeg,
            javafx.animation.Interpolator.EASE_BOTH);
        KeyFrame kf = new KeyFrame(Duration.millis(400), kv);
        timeline.getKeyFrames().add(kf);

        timeline.setOnFinished(e -> {
            // Move cubies back to cubeGroup
            rotateGroup.getChildren().clear();
            rotateGroup.getTransforms().clear();
            rotateGroup.setTranslateX(0);
            rotateGroup.setTranslateY(0);
            rotateGroup.setTranslateZ(0);

            for (Cubie3D c : affected) {
                cubeGroup.getChildren().add(c);
            }

            // Update model
            model.applyMove(move);

            // Refresh all cubie transforms
            refreshFromModel();

            animating = false;
            if (onFinished != null) onFinished.run();
        });

        timeline.play();
    }

    /** Sets a preset camera view. */
    public void setViewPreset(ViewPreset preset) {
        cameraSystem.setPresetView(preset);
        miniAxes.updateFromAffine(cameraSystem.getRotationStrategy().getRotationAffine());
    }

    public SubScene getSubScene() { return subScene; }
    public CameraSystem getCameraSystem() { return cameraSystem; }
    public MiniAxes getMiniAxes() { return miniAxes; }
    public boolean isAnimating() { return animating; }
    public Map<Cubie, Cubie3D> getCubieMap() { return cubieMap; }
}
```

- [ ] **Step 2: 编译验证**

Run: `mvn compile -pl . -q`
Expected: BUILD SUCCESS (may have warnings about unused variables)

- [ ] **Step 3: 提交**

```bash
git add src/main/java/com/bingbaihanji/cube/view3d/Cube3DView.java
git commit -m "feat: add Cube3DView with 3D scene, camera, and move animation"
```

---

## Task 6: FaceDragHandler — 面拖拽旋转交互

**Files:**
- Create: `src/main/java/com/bingbaihanji/cube/view3d/FaceDragHandler.java`

- [ ] **Step 1: 创建 FaceDragHandler 类**

```java
package com.bingbaihanji.cube.view3d;

import com.bingbaihanji.cube.model.CubeModel;
import com.bingbaihanji.cube.model.Face;
import com.bingbaihanji.cube.model.Move;
import javafx.geometry.Point2D;
import javafx.geometry.Point3D;
import javafx.scene.Node;
import javafx.scene.SubScene;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.shape.Box;
import javafx.scene.transform.Transform;

public class FaceDragHandler {
    private static final double DRAG_THRESHOLD = 30.0; // pixels

    private final Cube3DView cube3DView;
    private final CubeModel model;

    // Drag state
    private boolean dragging = false;
    private Face hitFace = null;
    private Point2D dragStart = null;
    private Point2D faceCenterScreen = null;
    private boolean moveTriggered = false;

    // Callback for when a move is triggered from drag
    private java.util.function.Consumer<Move> onMoveTriggered;

    public FaceDragHandler(Cube3DView cube3DView, CubeModel model) {
        this.cube3DView = cube3DView;
        this.model = model;
        attachHandlers();
    }

    public void setOnMoveTriggered(java.util.function.Consumer<Move> callback) {
        this.onMoveTriggered = callback;
    }

    private void attachHandlers() {
        SubScene subScene = cube3DView.getSubScene();

        subScene.addEventFilter(MouseEvent.MOUSE_PRESSED, this::handlePressed);
        subScene.addEventFilter(MouseEvent.MOUSE_DRAGGED, this::handleDragged);
        subScene.addEventFilter(MouseEvent.MOUSE_RELEASED, this::handleReleased);
    }

    private void handlePressed(MouseEvent e) {
        if (e.getButton() != MouseButton.PRIMARY) return;
        if (cube3DView.isAnimating()) return;

        // Ray-cast: check if we hit a cubie face
        PickResult pickResult = e.getPickResult();
        Node hitNode = pickResult.getIntersectedNode();

        if (hitNode instanceof Box box && box.getUserData() instanceof Face face) {
            // Find which cubie this box belongs to
            Node parent = hitNode.getParent();
            if (parent instanceof Cubie3D cubie3D) {
                hitFace = face;
                dragStart = new Point2D(e.getX(), e.getY());
                faceCenterScreen = computeFaceCenterScreen(face);
                moveTriggered = false;
                dragging = true;

                // Consume to prevent camera rotation
                e.consume();
            }
        }
    }

    private void handleDragged(MouseEvent e) {
        if (!dragging || moveTriggered) return;

        Point2D current = new Point2D(e.getX(), e.getY());
        Point2D delta = current.subtract(dragStart);
        double dist = delta.magnitude();

        if (dist > DRAG_THRESHOLD) {
            // Determine rotation direction
            Move move = determineMove(delta);
            if (move != null && onMoveTriggered != null) {
                moveTriggered = true;
                onMoveTriggered.accept(move);
            }
        }

        e.consume(); // prevent camera rotation during face drag
    }

    private void handleReleased(MouseEvent e) {
        if (dragging) {
            dragging = false;
            hitFace = null;
            dragStart = null;
            faceCenterScreen = null;
            moveTriggered = false;
        }
    }

    /** Determines the move based on drag direction relative to face center. */
    private Move determineMove(Point2D delta) {
        if (hitFace == null || faceCenterScreen == null) return null;

        // Get the two tangent axes in screen space
        int[] tangentAxes = hitFace.tangentAxes();

        // Project tangent axes to screen space
        Point2D axis1Screen = projectAxisToScreen(tangentAxes[0]);
        Point2D axis2Screen = projectAxisToScreen(tangentAxes[1]);

        if (axis1Screen == null || axis2Screen == null) return null;

        // Project drag delta onto each axis
        double proj1 = delta.dot(axis1Screen.normalize());
        double proj2 = delta.dot(axis2Screen.normalize());

        // Choose the axis with larger projection
        int rotAxis;
        boolean ccw;
        if (Math.abs(proj1) > Math.abs(proj2)) {
            rotAxis = tangentAxes[1]; // rotation around the OTHER tangent axis
            ccw = proj1 > 0;
        } else {
            rotAxis = tangentAxes[0];
            ccw = proj2 > 0;
        }

        // Adjust direction based on face orientation and coordinate flip
        ccw = adjustDirection(hitFace, rotAxis, ccw);

        return new Move(hitFace, ccw);
    }

    /** Projects a model axis direction to screen-space 2D vector. */
    private Point2D projectAxisToScreen(int axis) {
        // Get axis direction in JavaFX coords
        double[] dir = new double[]{0, 0, 0};
        dir[axis] = 1;

        // Apply camera transform to get screen projection
        Transform cameraTransform = cube3DView.getCameraSystem()
            .getCameraRootTransform().getLocalToSceneTransform();

        Point3D p0 = cameraTransform.transform(0, 0, 0);
        Point3D p1 = cameraTransform.transform(dir[0], dir[1], dir[2]);

        if (p0 == null || p1 == null) return null;

        return new Point2D(p1.getX() - p0.getX(), p1.getY() - p0.getY());
    }

    /** Adjusts CW/CCW based on face and rotation axis conventions. */
    private boolean adjustDirection(Face face, int rotAxis, boolean ccw) {
        // The direction depends on which face and which rotation axis
        // For faces on the positive side of their axis, the natural direction applies
        // For faces on the negative side, it's flipped
        // Also account for JavaFX coordinate flip
        boolean flip = false;
        if (face.value < 0) flip = !flip;
        if (rotAxis == 1) flip = !flip; // Y axis is flipped in JavaFX
        return ccw ^ flip;
    }

    /** Computes the screen-space center of a face for drag direction calculation. */
    private Point2D computeFaceCenterScreen(Face face) {
        double[] n = face.javafxNormal();
        Transform t = cube3DView.getCameraSystem()
            .getCameraRootTransform().getLocalToSceneTransform();
        Point3D center = t.transform(n[0], n[1], n[2]);
        return center != null ? new Point2D(center.getX(), center.getY()) : null;
    }
}
```

- [ ] **Step 2: 编译验证**

Run: `mvn compile -pl . -q`
Expected: BUILD SUCCESS

- [ ] **Step 3: 提交**

```bash
git add src/main/java/com/bingbaihanji/cube/view3d/FaceDragHandler.java
git commit -m "feat: add FaceDragHandler for mouse-drag face rotation"
```

---

## Task 7: CSS 暖黄色主题

**Files:**
- Create: `src/main/resources/css/theme.css`

- [ ] **Step 1: 创建主题 CSS**

```css
/* ===== MagicCubeView 暖黄色主题 ===== */

/* Root variables */
.root {
    -root-bg: #f1e9cf;
    -panel-bg: #fbf6e6;
    -accent: #a06a2c;
    -accent-hover: #c4843a;
    -text: #3a2a1a;
    -text-light: #8a7a6a;
    -menu-bg: #e8d8b8;
    -menu-hover: #d4c4a4;
    -btn-bg: #d4c4a4;
    -btn-border: #a06a2c;
}

/* Main background */
.root {
    -fx-background-color: -root-bg;
}

/* Menu bar */
.menu-bar {
    -fx-background-color: -menu-bg;
}

.menu-bar .menu-button {
    -fx-text-fill: -text;
}

.menu-bar .menu-item {
    -fx-text-fill: -text;
}

.menu-bar .menu-item:focused {
    -fx-background-color: -accent;
    -fx-text-fill: white;
}

.menu-bar .menu-item:focused .label {
    -fx-text-fill: white;
}

.context-menu {
    -fx-background-color: -panel-bg;
    -fx-border-color: -btn-border;
    -fx-border-width: 1;
}

/* Split pane */
.split-pane {
    -fx-background-color: -root-bg;
    -fx-padding: 4;
}

.split-pane-divider {
    -fx-background-color: -btn-border;
    -fx-padding: 2;
}

.split-pane-divider:hover {
    -fx-background-color: -accent-hover;
}

/* Buttons */
.button {
    -fx-background-color: -btn-bg;
    -fx-border-color: -btn-border;
    -fx-border-width: 1;
    -fx-border-radius: 4;
    -fx-background-radius: 4;
    -fx-text-fill: -text;
    -fx-cursor: hand;
    -fx-padding: 6 14;
}

.button:hover {
    -fx-background-color: -accent-hover;
    -fx-text-fill: white;
}

.button:pressed {
    -fx-background-color: -accent;
}

.toggle-button {
    -fx-background-color: -btn-bg;
    -fx-border-color: -btn-border;
    -fx-border-width: 1;
    -fx-border-radius: 4;
    -fx-background-radius: 4;
    -fx-text-fill: -text;
    -fx-cursor: hand;
    -fx-padding: 6 14;
}

.toggle-button:selected {
    -fx-background-color: -accent;
    -fx-text-fill: white;
}

/* Labels */
.label {
    -fx-text-fill: -text;
}

/* 3D viewport container */
.viewport-3d {
    -fx-background-color: linear-gradient(to bottom, #2a2a2a, #1a1a1a);
    -fx-background-radius: 4;
}

/* 2D viewport container */
.viewport-2d {
    -fx-background-color: -panel-bg;
    -fx-background-radius: 4;
    -fx-border-color: -btn-border;
    -fx-border-width: 1;
    -fx-border-radius: 4;
}

/* Status bar */
.status-bar {
    -fx-background-color: -menu-bg;
    -fx-padding: 4 10;
    -fx-border-color: -btn-border;
    -fx-border-width: 1 0 0 0;
}

.status-bar .label {
    -fx-text-fill: -text-light;
    -fx-font-size: 11px;
}

/* Toolbar */
.tool-bar {
    -fx-background-color: -menu-bg;
    -fx-padding: 4;
}

/* Tooltip */
.tooltip {
    -fx-background-color: -panel-bg;
    -fx-text-fill: -text;
    -fx-border-color: -btn-border;
    -fx-border-width: 1;
    -fx-font-size: 12px;
}

/* Scroll bar */
.scroll-bar {
    -fx-background-color: transparent;
}

.scroll-bar .thumb {
    -fx-background-color: -btn-bg;
    -fx-background-radius: 4;
}

.scroll-bar .increment-button,
.scroll-bar .decrement-button {
    -fx-background-color: transparent;
}
```

- [ ] **Step 2: 提交**

```bash
git add src/main/resources/css/theme.css
git commit -m "feat: add warm yellow CSS theme"
```

---

## Task 8: CrossNetView — 传统十字形 2D 展开

**Files:**
- Create: `src/main/java/com/bingbaihanji/cube/view2d/CrossNetView.java`

- [ ] **Step 1: 创建 CrossNetView 类**

```java
package com.bingbaihanji.cube.view2d;

import com.bingbaihanji.cube.model.CubeModel;
import com.bingbaihanji.cube.model.Face;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.paint.Color;
import javafx.scene.layout.Pane;

/**
 * Traditional cross-shaped net:
 *        [U]
 *   [L]  [F]  [R]  [B]
 *        [D]
 */
public class CrossNetView extends Pane {
    private static final double CELL = 38;
    private static final double GAP = 2;
    private static final double FACE_GAP = 6;
    private static final double CORNER_R = 3;

    private final CubeModel model;
    private final Canvas canvas;

    // Face positions in the cross layout (col, row offset in face units)
    // Each face is 3 cells wide + 2 gaps = 3*CELL + 2*GAP
    private static final double FACE_W = 3 * CELL + 2 * GAP;

    // Callback for when a face is clicked
    private java.util.function.Consumer<Face> onFaceClicked;

    public CrossNetView(CubeModel model) {
        this.model = model;
        this.canvas = new Canvas();
        getChildren().add(canvas);
        canvas.widthProperty().bind(widthProperty());
        canvas.heightProperty().bind(heightProperty());
        widthProperty().addListener((o, a, b) -> draw());
        heightProperty().addListener((o, a, b) -> draw());

        canvas.setOnMouseClicked(this::handleClick);

        draw();
    }

    public void setOnFaceClicked(java.util.function.Consumer<Face> callback) {
        this.onFaceClicked = callback;
    }

    /** Redraws the entire net from current model state. */
    public void draw() {
        double w = canvas.getWidth();
        double h = canvas.getHeight();
        if (w <= 0 || h <= 0) return;

        GraphicsContext gc = canvas.getGraphicsContext2D();
        gc.clearRect(0, 0, w, h);

        // Compute offsets to center the cross
        double totalW = 4 * FACE_W + 3 * FACE_GAP; // L + F + R + B
        double totalH = 2 * FACE_W + FACE_GAP;      // U + D (one row)
        double startX = (w - totalW) / 2;
        double startY = (h - totalH) / 2;

        // Face positions: [face] = (x, y) of top-left corner
        double[][] positions = new double[6][2];
        // U: column 1 (F), row 0
        positions[Face.U.ordinal()] = new double[]{
            startX + FACE_W + FACE_GAP, startY};
        // D: column 1 (F), row 1
        positions[Face.D.ordinal()] = new double[]{
            startX + FACE_W + FACE_GAP, startY + FACE_W + FACE_GAP};
        // F: column 1, row between U and D (same col as U)
        positions[Face.F.ordinal()] = new double[]{
            startX + FACE_W + FACE_GAP, startY + FACE_W/2 + FACE_GAP/2 - (FACE_W - FACE_W)/2};
        // Actually let me recalculate properly:
        // Row 0: U (centered above F)
        // Row 1: L, F, R, B
        // Row 2: D (centered below F)

        // Row 1 starts at y = FACE_W + FACE_GAP (below U)
        double row1Y = startY + FACE_W + FACE_GAP;
        positions[Face.U.ordinal()] = new double[]{
            startX + (FACE_W + FACE_GAP), startY};
        positions[Face.L.ordinal()] = new double[]{
            startX, row1Y};
        positions[Face.F.ordinal()] = new double[]{
            startX + (FACE_W + FACE_GAP), row1Y};
        positions[Face.R.ordinal()] = new double[]{
            startX + 2 * (FACE_W + FACE_GAP), row1Y};
        positions[Face.B.ordinal()] = new double[]{
            startX + 3 * (FACE_W + FACE_GAP), row1Y};
        positions[Face.D.ordinal()] = new double[]{
            startX + (FACE_W + FACE_GAP), startY + 2 * (FACE_W + FACE_GAP)};

        // Draw each face
        for (Face face : Face.values()) {
            drawFace(gc, face, positions[face.ordinal()][0], positions[face.ordinal()][1]);
        }
    }

    private void drawFace(GraphicsContext gc, Face face, double x, double y) {
        Face[][] grid = model.getFaceGrid(face);

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                double cx = x + col * (CELL + GAP);
                double cy = y + row * (CELL + GAP);

                Face sticker = grid[row][col];
                Color color = sticker != null ? sticker.color : Face.CORE_COLOR;

                gc.setFill(color);
                gc.fillRoundRect(cx, cy, CELL, CELL, CORNER_R, CORNER_R);

                gc.setStroke(Color.gray(0.3));
                gc.setLineWidth(1);
                gc.strokeRoundRect(cx, cy, CELL, CELL, CORNER_R, CORNER_R);
            }
        }

        // Draw face label
        gc.setFill(Color.gray(0.2));
        gc.fillText(face.notation, x + FACE_W / 2 - 4, y - 4);
    }

    private void handleClick(MouseEvent e) {
        if (e.getButton() != MouseButton.PRIMARY) return;
        if (onFaceClicked == null) return;

        double mx = e.getX();
        double my = e.getY();

        // Determine which face was clicked
        // (reuse position calculation from draw)
        double w = canvas.getWidth();
        double h = canvas.getHeight();
        double totalW = 4 * FACE_W + 3 * FACE_GAP;
        double totalH = 2 * (FACE_W + FACE_GAP) + FACE_W;
        double startX = (w - totalW) / 2;
        double startY = (h - totalH) / 2;
        double row1Y = startY + FACE_W + FACE_GAP;

        double[][] positions = new double[6][2];
        positions[Face.U.ordinal()] = new double[]{startX + (FACE_W + FACE_GAP), startY};
        positions[Face.L.ordinal()] = new double[]{startX, row1Y};
        positions[Face.F.ordinal()] = new double[]{startX + (FACE_W + FACE_GAP), row1Y};
        positions[Face.R.ordinal()] = new double[]{startX + 2 * (FACE_W + FACE_GAP), row1Y};
        positions[Face.B.ordinal()] = new double[]{startX + 3 * (FACE_W + FACE_GAP), row1Y};
        positions[Face.D.ordinal()] = new double[]{startX + (FACE_W + FACE_GAP), startY + 2 * (FACE_W + FACE_GAP)};

        for (Face face : Face.values()) {
            double fx = positions[face.ordinal()][0];
            double fy = positions[face.ordinal()][1];
            if (mx >= fx && mx <= fx + FACE_W && my >= fy && my <= fy + FACE_W) {
                // Determine CW/CCW based on click position relative to face center
                double cx = fx + FACE_W / 2;
                double cy = fy + FACE_W / 2;
                double dx = mx - cx;
                double dy = my - cy;
                boolean ccw = (dx * dy > 0); // simple heuristic
                onFaceClicked.accept(face);
                return;
            }
        }
    }
}
```

- [ ] **Step 2: 编译验证**

Run: `mvn compile -pl . -q`
Expected: BUILD SUCCESS

- [ ] **Step 3: 提交**

```bash
git add src/main/java/com/bingbaihanji/cube/view2d/CrossNetView.java
git commit -m "feat: add CrossNetView traditional cross-shaped 2D net"
```

---

## Task 9: ConcentricCirclesView — 同心圆 2D 展开

**Files:**
- Create: `src/main/java/com/bingbaihanji/cube/view2d/ConcentricCirclesView.java`

- [ ] **Step 1: 创建 ConcentricCirclesView 类**

```java
package com.bingbaihanji.cube.view2d;

import com.bingbaihanji.cube.model.CubeModel;
import com.bingbaihanji.cube.model.Face;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;

/**
 * Concentric circles net: 3 bundles of 3 circles each.
 * 54 intersection points = 54 facelets.
 * Ported from the HTML prototype.
 */
public class ConcentricCirclesView extends Pane {
    // Bundle centers at 120° apart on a triangle
    private static final double[] BUNDLE_ANGLES = {30, 270, 150}; // degrees
    private static final double BUNDLE_DIST = 150.0 / Math.sqrt(3);
    private static final double[] RADII = {126, 164, 203};
    private static final double STICKER_R = 9;

    // Axis → face pair mapping: axis 0(X) → R(+)/L(-), 1(Y) → U(+)/D(-), 2(Z) → F(+)/B(-)
    private static final Face[][] AXIS_FACES = {
        {Face.R, Face.L}, // X axis
        {Face.U, Face.D}, // Y axis
        {Face.F, Face.B}  // Z axis
    };

    private final CubeModel model;
    private final Canvas canvas;

    // Precomputed face→axis and sign for each face
    private static final int[] FACE_AXIS = {1, 1, 2, 2, 0, 0}; // U,D,F,B,R,L
    private static final int[] FACE_SIGN = {-1, 1, 1, -1, 1, -1}; // + or - face on its axis

    private java.util.function.Consumer<Face> onFaceClicked;

    public ConcentricCirclesView(CubeModel model) {
        this.model = model;
        this.canvas = new Canvas();
        getChildren().add(canvas);
        canvas.widthProperty().bind(widthProperty());
        canvas.heightProperty().bind(heightProperty());
        widthProperty().addListener((o, a, b) -> draw());
        heightProperty().addListener((o, a, b) -> draw());
        canvas.setOnMouseClicked(e -> {
            // Click handling for face rotation (simplified)
            if (onFaceClicked != null) {
                // Find nearest face center, determine face
                // (omitted for brevity — similar to HTML prototype logic)
            }
        });
        draw();
    }

    public void setOnFaceClicked(java.util.function.Consumer<Face> callback) {
        this.onFaceClicked = callback;
    }

    public void draw() {
        double w = canvas.getWidth();
        double h = canvas.getHeight();
        if (w <= 0 || h <= 0) return;

        GraphicsContext gc = canvas.getGraphicsContext2D();
        gc.clearRect(0, 0, w, h);

        double cx = w / 2;
        double cy = h / 2;

        // Scale to fit
        double maxR = RADII[2] + BUNDLE_DIST + STICKER_R;
        double scale = Math.min(w, h) / (2.2 * maxR);
        gc.save();
        gc.translate(cx, cy);
        gc.scale(scale, scale);

        // Compute bundle centers
        double[][] centers = new double[3][2];
        for (int i = 0; i < 3; i++) {
            double angle = Math.toRadians(BUNDLE_ANGLES[i]);
            centers[i][0] = BUNDLE_DIST * Math.cos(angle);
            centers[i][1] = BUNDLE_DIST * Math.sin(angle);
        }

        // Draw background circles
        gc.setStroke(Color.gray(0.7));
        gc.setLineWidth(0.5);
        for (int bundle = 0; bundle < 3; bundle++) {
            for (int r : RADII) {
                gc.strokeOval(centers[bundle][0] - r, centers[bundle][1] - r, 2 * r, 2 * r);
            }
        }

        // Draw bundle center dots
        gc.setFill(Color.gray(0.4));
        for (int bundle = 0; bundle < 3; bundle++) {
            gc.fillOval(centers[bundle][0] - 3, centers[bundle][1] - 3, 6, 6);
        }

        // Draw stickers at intersection points
        for (Face face : Face.values()) {
            drawFaceStickers(gc, face, centers);
        }

        gc.restore();
    }

    private void drawFaceStickers(GraphicsContext gc, Face face, double[][] centers) {
        int axis = face.axis;
        int sign = face.value;

        // The two OTHER axes' circles intersect to give this face's stickers
        int[] otherAxes = new int[2];
        int idx = 0;
        for (int a = 0; a < 3; a++) {
            if (a != axis) otherAxes[idx++] = a;
        }
        int ax1 = otherAxes[0], ax2 = otherAxes[1];

        Face[][] grid = model.getFaceGrid(face);
        int[] tangentAxes = face.tangentAxes();

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                // Determine which radii to use from each bundle
                int pos1 = getPosOnAxis(face, row, col, tangentAxes[0]);
                int pos2 = getPosOnAxis(face, row, col, tangentAxes[1]);

                int r1 = RADII[pos1 + 1]; // map -1,0,1 to RADII index
                int r2 = RADII[pos2 + 1];

                // Find intersection of two circles
                double[] pt = circleIntersection(
                    centers[ax1][0], centers[ax1][1], r1,
                    centers[ax2][0], centers[ax2][1], r2,
                    sign > 0);

                if (pt != null) {
                    Face sticker = grid[row][col];
                    Color color = sticker != null ? sticker.color : Face.CORE_COLOR;
                    gc.setFill(color);
                    gc.fillOval(pt[0] - STICKER_R, pt[1] - STICKER_R,
                        2 * STICKER_R, 2 * STICKER_R);
                    gc.setStroke(Color.gray(0.3));
                    gc.setLineWidth(0.8);
                    gc.strokeOval(pt[0] - STICKER_R, pt[1] - STICKER_R,
                        2 * STICKER_R, 2 * STICKER_R);
                }
            }
        }
    }

    private int getPosOnAxis(Face face, int row, int col, int axis) {
        // Map row/col to cubie position on the given axis
        // This is face-specific
        int[] tangentAxes = face.tangentAxes();
        if (axis == tangentAxes[0]) return row - 1;
        if (axis == tangentAxes[1]) return col - 1;
        return face.value; // the face's own axis
    }

    /** Finds intersection of two circles. Returns the one closer/farther from origin. */
    private double[] circleIntersection(double x1, double y1, double r1,
                                        double x2, double y2, double r2,
                                        boolean closerToOrigin) {
        double dx = x2 - x1, dy = y2 - y1;
        double d = Math.sqrt(dx * dx + dy * dy);
        if (d > r1 + r2 || d < Math.abs(r1 - r2) || d == 0) return null;

        double a = (r1 * r1 - r2 * r2 + d * d) / (2 * d);
        double h2 = r1 * r1 - a * a;
        if (h2 < 0) return null;
        double h = Math.sqrt(h2);

        double mx = x1 + a * dx / d;
        double my = y1 + a * dy / d;

        double ix = mx + h * dy / d;
        double iy = my - h * dx / d;
        double jx = mx - h * dy / d;
        double jy = my + h * dx / d;

        // Choose based on distance to origin
        double di = ix * ix + iy * iy;
        double dj = jx * jx + jy * jy;

        if (closerToOrigin) {
            return di <= dj ? new double[]{ix, iy} : new double[]{jx, jy};
        } else {
            return di > dj ? new double[]{ix, iy} : new double[]{jx, jy};
        }
    }
}
```

- [ ] **Step 2: 编译验证**

Run: `mvn compile -pl . -q`
Expected: BUILD SUCCESS

- [ ] **Step 3: 提交**

```bash
git add src/main/java/com/bingbaihanji/cube/view2d/ConcentricCirclesView.java
git commit -m "feat: add ConcentricCirclesView ported from HTML prototype"
```

---

## Task 10: MoveHistory — 撤销/重做栈

**Files:**
- Create: `src/main/java/com/bingbaihanji/cube/engine/MoveHistory.java`

- [ ] **Step 1: 创建 MoveHistory 类**

```java
package com.bingbaihanji.cube.engine;

import com.bingbaihanji.cube.model.Move;
import java.util.ArrayList;
import java.util.List;

public class MoveHistory {
    private final List<List<Move>> undoStack = new ArrayList<>();
    private final List<List<Move>> redoStack = new ArrayList<>();
    private final List<Move> allMoves = new ArrayList<>(); // flat list for export

    /** Records a single move as one undo step. */
    public void record(Move move) {
        record(List.of(move));
    }

    /** Records a list of moves as one undo step (e.g., scramble). */
    public void record(List<Move> moves) {
        undoStack.add(List.copyOf(moves));
        redoStack.clear();
        allMoves.addAll(moves);
    }

    /** Returns the reversed moves for undo, or null if nothing to undo. */
    public List<Move> undo() {
        if (undoStack.isEmpty()) return null;
        List<Move> step = undoStack.removeLast();
        redoStack.add(step);
        // Remove from allMoves
        for (int i = 0; i < step.size(); i++) {
            allMoves.removeLast();
        }
        // Return reversed
        List<Move> reversed = new ArrayList<>();
        for (int i = step.size() - 1; i >= 0; i--) {
            reversed.add(step.get(i).reverse());
        }
        return reversed;
    }

    /** Returns the moves for redo, or null if nothing to redo. */
    public List<Move> redo() {
        if (redoStack.isEmpty()) return null;
        List<Move> step = redoStack.removeLast();
        undoStack.add(step);
        allMoves.addAll(step);
        return List.copyOf(step);
    }

    public boolean canUndo() { return !undoStack.isEmpty(); }
    public boolean canRedo() { return !redoStack.isEmpty(); }

    /** Returns all moves as a flat list for export. */
    public List<Move> getAllMoves() {
        return List.copyOf(allMoves);
    }

    /** Clears all history. */
    public void clear() {
        undoStack.clear();
        redoStack.clear();
        allMoves.clear();
    }

    /** Exports all moves as standard notation string. */
    public String toNotation() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < allMoves.size(); i++) {
            if (i > 0) sb.append(' ');
            sb.append(allMoves.get(i).toNotation());
        }
        return sb.toString();
    }
}
```

- [ ] **Step 2: 编译验证**

Run: `mvn compile -pl . -q`
Expected: BUILD SUCCESS

- [ ] **Step 3: 提交**

```bash
git add src/main/java/com/bingbaihanji/cube/engine/MoveHistory.java
git commit -m "feat: add MoveHistory with undo/redo and notation export"
```

---

## Task 11: MoveEngine — 操作执行协调器

**Files:**
- Create: `src/main/java/com/bingbaihanji/cube/engine/MoveEngine.java`

- [ ] **Step 1: 创建 MoveEngine 类**

```java
package com.bingbaihanji.cube.engine;

import com.bingbaihanji.cube.model.CubeModel;
import com.bingbaihanji.cube.model.Move;
import com.bingbaihanji.cube.view3d.Cube3DView;
import javafx.application.Platform;

import java.util.List;

/**
 * Coordinates move execution: model update + 3D animation + 2D refresh.
 * All moves flow through this engine.
 */
public class MoveEngine {
    private final CubeModel model;
    private final Cube3DView cube3DView;
    private final MoveHistory history;
    private Runnable onViewRefreshNeeded; // callback to refresh 2D views

    public MoveEngine(CubeModel model, Cube3DView cube3DView) {
        this.model = model;
        this.cube3DView = cube3DView;
        this.history = new MoveHistory();
    }

    public void setOnViewRefreshNeeded(Runnable callback) {
        this.onViewRefreshNeeded = callback;
    }

    /** Execute a move with animation. Records in history. */
    public void executeMove(Move move) {
        executeMove(move, true);
    }

    /** Execute a move, optionally recording in history. */
    public void executeMove(Move move, boolean record) {
        if (cube3DView.isAnimating()) return;

        cube3DView.animateMove(move, () -> {
            if (record) history.record(move);
            refreshViews();
        });
    }

    /** Execute a sequence of moves with animation. Records as one undo step. */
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

    /** Scrambles the cube with random moves. */
    public void scramble(int moveCount) {
        List<Move> moves = model.scramble(moveCount);
        history.record(moves);
        cube3DView.refreshFromModel();
        refreshViews();
    }

    /** Undo the last move. */
    public void undo() {
        if (!history.canUndo() || cube3DView.isAnimating()) return;
        List<Move> reversed = history.undo();
        if (reversed != null) {
            executeSequenceRecursive(reversed, 0, null);
        }
    }

    /** Redo the last undone move. */
    public void redo() {
        if (!history.canRedo() || cube3DView.isAnimating()) return;
        List<Move> moves = history.redo();
        if (moves != null) {
            executeSequenceRecursive(moves, 0, null);
        }
    }

    /** Resets the cube to solved state. */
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
```

- [ ] **Step 2: 编译验证**

Run: `mvn compile -pl . -q`
Expected: BUILD SUCCESS

- [ ] **Step 3: 提交**

```bash
git add src/main/java/com/bingbaihanji/cube/engine/MoveEngine.java
git commit -m "feat: add MoveEngine to coordinate moves, animation, and history"
```

---

## Task 12: CubeController — 主控制器

**Files:**
- Create: `src/main/java/com/bingbaihanji/cube/CubeController.java`

- [ ] **Step 1: 创建 CubeController 类**

```java
package com.bingbaihanji.cube;

import com.bingbaihanji.cube.engine.MoveEngine;
import com.bingbaihanji.cube.model.CubeModel;
import com.bingbaihanji.cube.model.Face;
import com.bingbaihanji.cube.model.Move;
import com.bingbaihanji.cube.view2d.ConcentricCirclesView;
import com.bingbaihanji.cube.view2d.CrossNetView;
import com.bingbaihanji.cube.view3d.Cube3DView;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class CubeController {
    private final Stage stage;
    private final CubeModel model;
    private final Cube3DView cube3DView;
    private final CrossNetView crossNetView;
    private final ConcentricCirclesView circlesView;
    private final MoveEngine engine;

    private StackPane view2DContainer;
    private boolean showCrossNet = true;
    private Label statusLeft;
    private Label statusRight;

    public CubeController(Stage stage) {
        this.stage = stage;
        this.model = new CubeModel();
        this.cube3DView = new Cube3DView(model);
        this.crossNetView = new CrossNetView(model);
        this.circlesView = new ConcentricCirclesView(model);
        this.engine = new MoveEngine(model, cube3DView);

        init();
    }

    private void init() {
        // Wire engine to refresh 2D views
        engine.setOnViewRefreshNeeded(() -> {
            crossNetView.draw();
            circlesView.draw();
        });

        // Wire 2D face click → execute move
        crossNetView.setOnFaceClicked(face -> engine.executeMove(new Move(face, false)));
        circlesView.setOnFaceClicked(face -> engine.executeMove(new Move(face, false)));

        // Wire 3D face drag → execute move
        cube3DView.getSubScene().addEventFilter(javafx.scene.input.MouseEvent.MOUSE_PRESSED, e -> {});
        // FaceDragHandler is wired inside Cube3DView, we need to connect it to engine
        // This will be handled by adding a callback in Cube3DView's FaceDragHandler
    }

    /** Builds the main UI layout. */
    public BorderPane buildUI() {
        BorderPane root = new BorderPane();

        // Top: menu bar
        root.setTop(buildMenuBar());

        // Center: split pane (3D left, 2D right)
        SplitPane splitPane = new SplitPane();
        splitPane.setDividerPositions(0.6);

        // 3D viewport with mini axes overlay
        StackPane viewport3D = new StackPane(cube3DView.getSubScene(), cube3DView.getMiniAxes().getCanvas());
        StackPane.setAlignment(cube3DView.getMiniAxes().getCanvas(), javafx.geometry.Pos.TOP_LEFT);
        StackPane.setMargin(cube3DView.getMiniAxes().getCanvas(), new javafx.geometry.Insets(5));
        viewport3D.getStyleClass().add("viewport-3d");
        viewport3D.setMinWidth(400);

        // 2D viewport with toolbar
        VBox viewport2D = build2DPanel();
        viewport2D.setMinWidth(300);

        splitPane.getItems().addAll(viewport3D, viewport2D);
        root.setCenter(splitPane);

        // Bottom: status bar
        HBox statusBar = buildStatusBar();
        root.setBottom(statusBar);

        return root;
    }

    private MenuBar buildMenuBar() {
        MenuBar menuBar = new MenuBar();

        // 操作 menu
        Menu opMenu = new Menu("操作(O)");
        MenuItem scramble = new MenuItem("打乱    Ctrl+S");
        scramble.setOnAction(e -> engine.scramble(16));
        MenuItem reset = new MenuItem("重置    Ctrl+R");
        reset.setOnAction(e -> engine.reset());
        MenuItem exit = new MenuItem("退出");
        exit.setOnAction(e -> stage.close());
        opMenu.getItems().addAll(scramble, reset, new SeparatorMenuItem(), exit);

        // 编辑 menu
        Menu editMenu = new Menu("编辑(E)");
        MenuItem undo = new MenuItem("撤销    Ctrl+Z");
        undo.setOnAction(e -> engine.undo());
        MenuItem redo = new MenuItem("重做    Ctrl+Y");
        redo.setOnAction(e -> engine.redo());
        editMenu.getItems().addAll(undo, redo);

        // 视图 menu
        Menu viewMenu = new Menu("视图(V)");
        // 3D presets
        Menu presets = new Menu("3D视角");
        for (var preset : com.bingbaihanji.camera.ViewPreset.values()) {
            MenuItem item = new MenuItem(preset.name());
            item.setOnAction(e -> cube3DView.setViewPreset(preset));
            presets.getItems().add(item);
        }
        // 2D view toggle
        RadioMenuItem crossItem = new RadioMenuItem("十字展开");
        RadioMenuItem circlesItem = new RadioMenuItem("同心圆");
        crossItem.setSelected(true);
        ToggleGroup tg2d = new ToggleGroup();
        crossItem.setToggleGroup(tg2d);
        circlesItem.setToggleGroup(tg2d);
        crossItem.setOnAction(e -> switch2DView(true));
        circlesItem.setOnAction(e -> switch2DView(false));

        CheckMenuItem axesItem = new CheckMenuItem("显示坐标轴");
        axesItem.setSelected(true);

        viewMenu.getItems().addAll(presets, new SeparatorMenuItem(),
            crossItem, circlesItem, new SeparatorMenuItem(), axesItem);

        // 工具 menu
        Menu toolsMenu = new Menu("工具(T)");
        MenuItem export = new MenuItem("导出步骤");
        export.setOnAction(e -> exportSteps());
        MenuItem screenshot = new MenuItem("截图");
        screenshot.setOnAction(e -> takeScreenshot());
        toolsMenu.getItems().addAll(export, screenshot);

        menuBar.getMenus().addAll(opMenu, editMenu, viewMenu, toolsMenu);
        return menuBar;
    }

    private VBox build2DPanel() {
        VBox box = new VBox(4);

        // Toolbar with 2D view toggle
        ToolBar toolbar = new ToolBar();
        ToggleButton crossBtn = new ToggleButton("十字展开");
        ToggleButton circlesBtn = new ToggleButton("同心圆");
        crossBtn.setSelected(true);
        ToggleGroup tg = new ToggleGroup();
        crossBtn.setToggleGroup(tg);
        circlesBtn.setToggleGroup(tg);
        crossBtn.setOnAction(e -> switch2DView(true));
        circlesBtn.setOnAction(e -> switch2DView(false));
        toolbar.getItems().addAll(crossBtn, circlesBtn);

        // 2D view container
        view2DContainer = new StackPane(crossNetView);
        view2DContainer.getStyleClass().add("viewport-2d");
        VBox.setVgrow(view2DContainer, Priority.ALWAYS);

        box.getChildren().addAll(toolbar, view2DContainer);
        return box;
    }

    private HBox buildStatusBar() {
        statusLeft = new Label("就绪");
        statusRight = new Label("U/D/F/B/L/R 旋转面 | Shift=逆时针");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox bar = new HBox(10, statusLeft, spacer, statusRight);
        bar.getStyleClass().add("status-bar");
        return bar;
    }

    private void switch2DView(boolean showCross) {
        this.showCrossNet = showCross;
        view2DContainer.getChildren().clear();
        view2DContainer.getChildren().add(showCross ? crossNetView : circlesView);
    }

    /** Attaches keyboard shortcuts to the scene. */
    public void attachKeyboardShortcuts(Scene scene) {
        scene.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (cube3DView.isAnimating()) return;

            // Face rotation shortcuts
            Face face = null;
            boolean shift = e.isShiftDown();

            if (e.getCode() == KeyCode.U) face = Face.U;
            else if (e.getCode() == KeyCode.D) face = Face.D;
            else if (e.getCode() == KeyCode.F) face = Face.F;
            else if (e.getCode() == KeyCode.B) face = Face.B;
            else if (e.getCode() == KeyCode.R) face = Face.R;
            else if (e.getCode() == KeyCode.L) face = Face.L;

            if (face != null) {
                engine.executeMove(new Move(face, shift));
                statusLeft.setText("旋转 " + face.notation + (shift ? " 逆时针" : " 顺时针"));
                e.consume();
                return;
            }

            // Undo/Redo
            if (e.getCode() == KeyCode.Z && e.isControlDown()) {
                engine.undo();
                e.consume();
            } else if (e.getCode() == KeyCode.Y && e.isControlDown()) {
                engine.redo();
                e.consume();
            } else if (e.getCode() == KeyCode.S && e.isControlDown()) {
                engine.scramble(16);
                e.consume();
            }
        });
    }

    private void exportSteps() {
        FileChooser fc = new FileChooser();
        fc.setTitle("导出操作步骤");
        fc.setInitialFileName("rubik_moves_" +
            LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")) + ".txt");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("文本文件", "*.txt"));
        File file = fc.showSaveDialog(stage);
        if (file != null) {
            try (FileWriter fw = new FileWriter(file)) {
                String notation = engine.getHistory().toNotation();
                int total = engine.getHistory().getAllMoves().size();
                fw.write("魔方操作步骤\n");
                fw.write("============\n");
                fw.write("总步数: " + total + "\n\n");
                fw.write(notation + "\n");
                statusLeft.setText("已导出到: " + file.getName());
            } catch (IOException ex) {
                statusLeft.setText("导出失败: " + ex.getMessage());
            }
        }
    }

    private void takeScreenshot() {
        FileChooser fc = new FileChooser();
        fc.setTitle("保存截图");
        fc.setInitialFileName("rubik_" +
            LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")) + ".png");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("PNG 图片", "*.png"));
        File file = fc.showSaveDialog(stage);
        if (file != null) {
            javafx.scene.image.WritableImage img = stage.getScene().snapshot(null);
            try {
                javax.imageio.ImageIO.write(
                    javafx.embed.swing.SwingFXUtils.fromFXImage(img, null),
                    "png", file);
                statusLeft.setText("截图已保存: " + file.getName());
            } catch (IOException ex) {
                statusLeft.setText("截图失败: " + ex.getMessage());
            }
        }
    }
}
```

- [ ] **Step 2: 编译验证**

Run: `mvn compile -pl . -q`
Expected: BUILD SUCCESS

- [ ] **Step 3: 提交**

```bash
git add src/main/java/com/bingbaihanji/cube/CubeController.java
git commit -m "feat: add CubeController with menu, keyboard, export, screenshot"
```

---

## Task 13: CubeApp — Application 入口

**Files:**
- Create: `src/main/java/com/bingbaihanji/cube/CubeApp.java`
- Modify: `src/main/java/com/bingbaihanji/Main.java`
- Modify: `pom.xml`

- [ ] **Step 1: 创建 CubeApp 类**

```java
package com.bingbaihanji.cube;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.layout.BorderPane;
import javafx.stage.Stage;

public class CubeApp extends Application {

    @Override
    public void start(Stage primaryStage) {
        CubeController controller = new CubeController(primaryStage);
        BorderPane root = controller.buildUI();

        Scene scene = new Scene(root, 1200, 800);
        scene.getStylesheets().add(
            getClass().getResource("/css/theme.css").toExternalForm());

        controller.attachKeyboardShortcuts(scene);

        primaryStage.setTitle("魔方模拟器 - MagicCubeView");
        primaryStage.setScene(scene);
        primaryStage.show();
    }
}
```

- [ ] **Step 2: 修改 Main.java**

```java
package com.bingbaihanji;

import com.bingbaihanji.cube.CubeApp;
import javafx.application.Application;

public class Main {
    public static void main(String[] args) {
        Application.launch(CubeApp.class, args);
    }
}
```

- [ ] **Step 3: 修改 pom.xml 主类**

将 `<mainClass>com.bingbaihanji.StartMain</mainClass>` 改为 `<mainClass>com.bingbaihanji.Main</mainClass>`。

同时确保 `javafx-graphics` 依赖存在（3D 需要）。检查 `<dependencies>` 中是否有：
```xml
<dependency>
    <groupId>org.openjfx</groupId>
    <artifactId>javafx-graphics</artifactId>
    <version>25.0.3</version>
</dependency>
```

- [ ] **Step 4: 编译验证**

Run: `mvn compile -pl . -q`
Expected: BUILD SUCCESS

- [ ] **Step 5: 运行验证**

Run: `mvn javafx:run -pl .`
Expected: 窗口打开，显示 SplitPane 左侧 3D 魔方、右侧 2D 展开

- [ ] **Step 6: 提交**

```bash
git add src/main/java/com/bingbaihanji/cube/CubeApp.java \
        src/main/java/com/bingbaihanji/Main.java \
        pom.xml
git commit -m "feat: add CubeApp entry point and wire up Main class"
```

---

## Task 14: 集成联调与修复

**Files:**
- Modify: 多个文件按需修复

- [ ] **Step 1: 运行应用，检查 3D 魔方是否正确显示**

Run: `mvn javafx:run -pl .`
检查项：
- 27 个 cubie 是否全部可见
- 颜色是否正确（U=黄, D=白, F=蓝, B=绿, R=红, L=橙）
- 相机角度是否合理（能看到 3 个面）

- [ ] **Step 2: 测试面拖拽旋转**

- 在 3D 视图中点击某个面并拖拽
- 检查是否触发了正确的面旋转
- 检查动画是否流畅

- [ ] **Step 3: 测试 2D 视图同步**

- 通过键盘或拖拽旋转一个面
- 检查右侧 2D 视图是否同步更新
- 切换两种 2D 视图模式

- [ ] **Step 4: 测试菜单功能**

- 打乱：点击"操作→打乱"
- 撤销/重做：Ctrl+Z / Ctrl+Y
- 导出：工具→导出步骤
- 截图：工具→截图
- 视角切换：视图→3D视角

- [ ] **Step 5: 测试键盘快捷键**

- 按 U/D/F/B/L/R 旋转面
- Shift+字母 = 逆时针

- [ ] **Step 6: 修复发现的问题**

记录并修复所有发现的问题。

- [ ] **Step 7: 最终提交**

```bash
git add -A
git commit -m "fix: integration fixes and polish"
```

---

## 实现顺序总结

| # | Task | 依赖 |
|---|------|------|
| 1 | Face + Cubie + Move 数据模型 | - |
| 2 | CubeModel 状态管理 | 1 |
| 3 | CubeModel 单元测试 | 2 |
| 4 | Cubie3D 渲染 | 1 |
| 5 | Cube3DView 场景 | 4 |
| 6 | FaceDragHandler 交互 | 5 |
| 7 | CSS 主题 | - |
| 8 | CrossNetView 2D 展开 | 2 |
| 9 | ConcentricCirclesView 2D 展开 | 2 |
| 10 | MoveHistory 撤销/重做 | 1 |
| 11 | MoveEngine 协调器 | 2, 5, 10 |
| 12 | CubeController 主控制器 | 全部 |
| 13 | CubeApp 入口 | 12 |
| 14 | 集成联调 | 13 |

**可并行的 Task**: 1, 7 可并行; 4, 8, 9, 10 可在 1-2 完成后并行; 6 在 5 完成后; 11 在 5+10 完成后。
