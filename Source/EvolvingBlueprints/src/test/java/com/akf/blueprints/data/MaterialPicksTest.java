package com.akf.blueprints.data;

import static org.junit.jupiter.api.Assertions.*;

import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

class MaterialPicksTest {
	private static Identifier id(int i) {
		return Identifier.fromNamespaceAndPath("test", "m" + i);
	}

	@Test
	void avoidLimitIsAboveBundledMaterialCount() {
		long pickable = TestDefinitions.bundled().definitions().materials().values().stream().filter(MaterialPicks::pickable).count();
		assertTrue(MaterialPicks.AVOID_LIMIT > pickable, "every bundled material can be avoided in one part: " + pickable);
	}

	@Test
	void avoidStopsAtLimitAndUsedCanStillBeRemoved() {
		MaterialPicks p = MaterialPicks.EMPTY.with("wall", id(-1), true);
		for (int i = 0; i < MaterialPicks.AVOID_LIMIT; i++) p = p.withAvoid("wall", id(i), true);
		assertEquals(MaterialPicks.AVOID_LIMIT, p.avoided("wall").size());
		assertSame(p, p.withAvoid("wall", id(-1), true), "full: avoiding one more changes nothing");
		MaterialPicks removed = p.with("wall", id(-1), false);
		assertTrue(removed.get("wall").isEmpty(), "a used material can still be cleared when avoid is full");
		assertEquals(MaterialPicks.AVOID_LIMIT, removed.avoided("wall").size());
	}
}
