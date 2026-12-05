package com.akf.blueprints.net;

import com.akf.blueprints.AkBlueprints;
import com.akf.blueprints.book.BookView;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * 設計図帳の中身（design.md 4.4）。{@code open} なら画面を開く。そうでなければ、開いている画面の中身だけを変える。
 */
public record BookS2C(boolean open, BookView view) implements CustomPacketPayload {
	public static final Type<BookS2C> TYPE = new Type<>(AkBlueprints.id("book"));
	public static final StreamCodec<RegistryFriendlyByteBuf, BookS2C> CODEC = StreamCodec.composite(
			ByteBufCodecs.BOOL, BookS2C::open,
			BookView.STREAM_CODEC, BookS2C::view,
			BookS2C::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
