package com.akf.blueprints.core.village;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.grid.Dir;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** T121〜T123：村づくりの道と並べ方（R122、design.md 2.34）。 */
class VillagePlannerTest {
	private static RoadNetwork straight(int length) {
		return new RoadNetwork(List.of(new RoadNetwork.Node(0, 64, 0), new RoadNetwork.Node(length, 64, 0)), List.of(new RoadNetwork.Edge(0, 1)));
	}

	private static RoadNetwork cross() {
		return new RoadNetwork(List.of(new RoadNetwork.Node(0, 64, 0), new RoadNetwork.Node(40, 64, 0), new RoadNetwork.Node(20, 64, -25),
				new RoadNetwork.Node(20, 66, 25), new RoadNetwork.Node(55, 64, 30)),
				List.of(new RoadNetwork.Edge(0, 1), new RoadNetwork.Edge(2, 3), new RoadNetwork.Edge(1, 4)));
	}

	/** T121：道の線は、はしからはしまでつながり（斜めでも角だけで触れない）、高さは間をならす。幅の分だけ横に広がる。 */
	@Test
	void roadLineIsConnected() {
		RoadNetwork.Node a = new RoadNetwork.Node(0, 60, 0), b = new RoadNetwork.Node(7, 64, 3);
		List<RoadNetwork.Point> line = RoadNetwork.line(a, b);
		assertEquals(new RoadNetwork.Point(0, 60, 0), line.getFirst());
		assertEquals(7, line.getLast().x());
		assertEquals(3, line.getLast().z());
		assertEquals(64, line.getLast().y());
		for (int i = 1; i < line.size(); i++) {
			RoadNetwork.Point p = line.get(i - 1), q = line.get(i);
			assertEquals(1, Math.abs(p.x() - q.x()) + Math.abs(p.z() - q.z()), "steps by one side: " + p + " → " + q);
		}
		Map<Long, Integer> cells = straight(10).cells(3);
		assertEquals(11 * 3 + 2 * 0, cells.keySet().stream().filter(k -> RoadNetwork.keyX(k) >= 0 && RoadNetwork.keyX(k) <= 10).count());
		assertTrue(cells.containsKey(RoadNetwork.key(5, -1)) && cells.containsKey(RoadNetwork.key(5, 1)) && !cells.containsKey(RoadNetwork.key(5, 2)));
	}

	/** T122：区画は道・ほかの区画と重ならず、正面は道の方を向き、建築の印は道の上に来ない。基準の点は区画の正面のふち。 */
	@Test
	void plotsAvoidRoadsAndEachOther() {
		SplittableRandom r = new SplittableRandom(130);
		List<int[]> footprints = Arrays.asList(new int[] {9, 9}, new int[] {7, 11}, null, new int[] {5, 5});
		for (RoadNetwork net : List.of(straight(60), cross())) {
			for (int width = RoadNetwork.MIN_WIDTH; width <= RoadNetwork.MAX_WIDTH; width++) {
				for (int i = 0; i < 60; i++) {
					Genome g = VillageGenes.SPEC.random(r);
					VillagePlanner.Arrangement a = VillagePlanner.arrange(net, width, g, footprints);
					List<VillagePlanner.Plot> plots = a.plots();
					assertTrue(plots.size() <= g.get("house_count", 4));
					for (int k = 0; k < plots.size(); k++) {
						VillagePlanner.Plot p = plots.get(k);
						assertNotNull(footprints.get(p.slot()), "empty slot used");
						for (long key : a.road().keySet()) assertFalse(p.contains(RoadNetwork.keyX(key), RoadNetwork.keyZ(key)), "plot on the road " + p);
						int[] m = VillagePlanner.markerXZ(p);
						assertFalse(a.road().containsKey(RoadNetwork.key(m[0], m[1])), "marker on the road " + p);
						assertFalse(p.contains(m[0], m[1]), "marker inside the plot");
						assertTrue(p.contains(p.anchorX(), p.anchorZ()), "anchor outside the plot");
						assertFalse(p.contains(p.anchorX() + p.front().dx(), p.anchorZ() + p.front().dz()), "anchor is not on the front edge");
						for (int j = 0; j < k; j++) {
							VillagePlanner.Plot o = plots.get(j);
							boolean overlap = p.x0() < o.x0() + o.width() && o.x0() < p.x0() + p.width() && p.z0() < o.z0() + o.depth() && o.z0() < p.z0() + p.depth();
							assertFalse(overlap, "plots overlap " + p + " " + o);
						}
						// 正面の先に道がある（向きの先へ setback＋1 マスまでのどこか）
						boolean faces = false;
						for (int s = 1; s <= 6 && !faces; s++) faces = a.road().containsKey(RoadNetwork.key(p.anchorX() + p.front().dx() * s, p.anchorZ() + p.front().dz() * s));
						assertTrue(faces, "plot does not face the road " + p);
					}
					for (RoadNetwork.Point l : a.lamps()) {
						assertFalse(a.road().containsKey(RoadNetwork.key(l.x(), l.z())), "lamp on the road");
						for (VillagePlanner.Plot p : plots) assertFalse(p.contains(l.x(), l.z()), "lamp inside a plot");
					}
				}
			}
		}
	}

	@Test
	void housesOnBothSidesOfAStraightRoad() {
		Genome g = VillageGenes.SPEC.defaults().with("house_count", 6).with("sides", 0).with("spacing", 1);
		VillagePlanner.Arrangement a = VillagePlanner.arrange(straight(40), 3, g, Arrays.asList(new int[] {7, 7}, null, null, null));
		assertEquals(6, a.plots().size());
		assertTrue(a.plots().stream().anyMatch(p -> p.front() == Dir.SOUTH));
		assertTrue(a.plots().stream().anyMatch(p -> p.front() == Dir.NORTH));
		VillagePlanner.Arrangement one = VillagePlanner.arrange(straight(40), 3, g.with("sides", 1), Arrays.asList(new int[] {7, 7}, null, null, null));
		assertTrue(one.plots().stream().allMatch(p -> p.front() == Dir.SOUTH));
		assertTrue(VillagePlanner.arrange(straight(40), 3, g, Arrays.asList(null, null, null, null)).plots().isEmpty(), "no blueprints, no plots");
	}

	/** T123：案は 9 つで、どれも違う。次の世代は選んだ1つ目をそのまま残す。同じ乱数なら同じ並べ方。 */
	@Test
	void evolverMakesDistinctProposals() {
		List<Genome> first = VillageEvolver.first(new SplittableRandom(1));
		assertEquals(VillageEvolver.COUNT, first.size());
		assertEquals(first.size(), first.stream().distinct().count());
		List<Genome> next = VillageEvolver.next(List.of(first.get(3), first.get(5)), new SplittableRandom(2));
		assertEquals(VillageEvolver.COUNT, next.size());
		assertEquals(first.get(3), next.getFirst());
		assertEquals(next.size(), next.stream().distinct().count());
		List<int[]> fp = Arrays.asList(new int[] {9, 9}, new int[] {5, 7}, null, null);
		assertEquals(VillagePlanner.arrange(cross(), 3, next.get(4), fp).plots(), VillagePlanner.arrange(cross(), 3, next.get(4), fp).plots());
	}
}
