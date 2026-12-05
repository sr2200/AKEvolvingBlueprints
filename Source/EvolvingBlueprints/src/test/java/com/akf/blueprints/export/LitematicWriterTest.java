package com.akf.blueprints.export;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.export.PackedIndexArray;
import com.akf.blueprints.data.Definitions;
import com.akf.blueprints.data.KindDef;
import com.akf.blueprints.data.PaletteDef;
import com.akf.blueprints.data.TestDefinitions;
import com.akf.blueprints.world.BlueprintStates;
import com.akf.blueprints.world.BuiltBlueprint;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.SplittableRandom;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** T18：{@code .litematic} の NBT の形。読み戻すと、組み立ての結果と同じブロックの状態が並ぶ。ファイル名と、上書きしないこと。 */
class LitematicWriterTest {
	private static BlueprintStates states(String kindPath, String palettePath, long seed) {
		Definitions defs = TestDefinitions.bundled().definitions();
		KindDef kind = defs.kinds().stream().filter(k -> k.id().getPath().equals(kindPath)).findFirst().orElseThrow();
		PaletteDef palette = defs.palettes().stream().filter(p -> p.id().getPath().equals(palettePath)).findFirst().orElseThrow();
		BuiltBlueprint b = BuiltBlueprint.build(kind, palette, palette.specFor(kind.spec()).random(new SplittableRandom(seed)),
				kind.defaultSite().width(), kind.defaultSite().depth(), kind.defaultSite().height(), false);
		return BlueprintStates.of(b);
	}

	@Test
	void nbtShapeAndBlocksReadBack() {
		for (String kind : new String[] {"cottage", "tower"}) {
			BlueprintStates st = states(kind, "plains", 33);
			CompoundTag root = LitematicWriter.toNbt(new LitematicWriter.Schematic("My " + kind, "Steve", "desc", st, 1234L));
			assertEquals(7, root.getIntOr("Version", -1));
			assertEquals(1, root.getIntOr("SubVersion", -1));
			assertTrue(root.getIntOr("MinecraftDataVersion", 0) > 0);
			CompoundTag meta = root.getCompoundOrEmpty("Metadata");
			assertEquals("My " + kind, meta.getStringOr("Name", ""));
			assertEquals("Steve", meta.getStringOr("Author", ""));
			assertEquals(st.width() * st.height() * st.depth(), meta.getIntOr("TotalVolume", 0));
			assertEquals(1234L, meta.getLongOr("TimeCreated", 0));

			CompoundTag region = root.getCompoundOrEmpty("Regions").getCompoundOrEmpty("My " + kind);
			assertEquals(st.width(), region.getCompoundOrEmpty("Size").getIntOr("x", 0));
			assertEquals(st.height(), region.getCompoundOrEmpty("Size").getIntOr("y", 0));
			assertEquals(st.depth(), region.getCompoundOrEmpty("Size").getIntOr("z", 0));
			for (String key : new String[] {"TileEntities", "Entities", "PendingBlockTicks", "PendingFluidTicks"}) assertTrue(region.contains(key), key);
			ListTag paletteTag = region.getListOrEmpty("BlockStatePalette");
			BlockState[] palette = new BlockState[paletteTag.size()];
			for (int i = 0; i < palette.length; i++) palette[i] = NbtUtils.readBlockState(BuiltInRegistries.BLOCK, paletteTag.getCompoundOrEmpty(i));
			assertTrue(palette[0].isAir(), "palette 0 is air");
			int bits = PackedIndexArray.bitsFor(palette.length);
			long[] packed = region.getLongArray("BlockStates").orElseThrow();
			assertEquals(PackedIndexArray.longCount(st.states().length, bits), packed.length);
			int blocks = 0;
			for (int y = 0; y < st.height(); y++) {
				for (int z = 0; z < st.depth(); z++) {
					for (int x = 0; x < st.width(); x++) {
						BlockState expected = st.get(x, y, z);
						BlockState actual = palette[PackedIndexArray.get(packed, bits, (y * st.depth() + z) * st.width() + x)];
						assertEquals(expected.isAir() ? palette[0] : expected, actual, kind + " at " + x + "," + y + "," + z);
						if (!expected.isAir()) blocks++;
					}
				}
			}
			assertTrue(blocks > 0);
			assertEquals(blocks, meta.getIntOr("TotalBlocks", -1));
		}
	}

	@Test
	void fileNames() {
		assertEquals("My house", LitematicWriter.fileName(" My house "));
		assertEquals("a_b_c_d", LitematicWriter.fileName("a/b" + '\\' + "c:d"));
		assertEquals("blueprint", LitematicWriter.fileName("   "));
		assertEquals("_CON", LitematicWriter.fileName("CON"));
		assertEquals("_hidden", LitematicWriter.fileName(".hidden"));
		assertEquals(64, LitematicWriter.fileName("x".repeat(100)).length());
		assertEquals("小さな家", LitematicWriter.fileName("小さな家"));
	}

	@Test
	void writesWithoutOverwriting(@TempDir Path dir) throws IOException {
		LitematicWriter.Schematic s = new LitematicWriter.Schematic("House", "", "", states("cottage", "desert", 5), 0L);
		Path first = LitematicWriter.write(dir.resolve("sub"), s);
		Path second = LitematicWriter.write(dir.resolve("sub"), s);
		assertEquals("House.litematic", first.getFileName().toString());
		assertEquals("House_2.litematic", second.getFileName().toString());
		assertTrue(Files.size(first) > 0);
		CompoundTag read = NbtIo.readCompressed(first, NbtAccounter.unlimitedHeap());
		assertEquals(LitematicWriter.toNbt(s), read);
	}
}
