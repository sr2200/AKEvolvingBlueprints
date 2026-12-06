package com.akf.blueprints.core.layout;

import com.akf.blueprints.core.shared.gene.Genome;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** 組み立ての途中の、数で表した建物（小屋・塔の共通）。直す決まりはこれを変える。 */
public abstract class BuildingPlan {
	/** 材料の遺伝子の名前（材料の組の役割）。 */
	/** 材料の遺伝子（材料の組の役割の名前）。後ろの3つは 2026-12-05 に足した（R41・R42。design.md 2.14）。 */
	public static final List<String> MATERIAL_GENES = List.of("wall", "frame", "roof_mat", "floor", "glass", "accent", "base_mat", "trim_mat", "wall_mix_mat",
			"road_mat");
	/** 建物の材料の遺伝子（道 {@code road_mat} を除く。段階12 より前の種類が遺伝子に持つ一覧）。 */
	public static final List<String> BUILDING_MATERIAL_GENES = MATERIAL_GENES.subList(0, MATERIAL_GENES.indexOf("road_mat"));
	/** 材料の組に無くてもよい材料の遺伝子 → 代わりに使う候補の役割（前の版のデータパックも読めるように。道は段階12）。 */
	public static final Map<String, String> MATERIAL_FALLBACK = Map.of("base_mat", "accent", "trim_mat", "frame", "wall_mix_mat", "wall", "road_mat", "base_mat");

	public final Site site;
	public final MaterialLookup lookup;
	/** 材料の遺伝子（名前 → 番号）。 */
	public final Map<String, Integer> materials = new TreeMap<>();
	/** 土台の高さ。 */
	public int foundation;
	/** 壁の混ぜ方（{@link WallMix}。範囲の外は 0 と同じ）。 */
	public final int wallMix;
	/** 古び具合（{@link Weathering}。範囲の外は近い端）。 */
	public final int weathering;

	protected BuildingPlan(Genome genome, Site site, MaterialLookup lookup) {
		this.site = site;
		this.lookup = lookup.forGenome(genome); // 色でしぼった候補で引く（R63）
		for (String m : MATERIAL_GENES) materials.put(m, Math.max(0, genome.get(m, 0)));
		this.wallMix = genome.get(WallMix.GENE, WallMix.NONE);
		this.weathering = genome.get(Weathering.GENE, 0);
	}

	protected static int gene(Genome g, String name, int fallback, int min, int max) {
		return Math.max(min, Math.min(max, g.get(name, fallback)));
	}
}
