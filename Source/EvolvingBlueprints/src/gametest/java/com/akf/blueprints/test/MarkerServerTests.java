package com.akf.blueprints.test;

import com.akf.blueprints.block.BuildMarkerBlockEntity;
import com.akf.blueprints.config.ModConfig;
import com.akf.blueprints.core.build.Progress;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.data.Definitions;
import com.akf.blueprints.data.KindDef;
import com.akf.blueprints.data.PaletteDef;
import com.akf.blueprints.item.BlueprintComponent;
import com.akf.blueprints.item.BlueprintItem;
import com.akf.blueprints.marker.MarkerView;
import com.akf.blueprints.menu.MarkerMenu;
import com.akf.blueprints.net.PlaceMarkerC2S;
import com.akf.blueprints.registry.ModBlocks;
import com.akf.blueprints.world.BlueprintPlacement;
import com.akf.blueprints.world.BlueprintPlacer;
import com.akf.blueprints.world.BuiltBlueprint;
import java.util.List;
import java.util.Optional;
import java.util.SplittableRandom;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/**
 * 段階6（建てる）のサーバーのゲーム内テスト（T25）。場所は {@code ak_blueprints_test:site}（12 × 22 × 12 の空気）。
 * 小屋（敷地 9 × 9 × 12、正面は南）を、敷地の北西の角が相対座標 (1, 1, 1) になるように置く。基準の点は (5, 1, 9)、印は (0, 2, 10)。
 */
public class MarkerServerTests {
	private static final String SITE = "ak_blueprints_test:site";
	private static final BlockPos ANCHOR = new BlockPos(5, 1, 9);
	private static final BlockPos ORIGIN = new BlockPos(1, 1, 1);
	private static final BlockPos MARKER = new BlockPos(0, 2, 10);

	private static BlueprintComponent blueprint() {
		Definitions defs = Definitions.current();
		KindDef kind = defs.kind(Identifier.fromNamespaceAndPath("ak_blueprints", "cottage")).orElseThrow();
		PaletteDef palette = defs.palette(Identifier.fromNamespaceAndPath("ak_blueprints", "plains")).orElseThrow();
		Genome genome = palette.specFor(kind.spec()).random(new SplittableRandom(25));
		return new BlueprintComponent(1, kind.id(), palette.id(), genome, new BlueprintComponent.SiteSize(9, 9, 12), "Marker test",
				Optional.empty(), 0, List.of(), false);
	}

