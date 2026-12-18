package com.akf.blueprints.net;

import com.akf.blueprints.AkBlueprints;
import com.akf.blueprints.block.DraftingDeskBlockEntity;
import com.akf.blueprints.menu.DeskMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/**
 * 机の操作（design.md 4.4）。
 *
 * @param containerId 開いている机のメニューの番号
 * @param action      {@code select}・{@code next}・{@code reject}・{@code back}・{@code first}・{@code lock}・{@code change}・{@code kind}・{@code palette}・{@code site}・{@code take_input}・{@code shape}（「形」のタブ。text は列、a は番号で -1 はおまかせ）など
 * @param text        まとまりの ID・変化の大きさ・種類や材料の組の ID（使わない時は空）
 * @param a           枠の番号・敷地の幅（使わない時は 0）
 * @param b           敷地の奥行き
 * @param c           敷地の高さ
 */
public record DeskActionC2S(int containerId, String action, String text, int a, int b, int c) implements CustomPacketPayload {
	public static final Type<DeskActionC2S> TYPE = new Type<>(AkBlueprints.id("desk_action"));
	public static final StreamCodec<RegistryFriendlyByteBuf, DeskActionC2S> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, DeskActionC2S::containerId,
			ByteBufCodecs.stringUtf8(16), DeskActionC2S::action,
			ByteBufCodecs.stringUtf8(256), DeskActionC2S::text,
			ByteBufCodecs.VAR_INT, DeskActionC2S::a,
			ByteBufCodecs.VAR_INT, DeskActionC2S::b,
			ByteBufCodecs.VAR_INT, DeskActionC2S::c,
			DeskActionC2S::new);

	public static DeskActionC2S of(int containerId, String action) {
		return new DeskActionC2S(containerId, action, "", 0, 0, 0);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}

	public void handle(ServerPlayer player) {
		DraftingDeskBlockEntity desk = DeskMenu.openDesk(player, containerId);
		if (desk != null) desk.act(player, action, text, a, b, c);
	}
}
