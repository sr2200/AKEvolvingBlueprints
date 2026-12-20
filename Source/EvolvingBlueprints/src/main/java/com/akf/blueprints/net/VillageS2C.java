package com.akf.blueprints.net;

import com.akf.blueprints.AkBlueprints;
import com.akf.blueprints.village.VillageView;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * 村づくりの画面の中身（R122、design.md 2.34）。
 *
 * @param mode {@link #UPDATE}（開いている画面の中身を変える）・{@link #OPEN}（画面を開く）・{@link #CLOSE}（決めたので画面を閉じる）
 */
public record VillageS2C(int mode, VillageView view) implements CustomPacketPayload {
	public static final int UPDATE = 0;
	public static final int OPEN = 1;
	public static final int CLOSE = 2;

	public static final Type<VillageS2C> TYPE = new Type<>(AkBlueprints.id("village"));
	public static final StreamCodec<RegistryFriendlyByteBuf, VillageS2C> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, VillageS2C::mode,
			VillageView.STREAM_CODEC, VillageS2C::view,
			VillageS2C::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
