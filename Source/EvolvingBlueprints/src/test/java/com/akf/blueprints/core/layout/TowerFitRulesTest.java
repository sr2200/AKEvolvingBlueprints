package com.akf.blueprints.core.layout;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.layout.fix.Taper;
import com.akf.blueprints.core.layout.fix.TowerFitHeight;
import com.akf.blueprints.core.layout.fix.TowerFitSite;
import com.akf.blueprints.core.shared.gene.Genome;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** T6：塔の直す決まり（R11）。 */
class TowerFitRulesTest {
	static TowerPlan plan(Map<String, Integer> genes, Site site) {
		return TowerPlan.fromGenome(Genome.of(genes), site, MaterialLookup.NONE);
	}

	@Test
	void towerNeverGetsWiderUpward() {
		TowerPlan p = plan(Map.of("girth", 5, "height", 30, "taper", 2), new Site(15, 15, 40));
		assertTrue(new Taper().apply(p));
		assertEquals(1, p.taper, "てっぺんの太さは 3 より細くしない");
		assertTrue(p.topGirth() >= TowerPlan.MIN_GIRTH);
	}

	@Test
	void tooTallFlattensTheRoofThenLowersTheTower() {
		TowerPlan p = plan(Map.of("girth", 9, "height", 30, "roof_pitch", 1), new Site(15, 15, 20));
		assertTrue(new TowerFitHeight().apply(p));
		assertTrue(p.totalHeight() <= 20);
		assertTrue(p.pitch > 1);
	}

	@Test
	void tooWideDropsTheBalconyFirst() {
		TowerPlan p = plan(Map.of("girth", 9, "balcony", 2), new Site(10, 15, 30));
		assertTrue(new TowerFitSite().apply(p));
		assertEquals(0, p.balcony);
		assertTrue(p.boxSide() <= 10);
	}
}
