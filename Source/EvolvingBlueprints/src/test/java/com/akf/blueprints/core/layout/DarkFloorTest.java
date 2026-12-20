package com.akf.blueprints.core.layout;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.shared.gene.Genome;
import java.util.Map;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** T117：敵がわかないかの確かめ（R119、I37）。中の明かりのある小屋は、中に明るさ 0 の床が残らない。明かりの無い小屋は数えられる。 */
class DarkFloorTest {
	@Test
	void litCottagesHaveNoDarkFloorInside() {
		SplittableRandom r = new SplittableRandom(125);
		int checked = 0;
		for (int i = 0; i < 400; i++) {
			Genome g = LayoutChecksTest.randomGenome(Layouts.COTTAGE.defaultSpec(), r).with("attach_kind", 0).with("inner_light", 1 + r.nextInt(3));
			Layout l = SealedLights.apply(Layouts.COTTAGE.build(g, LayoutChecksTest.randomSite(r)));
			int dark = SealedLights.darkInside(l);
			assertEquals(0, dark, () -> "#" + where(l) + " " + g);
			assertTrue(BuildingChecks.of(l).passes(l.grid()), "#" + g);
			checked++;
		}
		assertTrue(checked > 0);
	}

	static String where(Layout l) {
		int[] light = SealedLights.lightMap(l.grid());
		StringBuilder sb = new StringBuilder();
		for (var p : l.inside()) {
			if (light[SealedLights.index(l.grid(), p.x(), p.y(), p.z())] == 0 && SealedLights.darkFloor(l.grid(), p.x(), p.y(), p.z()))
				sb.append(p).append(" below=").append(l.grid().role(p.x(), p.y() - 1, p.z())).append("; ");
		}
		return sb.toString();
	}

	@Test
	void unlitCottageCountsDarkFloor() {
		Genome g = InteriorTest.cottage(Map.of("inner_light", 0));
		Layout l = SealedLights.apply(Layouts.COTTAGE.build(g, new Site(19, 17, 24)));
		assertTrue(SealedLights.darkInside(l) > 0, "明かりの無い家の中は暗い");
		Layout lit = SealedLights.apply(Layouts.COTTAGE.build(g.with("inner_light", 2), new Site(19, 17, 24)));
		assertEquals(0, SealedLights.darkInside(lit));
	}
}
