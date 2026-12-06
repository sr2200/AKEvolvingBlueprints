package com.akf.blueprints.net;

import com.akf.blueprints.AkBlueprints;
import com.akf.blueprints.data.BlueprintData;
import java.util.Map;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * 種類・材料の組・材料の一式・飾り・色の定義（design.md 4.4）。読んだ JSON の文字そのものを送り、クライアントも
 * {@code Definitions.build} で読む。ログインの時と {@code /reload} の時に送る。
 */
public record DefinitionsS2C(Map<Identifier, String> kinds, Map<Identifier, String> palettes, Map<Identifier, String> materials,
		Map<Identifier, String> decorations, Map<Identifier, String> colors) implements CustomPacketPayload {
	public static final Type<DefinitionsS2C> TYPE = new Type<>(AkBlueprints.id("definitions"));
	private static final StreamCodec<RegistryFriendlyByteBuf, Map<Identifier, String>> FOLDER =
			ByteBufCodecs.map(java.util.HashMap::new, Identifier.STREAM_CODEC, ByteBufCodecs.stringUtf8(1 << 16));
	public static final StreamCodec<RegistryFriendlyByteBuf, DefinitionsS2C> CODEC = StreamCodec.composite(
			FOLDER, DefinitionsS2C::kinds,
			FOLDER, DefinitionsS2C::palettes,
			FOLDER, DefinitionsS2C::materials,
			FOLDER, DefinitionsS2C::decorations,
			FOLDER, DefinitionsS2C::colors,
			DefinitionsS2C::new);

	/** 今の読み込みの結果から作る。 */
	public static DefinitionsS2C current() {
		BlueprintData.Texts t = BlueprintData.lastTexts();
		return new DefinitionsS2C(t.kinds(), t.palettes(), t.materials(), t.decorations(), t.colors());
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
