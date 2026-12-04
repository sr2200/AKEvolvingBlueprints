package com.akf.blueprints.client.render;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.state.gui.GuiRenderState;

/**
 * 画面の中に {@link BlockMesh} を立体で描く（design.md 1.3・4.1、Q11）。
 * <p>バニラの「画面の中の絵」（PictureInPicture）の仕組みを使う。案ごとに絵を1枚作り、その中に描いて画面に貼る。
 * 同じ種類の絵が1フレームに何枚あっても、Fabric API が描き手を増やして別々に描く。
 * 登録は {@code PictureInPictureRendererRegistry}（{@link com.akf.blueprints.client.AkBlueprintsClient}）。
 */
public final class PreviewRenderer extends PictureInPictureRenderer<PreviewRenderState> {
	/** 重さを測るため：{@link #prepare} にかかった時間の合計（ナノ秒）と回数。クライアントのスレッドだけで使う。 */
	public static long prepareNanos;
	public static int prepareCount;

	@Override
	public Class<PreviewRenderState> getRenderStateClass() {
		return PreviewRenderState.class;
	}

	@Override
	public void prepare(PreviewRenderState renderState, GuiRenderState guiRenderState, FeatureRenderDispatcher featureRenderDispatcher, int guiScale) {
		long start = System.nanoTime();
		super.prepare(renderState, guiRenderState, featureRenderDispatcher, guiScale);
		prepareNanos += System.nanoTime() - start;
		prepareCount++;
	}

	@Override
	protected void renderToTexture(PreviewRenderState state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector) {
		Minecraft.getInstance().gameRenderer.lighting().setupFor(Lighting.Entry.ITEMS_3D);
		BlockMesh mesh = state.mesh();
		poseStack.rotateDegrees(Axis.ZP, 180.0F);
		poseStack.rotateDegrees(Axis.XP, -state.pitch());
		poseStack.rotateDegrees(Axis.YP, state.yaw());
		poseStack.translate(-mesh.sizeX() / 2.0F, -mesh.sizeY() / 2.0F, -mesh.sizeZ() / 2.0F);
		submitNodeCollector.submitCustomGeometry(poseStack, Sheets.cutoutBlockItemSheet(),
				(pose, buffer) -> mesh.emit(pose, buffer, false, 0xFFFFFFFF));
		if (mesh.hasTranslucent()) {
			submitNodeCollector.submitCustomGeometry(poseStack, Sheets.translucentBlockItemSheet(),
					(pose, buffer) -> mesh.emit(pose, buffer, true, 0xFFFFFFFF));
		}
	}

	@Override
	protected float getTranslateY(int height, int guiScale) {
		return height / 2.0F;
	}

	@Override
	protected String getTextureLabel() {
		return "ak_blueprints preview";
	}
}
