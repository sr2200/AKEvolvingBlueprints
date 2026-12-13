package com.akf.blueprints.test;

import com.akf.blueprints.compat.trade.TradeCompat;
import com.akf.blueprints.data.Definitions;
import com.akf.blueprints.data.SampleData;
import com.akf.blueprints.registry.ModDataComponents;
import com.akf.blueprints.registry.ModItems;
import com.akf.blueprints.world.BlueprintStructure;
import com.akf.blueprints.world.BuiltBlueprint;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

import java.util.Set;

/**
 * T89：AK Trade Expansion との連携（R92、design.md 8.1）。Trade Expansion が入っている時だけ確かめる（{@code -PtradeExpansion}。
 * 入っていなければ何もしないで通る）。見た目が設計図を受け付け、事務所の無い市場では断り、保存した NBT から同じ構造物ができる。
 */
public class TradeServerTests {
	@GameTest
	public void blueprintLookWithTradeExpansion(GameTestHelper helper) {
		if (!TradeCompat.LOADED) {
			helper.succeed();
			return;
		}
		Check.run(helper);
	}

	/** Trade Expansion のクラスを使う所（入っていない時は読み込まない）。 */
	private static final class Check {
		static void run(GameTestHelper helper) {
			MinecraftServer server = helper.getLevel().getServer();
			var look = com.akf.blueprints.compat.trade.TradeIntegration.LOOK_IMPL;
			Definitions defs = Definitions.current();
			var bp = SampleData.current().getFirst().toBlueprint(defs).orElseThrow();
			ItemStack stack = new ItemStack(ModItems.BLUEPRINT);
			stack.set(ModDataComponents.BLUEPRINT, bp);
			helper.assertTrue(look.accepts(stack), "a blueprint is not accepted");
			helper.assertTrue(!look.accepts(new ItemStack(Items.PAPER)), "paper is accepted");
			var market = new com.akf.tradeexpansion.api.TradeExpansionApi.MarketInfo(-424242L, Level.OVERWORLD, BlockPos.ZERO,
					Component.literal("none"), 1, Set.of());
			var refused = look.refuse(server, market, Identifier.parse("ak_trade_expansion:warehouse"), stack);
			helper.assertTrue(refused.isPresent(), "a market without an architect's office does not refuse");
			var data = look.save(stack).orElseThrow(() -> new IllegalStateException("the blueprint is not saved"));
			var template = look.template(server, data).orElseThrow(() -> new IllegalStateException("no structure from the saved blueprint"));
			var expected = BlueprintStructure.template(server.registryAccess().lookupOrThrow(Registries.BLOCK),
					BuiltBlueprint.cached(bp, defs).orElseThrow());
			helper.assertValueEqual(template.getSize(), expected.getSize(), "size of the structure from the saved blueprint");
			helper.succeed();
		}
	}
}
