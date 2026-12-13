package com.akf.blueprints.test;

import com.akf.blueprints.core.build.Progress;
import com.akf.blueprints.core.layout.BuildingRole;
import com.akf.blueprints.core.layout.Layout;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.gene.KindSpec;
import com.akf.blueprints.core.shared.grid.Rotation;
import com.akf.blueprints.data.Definitions;
import com.akf.blueprints.data.KindDef;
import com.akf.blueprints.data.PaletteDef;
import com.akf.blueprints.item.BlueprintComponent;
import com.akf.blueprints.item.BlueprintItem;
import com.akf.blueprints.registry.ModDataComponents;
import com.akf.blueprints.world.BlueprintPlacer;
import com.akf.blueprints.world.BuiltBlueprint;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * 段階4（データとブロックへの置き換え）のサーバーのゲーム内テスト。
 * 場所は {@code ak_blueprints_test:site}（12 × 22 × 12 の空気）。設計図は場所の角（相対座標 0, 0, 0）に建てる。
 */
public class BlueprintServerTests {
	private static final String SITE = "ak_blueprints_test:site";
	private static final String BIG_SITE = "ak_blueprints_test:big_site";
	private static final Identifier COTTAGE = Identifier.fromNamespaceAndPath("ak_blueprints", "cottage");
	private static final Identifier TOWER = Identifier.fromNamespaceAndPath("ak_blueprints", "tower");
	private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

	private static KindDef kind(Identifier id) {
		return Definitions.current().kind(id).orElseThrow(() -> new IllegalStateException("kind not loaded: " + id));
	}

	private static PaletteDef palette(String path) {
		return Definitions.current().palette(Identifier.fromNamespaceAndPath("ak_blueprints", path)).orElseThrow();
	}

	/** T10：同梱のデータが読み込まれている。 */
	@GameTest
	public void definitionsAreLoaded(GameTestHelper helper) {
		Definitions defs = Definitions.current();
		helper.assertTrue(defs.kind(COTTAGE).isPresent(), "cottage is not loaded");
		helper.assertTrue(defs.kind(TOWER).isPresent(), "tower is not loaded");
		helper.assertValueEqual(defs.palettes().size(), 27, "palettes"); // バイオーム 9・様式 18（R62・R87）
		helper.assertTrue(defs.paletteOrFallback(Definitions.FALLBACK_PALETTE).isPresent(), "plains is not loaded");
		helper.succeed();
	}

	/** T14：コマンドと同じ置き方で建てると完成になる。1つ壊すと完成でなくなる。小屋・塔、4つの向き。 */
	@GameTest(structure = SITE, maxTicks = 100)
	public void builtBlueprintIsComplete(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos origin = helper.absolutePos(BlockPos.ZERO);
		SplittableRandom random = new SplittableRandom(14);
		List<String> palettes = List.of("plains", "desert", "snowy", "nether");
		for (KindDef kind : List.of(kind(COTTAGE), kind(TOWER))) {
			for (Direction front : List.of(Direction.SOUTH, Direction.WEST, Direction.NORTH, Direction.EAST)) {
				for (int i = 0; i < 3; i++) {
					PaletteDef palette = palette(palettes.get(random.nextInt(palettes.size())));
					KindSpec spec = palette.specFor(kind.spec());
					BuiltBlueprint b = BuiltBlueprint.build(kind, palette, spec.random(random), 11, 11, kind.id().equals(TOWER) ? 22 : 14, false);
					Rotation rotation = BlueprintPlacer.rotationFor(front);
					clear(level, origin);
					BlueprintPlacer.Placed placed = BlueprintPlacer.place(level, origin, b, rotation);
					String what = kind.id().getPath() + " " + palette.id().getPath() + " facing " + front + " " + b.genome();
					Progress.Result r = BlueprintPlacer.progress(level, origin, b, rotation);
					helper.assertTrue(placed.blocks() > 0, "nothing placed: " + what);
					helper.assertValueEqual(r.matched(), r.total(), "matched blocks after building " + what);

					BlockPos broken = firstSolid(b.rotated(rotation), origin);
					level.setBlock(broken, Blocks.AIR.defaultBlockState(), FLAGS);
					Progress.Result after = BlueprintPlacer.progress(level, origin, b, rotation);
					helper.assertValueEqual(after.matched(), r.total() - 1, "matched blocks after breaking one, " + what);
					helper.assertTrue(!after.complete(1.0), "still complete after breaking one: " + what);
				}
			}
		}
		helper.succeed();
	}

