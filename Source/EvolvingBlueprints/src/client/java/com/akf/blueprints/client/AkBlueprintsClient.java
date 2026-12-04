package com.akf.blueprints.client;

import com.akf.blueprints.client.render.GhostRenderer;
import com.akf.blueprints.client.render.PreviewRenderer;
import com.akf.blueprints.menu.DeskMenu;
import com.akf.blueprints.net.DefinitionsS2C;
import com.akf.blueprints.net.DeskStateS2C;
import com.akf.blueprints.registry.ModMenus;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.PictureInPictureRendererRegistry;
import net.minecraft.client.gui.screens.MenuScreens;

/** AK Evolving Blueprints のクライアントの入口（画面・描画・連携）。 */
public class AkBlueprintsClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		PictureInPictureRendererRegistry.register(context -> new PreviewRenderer());
		GhostRenderer.register();
		MenuScreens.register(ModMenus.DRAFTING_DESK, DraftingDeskScreen::new);
		ClientPlayNetworking.registerGlobalReceiver(DefinitionsS2C.TYPE, (payload, context) -> ClientDefinitions.apply(payload));
		ClientPlayNetworking.registerGlobalReceiver(DeskStateS2C.TYPE, (payload, context) -> {
			if (context.player().containerMenu instanceof DeskMenu menu && menu.containerId == payload.containerId()) menu.setView(payload.view());
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ClientDefinitions.clear());
	}
}
