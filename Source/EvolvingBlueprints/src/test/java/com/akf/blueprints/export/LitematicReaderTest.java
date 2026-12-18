package com.akf.blueprints.export;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.export.PackedIndexArray;
import com.akf.blueprints.core.fit.ShapeClass;
import com.akf.blueprints.core.layout.Site;
import com.akf.blueprints.data.TestDefinitions;
import com.akf.blueprints.fit.BlockShapes;
import com.akf.blueprints.world.BlueprintStates;
import java.util.Arrays;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** T107：{@code .litematic} を読む（R108、design.md 2.29「読み方」）。 */
class LitematicReaderTest {
	static BlockState AIR;

	@BeforeAll
	static void boot() {
		TestDefinitions.boot();
		AIR = Blocks.AIR.defaultBlockState();
	}

	/** 幅 w・高さ h・奥行き d の箱で、{@code fill} で決めたブロック。 */
	interface Fill {
		BlockState at(int x, int y, int z);
	}

	static BlueprintStates states(int w, int h, int d, Fill fill) {
		BlockState[] s = new BlockState[w * h * d];
		for (int y = 0; y < h; y++) for (int z = 0; z < d; z++) for (int x = 0; x < w; x++) s[(y * d + z) * w + x] = fill.at(x, y, z);
		return new BlueprintStates(w, h, d, s);
	}

	static CompoundTag nbt(BlueprintStates st) {
		return LitematicWriter.toNbt(new LitematicWriter.Schematic("test", "", "", st, 0));
	}

	@Test
	void readsWhatTheWriterWrote() throws Exception {
		BlueprintStates st = states(5, 4, 3, (x, y, z) -> y == 0 ? Blocks.OAK_PLANKS.defaultBlockState() : x == 2 && z == 1 ? Blocks.GLASS.defaultBlockState() : AIR);
		LitematicReader.Imported in = LitematicReader.read(nbt(st), "test");
		// 空気だけの段は外す（いちばん下の板材は地面ではない）
		assertEquals(5, in.width());
		assertEquals(4, in.height());
		assertEquals(3, in.depth());
		assertFalse(in.groundRemoved());
		assertEquals(Blocks.GLASS, in.get(2, 3, 1).getBlock());
		assertEquals(Blocks.OAK_PLANKS, in.get(0, 0, 0).getBlock());
		assertEquals(ShapeClass.WINDOW, in.shape().get(2, 1, 1));
	}

	@Test
	void trimsAirAndGround() throws Exception {
		// 7×7 の草の上に、3×3×2 の小屋。まわりに空気
		BlueprintStates st = states(9, 5, 9, (x, y, z) -> {
			if (x == 0 || z == 0 || x == 8 || z == 8 || y == 4) return AIR;
			if (y == 0) return Blocks.GRASS_BLOCK.defaultBlockState();
			return x >= 3 && x <= 5 && z >= 3 && z <= 5 && y <= 2 ? Blocks.COBBLESTONE.defaultBlockState() : AIR;
		});
		LitematicReader.Imported in = LitematicReader.read(nbt(st), "house");
		assertTrue(in.groundRemoved());
		assertEquals(List.of(3, 2, 3), List.of(in.width(), in.height(), in.depth()));
		// 地面が 9割に足りなければ残す
		BlueprintStates mixed = states(4, 3, 4, (x, y, z) -> y == 0 ? (x < 2 ? Blocks.GRASS_BLOCK : Blocks.OAK_PLANKS).defaultBlockState() : y == 1 ? Blocks.STONE_BRICKS.defaultBlockState() : AIR);
		LitematicReader.Imported kept = LitematicReader.read(nbt(mixed), "m");
		assertFalse(kept.groundRemoved());
		assertEquals(2, kept.height());
	}

