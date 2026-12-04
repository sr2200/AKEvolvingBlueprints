package com.akf.blueprints.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * 世界に {@link BlockMesh} を半透明で描く（design.md 4.2、Q12）。
 * <p>Fabric API の {@link LevelRenderEvents#COLLECT_SUBMITS} で、半透明のブロックの描き方
 * （{@link Sheets#translucentBlockItemSheet()}）に頂点を渡す。頂点の色のアルファで濃さを決める。
 * <p>クライアントのスレッドでだけ使う。
 */
public final class GhostRenderer {
	/** 重さを測るため：頂点を渡すのにかかった時間の合計（ナノ秒）と回数。頂点は集めた後に描く時に渡すので、そこで測る。 */
	public static long submitNanos;
	public static int submitCount;

	private static @Nullable Ghost current;

	private GhostRenderer() {
	}

	/** 描く形。{@code tint} は ARGB（アルファが濃さ。ぶつかる所は赤など）。 */
	public record Ghost(BlockMesh mesh, BlockPos origin, int tint) {
	}

	public static void register() {
		LevelRenderEvents.COLLECT_SUBMITS.register(GhostRenderer::collect);
	}

	public static void show(@Nullable Ghost ghost) {
		current = ghost;
	}

	public static @Nullable Ghost current() {
		return current;
	}

	private static void collect(LevelRenderContext context) {
		Ghost ghost = current;
		if (ghost == null) return;
		Vec3 camera = context.levelState().cameraRenderState.pos;
		PoseStack poseStack = context.poseStack();
		poseStack.pushPose();
		poseStack.translate(ghost.origin().getX() - camera.x, ghost.origin().getY() - camera.y, ghost.origin().getZ() - camera.z);
		BlockMesh mesh = ghost.mesh();
		int tint = ghost.tint();
		// 不透明のブロックも半透明の描き方で描く（アルファを効かせるため）。
		context.submitNodeCollector().submitCustomGeometry(poseStack, Sheets.translucentBlockItemSheet(),
				(pose, buffer) -> {
					long start = System.nanoTime();
					mesh.emit(pose, buffer, false, tint);
					mesh.emit(pose, buffer, true, tint);
					submitNanos += System.nanoTime() - start;
					submitCount++;
				});
		poseStack.popPose();
	}
}