	/**
	 * T62：小屋・塔のほかの全部の種類と区画図を、コマンドと同じ置き方で建てると完成になる（4つの向き。R55・R58〜R61）。
	 * 敷地は種類の既定の大きさ。場所は {@code big_site}（32 × 40 × 32）。
	 */
	@GameTest(structure = BIG_SITE, maxTicks = 400)
	public void everyKindIsCompleteWhenBuilt(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos origin = helper.absolutePos(BlockPos.ZERO);
		SplittableRandom random = new SplittableRandom(62);
		Definitions defs = Definitions.current();
		List<String> palettes = List.of("plains", "desert", "snowy", "japanese", "modern");
		List<BlueprintComponent> members = List.of(member(defs, COTTAGE, 11, 11, 12), member(defs, Identifier.fromNamespaceAndPath("ak_blueprints", "well"), 5, 5, 8));
		List<String> failures = new ArrayList<>();
		int built = 0;
		for (KindDef kind : defs.kinds()) {
			if (kind.id().equals(COTTAGE) || kind.id().equals(TOWER)) continue; // T14 で確かめる
			var site = kind.defaultSite();
			for (Direction front : List.of(Direction.SOUTH, Direction.WEST, Direction.NORTH, Direction.EAST)) {
				PaletteDef palette = defs.paletteOrFallback(Identifier.fromNamespaceAndPath("ak_blueprints", palettes.get(random.nextInt(palettes.size())))).orElseThrow();
				Genome genes = palette.specFor(kind.spec()).random(random);
				BuiltBlueprint b = BuiltBlueprint.build(kind, palette, genes, site.width(), site.depth(), site.height(), false, members, defs);
				Rotation rotation = BlueprintPlacer.rotationFor(front);
				int span = Math.max(b.site().width(), b.site().depth());
				clear(level, origin, span, b.site().height());
				BlueprintPlacer.Placed placed = BlueprintPlacer.place(level, origin, b, rotation);
				Progress.Result r = BlueprintPlacer.progress(level, origin, b, rotation);
				String what = kind.id().getPath() + " " + palette.id().getPath() + " facing " + front;
				if (placed.blocks() == 0) failures.add("nothing placed: " + what);
				else if (r.matched() != r.total()) failures.add(what + " " + r.matched() + "/" + r.total());
				built++;
				clear(level, origin, span, b.site().height());
			}
		}
		helper.assertTrue(built >= 4 * 40, "too few kinds were built: " + built);
		helper.assertTrue(failures.isEmpty(), failures.size() + " buildings are not complete: " + String.join("; ", failures.subList(0, Math.min(8, failures.size()))));
		helper.succeed();
	}