	@Test
	void joinsRegionsWithNegativeSizes() throws Exception {
		CompoundTag root = new CompoundTag();
		root.putInt("Version", 6);
		CompoundTag regions = new CompoundTag();
		// 領域 a：(0,0,0) から 2×1×1 の石
		regions.put("a", region(0, 0, 0, 2, 1, 1, List.of(Blocks.STONE_BRICKS.defaultBlockState()), new int[] {1, 1}));
		// 領域 b：Position (5,1,0)・Size (-2,1,1) → x 4〜5 の板材
		regions.put("b", region(5, 1, 0, -2, 1, 1, List.of(Blocks.OAK_PLANKS.defaultBlockState()), new int[] {1, 1}));
		root.put("Regions", regions);
		LitematicReader.Imported in = LitematicReader.read(root, "two");
		assertEquals(List.of(6, 2, 1), List.of(in.width(), in.height(), in.depth()));
		assertEquals(Blocks.STONE_BRICKS, in.get(1, 0, 0).getBlock());
		assertEquals(Blocks.OAK_PLANKS, in.get(4, 1, 0).getBlock());
		assertEquals(Blocks.OAK_PLANKS, in.get(5, 1, 0).getBlock());
		assertTrue(in.get(2, 0, 0).isAir());
	}

	/** 前の版の Minecraft の書き方（Name・Properties）も読む。 */
	@Test
	void readsOldPaletteNames() throws Exception {
		CompoundTag old = new CompoundTag();
		old.putString("Name", "minecraft:oak_stairs");
		CompoundTag props = new CompoundTag();
		props.putString("facing", "east");
		old.put("Properties", props);
		BlockState s = NbtUtils.readBlockState(net.minecraft.core.registries.BuiltInRegistries.BLOCK, LitematicReader.paletteEntry(old));
		assertEquals(Blocks.OAK_STAIRS, s.getBlock());
		assertEquals(net.minecraft.core.Direction.EAST, s.getValue(net.minecraft.world.level.block.StairBlock.FACING));
	}

	@Test
	void unknownBlocksAreFullButNotMaterials() throws Exception {
		CompoundTag root = new CompoundTag();
		root.putInt("Version", 7);
		CompoundTag regions = new CompoundTag();
		CompoundTag r = region(0, 0, 0, 1, 2, 1, List.of(Blocks.OAK_PLANKS.defaultBlockState()), new int[] {1, 2});
		CompoundTag unknown = new CompoundTag();
		unknown.putString("id", "othermod:fancy_brick");
		r.getListOrEmpty("BlockStatePalette").add(unknown);
		regions.put("r", r);
		root.put("Regions", regions);
		LitematicReader.Imported in = LitematicReader.read(root, "u");
		assertEquals(2, in.height());
		assertNull(in.get(0, 1, 0));
		assertEquals(ShapeClass.FULL, in.shape().get(0, 1, 0));
	}

	@Test
	void refusesBadFiles() {
		assertEquals("format", reason(new CompoundTag()));
		CompoundTag root = new CompoundTag();
		root.putInt("Version", 7);
		root.put("Regions", new CompoundTag());
		assertEquals("empty", reason(root));
		// 空気だけ
		assertEquals("empty", reason(nbt(states(3, 3, 3, (x, y, z) -> AIR))));
		// 並びが短い
		CompoundTag bad = new CompoundTag();
		bad.putInt("Version", 7);
		CompoundTag regions = new CompoundTag();
		CompoundTag r = region(0, 0, 0, 4, 4, 4, List.of(Blocks.STONE.defaultBlockState()), new int[] {1});
		r.put("BlockStates", new LongArrayTag(new long[1]));
		regions.put("r", r);
		bad.put("Regions", regions);
		assertEquals("format", reason(bad));
	}

