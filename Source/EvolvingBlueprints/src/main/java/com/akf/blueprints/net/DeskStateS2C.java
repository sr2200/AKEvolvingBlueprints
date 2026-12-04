package com.akf.blueprints.net;

import com.akf.blueprints.AkBlueprints;
import com.akf.blueprints.desk.DeskView;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * 机の今の状態（design.md 4.4）。机が変わるたびに、開いている人に送る。
 *
 * @param containerId 机のメニューの番号（閉じた後に届いたものは捨てる）
 */
public record DeskStateS2C(int containerId, DeskView view) implements CustomPacketPayload {
	public static final Type<DeskStateS2C> TYPE = new Type<>(AkBlueprints.id("desk_state"));
	public static final StreamCodec<RegistryFriendlyByteBuf, DeskStateS2C> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, DeskStateS2C::containerId,
			DeskView.STREAM_CODEC, DeskStateS2C::view,
			DeskStateS2C::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
