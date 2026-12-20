package com.akf.blueprints.test;

import com.akf.blueprints.block.RoadMarkerBlockEntity;
import com.akf.blueprints.core.village.VillageGenes;
import com.akf.blueprints.data.Definitions;
import com.akf.blueprints.data.KindDef;
import com.akf.blueprints.data.PaletteDef;
import com.akf.blueprints.item.BlueprintComponent;
import com.akf.blueprints.item.BlueprintItem;
import com.akf.blueprints.registry.ModBlocks;
import com.akf.blueprints.village.VillagePlans;
import com.akf.blueprints.village.VillageService;
import com.akf.blueprints.core.shared.gene.Genome;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.SplittableRandom;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** 段階28 の村づくり（R122）のサーバーのゲーム内テスト（T124）。 */
public class VillageServerTests {
	private static final String SITE = "ak_blueprints_test:big_site";
	private static final BlockPos A = new BlockPos(2, 1, 16);
	private static final BlockPos B = new BlockPos(29, 1, 16);

	private static BlueprintComponent cottage(int seed) {
		Definitions defs = Definitions.current();
		KindDef kind = defs.kind(Identifier.fromNamespaceAndPath("ak_blueprints", "cottage")).orElseThrow();
		PaletteDef palette = defs.palette(Identifier.fromNamespaceAndPath("ak_blueprints", "plains")).orElseThrow();
		Genome genome = palette.specFor(kind.spec()).random(new SplittableRandom(seed));
		return new BlueprintComponent(1, kind.id(), palette.id(), genome, new BlueprintComponent.SiteSize(9, 9, 12), "Village test",
				Optional.empty(), 0, List.of(), false);
	}

	/** 草の地面を敷き、遊ぶ人を A のそばに立たせる。 */
	private static ServerPlayer setUp(GameTestHelper helper, GameType mode) {
		for (int x = 0; x < 32; x++) {
			for (int z = 0; z < 32; z++) helper.setBlock(new BlockPos(x, 0, z), Blocks.GRASS_BLOCK);
		}
		@SuppressWarnings("removal")
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(mode);
		BlockPos at = helper.absolutePos(A.north(2));
		player.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
		VillageService.forget(player.getUUID());
		return player;
	}

	private static void placeRoadMarker(GameTestHelper helper, ServerPlayer player, BlockPos rel) {
		helper.setBlock(rel, ModBlocks.ROAD_MARKER);
		VillageService.placed(player, helper.getLevel(), helper.absolutePos(rel));
	}

	private static VillagePlans.Plan plan(GameTestHelper helper, BlockPos rel) {
		return VillagePlans.get(helper.getLevel().getServer()).at(helper.getLevel().dimension(), helper.absolutePos(rel)).orElse(null);
	}

	/** T124：2つ目の道の印は前の印とつながり、印にもつないだ先が写る。壊すと計画から外れる。 */
	@GameTest(structure = SITE, maxTicks = 40)
	public void markersLink(GameTestHelper helper) {
		ServerPlayer player = setUp(helper, GameType.CREATIVE);
		placeRoadMarker(helper, player, A);
		placeRoadMarker(helper, player, B);
		VillagePlans.Plan plan = plan(helper, A);
		helper.assertTrue(plan != null && plan == plan(helper, B), "two markers are not in one plan");
		helper.assertValueEqual(plan.nodes.size(), 2, "nodes");
		helper.assertTrue(plan.linked(0, 1), "markers are not linked");
		RoadMarkerBlockEntity be = (RoadMarkerBlockEntity) helper.getBlockEntity(A, RoadMarkerBlockEntity.class);
		helper.assertValueEqual(be.links(), List.of(helper.absolutePos(B)), "links copied to the marker");
		helper.setBlock(B, Blocks.AIR);
		helper.assertValueEqual(plan.nodes.size(), 1, "nodes after breaking");
		helper.assertTrue(plan.edges.isEmpty(), "edge kept after breaking");
		helper.setBlock(A, Blocks.AIR);
		helper.assertTrue(plan(helper, A) == null, "empty plan kept");
		helper.succeed();
	}

	/** T124：設計図を枠に入れ、案を選んで決めると、道が敷かれ、建築の印が立ち、道の印と計画は無くなる。 */
	@GameTest(structure = SITE, maxTicks = 40)
	public void decideBuildsTheVillage(GameTestHelper helper) {
		ServerPlayer player = setUp(helper, GameType.CREATIVE);
		placeRoadMarker(helper, player, A);
		placeRoadMarker(helper, player, B);
		VillagePlans.Plan plan = plan(helper, A);
		BlockPos marker = helper.absolutePos(A);
		player.setItemInHand(InteractionHand.MAIN_HAND, BlueprintItem.create(cottage(3)));
		VillageService.act(player, marker, "slot_add", 0);
		helper.assertTrue(plan.slots[0] != null, "blueprint was not put in the slot");
		player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		VillageService.open(player, helper.getLevel(), marker);
		helper.assertValueEqual(plan.candidates.size(), 9, "candidates");
		// 決まった案で確かめる（両側に1軒ずつ、街灯あり）
		plan.candidates = new ArrayList<>(plan.candidates);
		plan.candidates.set(0, VillageGenes.SPEC.defaults().with("house_count", 2).with("sides", 0).with("lamps", 1).with("start", 1));
		VillageService.act(player, marker, "pick", 0);
		helper.assertValueEqual(plan.picked, List.of(0), "picked");
		VillageService.act(player, marker, "decide", 0);
		helper.assertTrue(plan(helper, A) == null, "plan was not removed");
		helper.assertBlockPresent(Blocks.AIR, A);
		helper.assertBlockPresent(Blocks.AIR, B);
		helper.assertBlockPresent(Blocks.DIRT_PATH, new BlockPos(15, 0, 16));
		helper.assertBlockPresent(Blocks.DIRT_PATH, new BlockPos(15, 0, 17));
		int markers = 0;
		for (BlockPos p : BlockPos.betweenClosed(helper.absolutePos(new BlockPos(0, 1, 0)), helper.absolutePos(new BlockPos(31, 3, 31)))) {
			if (helper.getLevel().getBlockState(p).is(ModBlocks.BUILD_MARKER)) markers++;
		}
		helper.assertValueEqual(markers, 2, "build markers");
		helper.succeed();
	}

	/** T124：サバイバルで材料が足りなければ、何も変えない。 */
	@GameTest(structure = SITE, maxTicks = 40)
	public void survivalNeedsMaterials(GameTestHelper helper) {
		ServerPlayer player = setUp(helper, GameType.SURVIVAL);
		placeRoadMarker(helper, player, A);
		placeRoadMarker(helper, player, B);
		VillagePlans.Plan plan = plan(helper, A);
		BlockPos marker = helper.absolutePos(A);
		plan.slots[0] = cottage(4);
		VillageService.act(player, marker, "material", 1); // 砂利
		VillageService.open(player, helper.getLevel(), marker);
		VillageService.act(player, marker, "pick", 0);
		VillageService.act(player, marker, "decide", 0);
		helper.assertTrue(plan(helper, A) == plan, "plan was removed without materials");
		helper.assertBlockPresent(ModBlocks.ROAD_MARKER, A);
		helper.assertBlockPresent(Blocks.GRASS_BLOCK, new BlockPos(15, 0, 16));
		helper.getLevel().setBlock(helper.absolutePos(A), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
		helper.getLevel().setBlock(helper.absolutePos(B), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
		helper.succeed();
	}
}
