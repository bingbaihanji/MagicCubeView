# MagicCubeView - JavaFX 3D 魔方应用设计文档

## 概述

使用 JavaFX 3D 功能实现一个三阶魔方模拟器，支持 3D 交互旋转和 2D 展开视图同步更新。基于已有的 MagicCubeView 相机/数学库构建。

## 需求总结

| 维度 | 决定 |
|------|------|
| 2D 展开 | 两种模式可切换：传统十字形 + 原型同心圆 |
| 3D 交互 | 鼠标拖拽旋转面 |
| 菜单功能 | 打乱、撤销/重做、导出步骤、截图、重置、视角切换 |
| 视觉风格 | 沿用原型暖黄色主题 |
| 键盘快捷键 | U/D/F/B/L/R，Shift=逆时针 |

## 架构设计

### 包结构

```
com.bingbaihanji/
├── Main.java                        -- 应用入口
├── cube/
│   ├── CubeApp.java                -- Application 类，Stage/Scene 搭建
│   ├── CubeController.java         -- 主控制器，协调所有组件
│   ├── model/
│   │   ├── CubeModel.java          -- 27个cubie状态、旋转逻辑、面网格提取
│   │   ├── Cubie.java              -- 单个cubie：位置、方向、颜色
│   │   ├── Face.java               -- 枚举：U/D/F/B/L/R，含轴/颜色/法线
│   │   └── Move.java               -- 操作表示：面 + 方向(CW/CCW)
│   ├── view3d/
│   │   ├── Cube3DView.java         -- 3D魔方SubScene，构建27个Cubie3D
│   │   ├── Cubie3D.java            -- 单个3D cubie：6个Box面+PhongMaterial
│   │   └── FaceDragHandler.java    -- 面拖拽旋转检测与动画
│   ├── view2d/
│   │   ├── CrossNetView.java       -- 传统十字形展开(Canvas绘制)
│   │   ├── ConcentricCirclesView.java -- 同心圆展开(Canvas绘制)
│   │   └── View2DSwitcher.java     -- 2D视图切换器
│   ├── engine/
│   │   ├── MoveEngine.java         -- 执行操作、协调动画
│   │   └── MoveHistory.java        -- 撤销/重做栈
│   └── util/
│       ├── ExportUtil.java         -- 导出操作步骤
│       └── ScreenshotUtil.java     -- 截图功能
├── camera/          -- 复用：CameraSystem, CameraConfig, ViewPreset
├── interaction/     -- 复用：MouseInteraction
├── matrix/          -- 复用：Matrix3, Vector3, ArcBall
├── quaternion/      -- 复用：Quaternion
├── rotation/        -- 复用：RotationStrategy, QuaternionRotation
├── view/            -- 复用：MiniAxes
└── world/           -- 复用：GroupTransform
```

**核心原则**：CubeModel 是唯一状态源，3D 和 2D 视图都从它读取数据，保证同步。

### 复用现有组件

| 组件 | 用途 |
|------|------|
| CameraSystem | 3 层相机变换、透视/正交切换、视角预设 |
| MouseInteraction | ArcBall 旋转、平移、缩放 |
| MiniAxes | 坐标轴小部件 |
| Vector3 / Matrix3 | 向量/矩阵运算 |
| Quaternion | 四元数旋转 |
| GroupTransform | 场景图变换 |

## 魔方模型设计

### Cubie 数据结构

```java
class Cubie {
    int[] pos;          // 整数坐标 [-1, 0, 1]³
    Matrix3 orient;     // 3x3 旋转矩阵，初始为单位矩阵
    Map<LocalFace, FaceColor> paint;  // 面颜色映射
}
```

- 27 个 cubie，位置覆盖 [-1, 0, 1]³
- 只有外层 cubie 的朝外面有颜色
- 内层（核心）不参与渲染

### 坐标系映射

| | HTML 原型 | JavaFX 3D |
|---|---|---|
| X | 右 | 右 |
| Y | 上 | 下 |
| Z | 朝屏幕外 | 朝屏幕内 |

映射公式：`javafxX = modelX, javafxY = -modelY, javafxZ = -modelZ`

### 面定义

