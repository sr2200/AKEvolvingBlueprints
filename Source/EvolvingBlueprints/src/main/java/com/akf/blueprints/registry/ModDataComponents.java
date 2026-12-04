package com.akf.blueprints.registry;

import com.akf.blueprints.AkBlueprints;
import com.akf.blueprints.item.BlueprintComponent;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;

/** アイテムの付加情報の種類（design.md 6.1）。 */
public final class ModDataComponents {
	/** 設計図の遺伝子・種類・材料の組など。 */
	public static final DataComponentType<BlueprintComponent> BLUEPRINT = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, AkBlueprints.id("blueprint"),
			DataComponentType.<BlueprintComponent>builder().persistent(BlueprintComponent.CODEC).networkSynchronized(BlueprintComponent.STREAM_CODEC).build());

	private ModDataComponents() {
	}

	public static void init() {
	}
}
