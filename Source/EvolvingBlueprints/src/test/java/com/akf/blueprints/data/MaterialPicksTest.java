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
	void withStateSetsRangeAndStopsAtUseLimit() {
		java.util.List<Identifier> ids = new java.util.ArrayList<>();
		for (int i = 0; i < 20; i++) ids.add(id(i));
		MaterialPicks avoided = MaterialPicks.EMPTY.withState("roof", ids, MaterialPicks.AVOID);
		assertEquals(20, avoided.avoided("roof").size());
		assertTrue(avoided.get("wall").isEmpty() && avoided.avoided("wall").isEmpty(), "other parts are untouched");
		MaterialPicks used = avoided.withState("roof", ids, MaterialPicks.USE);
		assertEquals(MaterialPicks.LIMIT, used.get("roof").size(), "use stops at the limit");
		assertEquals(ids.subList(0, MaterialPicks.LIMIT), used.get("roof"), "taken in order");
		assertEquals(ids.subList(MaterialPicks.LIMIT, 20), used.avoided("roof"), "the rest keep their state");
		assertEquals(MaterialPicks.USE, used.stateOf("roof", id(0)));
		assertEquals(MaterialPicks.AVOID, used.stateOf("roof", id(19)));
		MaterialPicks none = used.withState("roof", ids, MaterialPicks.NONE);
		assertTrue(none.get("roof").isEmpty() && none.avoided("roof").isEmpty());
		assertEquals(MaterialPicks.NONE, none.stateOf("roof", id(0)));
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
