package com.akf.blueprints.core.layout;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/** T39：遺伝子の範囲の上を敷地に合わせる決まり（{@link SiteFit}）。 */
class SiteFitTest {
	@Test
	void maxFollowsTheSiteButNotBelowAtLeast() {
		SiteFit width = new SiteFit(SiteFit.Axis.WIDTH, 2, 1, 13);
		assertEquals(13, width.max(new Site(9, 20, 12)), "小さい敷地では at_least");
		assertEquals(13, width.max(new Site(15, 20, 12)));
		assertEquals(29, width.max(new Site(31, 5, 12)));
		assertEquals(18, new SiteFit(SiteFit.Axis.DEPTH, 2, 1, 13).max(new Site(5, 20, 12)));
	}

	@Test
	void perDividesAndSideUsesTheSmallerSide() {
		SiteFit floors = new SiteFit(SiteFit.Axis.HEIGHT, 4, 9, 3);
		assertEquals(3, floors.max(new Site(9, 9, 30)));
		assertEquals(4, floors.max(new Site(9, 9, 40)));
		SiteFit girth = new SiteFit(SiteFit.Axis.SIDE, 6, 1, 9);
		assertEquals(14, girth.max(new Site(31, 20, 30)));
		assertEquals(25, girth.max(new Site(31, 31, 30)));
	}

	@Test
	void perMustBePositive() {
		assertThrows(IllegalArgumentException.class, () -> new SiteFit(SiteFit.Axis.WIDTH, 0, 0, 1));
	}
}
