package com.akf.blueprints.net;

import com.akf.blueprints.AkBlueprints;
import com.akf.blueprints.marker.MarkerView;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * 建築の印の今の状態（design.md 4.4）。画面を開いた時と、数えるたび（20 tick ごと）に、開いている人に送る。
 *
 * @param containerId 印のメニューの番号（閉じた後に届いたものは捨てる）
 * @param pos         印の場所
 */
public record MarkerStateS2C(int containerId, BlockPos pos, MarkerView view) implements CustomPacketPayload {
	public static final Type<MarkerStateS2C> TYPE = new Type<>(AkBlueprints.id("marker_state"));
	public static final StreamCodec<RegistryFriendlyByteBuf, MarkerStateS2C> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, MarkerStateS2C::containerId,
			BlockPos.STREAM_CODEC, MarkerStateS2C::pos,
			MarkerView.STREAM_CODEC, MarkerStateS2C::view,
			MarkerStateS2C::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
