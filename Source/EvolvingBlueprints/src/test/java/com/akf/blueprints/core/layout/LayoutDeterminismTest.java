package com.akf.blueprints.core.layout;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.grid.Rotation;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** T5：同じ遺伝子を2回組み立てると同じ格子になる。4回まわすと元に戻る（R12）。 */
class LayoutDeterminismTest {
	@Test
	void sameGenesGiveTheSameGrid() {
		SplittableRandom r = new SplittableRandom(5);
		for (LayoutBuilder b : Layouts.all()) {
			for (int i = 0; i < 500; i++) {
				Genome g = LayoutChecksTest.randomGenome(b.defaultSpec(), r);
				Site site = LayoutChecksTest.randomSite(b, r);
				Layout first = b.build(g, site), second = b.build(g, site);
				assertEquals(first.grid(), second.grid(), b.id() + " " + g);
				assertEquals(first.start(), second.start());
				assertEquals(first.fixes(), second.fixes());
			}
		}
	}

	@Test
	void fourQuarterTurnsGiveTheSameLayout() {
		SplittableRandom r = new SplittableRandom(6);
		for (LayoutBuilder b : Layouts.all()) {
			for (int i = 0; i < 100; i++) {
				Layout l = b.build(LayoutChecksTest.randomGenome(b.defaultSpec(), r), LayoutChecksTest.randomSite(b, r));
				Layout turned = l;
				for (int t = 0; t < 4; t++) {
					turned = turned.rotate(Rotation.CLOCKWISE_90);
					assertTrue(BuildingChecks.of(turned).passes(turned.grid()), "回しても確かめが通る");
				}
				assertEquals(l.grid(), turned.grid());
				assertEquals(l.start(), turned.start());
				assertEquals(l.rooms(), turned.rooms());
			}
		}
	}
}