	@Test
	void sizeIsCheckedAgainstTheDesk() throws Exception {
		LitematicReader.Imported in = LitematicReader.read(nbt(states(12, 6, 8, (x, y, z) -> Blocks.STONE_BRICKS.defaultBlockState())), "big");
		Site min = new Site(5, 5, 8);
		assertNull(LitematicReader.checkSize(in, min, new Site(15, 15, 30)));
		assertNull(LitematicReader.checkSize(in, min, new Site(8, 12, 30)), "回せば入る");
		assertEquals("too_big", LitematicReader.checkSize(in, min, new Site(11, 11, 30)));
		assertEquals("too_big", LitematicReader.checkSize(in, min, new Site(15, 15, 5)));
		LitematicReader.Imported tiny = LitematicReader.read(nbt(states(1, 1, 1, (x, y, z) -> Blocks.STONE_BRICKS.defaultBlockState())), "tiny");
		assertEquals("too_small", LitematicReader.checkSize(tiny, min, new Site(15, 15, 30)));
	}

	@Test
	void blockShapes() {
		assertEquals(ShapeClass.STAIR, BlockShapes.of(Blocks.OAK_STAIRS.defaultBlockState()));
		assertEquals(ShapeClass.SLAB, BlockShapes.of(Blocks.OAK_SLAB.defaultBlockState()));
		assertEquals(ShapeClass.WINDOW, BlockShapes.of(Blocks.GLASS_PANE.defaultBlockState()));
		assertEquals(ShapeClass.WINDOW, BlockShapes.of(Blocks.STAINED_GLASS.pick(net.minecraft.world.item.DyeColor.WHITE).defaultBlockState()));
		assertEquals(ShapeClass.DOOR, BlockShapes.of(Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER)));
		for (var b : List.of(Blocks.OAK_FENCE, Blocks.TORCH, Blocks.WALL_TORCH, Blocks.LANTERN, Blocks.BANNER.pick(net.minecraft.world.item.DyeColor.WHITE), Blocks.OAK_TRAPDOOR, Blocks.LADDER)) {
			assertEquals(ShapeClass.DECOR, BlockShapes.of(b.defaultBlockState()), b.toString());
		}
		for (var b : List.of(Blocks.AIR, Blocks.SHORT_GRASS, Blocks.POPPY, Blocks.WATER)) assertEquals(ShapeClass.EMPTY, BlockShapes.of(b.defaultBlockState()), b.toString());
		for (var b : List.of(Blocks.OAK_PLANKS, Blocks.OAK_LOG, Blocks.STONE_BRICKS, Blocks.OAK_LEAVES)) assertEquals(ShapeClass.FULL, BlockShapes.of(b.defaultBlockState()), b.toString());
		assertTrue(BlockShapes.ground(Blocks.GRASS_BLOCK.defaultBlockState()));
		assertFalse(BlockShapes.ground(Blocks.OAK_PLANKS.defaultBlockState()));
	}

	static String reason(CompoundTag root) {
		try {
			LitematicReader.read(root, "x");
			return null;
		} catch (LitematicReader.ImportException e) {
			return e.reason();
		}
	}

	/** 領域（一覧の 0 番は空気。{@code indices} はマスごとの一覧の番号）。 */
	static CompoundTag region(int px, int py, int pz, int sx, int sy, int sz, List<BlockState> blocks, int[] indices) {
		CompoundTag r = new CompoundTag();
		r.put("Position", xyz(px, py, pz));
		r.put("Size", xyz(sx, sy, sz));
		ListTag palette = new ListTag();
		palette.add(NbtUtils.writeBlockState(AIR));
		for (BlockState b : blocks) palette.add(NbtUtils.writeBlockState(b));
		r.put("BlockStatePalette", palette);
		int size = palette.size() + (blocks.size() == 1 && Arrays.stream(indices).anyMatch(i -> i >= 2) ? 1 : 0);
		r.put("BlockStates", new LongArrayTag(PackedIndexArray.pack(indices, PackedIndexArray.bitsFor(size))));
		return r;
	}

	static CompoundTag xyz(int x, int y, int z) {
		CompoundTag t = new CompoundTag();
		t.putInt("x", x);
		t.putInt("y", y);
		t.putInt("z", z);
		return t;
	}
}
