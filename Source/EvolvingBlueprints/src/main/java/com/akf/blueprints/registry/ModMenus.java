package com.akf.blueprints.registry;

import com.akf.blueprints.AkBlueprints;
import com.akf.blueprints.menu.DeskMenu;
import com.akf.blueprints.menu.MarkerMenu;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;

/** メニュー（画面の中身）。 */
public final class ModMenus {
	public static final ExtendedMenuType<DeskMenu, BlockPos> DRAFTING_DESK = Registry.register(BuiltInRegistries.MENU, AkBlueprints.id("drafting_desk"),
			new ExtendedMenuType<>(DeskMenu::new, BlockPos.STREAM_CODEC));

	public static final ExtendedMenuType<MarkerMenu, BlockPos> BUILD_MARKER = Registry.register(BuiltInRegistries.MENU, AkBlueprints.id("build_marker"),
			new ExtendedMenuType<>(MarkerMenu::new, BlockPos.STREAM_CODEC));

	private ModMenus() {
	}

	public static void init() {
	}
}
