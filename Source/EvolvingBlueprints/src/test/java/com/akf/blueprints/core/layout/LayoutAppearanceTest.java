package com.akf.blueprints.core.layout;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.shared.gene.Genome;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** T37：見た目の違い（R39、design.md 2.14）。 */
class LayoutAppearanceTest {
	static final Site SITE = new Site(9, 9, 12);

	@Test
	void sameIsZeroAndMaterialsCount() {
		SplittableRandom r = new SplittableRandom(41);
		LayoutAppearance a = new LayoutAppearance(Layouts.COTTAGE, SITE, MaterialLookup.NONE);
		for (int i = 0; i < 100; i++) {
			// 腰壁が 0 でないと、1階だけの家では壁がぜんぶ差し色になり、壁の材料が見えない
			Genome g = Layouts.COTTAGE.defaultSpec().random(r).with("lower_wall", 0);
			assertEquals(0, a.difference(g, g));
			int wall = g.get("wall", 0);
			Genome other = g.with("wall", wall == 0 ? 1 : wall - 1);
			assertTrue(a.difference(g, other) > 0, "壁の材料だけ違っても数える");
			assertEquals(a.difference(g, other), a.difference(other, g));
		}
	}

	@Test
	void differentSizeIsHundred() {
		Genome g = Layouts.COTTAGE.defaultSpec().defaults();
		Layout small = Layouts.COTTAGE.build(g, SITE);
		Layout big = Layouts.COTTAGE.build(g, new Site(13, 13, 12));
		assertEquals(100, LayoutAppearance.difference(small, big));
	}
}
