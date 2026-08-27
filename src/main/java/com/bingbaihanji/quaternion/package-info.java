/**
 * 四元数数学工具包.
 * <p>
 * 提供基于四元数的3D旋转实现,包括:
 * <ul>
 *   <li>{@link com.bingbaihanji.quaternion.Quaternion} — 四元数核心类,支持旋转运算和矩阵转换</li>
 *   <li>{@link com.bingbaihanji.quaternion.QuaternionArcBall} — 基于四元数的ArcBall旋转控制器</li>
 *   <li>{@link com.bingbaihanji.quaternion.QuaternionArcBallUtils} — ArcBall工具类,提供ArcBallUtils接口的四元数实现</li>
 *   <li>{@link com.bingbaihanji.quaternion.QuaternionRotation} — 四元数旋转策略实现</li>
 * </ul>
 * </p>
 * <p>
 * 四元数相比旋转矩阵的优势:
 * <ul>
 *   <li>无万向节锁问题</li>
 *   <li>插值更平滑(Slerp球面线性插值)</li>
 *   <li>存储空间更小(4个数 vs 9个数)</li>
 *   <li>组合旋转更高效(四元数乘法 vs 矩阵乘法)</li>
 * </ul>
 * </p>
 */
package com.bingbaihanji.quaternion;
