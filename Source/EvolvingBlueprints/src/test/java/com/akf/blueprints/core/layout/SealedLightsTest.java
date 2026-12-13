package com.akf.blueprints.core.layout;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.Map;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** 閉じた空間の明かり（SealedLights）：屋根裏などの入れない所に、敵が湧ける暗い所が残らない。入れる所には明かりを足さない。 */
class SealedLightsTest {
	@Test
	void noDarkSpawnSpotsLeftInSealedSpaces() {
		SplittableRandom r = new SplittableRandom(12);
		for (LayoutBuilder b : Layouts.all()) {
			for (int i = 0; i < 150; i++) {
				Genome g = LayoutChecksTest.randomGenome(b.defaultSpec(), r);
				Layout before = b.build(g, LayoutChecksTest.randomSite(b, r));
				Layout after = SealedLights.apply(before);
				assertEquals(0, SealedLights.darkSpots(after.grid(), after.start()), b.id() + " " + g);
				boolean[] reached = SealedLights.reach(before.grid(), before.start());
				RoleGrid a = after.grid(), o = before.grid();
				for (int x = 0; x < a.width(); x++) {
					for (int y = 0; y < a.height(); y++) {
						for (int z = 0; z < a.depth(); z++) {
							if (a.get(x, y, z).equals(o.get(x, y, z))) continue;
							assertEquals(BuildingRole.DECOR_LAMP, a.role(x, y, z), "変えるのは明かりを置くことだけ");
							assertFalse(reached[(x * a.height() + y) * a.depth() + z], "入れる所には置かない");
						}
					}
				}
				assertTrue(BuildingChecks.of(after).passes(after.grid()), b.id() + " " + g);
			}
		}
	}

	@Test
	void pitchedRoofAtticGetsALamp() {
		Layout l = Layouts.COTTAGE.build(Genome.of(Map.of("width", 9, "depth", 9, "roof_shape", 0, "roof_pitch", 2)), new Site(15, 15, 16));
		assertTrue(SealedLights.darkSpots(l.grid(), l.start()) > 0, "屋根裏は暗い");
		Layout lit = SealedLights.apply(l);
		assertEquals(0, SealedLights.darkSpots(lit.grid(), lit.start()));
	}
}
