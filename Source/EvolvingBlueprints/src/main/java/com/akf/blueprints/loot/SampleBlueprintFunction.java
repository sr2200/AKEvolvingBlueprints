package com.akf.blueprints.loot;

import com.akf.blueprints.AkBlueprints;
import com.akf.blueprints.config.ModConfig;
import com.akf.blueprints.data.Definitions;
import com.akf.blueprints.data.SampleData;
import com.akf.blueprints.item.BlueprintComponent;
import com.akf.blueprints.registry.ModDataComponents;
import com.mojang.serialization.MapCodec;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.ValidationContext;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.server.level.ServerPlayer;
import com.akf.blueprints.world.ModAdvancements;

/**
 * 宝箱の見本の設計図（design.md 2.9、R23）。決まった宝箱のルートテーブルに、設計図1枚の枠を足す。
 * 設計図には、この関数（{@code ak_blueprints:sample_blueprint}）が、確率 {@code sample_loot_chance} で見本を1つ選んで入れる。
 * 外れた時・見本が無い時は、何も入らない（空のアイテム）。
 */
public final class SampleBlueprintFunction implements LootItemFunction {
	public static final SampleBlueprintFunction INSTANCE = new SampleBlueprintFunction();
	public static final MapCodec<SampleBlueprintFunction> CODEC = MapCodec.unit(INSTANCE);

	/** 見本の設計図が入る宝箱（Q9。村の家・地図の部屋・難破船の地図・要塞の図書室・森の洋館）。 */
	public static final List<ResourceKey<LootTable>> TABLES = List.of(
			BuiltInLootTables.VILLAGE_PLAINS_HOUSE, BuiltInLootTables.VILLAGE_DESERT_HOUSE, BuiltInLootTables.VILLAGE_SAVANNA_HOUSE,
			BuiltInLootTables.VILLAGE_SNOWY_HOUSE, BuiltInLootTables.VILLAGE_TAIGA_HOUSE, BuiltInLootTables.VILLAGE_CARTOGRAPHER,
			BuiltInLootTables.SHIPWRECK_MAP, BuiltInLootTables.STRONGHOLD_LIBRARY, BuiltInLootTables.WOODLAND_MANSION);

	private SampleBlueprintFunction() {
	}

	public static void init() {
		Registry.register(BuiltInRegistries.LOOT_FUNCTION_TYPE, AkBlueprints.id("sample_blueprint"), CODEC);
		LootTableEvents.MODIFY.register((key, table, source, registries) -> {
			if (!source.isBuiltin() || !TABLES.contains(key)) return;
			table.withPool(LootPool.lootPool()
					.add(LootItem.lootTableItem(com.akf.blueprints.registry.ModItems.BLUEPRINT).apply(() -> INSTANCE)));
		});
	}

	@Override
	public MapCodec<? extends LootItemFunction> codec() {
		return CODEC;
	}

	/** 確かめる設定は無い（26.4 で Validatable.validate に既定の中身が無くなった）。 */
	@Override
	public void validate(ValidationContext context) {
	}

	@Override
	public ItemStack apply(ItemStack stack, LootContext context) {
		double chance = ModConfig.get().sampleLootChance;
		if (chance <= 0 || context.getRandom().nextDouble() >= chance) return ItemStack.EMPTY;
		Optional<BlueprintComponent> bp = SampleData.pick(SampleData.current(), context.getRandom())
				.flatMap(s -> s.toBlueprint(Definitions.current()));
		if (bp.isEmpty()) return ItemStack.EMPTY;
		stack.set(ModDataComponents.BLUEPRINT, bp.get());
		if (context.getOptional(LootContextParams.THIS_ENTITY) instanceof ServerPlayer player) ModAdvancements.award(player, ModAdvancements.FOUND_SAMPLE);
		return stack;
	}
}
