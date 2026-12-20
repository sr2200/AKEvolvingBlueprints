package com.akf.blueprints.net;

import com.akf.blueprints.AkBlueprints;
import com.akf.blueprints.book.BookService;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/**
 * 設計図帳の操作（design.md 4.4）。
 *
 * @param action {@code open}（自分の設計図帳を開く）・{@code favorite_add}（手に持った設計図を入れる）・
 *               {@code favorite_remove}・{@code favorite_make}（お気に入りから設計図にする。机のそばだけ）・
 *               {@code built_add}（持っている設計図を建てた設計図に載せる。R74）・{@code built_remove}・
 *               {@code grow_toggle}（お気に入りを世界に生やす設計図に入れる・外す。R121）
 * @param index  お気に入り・建てた設計図の番号（使わない時は 0）
 */
public record BookActionC2S(String action, int index) implements CustomPacketPayload {
	public static final Type<BookActionC2S> TYPE = new Type<>(AkBlueprints.id("book_action"));
	public static final StreamCodec<RegistryFriendlyByteBuf, BookActionC2S> CODEC = StreamCodec.composite(
			ByteBufCodecs.stringUtf8(32), BookActionC2S::action,
			ByteBufCodecs.VAR_INT, BookActionC2S::index,
			BookActionC2S::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}

	public void handle(ServerPlayer player) {
		BookService.act(player, action, index);
	}
}
