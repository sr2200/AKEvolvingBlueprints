package com.akf.blueprints.fit;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.AkBlueprints;
import com.akf.blueprints.core.layout.MaterialGenes;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.grid.Rotation;
import com.akf.blueprints.data.Definitions;
import com.akf.blueprints.data.KindDef;
import com.akf.blueprints.data.PaletteDef;
import com.akf.blueprints.data.TestDefinitions;
import com.akf.blueprints.export.LitematicReader;
import com.akf.blueprints.export.LitematicWriter;
import com.akf.blueprints.world.BlueprintStates;
import com.akf.blueprints.world.BuiltBlueprint;
import java.util.Map;
import java.util.SplittableRandom;
import net.minecraft.world.level.block.Block;
import org.junit.jupiter.api.Test;

/** T108：取り込んだ建物の材料を当てる（R110、design.md 2.29「材料」）。 */
class MaterialGuessTest {
	static LitematicReader.Imported roundTrip(BuiltBlueprint built) throws Exception {
		return LitematicReader.read(LitematicWriter.toNbt(new LitematicWriter.Schematic("t", "", "", BlueprintStates.of(built), 0)), "t");
	}

	@Test
	void materialsOfABuiltHouseAreFoundAgain() throws Exception {
		Definitions defs = TestDefinitions.bundled().definitions();
		KindDef cottage = defs.kind(AkBlueprints.id("cottage")).orElseThrow();
		// 2026-12-20（段階27）：遺伝子が増えて乱数の家が変わり、3 では石の土台をいちばん下の段の地面として外す家（Q79）に当たったので 4 にした
		SplittableRandom r = new SplittableRandom(4);
		int checked = 0;
		for (PaletteDef palette : defs.palettes()) {
			Genome g = palette.specFor(cottage.spec()).random(r).with("attach_kind", 0).with(MaterialGenes.MAIN_COLOR, 0).with(MaterialGenes.ACCENT_COLOR, 0);
			BuiltBlueprint built = BuiltBlueprint.build(cottage, palette, g, 15, 15, 24, false);
			LitematicReader.Imported in = roundTrip(built);
			Map<String, Block> blocks = MaterialGuess.commonBlocks(built.layout().grid(), in, Rotation.NONE);
			assertTrue(blocks.containsKey("wall") && blocks.containsKey("roof_mat"), palette.id() + " " + blocks);
			// 自分の組が今の組なら、選んだ組（自分か、同じ材料をもっと前に持つ組）の材料の遺伝子で、同じブロックになる
			MaterialGuess.Guess same = MaterialGuess.guess(blocks, defs.palettes(), palette.id(), defs.colors());
			PaletteDef samePalette = defs.palette(same.palette()).orElseThrow();
			// 色を当てた時は、色でしぼった候補の番号
			PaletteDef colored = samePalette.colored(same.apply(g));
			for (Map.Entry<String, Block> e : blocks.entrySet()) {
				int i = same.genes().getOrDefault(e.getKey(), -1);
				assertTrue(i >= 0, samePalette.id() + " " + e.getKey() + " " + e.getValue() + " in " + samePalette.roles().get(e.getKey()).stream().map(m -> m.blocks().toString()).toList());
				assertTrue(colored.material(e.getKey(), i).blocks().containsValue(e.getValue()), samePalette.id() + " " + e.getKey());
			}
			// 違う組が今の組でも、選んだ組は全部の材料を持つ
			MaterialGuess.Guess other = MaterialGuess.guess(blocks, defs.palettes(), Definitions.FALLBACK_PALETTE, defs.colors());
			PaletteDef chosen = defs.palette(other.palette()).orElseThrow();
			PaletteDef chosenColored = chosen.colored(other.apply(g));
			for (Map.Entry<String, Block> e : blocks.entrySet()) {
				assertTrue(MaterialGuess.index(chosen, e.getKey(), e.getValue()) >= 0 || MaterialGuess.index(chosenColored, e.getKey(), e.getValue()) >= 0,
						chosen.id() + " " + e.getKey());
			}
			// 回した建物でも同じ
			assertEquals(blocks, MaterialGuess.commonBlocks(built.layout().grid(), rotated(in), Rotation.CLOCKWISE_90));
			checked++;
		}
		assertTrue(checked >= 5);
	}

	/**
	 * 合う数が同じ組が他にあっても、合った材料が並びの前のほうにある組を選ぶ（タイガの初めの材料は平原にもある）。
	 * 雪原の組は、この家の材料がどれも並びの最初でタイガと同じなので、ブロックからは見分けられない。
	 */
	@Test
	void typicalMaterialsChooseTheirPalette() throws Exception {
		Definitions defs = TestDefinitions.bundled().definitions();
		KindDef cottage = defs.kind(AkBlueprints.id("cottage")).orElseThrow();
		PaletteDef taiga = defs.palette(AkBlueprints.id("taiga")).orElseThrow();
		Genome g = taiga.specFor(cottage.spec()).defaults().with("width", 9).with("depth", 7).with("floors", 2).with("roof_shape", 1);
		BuiltBlueprint built = BuiltBlueprint.build(cottage, taiga, g, 13, 11, 16, false);
		Map<String, Block> blocks = MaterialGuess.commonBlocks(built.layout().grid(), roundTrip(built), Rotation.NONE);
		MaterialGuess.Guess guess = MaterialGuess.guess(blocks, defs.palettes(), Definitions.FALLBACK_PALETTE, defs.colors());
		assertTrue(java.util.Set.of(taiga.id(), AkBlueprints.id("snowy")).contains(guess.palette()), guess.palette() + " " + blocks);
		// 選んだ組でも、材料はどれも並びの最初
		for (String gene : blocks.keySet()) assertEquals(0, guess.genes().get(gene), gene);
	}

	@Test
	void dyedWallsSetTheMainColor() {
		Definitions defs = TestDefinitions.bundled().definitions();
		Block wool = net.minecraft.world.level.block.Blocks.DYED_TERRACOTTA.pick(net.minecraft.world.item.DyeColor.RED);
		var red = defs.colors().stream().filter(c -> c.dye() == net.minecraft.world.item.DyeColor.RED).findFirst();
		MaterialGuess.Guess g = MaterialGuess.guess(Map.of("wall", wool), defs.palettes(), Definitions.FALLBACK_PALETTE, defs.colors());
		if (red.isPresent()) assertEquals(red.get().index(), g.genes().get(MaterialGenes.MAIN_COLOR), g.toString() + " " + MaterialGuess.color(wool, defs.colors()));
		assertTrue(MaterialGuess.color(net.minecraft.world.level.block.Blocks.OAK_PLANKS, defs.colors()).isEmpty());
	}

	/** 取り込んだ建物を反時計回りに回した物（CLOCKWISE_90 で元に戻る）。 */
	static LitematicReader.Imported rotated(LitematicReader.Imported in) {
		Rotation r = Rotation.COUNTERCLOCKWISE_90;
		int w = r.width(in.width(), in.depth()), d = r.depth(in.width(), in.depth());
		var states = new net.minecraft.world.level.block.state.BlockState[in.states().length];
		for (int y = 0; y < in.height(); y++) {
			for (int z = 0; z < in.depth(); z++) {
				for (int x = 0; x < in.width(); x++) {
					var p = r.apply(new com.akf.blueprints.core.shared.grid.Pos(x, y, z), in.width(), in.depth());
					states[(y * d + p.z()) * w + p.x()] = in.get(x, y, z);
				}
			}
		}
		return new LitematicReader.Imported(in.name(), w, in.height(), d, states, false);
	}
}