	private static ServerPlayer player(GameTestHelper helper, GameType mode, BlueprintComponent bp) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(mode);
		BlockPos at = helper.absolutePos(ANCHOR.south(1).above());
		player.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
		player.setItemInHand(InteractionHand.MAIN_HAND, BlueprintItem.create(bp));
		return player;
	}

	/** T25：置き方の計算：基準の点・向きから、敷地の角と印の場所が決まる（4つの向きで、印は敷地の外）。 */
	@GameTest
	public void placementMath(GameTestHelper helper) {
		BlueprintPlacement south = BlueprintPlacement.at(new BlockPos(100, 64, 100), Direction.SOUTH, 9, 7, 12);
		helper.assertValueEqual(south.origin(), new BlockPos(96, 64, 94), "origin facing south");
		helper.assertValueEqual(south.markerPos(), new BlockPos(95, 65, 101), "marker facing south");
		for (Direction front : List.of(Direction.SOUTH, Direction.WEST, Direction.NORTH, Direction.EAST)) {
			BlueprintPlacement p = BlueprintPlacement.at(new BlockPos(0, 64, 0), front, 9, 7, 12);
			helper.assertTrue(p.contains(new BlockPos(0, 64, 0)), "anchor is outside the site, facing " + front);
			helper.assertTrue(!p.contains(p.markerPos().below()), "marker column is inside the site, facing " + front);
			BlockPos m = p.markerPos();
			BlockPos inFront = new BlockPos(0, 64, 0).relative(front);
			helper.assertTrue(!p.contains(inFront), "the cell in front of the anchor is inside the site, facing " + front);
			helper.assertTrue(m.distManhattan(new BlockPos(0, 65, 0)) <= 9, "marker is far from the front, facing " + front);
		}
		helper.succeed();
	}

	/** T25：印を置く → 数える → サバイバルでは一度に建てられない → クリエイティブで一度に建てると完成し、印が消える。 */
	@GameTest(structure = SITE, maxTicks = 100)
	public void markerFlow(GameTestHelper helper) {
		BlueprintComponent bp = blueprint();
		ServerPlayer survival = player(helper, GameType.SURVIVAL, bp);

		// 印のマスがふさがっていれば置けない
		helper.setBlock(MARKER, Blocks.STONE);
		new PlaceMarkerC2S(helper.absolutePos(ANCHOR), Direction.SOUTH).handle(survival);
		helper.assertBlockPresent(Blocks.STONE, MARKER);
		helper.setBlock(MARKER, Blocks.AIR);

		// 置く
		new PlaceMarkerC2S(helper.absolutePos(ANCHOR), Direction.SOUTH).handle(survival);
		helper.assertBlockPresent(ModBlocks.BUILD_MARKER, MARKER);
		BuildMarkerBlockEntity marker = helper.getBlockEntity(MARKER, BuildMarkerBlockEntity.class);
		helper.assertValueEqual(marker.blueprint(), bp, "marker blueprint");
		helper.assertValueEqual(marker.origin(), helper.absolutePos(ORIGIN), "marker origin");
		helper.assertTrue(marker.total() > 0, "marker did not count");
		helper.assertTrue(marker.matched() < marker.total(), "empty site counted as complete");
		helper.assertTrue(BlueprintItem.blueprint(survival.getMainHandItem()) != null, "blueprint was used up");

		// 画面と、材料の一覧
		marker.open(survival);
		helper.assertTrue(survival.containerMenu instanceof MarkerMenu, "marker menu is not open");
		MarkerView view = marker.view(survival, null);
		helper.assertTrue(view != null && !view.materials().isEmpty(), "no materials listed");
		helper.assertTrue(view.materials().stream().allMatch(m -> m.remaining() == m.required()), "materials already placed on an empty site");
		helper.assertTrue(!view.instant(), "instant build offered in survival");

		// サバイバル：設定が切ってあれば建てない。入れても、材料が無ければ建てない
		marker.instantBuild(survival);
		helper.assertValueEqual(marker.matched() < marker.total(), true, "built in survival without the setting");
		boolean old = ModConfig.get().allowInstantBuild;
		try {
			ModConfig.get().allowInstantBuild = true;
			marker.instantBuild(survival);
			helper.assertValueEqual(marker.matched() < marker.total(), true, "built in survival without materials");
		} finally {
			ModConfig.get().allowInstantBuild = old;
		}

		// クリエイティブ：一度に建てると完成し、印が消える
		ServerPlayer creative = player(helper, GameType.CREATIVE, bp);
		marker.instantBuild(creative);
		helper.assertBlockNotPresent(ModBlocks.BUILD_MARKER, MARKER);
		BuiltBlueprint built = BuiltBlueprint.cached(bp, Definitions.current()).orElseThrow();
		Progress.Result r = BlueprintPlacer.progress(helper.getLevel(), helper.absolutePos(ORIGIN), built, BlueprintPlacer.rotationFor(Direction.SOUTH));
		helper.assertValueEqual(r.matched(), r.total(), "matched blocks after instant build");
		// 印を置いた人の設計図帳に、建てた設計図が残る（T28）
		var builtList = com.akf.blueprints.world.BlueprintBookData.get(helper.getLevel().getServer()).book(survival.getUUID()).built();
		helper.assertTrue(!builtList.isEmpty() && builtList.getFirst().name().equals("Marker test"), "built record");
		helper.succeed();
	}
}
