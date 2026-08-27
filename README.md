# MagicCubeView — 3D 魔方模拟器

基于 **Java 25 + JavaFX 25** 的三阶魔方模拟器，支持 3D 交互旋转与 2D 同心圆展开动画。

## 功能特性

- **3D 魔方渲染** — Phong 材质 + 双光源，国际标准配色（上白下黄前绿后蓝右红左橙）
- **ArcBall 旋转** — 鼠标左键拖拽旋转整个魔方，四元数插值平滑无万向锁
- **面旋转** — Ctrl+左键拖拽旋转单层，支持键盘快捷键（U/D/F/B/R/L，Shift 逆时针）
- **2D 同心圆展开** — 3 组×3 个同心圆，54 个交点对应 54 个贴纸，面旋转时贴纸沿圆弧飞行
- **2D 十字展开** — 经典十字网展开图，点击面可触发旋转
- **控制面板** — 右侧面板提供 CW/CCW 按钮控制每个面的旋转
- **ViewingAxes** — 左上角3D 坐标轴指示器，带投影椭圆与轴标签
- **撤销/重做** — 完整的操作历史记录
- **打乱/重置** — 一键打乱或恢复初始状态
- **导出步骤** — 将操作历史导出为文本文件

## 技术栈

| 组件 | 版本 |
|------|------|
| Java | 25 |
| JavaFX | 25.0.3 |
| Maven | 3.9+ |

## 项目结构

```
src/main/java/com/bingbaihanji/
├── Main.java                          # 入口
├── cube/
│   ├── CubeApp.java                   # Application 启动类
│   ├── CubeController.java            # 主控制器（菜单、布局、快捷键）
│   ├── model/
│   │   ├── CubeModel.java             # 魔方状态模型（27 个 cubie）
│   │   ├── Cubie.java                 # 单个方块（位置、朝向、贴纸）
│   │   ├── Face.java                  # 面枚举（U/D/F/B/R/L + 颜色）
│   │   └── Move.java                  # 操作记录（面、方向、次数）
│   ├── engine/
│   │   ├── MoveEngine.java            # 操作协调（3D 动画 ↔ 模型更新）
│   │   └── MoveHistory.java           # 撤销/重做历史
│   ├── view3d/
│   │   ├── Cube3DView.java            # 3D 视图（场景图、光照、ArcBall）
│   │   ├── Cubie3D.java               # 单个方块的 3D 渲染
│   │   └── FaceDragHandler.java       # Ctrl+拖拽面旋转
│   └── view2d/
│       ├── ConcentricCirclesView.java # 同心圆展开（极坐标插值动画）
│       └── CrossNetView.java          # 十字网展开
├── camera/
│   ├── CameraSystem.java              # 相机系统
│   └── ViewPreset.java                # 预设视角
├── interaction/
│   └── PickingController.java         # 3D 拾取
├── matrix/
│   ├── Matrix3.java                   # 3×3 旋转矩阵
│   └── Vector3.java                   # 3D 向量
├── rotation/
│   └── QuaternionRotation.java        # 四元数 ArcBall 旋转
└── view/
    ├── ViewingAxes.java               # 3D 坐标轴指示器
    └── MiniAxes.java                  # 迷你坐标轴（备用）
```

## 快速开始

### 环境要求

- JDK 25+
- Maven 3.9+

### 编译运行

```bash
# 编译
mvn compile

# 运行
mvn javafx:run
```

### 操作方式

| 操作 | 方式 |
|------|------|
| 旋转魔方视角 | 鼠标左键拖拽 |
| 旋转单层 | Ctrl + 鼠标左键拖拽 |
| 缩放 | 鼠标滚轮 |
| 面旋转（键盘） | U / D / F / B / R / L |
| 逆时针旋转 | Shift + 上述按键 |
| 撤销 | Ctrl + Z |
| 重做 | Ctrl + Y |
| 打乱 | Ctrl + S |
| 重置 | 菜单 → 操作 → 重置 |

## 同心圆动画原理

2D 同心圆展开基于以下数学原理：

1. **3 组同心圆** — X/Y/Z 轴各一组，圆心构成等边三角形
2. **54 个交点** — 每组圆与另一组圆的交点对应一个贴纸位置
3. **极坐标插值** — 面旋转时，贴纸绕圆心沿圆弧飞行到新位置
4. **三阶段停靠** — 跨面贴纸：前14% 移至轨道 → 中间72% 沿弧旋转 → 后14% 移至目标

## 致谢

2D 同心圆展开动画逻辑参考了 HTML 原型项目的设计。

## License

MIT
