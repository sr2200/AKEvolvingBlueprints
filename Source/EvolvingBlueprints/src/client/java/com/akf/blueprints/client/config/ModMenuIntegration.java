package com.akf.blueprints.client.config;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Mod Menu の「設定」ボタン。Mod Menu が入っている時だけ読まれる。YACL の画面のクラスは YACL も入っている時だけ触る
 * （無ければボタンは出ない）。
 */
public class ModMenuIntegration implements ModMenuApi {
	public static final String YACL_MOD_ID = "yet_another_config_lib_v3";

	@Override
	public ConfigScreenFactory<?> getModConfigScreenFactory() {
		if (!FabricLoader.getInstance().isModLoaded(YACL_MOD_ID)) return parent -> null;
		return ConfigScreen::create;
	}
}
