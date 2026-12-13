package com.akf.blueprints.compat.trade;

import com.akf.blueprints.AkBlueprints;
import com.akf.blueprints.data.Definitions;
import com.akf.blueprints.item.BlueprintComponent;
import com.akf.blueprints.registry.ModDataComponents;
import com.akf.blueprints.world.BlueprintStructure;
import com.akf.blueprints.world.BuiltBlueprint;
import com.akf.tradeexpansion.api.FacilityLook;
import com.akf.tradeexpansion.api.TradeExpansionApi;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import java.util.Optional;

/**
 * AK Trade Expansion との連携（design.md 8章）。Trade Expansion の公開 API だけを使う。
 * このクラスは {@link TradeCompat#LOADED} の時だけ読み込む（入っていない時に読み込むと落ちる）。
 */
public final class TradeIntegration {
	/** 設計士の事務所（R91）。Trade Expansion の「ほかの Mod の建物」（その設計書 N-12）の種類の ID。 */
	public static final Identifier ARCHITECT = AkBlueprints.id("architect");
	/** 見た目の ID。 */
	public static final Identifier LOOK = AkBlueprints.id("blueprint");
	/** 保存する NBT の中の、設計図の付加情報の名前。 */
	private static final String KEY = "blueprint";

	private TradeIntegration() {
	}

	/**
	 * 村の建物を設計図の見た目で建てる（R92、Trade Expansion の設計書 N-13）。設計士の事務所のある市場でだけ使える。
	 * クライアントもボタンの説明に使うので、メインの初期化で呼ぶ。
	 */
	public static void registerLook() {
		FacilityLook.register(LOOK, LOOK_IMPL);
	}

	/** 登録する見た目（ゲーム内テストも使う）。 */
	public static final FacilityLook LOOK_IMPL = new FacilityLook() {
		@Override
		public boolean accepts(ItemStack stack) {
			return stack.has(ModDataComponents.BLUEPRINT);
		}

		@Override
		public Optional<Component> refuse(MinecraftServer server, TradeExpansionApi.MarketInfo market, Identifier kind, ItemStack stack) {
			if (TradeExpansionApi.facilityLevel(server, market.id(), ARCHITECT) <= 0) {
				return Optional.of(Component.translatable("message.ak_blueprints.trade.no_architect"));
			}
			BlueprintComponent bp = stack.get(ModDataComponents.BLUEPRINT);
			if (bp == null || BuiltBlueprint.cached(bp, Definitions.current()).isEmpty()) {
				return Optional.of(Component.translatable("message.ak_blueprints.trade.unknown_kind"));
			}
			return Optional.empty();
		}

		@Override
		public Optional<CompoundTag> save(ItemStack stack) {
			BlueprintComponent bp = stack.get(ModDataComponents.BLUEPRINT);
			if (bp == null) return Optional.empty();
			return BlueprintComponent.CODEC.encodeStart(NbtOps.INSTANCE, bp).result().map(tag -> {
				CompoundTag data = new CompoundTag();
				data.put(KEY, tag);
				return data;
			});
		}

		@Override
		public Optional<StructureTemplate> template(MinecraftServer server, CompoundTag data) {
			return data.get(KEY) == null ? Optional.empty()
					: BlueprintComponent.CODEC.parse(NbtOps.INSTANCE, data.get(KEY)).result()
							.flatMap(bp -> BuiltBlueprint.cached(bp, Definitions.current()))
							.map(built -> BlueprintStructure.template(server.registryAccess().lookupOrThrow(Registries.BLOCK), built));
		}
	};
}