| 面 | 轴 | 值 | 颜色 | 色值 | JavaFX 法线 |
|---|---|---|---|---|---|
| U(上) | Y | -1 | 黄 | #f7d000 | (0,-1,0) |
| D(下) | Y | +1 | 白 | #f5f5f5 | (0,+1,0) |
| F(前) | Z | +1 | 蓝 | #1e6fd6 | (0,0,+1) |
| B(后) | Z | -1 | 绿 | #1faa4a | (0,0,-1) |
| R(右) | X | +1 | 红 | #d92121 | (+1,0,0) |
| L(左) | X | -1 | 橙 | #ff7a1a | (-1,0,0) |

### 旋转应用 (applyMove)

1. 根据面选择旋转矩阵（如 U 面绕 Y 轴转 90°）
2. CW：直接乘；CCW：转置后乘（正交矩阵的逆=转置）
3. 更新受影响的 9 个 cubie 的 pos 和 orient
4. 触发监听器通知视图更新

### 面网格提取 (getFaceGrid)

1. 遍历 27 个 cubie，找出在目标层上的 9 个
2. 对每个 cubie，计算其局部哪个面朝外（法线 × orient⁻¹）
3. 读取该面的 paint 颜色，填入 3×3 网格

## 3D 渲染设计

### Cubie3D 实现

- 每个 cubie 是一个 `Group`，包含最多 6 个 `Box` 子节点
- Box 尺寸：`0.9 × 0.9 × 0.9`（留 0.1 间隙）
- 每个 Box 使用 `PhongMaterial`，设置对应的面颜色
- 朝内的面使用深灰色 `#2a2a2a`（核心色）
- 使用 `selfIlluminationMap` 让颜色更鲜艳

### 位置与方向

- cubie 的世界位置 = `pos × 1.0`（间距 1.0 单位）
- 方向通过 orient 矩阵转换为 JavaFX 的 `Affine` 变换
- 坐标系转换内置于渲染逻辑中

### 相机设置

- 复用 `CameraSystem`，默认透视相机
- 初始距离约 -10 单位，FOV 30°
- 默认视角：X 旋转 -24°, Y 旋转 -35°
- 支持 ArcBall 旋转、滚轮缩放
- 复用 `MiniAxes` 显示在角落

## 面拖拽交互设计

### 检测流程

1. 鼠标按下 → 射线检测（PickResult）→ 判断命中 cubie 的哪个面
2. 记录：命中的面(Face)、命中点坐标
3. 鼠标拖拽 → 计算拖拽方向向量
4. 将拖拽方向投影到该面的两个可能旋转轴上
5. 选择投影更大的轴，符号决定 CW/CCW
6. 拖拽距离超过阈值（30px）→ 触发旋转

### 射线检测

- 使用 JavaFX 的 `PickResult` 从 SubScene 鼠标事件获取
- `PickResult.getIntersectedNode()` 获取命中的 Box
- 通过 Box 的平移确定属于哪个 cubie 的哪个面

### 旋转轴确定（以 U 面为例）

- U 面法线 = (0, -1, 0)
- 两个可能的旋转轴：X 轴和 Z 轴
- 拖拽方向投影到 X 轴 → 判断绕 Z 轴旋转方向
- 拖拽方向投影到 Z 轴 → 判断绕 X 轴旋转方向

### 动画

- 将 9 个受影响的 cubie 移入旋转 Group
- 使用 `RotateTransition`（Duration 400ms，Interpolator.EASE_BOTH）
- 动画完成后：更新模型状态 → 重建 cubie → 同步 2D

### 与相机旋转的协调

- 鼠标按下时先做射线检测
- 命中 cubie → 面拖拽模式，禁用相机旋转
- 未命中 → 交给 MouseInteraction 处理相机

## 2D 视图设计

### 模式一：传统十字形展开 (CrossNetView)

```
        [U]
   [L]  [F]  [R]  [B]
        [D]
```

- Canvas 绘制
- 每个面 = 3×3 色块网格
- 色块大小：40×40px，间距 2px
- 面之间间距：8px
- 色块带圆角（radius=3px）

### 模式二：同心圆展开 (ConcentricCirclesView)

移植自 HTML 原型，Canvas 绘制：

- 3 组同心圆（X/Y/Z 轴），中心在等边三角形顶点
- 圆半径：[126, 164, 203]（按比例缩放）
- 54 个交叉点 = 54 个色块圆（半径 9px）
- 绘制 9 条背景圆线 + 54 个色块

