package com.akf.blueprints;

import com.akf.blueprints.command.BlueprintsCommand;
import com.akf.blueprints.config.ModConfig;
import com.akf.blueprints.data.BlueprintData;
import com.akf.blueprints.data.SampleData;
import com.akf.blueprints.loot.SampleBlueprintFunction;
import com.akf.blueprints.net.ModPayloads;
import com.akf.blueprints.registry.ModBlockEntities;
import com.akf.blueprints.registry.ModBlocks;
import com.akf.blueprints.registry.ModDataComponents;
import com.akf.blueprints.registry.ModItems;
import com.akf.blueprints.registry.ModMenus;
import com.akf.blueprints.registry.ModRecipes;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** AK Evolving Blueprints の入口（サーバーとクライアントの共通）。 */
public class AkBlueprints implements ModInitializer {
	public static final String MOD_ID = "ak_blueprints";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		ModConfig.load();
		ModDataComponents.init();
		ModBlocks.init();
		ModBlockEntities.init();
		ModItems.init();
		ModMenus.init();
		ModRecipes.init();
		ModPayloads.init();
		BlueprintData.init();
		SampleData.init();
		SampleBlueprintFunction.init();
		com.akf.blueprints.world.gen.ModStructures.init(); // 世界に生える家（R121）
		com.akf.blueprints.world.WorldHouses.init();
		com.akf.blueprints.compat.trade.TradeCompat.init(); // AK Trade Expansion があれば（design.md 8章）
		CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> BlueprintsCommand.register(dispatcher));
		LOGGER.info("AK Evolving Blueprints loaded");
	}

	/** この Mod の識別子（{@code ak_blueprints:<path>}）。 */
	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
