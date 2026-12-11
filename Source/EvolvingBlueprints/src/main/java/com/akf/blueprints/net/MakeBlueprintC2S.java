package com.akf.blueprints.net;

import com.akf.blueprints.AkBlueprints;
import com.akf.blueprints.block.DraftingDeskBlockEntity;
import com.akf.blueprints.desk.DeskRules;
import com.akf.blueprints.menu.DeskMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/**
 * 設計図にする（design.md 2.7・4.4）。使うのは、画面で大きくした案（R81、2.21）。
 *
 * @param containerId 開いている机のメニューの番号
 * @param slot        案の番号
 * @param name        設計図の名前（空なら「名前のない小屋」など）
 */
public record MakeBlueprintC2S(int containerId, int slot, String name) implements CustomPacketPayload {
	public static final Type<MakeBlueprintC2S> TYPE = new Type<>(AkBlueprints.id("make_blueprint"));
	public static final StreamCodec<RegistryFriendlyByteBuf, MakeBlueprintC2S> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, MakeBlueprintC2S::containerId,
			ByteBufCodecs.VAR_INT, MakeBlueprintC2S::slot,
			ByteBufCodecs.stringUtf8(DeskRules.NAME_LIMIT * 4), MakeBlueprintC2S::name,
			MakeBlueprintC2S::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}

	public void handle(ServerPlayer player) {
		DraftingDeskBlockEntity desk = DeskMenu.openDesk(player, containerId);
		if (desk != null) desk.make(player, slot, name);
	}
}
