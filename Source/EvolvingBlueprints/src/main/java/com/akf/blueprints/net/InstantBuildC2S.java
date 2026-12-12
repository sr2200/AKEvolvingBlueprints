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
 * 印の画面の右下のボタン（design.md 2.8・2.24・4.4、R22・R85）。クリエイティブなら一度に建て、そうでなければ自動で建てるのを始める・止める。
 * 使えるか（設定・材料の箱）はサーバーが確かめる。
 *
 * @param containerId 開いている印のメニューの番号
 */
public record InstantBuildC2S(int containerId) implements CustomPacketPayload {
	public static final Type<InstantBuildC2S> TYPE = new Type<>(AkBlueprints.id("instant_build"));
	public static final StreamCodec<RegistryFriendlyByteBuf, InstantBuildC2S> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, InstantBuildC2S::containerId,
			InstantBuildC2S::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}

	public void handle(ServerPlayer player) {
		BuildMarkerBlockEntity marker = MarkerMenu.openMarker(player, containerId);
		if (marker != null) marker.buildButton(player);
	}
}
