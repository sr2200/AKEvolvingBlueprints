package com.akf.blueprints.world.gen;

import com.akf.blueprints.AkBlueprints;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/** 世界に生える家（R121）の構造物の型と部品の型。構造物そのもの・出る間隔・バイオームはデータ（{@code worldgen/}）。 */
public final class ModStructures {
	public static StructureType<BlueprintHouseStructure> BLUEPRINT_HOUSE;
	public static StructurePieceType BLUEPRINT_HOUSE_PIECE;

	private ModStructures() {
	}

	public static void init() {
		BLUEPRINT_HOUSE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE, AkBlueprints.id("blueprint_house"), () -> BlueprintHouseStructure.CODEC);
		BLUEPRINT_HOUSE_PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE, AkBlueprints.id("blueprint_house"),
				(StructurePieceType.ContextlessType) BlueprintHousePiece::new);
	}
}
