package com.akf.blueprints.client.render;

import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import org.jspecify.annotations.Nullable;

/**
 * 画面の中の立体1つ（{@link PreviewRenderer} が描く）。
 *
 * @param mesh   描く形
 * @param yaw    横の回り（度）
 * @param pitch  見下ろす角度（度）
 * @param scale  1ブロックの大きさ（画面の単位）
 */
public record PreviewRenderState(
		BlockMesh mesh,
		float yaw,
		float pitch,
		int x0,
		int y0,
		int x1,
		int y1,
		float scale,
		@Nullable ScreenRectangle scissorArea,
		@Nullable ScreenRectangle bounds
) implements PictureInPictureRenderState {
	public PreviewRenderState(BlockMesh mesh, float yaw, float pitch, int x0, int y0, int x1, int y1, float scale, @Nullable ScreenRectangle scissorArea) {
		this(mesh, yaw, pitch, x0, y0, x1, y1, scale, scissorArea, PictureInPictureRenderState.getBounds(x0, y0, x1, y1, scissorArea));
	}

	/** 枠いっぱいに入る 1ブロックの大きさ（どの向きに回してもはみ出さない）。 */
	public static float fitScale(BlockMesh mesh, int width, int height) {
		float diagonal = (float) Math.sqrt(
				(double) mesh.sizeX() * mesh.sizeX() + (double) mesh.sizeY() * mesh.sizeY() + (double) mesh.sizeZ() * mesh.sizeZ());
		return Math.min(width, height) / Math.max(1.0F, diagonal) * 0.95F;
	}
}
