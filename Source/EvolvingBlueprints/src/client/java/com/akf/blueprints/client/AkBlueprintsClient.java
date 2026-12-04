package com.akf.blueprints.client;

import com.akf.blueprints.client.render.GhostRenderer;
import com.akf.blueprints.client.render.PreviewRenderer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.PictureInPictureRendererRegistry;

/** AK Evolving Blueprints のクライアントの入口（画面・描画・連携）。 */
public class AkBlueprintsClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		PictureInPictureRendererRegistry.register(context -> new PreviewRenderer());
		GhostRenderer.register();
	}
}
