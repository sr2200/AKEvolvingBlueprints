package com.akf.blueprints.client;

import com.akf.blueprints.client.render.GhostRenderer;
import com.akf.blueprints.client.render.PreviewRenderer;
import com.akf.blueprints.item.BlueprintItem;
import com.akf.blueprints.menu.DeskMenu;
import com.akf.blueprints.menu.MarkerMenu;
import com.akf.blueprints.net.BookS2C;
import com.akf.blueprints.net.DefinitionsS2C;
import com.akf.blueprints.net.DeskStateS2C;
import com.akf.blueprints.net.MarkerStateS2C;
import com.akf.blueprints.registry.ModMenus;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.PictureInPictureRendererRegistry;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

/** AK Evolving Blueprints のクライアントの入口（画面・描画・連携）。 */
public class AkBlueprintsClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		PictureInPictureRendererRegistry.register(context -> new PreviewRenderer());
		GhostRenderer.register();
		MenuScreens.register(ModMenus.DRAFTING_DESK, DraftingDeskScreen::new);
		MenuScreens.register(ModMenus.BUILD_MARKER, MarkerScreen::new);
		ClientPlayNetworking.registerGlobalReceiver(DefinitionsS2C.TYPE, (payload, context) -> ClientDefinitions.apply(payload));
		ClientPlayNetworking.registerGlobalReceiver(DeskStateS2C.TYPE, (payload, context) -> {
			if (context.player().containerMenu instanceof DeskMenu menu && menu.containerId == payload.containerId()) menu.setView(payload.view());
		});
		ClientPlayNetworking.registerGlobalReceiver(MarkerStateS2C.TYPE, (payload, context) -> {
			if (context.player().containerMenu instanceof MarkerMenu menu && menu.containerId == payload.containerId()) menu.setView(payload.view());
		});
		ClientPlayNetworking.registerGlobalReceiver(BookS2C.TYPE, (payload, context) -> {
			var mc = context.client();
			if (mc.gui.screen() instanceof BookScreen book) {
				book.update(payload.view());
			} else if (payload.open()) {
				// 机の画面から開いた時は、閉じると机の画面に戻る
				Screen parent = mc.gui.screen() instanceof AbstractContainerScreen<?> s ? s : null;
				mc.gui.setScreen(new BookScreen(payload.view(), parent));
			}
		});
		// 設計図を使った時の向き・印を置く働きと、建てる時の半透明の表示
		BlueprintItem.clientUse = BuildGhosts.INSTANCE;
		ClientTickEvents.END_CLIENT_TICK.register(BuildGhosts.INSTANCE::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			ClientDefinitions.clear();
			BuildGhosts.INSTANCE.clear();
		});
	}
}
