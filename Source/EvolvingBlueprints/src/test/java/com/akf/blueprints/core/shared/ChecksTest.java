package com.akf.blueprints.core.shared;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.shared.fix.Checker;
import com.akf.blueprints.core.shared.fix.FixRule;
import com.akf.blueprints.core.shared.fix.Fixer;
import com.akf.blueprints.core.shared.fix.check.Contained;
import com.akf.blueprints.core.shared.fix.check.Covered;
import com.akf.blueprints.core.shared.fix.check.InBounds;
import com.akf.blueprints.core.shared.fix.check.Reachable;
import com.akf.blueprints.core.shared.fix.check.Supported;
import com.akf.blueprints.core.shared.grid.Pos;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** 直す仕組みと、よく使う確かめ4つ。確かめが、壊れた形を見つけること。 */
class ChecksTest {
	/** 7×7×7 の中に、5×5 の床・壁・天井の箱（中は 3×3×2）。扉は南の真ん中。外は OUTSIDE。 */
	static RoleGrid box() {
		RoleGrid g = new RoleGrid(7, 7, 7, TestRole.OUTSIDE);
		for (int x = 1; x <= 5; x++) {
			for (int z = 1; z <= 5; z++) {
				boolean edge = x == 1 || x == 5 || z == 1 || z == 5;
				g.set(x, 0, z, TestRole.WALL);
				for (int y = 1; y <= 2; y++) g.set(x, y, z, edge ? TestRole.WALL : TestRole.AIR);
				g.set(x, 3, z, TestRole.WALL);
			}
		}
		g.set(3, 1, 5, TestRole.DOOR);
		g.set(3, 2, 5, TestRole.DOOR);
		return g;
	}

	static List<Pos> room() {
		List<Pos> r = new ArrayList<>();
		for (int x = 2; x <= 4; x++) for (int z = 2; z <= 4; z++) r.add(new Pos(x, 1, z));
		return r;
	}

	static Checker<RoleGrid> checker() {
		return new Checker<>(List.of(
				new InBounds(),
				new Supported(0, r -> r == TestRole.OUTSIDE),
				new Reachable(new Pos(3, 1, 6), List.of(room()), 2, 3),
				new Covered(room(), r -> r == TestRole.OUTSIDE)));
	}

	@Test
	void aClosedBoxWithADoorPasses() {
		assertEquals(List.of(), checker().check(box()));
	}

	@Test
	void aHoleInTheRoofIsFound() {
		RoleGrid g = box();
		g.set(3, 3, 3, TestRole.AIR);
		assertEquals(List.of(Covered.ID), ids(g));
	}

	@Test
	void aFloatingBlockIsFound() {
		RoleGrid g = box();
		g.set(0, 5, 0, TestRole.WALL);
		assertEquals(List.of(Supported.ID), ids(g));
	}

	@Test
	void aBlockedDoorIsFound() {
		RoleGrid g = box();
		g.set(3, 1, 4, TestRole.WALL);
		g.set(3, 2, 4, TestRole.WALL);
		assertTrue(ids(g).contains(Reachable.ID));
	}

	@Test
	void aLadderLeadsUp() {
		// 2段目の部屋（天井の上）へ、はしごで上がる
		RoleGrid g = new RoleGrid(5, 8, 5, TestRole.OUTSIDE);
		for (int x = 0; x < 5; x++) for (int z = 0; z < 5; z++) g.set(x, 0, z, TestRole.WALL);
		for (int x = 0; x < 5; x++) for (int z = 0; z < 5; z++) g.set(x, 4, z, TestRole.WALL);
		for (int y = 1; y <= 4; y++) g.set(1, y, 1, TestRole.LADDER);
		Reachable up = new Reachable(new Pos(3, 1, 3), List.of(List.of(new Pos(3, 5, 3))), 2, 3);
		assertEquals(List.of(), up.check(g));
		g.set(1, 4, 1, TestRole.WALL);
		assertEquals(1, up.check(g).size());
	}

	@Test
	void writingOutsideIsFound() {
		RoleGrid g = box();
		g.set(9, 0, 0, TestRole.WALL);
		assertEquals(List.of(InBounds.ID), ids(g));
	}

	@Test
	void fixerAppliesRulesInOrderAndReportsChanges() {
		List<String> log = new ArrayList<>();
		FixRule<StringBuilder> a = rule("a", sb -> sb.append('a'), log);
		FixRule<StringBuilder> none = new FixRule<>() {
			public String id() {
				return "none";
			}

			public boolean apply(StringBuilder t) {
				log.add("none");
				return false;
			}
		};
		FixRule<StringBuilder> b = rule("b", sb -> sb.append('b'), log);
		StringBuilder sb = new StringBuilder();
		assertEquals(List.of("a", "b"), new Fixer<>(List.of(a, none, b)).apply(sb));
		assertEquals("ab", sb.toString());
		assertEquals(List.of("a", "none", "b"), log);
	}

	private static FixRule<StringBuilder> rule(String id, java.util.function.Consumer<StringBuilder> f, List<String> log) {
		return new FixRule<>() {
			public String id() {
				return id;
			}

			public boolean apply(StringBuilder t) {
				log.add(id);
				f.accept(t);
				return true;
			}
		};
	}

	private static List<String> ids(RoleGrid g) {
		return checker().check(g).stream().map(p -> p.rule()).distinct().toList();
	}

	/** T48：流れるもの（水）が流れ出さない（段階11、design.md 2.16）。 */
	@Test
	void fluidMustBeContained() {
		Contained contained = new Contained(r -> r == TestRole.WATER);
		// 3×2×3：底と縁で囲った真ん中に水
		RoleGrid g = new RoleGrid(3, 2, 3, TestRole.WALL);
		g.set(1, 1, 1, TestRole.WATER);
		assertEquals(List.of(), contained.check(g), "囲った水は通る");
		g.set(1, 1, 2, TestRole.AIR);
		assertEquals(Contained.ID, contained.check(g).getFirst().rule(), "横が空いた水は見つかる");
		g.set(1, 1, 2, TestRole.WATER);
		assertEquals(Contained.ID, contained.check(g).getFirst().rule(), "格子の横のふちの水は見つかる（外へ流れ出す）");
		RoleGrid bottom = new RoleGrid(3, 1, 3, TestRole.WALL);
		bottom.set(1, 0, 1, TestRole.WATER);
		assertEquals(List.of(), contained.check(bottom), "格子の下は地面として通す");
		RoleGrid two = new RoleGrid(4, 2, 3, TestRole.WALL);
		two.set(1, 1, 1, TestRole.WATER);
		two.set(2, 1, 1, TestRole.WATER);
		assertEquals(List.of(), contained.check(two), "水どうしはつながってよい");
		two.set(2, 0, 1, TestRole.AIR);
		assertEquals(1, contained.check(two).size(), "下が空いても見つかる");
	}
}
