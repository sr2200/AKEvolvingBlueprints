package com.akf.blueprints.core.layout;

import com.akf.blueprints.core.shared.gene.GeneSpec;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.gene.KindSpec;
import java.util.ArrayList;
import java.util.List;

/**
 * 灯台の組み立て（R50、design.md 2.16）。塔（{@link TowerPlan}・{@link TowerLayout}）に、灯室（いちばん上の階の上の段を窓にし、
 * 真ん中に灯）・回廊（灯室の床のまわり）・しまを足したもの。階はいつも2つ以上。
 */
public final class LighthouseLayout implements LayoutBuilder {
	public static final String ID = "lighthouse";
	public static final Site MIN_SITE = new Site(7, 7, 16);
	/** てっぺんの太さの下（灯を置き、まわりを歩けるように）。 */
	static final int MIN_TOP_GIRTH = 5;

	private static final KindSpec SPEC = new KindSpec(ID, MaterialGenes.withColors(SmallKit.concat(List.of(
			new GeneSpec("plan", "shape", 0, 2, 0, true),
			GeneSpec.of("girth", "shape", 5, 15, 7),
			GeneSpec.of("height", "shape", 16, 60, 24),
			GeneSpec.of("taper", "shape", 0, 2, 1),
			GeneSpec.of("foundation", "shape", 0, 2, 0),
			new GeneSpec("roof_shape", "roof", 0, 2, 1, true),
			GeneSpec.of("roof_pitch", "roof", 1, 3, 1),
			GeneSpec.of("roof_trim", "roof", 0, 1, 0),
			new GeneSpec("door_pos", "openings", 0, 3, 0, true),
			GeneSpec.of("slit_gap", "openings", 2, 5, 3)),
			SmallKit.materials(BuildingPlan.BUILDING_MATERIAL_GENES.toArray(String[]::new)),
			List.of(GeneSpec.of("lamp_room", "decoration", 2, 3, 2),
					GeneSpec.of("gallery", "decoration", 0, 1, 1),
					new GeneSpec("stripes", "decoration", 0, 2, 2, true),
					GeneSpec.of("lights", "decoration", 0, 1, 0),
					GeneSpec.of("banner", "decoration", 0, 1, 0),
					GeneSpec.of("wall_mix", "decoration", 0, 3, 0),
					GeneSpec.of("weathering", "decoration", 0, 2, 0)))));

	@Override
	public String id() {
		return ID;
	}

	@Override
	public KindSpec defaultSpec() {
		return SPEC;
	}

	@Override
	public Site minSite() {
		return MIN_SITE;
	}

	/** 遺伝子から、直した後の塔の形を作る。 */
	public TowerPlan plan(Genome genome, Site site, MaterialLookup materials, List<String> fixes) {
		// 屋根：0 とんがり・1 ドーム・2 平ら（塔の 0・3・1）。見張り台は使わない
		int roof = switch (Math.floorMod(genome.get("roof_shape", 1), 3)) {
			case 1 -> 3;
			case 2 -> 1;
			default -> 0;
		};
		TowerPlan p = TowerPlan.fromGenome(genome.with("roof_shape", roof).with("balcony", 0).with("planters", 0), site, materials);
		p.minFloors = 2;
		p.minTopGirth = MIN_TOP_GIRTH;
		p.lampRoom = Math.max(2, Math.min(3, genome.get("lamp_room", 2)));
		p.gallery = genome.get("gallery", 1) > 0;
		p.stripes = Math.floorMod(genome.get("stripes", 2), 3);
		fixes.addAll(TowerLayout.RULES.apply(p));
		return p;
	}

	@Override
	public Layout build(Genome genome, Site site, MaterialLookup materials) {
		List<String> fixes = new ArrayList<>();
		return TowerLayout.assemble(plan(genome, site, materials, fixes), fixes);
	}
}
