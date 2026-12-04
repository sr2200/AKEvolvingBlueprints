package com.akf.blueprints.net;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

/** パケットの登録（共通）と、サーバーで受け取る処理（design.md 4.4）。クライアントで受け取る処理は src/client。 */
public final class ModPayloads {
	private ModPayloads() {
	}

	public static void init() {
		PayloadTypeRegistry.serverboundPlay().register(DeskActionC2S.TYPE, DeskActionC2S.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(MakeBlueprintC2S.TYPE, MakeBlueprintC2S.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(DeskStateS2C.TYPE, DeskStateS2C.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(DefinitionsS2C.TYPE, DefinitionsS2C.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(DeskActionC2S.TYPE, (payload, context) -> payload.handle(context.player()));
		ServerPlayNetworking.registerGlobalReceiver(MakeBlueprintC2S.TYPE, (payload, context) -> payload.handle(context.player()));
		// ログインした時と /reload の時に、定義を送る
		ServerLifecycleEvents.SYNC_DATA_PACK_CONTENTS.register((player, joined) -> {
			if (ServerPlayNetworking.canSend(player, DefinitionsS2C.TYPE)) ServerPlayNetworking.send(player, DefinitionsS2C.current());
		});
	}
}
