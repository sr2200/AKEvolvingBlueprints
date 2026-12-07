package com.akf.blueprints.data;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.layout.BuildingRole;
import com.akf.blueprints.core.layout.Site;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.gene.KindSpec;
import com.akf.blueprints.world.BuiltBlueprint;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import java.util.SplittableRandom;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

/**
 * T69：種類のらしさ（R75、design.md 2.20）。種類ごとに最初の世代（全部野生の案）を何回か作り、輪郭の違いを数える。
 * まず小屋と現代の家（Q61）。ほかの種類は、らしさを足した時にここへ足す。
 */
class KindLooksTest {
	static final int RUNS = 120;
	static final Set<BuildingRole> WALLS = EnumSet.of(BuildingRole.WALL, BuildingRole.WALL_MIX, BuildingRole.FRAME, BuildingRole.WALL_AGED,
			BuildingRole.WALL_MIX_AGED);
	static final Set<BuildingRole> ROOFS = EnumSet.of(BuildingRole.ROOF, BuildingRole.ROOF_EDGE, BuildingRole.ROOF_TOP, BuildingRole.HAY);

	/** 種類の輪郭の平均：ガラスの割合（壁とガラスのうちガラス）と、屋根の段の数（屋根のある高さの数）。 */
	record Looks(double glass, double roofLevels) {
	}

	static Looks looks(Definitions defs, String kindPath, SplittableRandom random) {
		KindDef kind = defs.kind(Identifier.fromNamespaceAndPath("ak_blueprints", kindPath)).orElseThrow();
		PaletteDef palette = kind.defaultPalette().flatMap(defs::palette)
				.orElseGet(() -> defs.palette(Identifier.fromNamespaceAndPath("ak_blueprints", "plains")).orElseThrow());
		Site site = new Site(kind.defaultSite().width(), kind.defaultSite().depth(), kind.defaultSite().height());
		KindSpec spec = kind.fitToSite(palette.specFor(kind.spec()), site);
		double glass = 0, levels = 0;
		for (int i = 0; i < RUNS; i++) {
			Genome g = spec.random(random);
			BuiltBlueprint b = BuiltBlueprint.build(kind, palette, g, site.width(), site.depth(), site.height(), false);
			int[] count = new int[2];
			Set<Integer> ys = new HashSet<>();
			b.layout().grid().forEach((x, y, z, cell) -> {
				BuildingRole r = (BuildingRole) cell.role();
				if (r == BuildingRole.WINDOW) count[0]++;
				else if (WALLS.contains(r)) count[1]++;
				if (ROOFS.contains(r)) ys.add(y);
			});
			glass += count[0] + count[1] == 0 ? 0 : (double) count[0] / (count[0] + count[1]);
			levels += ys.size();
		}
		return new Looks(glass / RUNS, levels / RUNS);
	}

	@Test
	void modernHouseLooksDifferentFromCottage() {
		Definitions defs = TestDefinitions.bundled().definitions();
		SplittableRandom random = new SplittableRandom(69);
		Looks cottage = looks(defs, "cottage", random);
		Looks modern = looks(defs, "modern_house", random);
		// 現代の家は、ガラスがはっきり多く、屋根の段が少ない（平らな屋根が多い）。
		// 2026-12-07 に測った：らしさの前 小屋 0.11・2.6、現代の家 0.20・3.0（屋根の段は現代の家の方が多かった）→ 後 現代の家 0.25・1.8
		assertTrue(modern.glass() > cottage.glass() + 0.12, "glass " + modern + " vs " + cottage);
		assertTrue(modern.roofLevels() < cottage.roofLevels() - 0.6, "roof levels " + modern + " vs " + cottage);
	}
}
