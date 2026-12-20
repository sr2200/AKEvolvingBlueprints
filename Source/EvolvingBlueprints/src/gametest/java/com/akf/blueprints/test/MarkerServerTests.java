package com.akf.blueprints.test;

import com.akf.blueprints.block.BuildMarkerBlockEntity;
import com.akf.blueprints.config.ModConfig;
import com.akf.blueprints.core.build.AutoBuild;
import com.akf.blueprints.core.build.MaterialCount;
import com.akf.blueprints.core.build.Progress;
import com.akf.blueprints.core.shared.grid.RoleGrid;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;

/**
 * 段階6（建てる）のサーバーのゲーム内テスト（T25）。場所は {@code ak_blueprints_test:site}（12 × 22 × 12 の空気）。
 * 小屋（敷地 9 × 9 × 12、正面は南）を、敷地の北西の角が相対座標 (1, 1, 1) になるように置く。基準の点は (5, 1, 9)、印は正面の真ん中の (5, 2, 10)（R86）。
 */
public class MarkerServerTests {
	private static final String SITE = "ak_blueprints_test:site";
	private static final BlockPos ANCHOR = new BlockPos(5, 1, 9);
	private static final BlockPos ORIGIN = new BlockPos(1, 1, 1);
	private static final BlockPos MARKER = new BlockPos(5, 2, 10);

	private static BlueprintComponent blueprint() {
		return blueprint(25);
	}

