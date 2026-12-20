package com.akf.blueprints.client;

import com.akf.blueprints.client.render.GhostRenderer;
import com.akf.blueprints.client.render.PreviewRenderer;
import com.akf.blueprints.item.BlueprintItem;
import com.akf.blueprints.menu.DeskMenu;
import com.akf.blueprints.menu.MarkerMenu;
import com.akf.blueprints.net.BookS2C;
import com.akf.blueprints.net.VillageS2C;
import com.akf.blueprints.net.DefinitionsS2C;
import com.akf.blueprints.net.DeskStateS2C;
import com.akf.blueprints.net.MarkerStateS2C;
import com.akf.blueprints.registry.ModMenus;
import com.akf.blueprints.item.BlueprintComponent;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.PictureInPictureRendererRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

/** AK Evolving Blueprints のクライアントの入口（画面・描画・連携）。 */
public class AkBlueprintsClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		PictureInPictureRendererRegistry.register(context -> new PreviewRenderer());
		GhostRenderer.register();
		// 26.4：入れ物の画面はクライアントのレジストリに入れる（Fabric API が初期化まで閉じずにおく）
		Registry.register(BuiltInClientRegistries.MENU_SCREEN, BuiltInRegistries.MENU.getKey(ModMenus.DRAFTING_DESK),
				(MenuScreens.ScreenConstructor<DeskMenu, DraftingDeskScreen>) DraftingDeskScreen::new);
		Registry.register(BuiltInClientRegistries.MENU_SCREEN, BuiltInRegistries.MENU.getKey(ModMenus.BUILD_MARKER),
				(MenuScreens.ScreenConstructor<MarkerMenu, MarkerScreen>) MarkerScreen::new);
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
		ClientPlayNetworking.registerGlobalReceiver(VillageS2C.TYPE, (payload, context) -> {
			var mc = context.client();
			if (mc.gui.screen() instanceof VillageScreen screen && screen.view().marker().equals(payload.view().marker())) {
				if (payload.mode() == VillageS2C.CLOSE) mc.gui.setScreen(null);
				else screen.update(payload.view());
			} else if (payload.mode() == VillageS2C.OPEN) {
				mc.gui.setScreen(new VillageScreen(payload.view()));
			}
		});
		// クライアントのコマンド：手に持った設計図を .litematic に書き出す（design.md 2.10）
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> dispatcher.register(ClientCommands.literal("ak_blueprints_client")
				.then(ClientCommands.literal("export").executes(c -> {
					BlueprintComponent bp = null;
					for (InteractionHand hand : InteractionHand.values()) {
						if (bp == null) bp = BlueprintItem.blueprint(c.getSource().getPlayer().getItemInHand(hand));
					}
					if (bp == null) {
						c.getSource().sendError(Component.translatable("message.ak_blueprints.export.no_blueprint"));
						return 0;
					}
					return LitematicExport.exportAndReport(bp).isPresent() ? 1 : 0;
				}))));
		// 設計図を使った時の向き・印を置く働きと、建てる時の半透明の表示
		BlueprintItem.clientUse = BuildGhosts.INSTANCE;
		ClientTickEvents.END_CLIENT_TICK.register(BuildGhosts.INSTANCE::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			ClientDefinitions.clear();
			BuildGhosts.INSTANCE.clear();
		});
	}
}
