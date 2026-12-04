package com.akf.blueprints;

import com.akf.blueprints.config.ModConfig;
import net.fabricmc.api.ModInitializer;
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
		LOGGER.info("AK Evolving Blueprints loaded");
	}

	/** この Mod の識別子（{@code ak_blueprints:<path>}）。 */
	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