	/**
	 * T87：設計図をバニラの構造物にして置くと、正面を北に向けて建てた設計図と同じになる（R92。AK Trade Expansion の村の建物を
	 * 設計図の見た目で建てる時の形）。小屋・塔と、見本の設計図（R90 で商人が売る）すべて。場所は {@code big_site}。
	 */
	@GameTest(structure = BIG_SITE, maxTicks = 200)
	public void structureMatchesBlueprintFacingNorth(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos origin = helper.absolutePos(BlockPos.ZERO);
		Definitions defs = Definitions.current();
		SplittableRandom random = new SplittableRandom(87);
		List<BuiltBlueprint> buildings = new ArrayList<>();
		for (KindDef kind : List.of(kind(COTTAGE), kind(TOWER))) {
			PaletteDef palette = palette("plains");
			buildings.add(BuiltBlueprint.build(kind, palette, palette.specFor(kind.spec()).random(random), 11, 11, kind.id().equals(TOWER) ? 22 : 14, false));
		}
		for (var sample : com.akf.blueprints.data.SampleData.current()) {
			buildings.add(BuiltBlueprint.cached(sample.toBlueprint(defs).orElseThrow(), defs).orElseThrow());
		}
		helper.assertTrue(buildings.size() >= 2 + 9, "too few samples: " + buildings.size());
		Rotation north = BlueprintPlacer.rotationFor(Direction.NORTH);
		for (BuiltBlueprint b : buildings) {
			String what = b.kind().id().getPath() + " " + b.site();
			int span = Math.max(b.site().width(), b.site().depth());
			clear(level, origin, span, b.site().height());
			var template = com.akf.blueprints.world.BlueprintStructure.template(level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.BLOCK), b);
			var size = template.getSize();
			var rotated = b.rotated(north).grid();
			helper.assertTrue(size.getX() == rotated.width() && size.getY() == rotated.height() && size.getZ() == rotated.depth(),
					"size of the structure " + size + " is not that of the blueprint facing north: " + what);
			// Known shapes: the conversion is checked, not whether each block survives its neighbours (a ladder of the barn
			// sample stands on a face that cannot hold it; it falls when its neighbours change, TODO.todo).
			template.placeInWorld(level, origin, origin, new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings()
					.setKnownShape(true), level.getRandom(), FLAGS);
			Progress.Result r = BlueprintPlacer.progress(level, origin, b, north);
			if (r.matched() != r.total()) {
				var lookup = BlueprintPlacer.lookup(level, origin);
				List<String> wrong = new ArrayList<>();
				rotated.forEach((x, y, z, cell) -> {
					if (!Progress.matches(cell, b.resolver()::blockId, lookup.blockAt(x, y, z))) {
						wrong.add(x + "," + y + "," + z + " " + cell.role() + " want " + b.resolver().blockId(cell) + " got " + lookup.blockAt(x, y, z));
					}
				});
				helper.fail("the structure of " + what + " differs at " + String.join("; ", wrong.subList(0, Math.min(5, wrong.size()))));
			}
			clear(level, origin, span, b.site().height());
		}
		helper.succeed();
	}

	/** 区画図の中の建物の設計図（既定の遺伝子）。 */
	private static BlueprintComponent member(Definitions defs, Identifier id, int w, int d, int h) {
		KindDef kind = kind(id);
		PaletteDef palette = defs.paletteOrFallback(Definitions.FALLBACK_PALETTE).orElseThrow();
		return new BlueprintComponent(1, id, palette.id(), palette.specFor(kind.spec()).defaults(), new BlueprintComponent.SiteSize(w, d, h), "", java.util.Optional.empty(),
				0, List.of(), false);
	}

	/** T15：設計図の付加情報が、アイテムごと保存して読み直しても同じ。 */
	@GameTest
	public void blueprintSurvivesSaving(GameTestHelper helper) {
		KindDef kind = kind(COTTAGE);
		PaletteDef palette = palette("taiga");
		Genome genome = palette.specFor(kind.spec()).random(new SplittableRandom(15));
		BlueprintComponent bp = new BlueprintComponent(1, kind.id(), palette.id(), genome, BlueprintComponent.SiteSize.of(kind.defaultSite()), "Test house",
				java.util.Optional.of(new BlueprintComponent.Author(UUID.fromString("00000000-0000-0000-0000-000000000015"), "Tester")), 7,
				List.of(new BlueprintComponent.Parent("Parent", "Someone")), false);
		ItemStack stack = BlueprintItem.create(bp);
		var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
		Tag saved = ItemStack.CODEC.encodeStart(ops, stack).getOrThrow();
		ItemStack loaded = ItemStack.CODEC.parse(ops, saved).getOrThrow();
		helper.assertValueEqual(loaded.get(ModDataComponents.BLUEPRINT), bp, "blueprint component");
		helper.assertTrue(ItemStack.matches(stack, loaded), "item stacks differ after saving");
		helper.assertValueEqual(loaded.getHoverName().getString(), "Test house", "name");
		helper.succeed();
	}

	/**
	 * T22（Q13）：屋根の階段の形（向き・角）が、置いた後にバニラがまわりから決める形と同じ。
	 * 屋根の形（切妻・寄棟・片流れ・平ら・腰折れ）× 棟の向き × 傾き、塔の屋根（とんがり・切妻）を建てて比べる。
	 */
	@GameTest(structure = SITE, maxTicks = 100)
	public void roofStairsMatchVanilla(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos origin = helper.absolutePos(BlockPos.ZERO);
		PaletteDef palette = palette("plains");
		List<String> mismatches = new ArrayList<>();
		int checked = 0;
		KindDef cottage = kind(COTTAGE);
		KindSpec cottageSpec = palette.specFor(cottage.spec());
		for (int shape = 0; shape <= 10; shape++) { // R36 で 5〜8、R62 で 9・10 を足した
			for (int ridge = 0; ridge <= 1; ridge++) {
				for (int pitch = 1; pitch <= 3; pitch++) {
					Genome g = cottageSpec.defaults().with("width", 7).with("depth", 9).with("roof_shape", shape).with("ridge_dir", ridge)
							.with("roof_pitch", pitch).with("wing_count", 1).with("wing1_side", shape % 3).with("dormers", 2)
							.with("wing1_height", pitch == 2 ? 1 : 0); // 棟の張り出しの屋根の谷（R53）
					checked += compareRoof(level, origin, BuiltBlueprint.build(cottage, palette, g, 11, 11, 14, false), mismatches);
				}
			}
		}
		KindDef tower = kind(TOWER);
		KindSpec towerSpec = palette.specFor(tower.spec());
		for (int plan = 0; plan <= 2; plan++) {
			for (int shape : new int[]{0, 2, 3, 4}) { // 3 はドーム（R36）、4 は玉ねぎ（R62）
				Genome g = towerSpec.defaults().with("plan", plan).with("girth", 7).with("height", 14).with("roof_shape", shape);
				checked += compareRoof(level, origin, BuiltBlueprint.build(tower, palette, g, 11, 11, 22, false), mismatches);
			}
		}
		helper.assertTrue(checked > 100, "too few roof stairs were checked: " + checked);
		helper.assertTrue(mismatches.isEmpty(), mismatches.size() + " of " + checked + " roof stairs differ from vanilla: "
				+ String.join("; ", mismatches.subList(0, Math.min(8, mismatches.size()))));
		helper.succeed();
	}

	/** T57：建てた旗に模様が書かれ、旗は差し色の染料の色。合っているかの数え方は模様を見ない（R54）。 */
	@GameTest(structure = SITE, maxTicks = 100)
	public void bannerPatternIsWritten(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos origin = helper.absolutePos(BlockPos.ZERO);
		KindDef kind = kind(COTTAGE);
		PaletteDef palette = palette("plains");
		int blue = Definitions.current().colors().stream().filter(c -> c.id().getPath().equals("blue")).findFirst().orElseThrow().index();
		Genome genome = palette.specFor(kind.spec()).normalize(Genome.of(java.util.Map.of("banner", 1, "banner_pattern", 4, "accent_color", blue)), false);
		BuiltBlueprint b = BuiltBlueprint.build(kind, palette, genome, 11, 11, 12, false);
		clear(level, origin);
		BlueprintPlacer.place(level, origin, b, Rotation.NONE);
		int[] banners = {0};
		b.layout().grid().forEach((x, y, z, cell) -> {
			if (cell.role() != BuildingRole.DECOR_BANNER) return;
			banners[0]++;
			BlockPos pos = origin.offset(x, y, z);
			var entity = level.getBlockEntity(pos);
			helper.assertTrue(entity instanceof net.minecraft.world.level.block.entity.BannerBlockEntity, "no banner at " + pos);
			var be = (net.minecraft.world.level.block.entity.BannerBlockEntity) entity;
			helper.assertValueEqual(be.getBaseColor(), net.minecraft.world.item.DyeColor.BLUE, "banner color");
			var layers = be.getPatterns().layers();
			helper.assertValueEqual(layers.size(), 1, "pattern layers");
			helper.assertTrue(layers.getFirst().pattern().is(Identifier.withDefaultNamespace("cross")), "pattern is cross");
		});
		helper.assertTrue(banners[0] > 0, "the house has a banner");
		Progress.Result progress = BlueprintPlacer.progress(level, origin, b, Rotation.NONE);
		helper.assertValueEqual(progress.matched(), progress.total(), "complete");
		helper.succeed();
	}

	/** 建てて、屋根の階段をバニラの形と比べる。比べた数を返す。 */
	private static int compareRoof(ServerLevel level, BlockPos origin, BuiltBlueprint b, List<String> mismatches) {
		clear(level, origin);
		BlueprintPlacer.place(level, origin, b, Rotation.NONE);
		int[] n = {0};
		b.layout().grid().forEach((x, y, z, cell) -> {
			if (cell.role() != BuildingRole.ROOF) return;
			BlockPos pos = origin.offset(x, y, z);
			BlockState placed = level.getBlockState(pos);
			if (!placed.hasProperty(BlockStateProperties.STAIRS_SHAPE)) return;
			n[0]++;
			BlockState vanilla = Block.updateFromNeighbourShapes(placed, level, pos);
			if (vanilla.getValue(BlockStateProperties.STAIRS_SHAPE) != placed.getValue(BlockStateProperties.STAIRS_SHAPE)) {
				mismatches.add(b.genome().get("roof_shape", -1) + "/" + b.kind().id().getPath() + " at " + x + "," + y + "," + z + " "
						+ placed.getValue(BlockStateProperties.HORIZONTAL_FACING) + " ours " + placed.getValue(BlockStateProperties.STAIRS_SHAPE)
						+ " vanilla " + vanilla.getValue(BlockStateProperties.STAIRS_SHAPE));
			}
		});
		return n[0];
	}

	/** 場所を空気にする（前に建てたものの残りを消す）。 */
	private static void clear(ServerLevel level, BlockPos origin) {
		clear(level, origin, 12, 22);
	}

	/** 場所の角から {@code span} × {@code height} × {@code span} を空気にする。 */
	private static void clear(ServerLevel level, BlockPos origin, int span, int height) {
		for (BlockPos p : BlockPos.betweenClosed(origin, origin.offset(span - 1, height - 1, span - 1))) level.setBlock(p, Blocks.AIR.defaultBlockState(), FLAGS);
	}

	/** いちばん下の、ブロックを置く（空気でも残す所でもない）マスの世界の位置。 */
	private static BlockPos firstSolid(Layout layout, BlockPos origin) {
		BlockPos[] found = {null};
		layout.grid().forEach((x, y, z, cell) -> {
			BuildingRole r = com.akf.blueprints.core.layout.MemberRole.base(cell.role());
			if (found[0] == null && !r.open() && r != BuildingRole.DOOR_UPPER) found[0] = origin.offset(x, y, z);
		});
		if (found[0] == null) throw new IllegalStateException("no solid cell");
		return found[0];
	}
}
