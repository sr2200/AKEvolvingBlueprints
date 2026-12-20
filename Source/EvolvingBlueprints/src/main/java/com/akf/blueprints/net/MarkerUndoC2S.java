package com.akf.blueprints.net;

import com.akf.blueprints.AkBlueprints;
import com.akf.blueprints.block.BuildMarkerBlockEntity;
import com.akf.blueprints.menu.MarkerMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/**
 * 印の画面の「元に戻す」（R120、design.md 2.33）：改築をやめて、前の設計図に戻す。
 *
 * @param containerId 開いている印のメニューの番号
 */
public record MarkerUndoC2S(int containerId) implements CustomPacketPayload {
	public static final Type<MarkerUndoC2S> TYPE = new Type<>(AkBlueprints.id("marker_undo"));
	public static final StreamCodec<RegistryFriendlyByteBuf, MarkerUndoC2S> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, MarkerUndoC2S::containerId,
			MarkerUndoC2S::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}

	public void handle(ServerPlayer player) {
		BuildMarkerBlockEntity marker = MarkerMenu.openMarker(player, containerId);
		if (marker != null) marker.undoRenovation();
	}
}
