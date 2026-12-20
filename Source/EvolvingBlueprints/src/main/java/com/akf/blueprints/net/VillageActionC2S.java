package com.akf.blueprints.net;

import com.akf.blueprints.AkBlueprints;
import com.akf.blueprints.village.VillageService;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/**
 * 村づくりの画面の操作（R122、design.md 2.34）。
 *
 * @param marker 画面を開いた道の印
 * @param action {@code slot_add}（手に持った設計図を枠に入れる）・{@code slot_remove}・{@code pick}（案を選ぶ・外す）・{@code next}（次の世代）・
 *               {@code back}（前の世代）・{@code width}・{@code material}（{@code index} の符号で増やす・減らす）・{@code decide}（案で決める）
 * @param index  枠・案の番号、または増やす向き
 */
public record VillageActionC2S(BlockPos marker, String action, int index) implements CustomPacketPayload {
	public static final Type<VillageActionC2S> TYPE = new Type<>(AkBlueprints.id("village_action"));
	public static final StreamCodec<RegistryFriendlyByteBuf, VillageActionC2S> CODEC = StreamCodec.composite(
			BlockPos.STREAM_CODEC, VillageActionC2S::marker,
			ByteBufCodecs.stringUtf8(32), VillageActionC2S::action,
			ByteBufCodecs.VAR_INT, VillageActionC2S::index,
			VillageActionC2S::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}

	public void handle(ServerPlayer player) {
		VillageService.act(player, marker, action, index);
	}
}
