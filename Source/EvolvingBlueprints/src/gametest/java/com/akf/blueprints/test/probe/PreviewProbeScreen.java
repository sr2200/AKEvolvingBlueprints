package com.akf.blueprints.test.probe;

import com.akf.blueprints.client.render.BlockMesh;
import com.akf.blueprints.client.render.PreviewRenderState;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * 段階1の試しの画面：机の画面（design.md 4.1）のように、案を横に並べて回しながら描く。
 * 1フレームごとに少しずつ回すので、毎フレーム描き直しになる（いちばん重い場合）。
 */
public final class PreviewProbeScreen extends Screen {
	private final List<BlockMesh> meshes;
	private final int columns;
	private final float degreesPerFrame;
	private float yaw = 30.0F;

	public PreviewProbeScreen(List<BlockMesh> meshes, int columns, float degreesPerFrame) {
		super(Component.literal("Preview probe"));
		this.meshes = meshes;
		this.columns = columns;
		this.degreesPerFrame = degreesPerFrame;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractRenderState(graphics, mouseX, mouseY, a);
		yaw += degreesPerFrame;
		int rows = (meshes.size() + columns - 1) / columns;
		int margin = 8;
		int top = 24;
		int cellW = (width - margin * (columns + 1)) / columns;
		int cellH = (height - top - margin * (rows + 1)) / rows;
		graphics.text(font, title, margin, 8, 0xFFFFFFFF);
		for (int i = 0; i < meshes.size(); i++) {
			BlockMesh mesh = meshes.get(i);
			int x0 = margin + (i % columns) * (cellW + margin);
			int y0 = top + margin + (i / columns) * (cellH + margin);
			graphics.fill(x0, y0, x0 + cellW, y0 + cellH, 0x80202830);
			float scale = PreviewRenderState.fitScale(mesh, cellW, cellH);
			graphics.guiRenderState.addPicturesInPictureState(
					new PreviewRenderState(mesh, yaw + i * 20.0F, 25.0F, x0, y0, x0 + cellW, y0 + cellH, scale, null));
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
