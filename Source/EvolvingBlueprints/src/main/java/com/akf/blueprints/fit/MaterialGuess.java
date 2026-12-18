package com.akf.blueprints.fit;

import com.akf.blueprints.core.fit.FitScore;
import com.akf.blueprints.core.fit.ShapeGrid;
import com.akf.blueprints.core.layout.BuildingRole;
import com.akf.blueprints.core.layout.MaterialGenes;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.grid.Pos;
import com.akf.blueprints.core.shared.grid.Role;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import com.akf.blueprints.core.shared.grid.Rotation;
import com.akf.blueprints.data.ColorDef;
import com.akf.blueprints.data.MaterialDef;
import com.akf.blueprints.data.PaletteDef;
import com.akf.blueprints.export.LitematicReader;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * 取り込んだ建物の材料を当てる（R110、design.md 2.29「材料」）。見つけた遺伝子で組み立てた役割の格子と、取り込んだブロックを重ね、
 * 材料の遺伝子ごと（壁・柱・屋根・床・土台・ガラス）にいちばん多いブロックを数える。そのブロックを持つ材料がいちばん多く合う材料の組を選び
 * （同じ数なら、合った材料が並びの前のほうにある組）、
 * 材料の遺伝子をその材料の番号にする。壁と差し色が羊毛・テラコッタ・コンクリートなら、色の遺伝子（R63）にも当てる。
 */
public final class MaterialGuess {
	/** 数える役割 → 材料の遺伝子。 */
	static final Map<BuildingRole, String> GENES = Map.ofEntries(Map.entry(BuildingRole.WALL, "wall"), Map.entry(BuildingRole.FRAME, "frame"),
			Map.entry(BuildingRole.ROOF, "roof_mat"), Map.entry(BuildingRole.ROOF_EDGE, "roof_mat"), Map.entry(BuildingRole.ROOF_TOP, "roof_mat"),
			Map.entry(BuildingRole.FLOOR, "floor"), Map.entry(BuildingRole.FOUNDATION, "base_mat"), Map.entry(BuildingRole.WINDOW, "glass"),
			Map.entry(BuildingRole.ACCENT, "accent"));
	private static final List<String> DYED = List.of("_wool", "_terracotta", "_concrete");

	/**
	 * 当てた材料。
	 *
	 * @param palette 材料の組
	 * @param genes   材料の遺伝子と色の遺伝子（当たった物だけ）
	 * @param blocks  材料の遺伝子 → いちばん多いブロック
	 */
	public record Guess(Identifier palette, Map<String, Integer> genes, Map<String, Block> blocks) {
		/** {@code genome} の材料の遺伝子を、当てた物にする。 */
		public Genome apply(Genome genome) {
			Genome out = genome;
			for (Map.Entry<String, Integer> e : genes.entrySet()) out = out.with(e.getKey(), e.getValue());
			return out;
		}
	}

	private MaterialGuess() {
	}

	/**
	 * 材料の遺伝子ごとに、いちばん多いブロック。
	 *
	 * @param built    見つけた遺伝子で組み立てた役割の格子
	 * @param imported 取り込んだ建物
	 * @param rotation 取り込んだ建物をこれだけ回すと、組み立てた格子に重なる
	 */
	public static Map<String, Block> commonBlocks(RoleGrid built, LitematicReader.Imported imported, Rotation rotation) {
		ShapeGrid shape = ShapeGrid.of(built);
		ShapeGrid target = imported.shape().rotated(rotation);
		int[] bb = shape.bounds(), tb = target.bounds();
		if (bb == null || tb == null) return Map.of();
		int[] offset = FitScore.bestOffset(FitScore.prepare(target), FitScore.prepare(shape));
		int tw = target.width(), td = target.depth();
		Rotation back = rotation.inverse();
		Map<String, Map<Block, Integer>> counts = new HashMap<>();
		for (int y = bb[1]; y <= bb[4]; y++) {
			for (int z = bb[2]; z <= bb[5]; z++) {
				for (int x = bb[0]; x <= bb[3]; x++) {
					Role role = built.role(x, y, z);
					String gene = role instanceof BuildingRole r ? GENES.get(r) : null;
					if (gene == null) continue;
					// 組み立てた格子 → 取り込んだ建物（回した後）→ 回す前
					int rx = x - bb[0] + offset[0] + tb[0], ry = y - bb[1] + tb[1], rz = z - bb[2] + offset[1] + tb[2];
					if (rx < 0 || rz < 0 || rx >= tw || rz >= td || ry >= target.height()) continue;
					Pos p = back.apply(new Pos(rx, ry, rz), tw, td);
					BlockState state = imported.get(p.x(), p.y(), p.z());
					if (state == null || state.isAir()) continue;
					counts.computeIfAbsent(gene, k -> new HashMap<>()).merge(state.getBlock(), 1, Integer::sum);
				}
			}
		}
		Map<String, Block> out = new LinkedHashMap<>();
		counts.forEach((gene, c) -> c.entrySet().stream()
				.max(Map.Entry.<Block, Integer>comparingByValue().thenComparing(e -> BuiltInRegistries.BLOCK.getKey(e.getKey()).toString(), (a, b) -> b.compareTo(a)))
				.ifPresent(e -> out.put(gene, e.getKey())));
		return out;
	}