### 2D 视图交互

- 点击面的色块区域 → 旋转该面
- 鼠标位置相对于面中心判断 CW/CCW
- 悬停高亮旋转方向提示

### 同步机制（双向）

- CubeModel 注册监听器（Listener 模式）
- **3D → 2D**：3D 面拖拽旋转 → 更新模型 → 触发监听器 → 2D 重绘
- **2D → 3D**：2D 点击面旋转 → 更新模型 → 触发监听器 → 3D 重建 cubie 位置/颜色
- **菜单/键盘 → 两者**：菜单或键盘操作 → 更新模型 → 触发监听器 → 3D 和 2D 同时更新
- 2D/3D 重绘都从 `model.getFaceGrid(face)` 读取最新状态

### 视图切换

- 工具栏 ToggleButton 切换
- 切换时替换 Canvas 绘制逻辑

## 菜单与功能设计

### 菜单栏结构

```
操作(&O)  编辑(&E)  视图(&V)  工具(&T)
├─ 打乱     ├─ 撤销    ├─ 3D视角    ├─ 导出步骤
├─ 重置     └─ 重做    │  ├─ 前/后   └─ 截图
└─ 退出                │  ├─ 左/右
                       │  └─ 上/下
                       ├─ 2D视图
                       │  ├─ 十字展开
                       │  └─ 同心圆
                       └─ 显示坐标轴
```

### 键盘快捷键

| 按键 | 操作 | Shift+按键 |
|------|------|-----------|
| U | 上面 CW | 上面 CCW |
| D | 下面 CW | 下面 CCW |
| F | 前面 CW | 前面 CCW |
| B | 后面 CW | 后面 CCW |
| R | 右面 CW | 右面 CCW |
| L | 左面 CW | 左面 CCW |
| Ctrl+Z | 撤销 | - |
| Ctrl+Y | 重做 | - |

### 导出步骤

- 格式：标准魔方记号（R U R' U' F2 D' ...）
- CW = 面字母，CCW = 面字母 + '，180° = 面字母 + 2
- 保存为 .txt 文件，带时间戳
- 包含操作总数

### 截图

- `WritableImage` + `scene.snapshot()` 截取场景
- 保存为 PNG，带时间戳文件名
- FileChooser 选择保存位置

### 撤销/重做

- MoveHistory 维护 undoStack 和 redoStack
- 每次操作压入 undoStack，清空 redoStack
- 撤销：弹出 → 反转操作 → 压入 redoStack
- 支持单步和组合操作

## 界面布局

```
┌─────────────────────────────────────────────────┐
│  菜单栏 (MenuBar)                                │
├──────────────────────────┬──────────────────────┤
│                          │  工具栏 (2D切换按钮)   │
│     3D 魔方视图           ├──────────────────────┤
│   (SubScene + MiniAxes)  │                      │
│                          │   2D 展开视图          │
│                          │  (Canvas)             │
│                          │                      │
├──────────────────────────┴──────────────────────┤
│  状态栏 (操作提示/快捷键说明)                      │
└─────────────────────────────────────────────────┘
```

- SplitPane 分隔左右，可拖拽调整
- 默认比例：3D 60%，2D 40%
- 3D 最小宽度 400px，2D 最小宽度 300px

## 视觉主题（暖黄色）

### CSS 变量

```css
-root-bg: #f1e9cf;
-panel-bg: #fbf6e6;
-accent: #a06a2c;
-accent-hover: #c4843a;
-text: #3a2a1a;
-text-light: #8a7a6a;

-face-U: #f7d000;
-face-D: #f5f5f5;
-face-F: #1e6fd6;
-face-B: #1faa4a;
-face-R: #d92121;
-face-L: #ff7a1a;
-face-core: #2a2a2a;

-menu-bg: #e8d8b8;
-menu-hover: #d4c4a4;
-btn-bg: #d4c4a4;
-btn-border: #a06a2c;
```

### 3D 视图背景

- 线性渐变：#2a2a2a（顶部）→ #1a1a1a（底部）

### 状态栏

- 左侧：当前操作提示
- 右侧：快捷键提示

## 技术约束

- Java 25 + JavaFX 25.0.3
- Maven 构建
- 不做国际化
- 不使用外部 JS 库，纯 JavaFX 实现
