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
		PayloadTypeRegistry.serverboundPlay().register(PlaceMarkerC2S.TYPE, PlaceMarkerC2S.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(InstantBuildC2S.TYPE, InstantBuildC2S.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(MarkerUndoC2S.TYPE, MarkerUndoC2S.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(DeskImportC2S.TYPE, DeskImportC2S.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(DeskStateS2C.TYPE, DeskStateS2C.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(MarkerStateS2C.TYPE, MarkerStateS2C.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(BookS2C.TYPE, BookS2C.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(BookActionC2S.TYPE, BookActionC2S.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(BookActionC2S.TYPE, (payload, context) -> payload.handle(context.player()));
		PayloadTypeRegistry.clientboundPlay().register(DefinitionsS2C.TYPE, DefinitionsS2C.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(VillageS2C.TYPE, VillageS2C.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(VillageActionC2S.TYPE, VillageActionC2S.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(VillageActionC2S.TYPE, (payload, context) -> payload.handle(context.player()));
		ServerPlayNetworking.registerGlobalReceiver(DeskActionC2S.TYPE, (payload, context) -> payload.handle(context.player()));
		ServerPlayNetworking.registerGlobalReceiver(MakeBlueprintC2S.TYPE, (payload, context) -> payload.handle(context.player()));
		ServerPlayNetworking.registerGlobalReceiver(PlaceMarkerC2S.TYPE, (payload, context) -> payload.handle(context.player()));
		ServerPlayNetworking.registerGlobalReceiver(InstantBuildC2S.TYPE, (payload, context) -> payload.handle(context.player()));
		ServerPlayNetworking.registerGlobalReceiver(MarkerUndoC2S.TYPE, (payload, context) -> payload.handle(context.player()));
		ServerPlayNetworking.registerGlobalReceiver(DeskImportC2S.TYPE, (payload, context) -> payload.handle(context.player()));
		// ログインした時と /reload の時に、定義を送る
		ServerLifecycleEvents.SYNC_DATA_PACK_CONTENTS.register((player, joined) -> {
			if (ServerPlayNetworking.canSend(player, DefinitionsS2C.TYPE)) ServerPlayNetworking.send(player, DefinitionsS2C.current());
		});
	}
}