	private static BlueprintComponent blueprint(int seed) {
		Definitions defs = Definitions.current();
		KindDef kind = defs.kind(Identifier.fromNamespaceAndPath("ak_blueprints", "cottage")).orElseThrow();
		PaletteDef palette = defs.palette(Identifier.fromNamespaceAndPath("ak_blueprints", "plains")).orElseThrow();
		Genome genome = palette.specFor(kind.spec()).random(new SplittableRandom(seed));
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

	/** T25・T83：置き方の計算：基準の点・向きから、敷地の角と印の場所が決まる（4つの向きで、印は敷地の外。正面の真ん中と左の角）。 */
	@GameTest
	public void placementMath(GameTestHelper helper) {
		BlueprintPlacement south = BlueprintPlacement.at(new BlockPos(100, 64, 100), Direction.SOUTH, 9, 7, 12);
		helper.assertValueEqual(south.origin(), new BlockPos(96, 64, 94), "origin facing south");
		helper.assertValueEqual(south.markerPos(ModConfig.MARKER_FRONT_LEFT), new BlockPos(95, 65, 101), "left marker facing south");
		helper.assertValueEqual(south.markerPos(ModConfig.MARKER_FRONT_CENTER), new BlockPos(100, 65, 101), "center marker facing south");
		for (Direction front : List.of(Direction.SOUTH, Direction.WEST, Direction.NORTH, Direction.EAST)) {
			BlockPos anchor = new BlockPos(0, 64, 0);
			BlueprintPlacement p = BlueprintPlacement.at(anchor, front, 9, 7, 12);
			helper.assertTrue(p.contains(anchor), "anchor is outside the site, facing " + front);
			BlockPos inFront = anchor.relative(front);
			helper.assertTrue(!p.contains(inFront), "the cell in front of the anchor is inside the site, facing " + front);
			for (String position : List.of(ModConfig.MARKER_FRONT_LEFT, ModConfig.MARKER_FRONT_CENTER)) {
				BlockPos m = p.markerPos(position);
				helper.assertTrue(!p.contains(m.below()), "marker column is inside the site, facing " + front + ", " + position);
				helper.assertTrue(m.distManhattan(anchor.above()) <= 9, "marker is far from the front, facing " + front + ", " + position);
			}
			helper.assertValueEqual(p.markerPos(ModConfig.MARKER_FRONT_CENTER), inFront.above(), "center marker is in front of the anchor, facing " + front);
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
		helper.assertTrue(view.auto().available(), "auto build not offered in survival");

		// サバイバル：一度には建てない。材料の箱が無ければ、自動で建てるのも始めない（T82）
		marker.buildButton(survival);
		helper.assertValueEqual(marker.matched() < marker.total(), true, "built in survival at once");
		helper.assertTrue(!marker.autoBuilding(), "auto build started without a material chest");

		// クリエイティブ：一度に建てると完成し、印が消える
		ServerPlayer creative = player(helper, GameType.CREATIVE, bp);
		marker.buildButton(creative);
		helper.assertBlockNotPresent(ModBlocks.BUILD_MARKER, MARKER);
		BuiltBlueprint built = BuiltBlueprint.cached(bp, Definitions.current()).orElseThrow();
		Progress.Result r = BlueprintPlacer.progress(helper.getLevel(), helper.absolutePos(ORIGIN), built, BlueprintPlacer.rotationFor(Direction.SOUTH));
		helper.assertValueEqual(r.matched(), r.total(), "matched blocks after instant build");
		// 完成しても、印を置いた人の設計図帳には自動で載らない（T28、R74）
		var builtList = com.akf.blueprints.world.BlueprintBookData.get(helper.getLevel().getServer()).book(survival.getUUID()).built();
		helper.assertTrue(builtList.isEmpty(), "built record was added automatically");
		helper.succeed();
	}

	/**
	 * T116：斜面に合わせる（R118）。敷地の下が空いていれば、印を置いた時に土台を下へ伸ばし、伸ばした所も数えて建てる。
	 * 下が地面なら伸ばさない（{@link #autoBuildFlow}）。
	 */
	@GameTest(structure = SITE, maxTicks = 100)
	public void groundFillUnderSite(GameTestHelper helper) {
		BlueprintComponent bp = blueprint();
		ServerPlayer survival = player(helper, GameType.SURVIVAL, bp);
		new PlaceMarkerC2S(helper.absolutePos(ANCHOR), Direction.SOUTH).handle(survival);
		BuildMarkerBlockEntity marker = helper.getBlockEntity(MARKER, BuildMarkerBlockEntity.class);
		BuiltBlueprint built = BuiltBlueprint.cached(bp, Definitions.current()).orElseThrow();
		RoleGrid grid = built.rotated(BlueprintPlacer.rotationFor(Direction.SOUTH)).grid();
		BlueprintPlacement p = marker.placement(built);
		helper.assertTrue(p.origin().getY() < helper.absolutePos(ORIGIN).getY(), "ground was not filled over an empty space");
		helper.assertValueEqual(p.height() - grid.height(), helper.absolutePos(ORIGIN).getY() - p.origin().getY(), "filled grid height");
		helper.assertValueEqual(marker.origin(), helper.absolutePos(ORIGIN), "marker origin (ground layer) moved");
		// クリエイティブで一度に建てると、地面の段の下（y = 0）にも土台が入る
		ServerPlayer creative = player(helper, GameType.CREATIVE, bp);
		marker.buildButton(creative);
		helper.assertBlockNotPresent(ModBlocks.BUILD_MARKER, MARKER);
		int filled = 0;
		BlockPos rel = helper.relativePos(p.origin());
		for (int x = 0; x < p.width(); x++) {
			for (int z = 0; z < p.depth(); z++) {
				if (!helper.getBlockState(new BlockPos(rel.getX() + x, ORIGIN.getY() - 1, rel.getZ() + z)).isAir()) filled++;
			}
		}
		helper.assertTrue(filled > 0, "no blocks under the ground layer");
		helper.succeed();
	}

	/**
	 * T119：改築（R120）。完成して印の消えた家のブロックに新しい設計図を使うと、印が前の場所に戻って改築になり、変わる所だけを数える。
	 * 「元に戻す」で前の設計図に戻る。改築して完成すると、新しい設計図の家になり、家の記録も新しい設計図になる。
	 */
	@GameTest(structure = SITE, maxTicks = 100)
	public void renovationFlow(GameTestHelper helper) {
		floor(helper);
		BlueprintComponent bp = blueprint();
		BlueprintComponent next = blueprint(26);
		ServerPlayer survival = player(helper, GameType.SURVIVAL, bp);
		ServerPlayer creative = player(helper, GameType.CREATIVE, bp);
		new PlaceMarkerC2S(helper.absolutePos(ANCHOR), Direction.SOUTH).handle(survival);
		helper.getBlockEntity(MARKER, BuildMarkerBlockEntity.class).buildButton(creative);
		helper.assertBlockNotPresent(ModBlocks.BUILD_MARKER, MARKER);
		var records = com.akf.blueprints.world.HouseRecords.get(helper.getLevel().getServer());
		helper.assertTrue(records.at(helper.getLevel().dimension(), helper.absolutePos(ORIGIN.above())).isPresent(), "completed house was not remembered");

		// 家のブロックに新しい設計図を使う → 印が戻り、改築になる
		survival.setItemInHand(InteractionHand.MAIN_HAND, BlueprintItem.create(next));
		new PlaceMarkerC2S(helper.absolutePos(ANCHOR.north(3)), Direction.SOUTH, helper.absolutePos(ANCHOR.above())).handle(survival);
		helper.assertBlockPresent(ModBlocks.BUILD_MARKER, MARKER);
		BuildMarkerBlockEntity marker = helper.getBlockEntity(MARKER, BuildMarkerBlockEntity.class);
		helper.assertTrue(marker.renovating(), "not renovating");
		helper.assertValueEqual(marker.previous(), bp, "previous blueprint");
		helper.assertValueEqual(marker.blueprint(), next, "new blueprint");
		helper.assertTrue(records.at(helper.getLevel().dimension(), helper.absolutePos(ORIGIN.above())).isEmpty(), "house record was not taken");
		BuiltBlueprint nextBuilt = BuiltBlueprint.cached(next, Definitions.current()).orElseThrow();
		int full = Progress.count(nextBuilt.rotated(BlueprintPlacer.rotationFor(Direction.SOUTH)).grid(), nextBuilt.resolver()::blockId, (x, y, z) -> null).total();
		helper.assertTrue(marker.total() > 0 && marker.total() < full, "renovation counts " + marker.total() + " of " + full + " cells");
		helper.assertTrue(marker.matched() < marker.total(), "renovation counted as done");
		MarkerView view = marker.view(survival, null);
		helper.assertTrue(view != null && view.previous().isPresent(), "marker screen does not show the renovation");

		// 同じ設計図で右クリックしても何もしない（改築中なら新しい設計図だけ置きかえる）
		helper.assertValueEqual(marker.renovate(next) == null, true, "re-renovating while renovating was refused");
		helper.assertValueEqual(marker.previous(), bp, "previous blueprint changed while renovating");

		// 元に戻す
		marker.undoRenovation();
		helper.assertTrue(!marker.renovating(), "still renovating after undo");
		helper.assertValueEqual(marker.blueprint(), bp, "blueprint after undo");
		helper.assertValueEqual(marker.matched(), marker.total(), "the old house does not match after undo");
		helper.assertValueEqual(marker.renovate(bp), "message.ak_blueprints.renovate.same", "same blueprint");

		// もう一度改築して、一度に建てる → 新しい設計図の家になる
		helper.assertTrue(marker.renovate(next) == null, "renovation refused");
		marker.buildButton(creative);
		helper.assertBlockNotPresent(ModBlocks.BUILD_MARKER, MARKER);
		Progress.Result r = BlueprintPlacer.progress(helper.getLevel(), helper.absolutePos(ORIGIN), nextBuilt, BlueprintPlacer.rotationFor(Direction.SOUTH));
		helper.assertValueEqual(r.matched(), r.total(), "the renovated house does not match the new blueprint");
		var house = records.at(helper.getLevel().dimension(), helper.absolutePos(ORIGIN.above()));
		helper.assertTrue(house.isPresent() && house.get().blueprint().equals(next), "house record is not the new blueprint");
		helper.succeed();
	}

	/** 敷地の下（y = 0）を石の地面にする。 */
	private static void floor(GameTestHelper helper) {
		for (int x = 0; x < 12; x++) {
			for (int z = 0; z < 12; z++) helper.setBlock(new BlockPos(x, ORIGIN.getY() - 1, z), Blocks.STONE);
		}
	}

	/**
	 * T82：自動で建てる。材料の無いマスは飛ばして待ち（その段より上には進まない）、材料を入れると進み、違うブロックは壊して箱に入れ、全部の材料があれば完成する。
	 * 速さは試しのあいだだけ 200 にする（設定の上は 20 だが、フィールドを直に書くと収めない）。
	 */
	@GameTest(structure = SITE, maxTicks = 400)
	public void autoBuildFlow(GameTestHelper helper) {
		BlueprintComponent bp = blueprint();
		ServerPlayer survival = player(helper, GameType.SURVIVAL, bp);
		// 敷地の下は地面（土台を伸ばさない。R118）
		floor(helper);
		new PlaceMarkerC2S(helper.absolutePos(ANCHOR), Direction.SOUTH).handle(survival);
		BuildMarkerBlockEntity marker = helper.getBlockEntity(MARKER, BuildMarkerBlockEntity.class);
		BuiltBlueprint built = BuiltBlueprint.cached(bp, Definitions.current()).orElseThrow();
		RoleGrid grid = built.rotated(BlueprintPlacer.rotationFor(Direction.SOUTH)).grid();
		helper.assertValueEqual(marker.placement(built).origin(), helper.absolutePos(ORIGIN), "ground was filled on a flat site");
		Map<String, Integer> required = MaterialCount.required(grid, built.resolver()::itemId);

		// 敷地の角に違うブロック（壊すと金ブロックが落ちる）
		BlockPos wrong = ORIGIN;
		helper.setBlock(wrong, Blocks.GOLD_BLOCK);
		// 材料の要るいちばん下の段と、その段でいちばん多い材料
		List<AutoBuild.Step> initial = AutoBuild.steps(grid, built.resolver()::itemId, built.resolver()::blockId,
				BlueprintPlacer.lookup(helper.getLevel(), helper.absolutePos(ORIGIN)));
		int low = initial.stream().filter(st -> st.item() != null).mapToInt(AutoBuild.Step::y).min().orElseThrow();
		Map<String, Integer> lowCount = new HashMap<>();
		for (AutoBuild.Step st : initial) {
			if (st.y() == low && st.item() != null) lowCount.merge(st.item(), 1, Integer::sum);
		}
		String first = lowCount.entrySet().stream().max(Map.Entry.comparingByValue()).orElseThrow().getKey();
		int given = Math.min(3, lowCount.get(first));
		long upper = initial.stream().filter(st -> st.y() > low).count();
		// 箱（樽）：右・左・上・下。最初は、下の段の材料を 3 つだけ
		List<BlockPos> boxes = List.of(MARKER.east(), MARKER.west(), MARKER.above(), MARKER.below());
		for (BlockPos b : boxes) helper.setBlock(b, Blocks.BARREL);
		Container east = (Container) helper.getBlockEntity(MARKER.east(), BlockEntity.class);
		east.setItem(0, new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(first)), given));

		double oldSpeed = ModConfig.get().autoBuildSpeed;
		ModConfig.get().autoBuildSpeed = 200;
		marker.buildButton(survival);
		helper.assertTrue(marker.autoBuilding(), "auto build did not start with a chest next to the marker");
		int before = marker.matched();

		helper.startSequence()
				.thenExecuteAfter(30, () -> {
					helper.assertTrue(east.getItem(0).isEmpty(), "materials were not taken from the chest");
					helper.assertTrue(marker.matched() >= before + given, "auto build did not place the materials");
					List<AutoBuild.Step> now = AutoBuild.steps(grid, built.resolver()::itemId, built.resolver()::blockId,
							BlueprintPlacer.lookup(helper.getLevel(), helper.absolutePos(ORIGIN)));
					helper.assertValueEqual(now.stream().filter(st -> st.y() > low).count(), upper,
							"cells above the waiting layer changed (auto build must go bottom up)");
					helper.assertTrue(marker.autoBuilding(), "auto build stopped while waiting for materials");
					MarkerView view = marker.view(survival, null);
					helper.assertTrue(view != null && view.auto().state() == MarkerView.AutoState.WAITING, "auto build is not waiting for materials");
					// 全部の材料を入れる
					List<Container> all = boxes.stream().map(b -> (Container) helper.getBlockEntity(b, BlockEntity.class)).toList();
					for (Map.Entry<String, Integer> e : required.entrySet()) {
						var item = BuiltInRegistries.ITEM.getValue(Identifier.parse(e.getKey()));
						int left = e.getValue();
						while (left > 0) {
							ItemStack stack = new ItemStack(item, Math.min(left, item.getDefaultMaxStackSize()));
							left -= stack.getCount();
							for (Container c : all) stack = HopperBlockEntity.addItem(null, c, stack, null);
							helper.assertTrue(stack.isEmpty(), "the barrels are too small for the materials");
						}
					}
				})
				.thenWaitUntil(() -> helper.assertBlockNotPresent(ModBlocks.BUILD_MARKER, MARKER))
				.thenExecute(() -> {
					ModConfig.get().autoBuildSpeed = oldSpeed;
					Progress.Result r = BlueprintPlacer.progress(helper.getLevel(), helper.absolutePos(ORIGIN), built, BlueprintPlacer.rotationFor(Direction.SOUTH));
					helper.assertValueEqual(r.matched(), r.total(), "matched blocks after auto build");
					boolean gold = boxes.stream().map(b -> (Container) helper.getBlockEntity(b, BlockEntity.class))
							.anyMatch(c -> c.countItem(Items.GOLD_BLOCK) > 0);
					helper.assertTrue(gold, "the broken block was not put in the chest");
				})
				.thenSucceed();
	}
}
