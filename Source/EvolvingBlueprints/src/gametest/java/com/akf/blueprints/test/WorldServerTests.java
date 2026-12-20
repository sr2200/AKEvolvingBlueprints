package com.akf.blueprints.test;

import com.akf.blueprints.AkBlueprints;
import com.akf.blueprints.data.Definitions;
import com.akf.blueprints.item.BlueprintComponent;
import com.akf.blueprints.world.BlueprintBookData;
import com.akf.blueprints.world.BlueprintPlacer;
import com.akf.blueprints.world.BuiltBlueprint;
import com.akf.blueprints.world.WorldHouses;
import com.akf.blueprints.world.gen.BlueprintHousePiece;
import com.akf.blueprints.core.build.Progress;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/** 段階28 の世界に生える家（R121）のサーバーのゲーム内テスト（T120）。 */
public class WorldServerTests {
	private static final String SITE = "ak_blueprints_test:site";

	/** T120：構造物と出る間隔が読み込まれ、候補には見本が入り、1軒では建たない種類は入らない。 */
	@GameTest
	public void structureIsRegistered(GameTestHelper helper) {
		var access = helper.getLevel().registryAccess();
		helper.assertTrue(access.lookupOrThrow(Registries.STRUCTURE).get(ResourceKey.create(Registries.STRUCTURE, AkBlueprints.id("blueprint_house"))).isPresent(),
				"structure ak_blueprints:blueprint_house is missing");
		helper.assertTrue(access.lookupOrThrow(Registries.STRUCTURE_SET).get(ResourceKey.create(Registries.STRUCTURE_SET, AkBlueprints.id("blueprint_houses")))
				.isPresent(), "structure set ak_blueprints:blueprint_houses is missing");
		RandomSource random = RandomSource.create(128);
		for (int i = 0; i < 50; i++) {
			BlueprintComponent bp = WorldHouses.pick(random, Definitions.current()).orElse(null);
			helper.assertTrue(bp != null, "no candidate");
			helper.assertTrue(!WorldHouses.EXCLUDED_KINDS.contains(bp.kind()), "excluded kind " + bp.kind());
		}
		helper.succeed();
	}

	/** T120：お気に入りを「世界に生やす」にすると候補に入り、外すと出なくなる。お気に入りから外すと一緒に外れる。 */
	@GameTest
	public void growToggle(GameTestHelper helper) {
		BlueprintBookData data = BlueprintBookData.get(helper.getLevel().getServer());
		UUID id = UUID.randomUUID();
		BlueprintComponent bp = WorldHouses.pick(RandomSource.create(1), Definitions.current()).orElseThrow();
		data.addFavorite(id, bp, 10);
		helper.assertValueEqual(data.toggleGrow(id, 0), BlueprintBookData.GrowResult.ON, "toggle on");
		helper.assertTrue(WorldHouses.playerBlueprints().contains(bp), "not a candidate after turning on");
		helper.assertValueEqual(data.toggleGrow(id, 0), BlueprintBookData.GrowResult.OFF, "toggle off");
		helper.assertTrue(!WorldHouses.playerBlueprints().contains(bp), "still a candidate after turning off");
		data.toggleGrow(id, 0);
		data.removeFavorite(id, 0);
		helper.assertTrue(data.book(id).grow().isEmpty(), "grow list kept a removed favorite");
		helper.assertTrue(!WorldHouses.playerBlueprints().contains(bp), "removed favorite is still a candidate");
		helper.assertValueEqual(data.toggleGrow(id, 5), BlueprintBookData.GrowResult.NONE, "toggle outside the list");
		helper.succeed();
	}

	/** T120：家の部品は、範囲の中のマスを設計図どおりに置き、保存して読み直しても同じ設計図・場所・向き。 */
	@GameTest(structure = SITE, maxTicks = 40)
	public void pieceBuildsTheBlueprint(GameTestHelper helper) {
		BlueprintComponent bp = WorldHouses.pick(RandomSource.create(7), Definitions.current()).orElseThrow();
		BuiltBlueprint built = BuiltBlueprint.cached(bp, Definitions.current()).orElseThrow();
		var grid = built.rotated(BlueprintPlacer.rotationFor(Direction.EAST)).grid();
		BlockPos origin = helper.absolutePos(new BlockPos(0, 1, 0));
		BlueprintHousePiece piece = new BlueprintHousePiece(bp, origin, Direction.EAST, grid.width(), grid.height(), grid.depth());
		helper.assertValueEqual(piece.getBoundingBox().minY(), origin.getY() + 1, "piece box starts above the ground layer");
		int placed = piece.place(helper.getLevel(), BoundingBox.infinite());
		helper.assertTrue(placed > 0, "nothing was placed");
		Progress.Result r = BlueprintPlacer.progress(helper.getLevel(), origin, grid, built.resolver());
		helper.assertValueEqual(r.matched(), r.total(), "placed house does not match the blueprint");
		CompoundTag tag = piece.createTag(StructurePieceSerializationContext.fromLevel(helper.getLevel()));
		BlueprintHousePiece back = new BlueprintHousePiece(tag);
		helper.assertValueEqual(back.blueprint(), bp, "blueprint after save");
		helper.assertValueEqual(back.origin(), origin, "origin after save");
		helper.assertValueEqual(back.front(), Direction.EAST, "front after save");
		helper.succeed();
	}
}