	/**
	 * 材料の組と材料の遺伝子を決める。
	 *
	 * @param blocks   材料の遺伝子 → いちばん多いブロック（{@link #commonBlocks}）
	 * @param palettes 全部の材料の組
	 * @param current  机の今の組（合う数が同じなら、これにする）
	 * @param colors   色の一覧（番号の順。R63）
	 */
	public static Guess guess(Map<String, Block> blocks, Collection<PaletteDef> palettes, Identifier current, List<ColorDef> colors) {
		Optional<Integer> mainColor = color(blocks.get("wall"), colors), accentColor = color(blocks.get("accent"), colors);
		Map<String, Integer> colorGenes = new LinkedHashMap<>();
		mainColor.ifPresent(c -> colorGenes.put(MaterialGenes.MAIN_COLOR, c));
		accentColor.ifPresent(c -> colorGenes.put(MaterialGenes.ACCENT_COLOR, c));
		Genome colorGenome = Genome.of(colorGenes);
		// 合う数が多い組。同じなら、合ったブロックが並びの前のほう（その組らしい材料）にある組。それも同じなら今の組、次に ID の順（読み込みの順によらない）
		PaletteDef best = null;
		int bestHits = -1, bestRank = Integer.MAX_VALUE;
		for (PaletteDef p : palettes) {
			int hits = 0, rank = 0;
			PaletteDef colored = colorGenes.isEmpty() ? p : p.colored(colorGenome);
			for (Map.Entry<String, Block> e : blocks.entrySet()) {
				int i = index(p, e.getKey(), e.getValue());
				if (i < 0) i = index(colored, e.getKey(), e.getValue());
				if (i < 0) continue;
				hits++;
				rank += i;
			}
			boolean better = hits > bestHits || hits == bestHits && (rank < bestRank
					|| rank == bestRank && (p.id().equals(current) || !best.id().equals(current) && p.id().toString().compareTo(best.id().toString()) < 0));
			if (better) {
				best = p;
				bestHits = hits;
				bestRank = rank;
			}
		}
		Map<String, Integer> genes = new LinkedHashMap<>();
		if (best == null) return new Guess(current, genes, blocks);
		for (Map.Entry<String, Block> e : blocks.entrySet()) {
			int i = index(best, e.getKey(), e.getValue());
			if (i >= 0) genes.put(e.getKey(), i);
		}
		// 色を当てた時は、壁・差し色の候補が色でしぼられるので、しぼった並びの番号にする
		Optional<Integer> main = mainColor, accent = accentColor;
		main.ifPresent(c -> genes.put(MaterialGenes.MAIN_COLOR, c));
		accent.ifPresent(c -> genes.put(MaterialGenes.ACCENT_COLOR, c));
		// しぼった候補にそのブロックが無ければ、色は当てない
		if (main.isPresent() || accent.isPresent()) {
			PaletteDef colored = best.colored(Genome.of(genes));
			for (String gene : List.of("wall", "accent")) {
				Block b = blocks.get(gene);
				if (b == null || !genes.containsKey(gene.equals("wall") ? MaterialGenes.MAIN_COLOR : MaterialGenes.ACCENT_COLOR)) continue;
				int i = index(colored, gene, b);
				if (i >= 0) genes.put(gene, i);
				else genes.remove(gene.equals("wall") ? MaterialGenes.MAIN_COLOR : MaterialGenes.ACCENT_COLOR);
			}
		}
		return new Guess(best.id(), genes, blocks);
	}

	/** 組の候補の中で、{@code block} を持つ材料の番号。無ければ -1。 */
	static int index(PaletteDef palette, String gene, Block block) {
		for (int i = 0; i < palette.count(gene); i++) {
			MaterialDef m = palette.material(gene, i);
			if (m.blocks().containsValue(block)) return i;
		}
		return -1;
	}

	/** 羊毛・テラコッタ・コンクリートの色の番号（1〜）。 */
	static Optional<Integer> color(@Nullable Block block, List<ColorDef> colors) {
		if (block == null) return Optional.empty();
		String path = BuiltInRegistries.BLOCK.getKey(block).getPath();
		for (String suffix : DYED) {
			if (!path.endsWith(suffix) || path.endsWith("glazed" + suffix)) continue;
			DyeColor dye = DyeColor.byName(path.substring(0, path.length() - suffix.length()), null);
			if (dye == null) continue;
			for (ColorDef c : colors) if (c.dye() == dye) return Optional.of(c.index());
		}
		return Optional.empty();
	}
}
