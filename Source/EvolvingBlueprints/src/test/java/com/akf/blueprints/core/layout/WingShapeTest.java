package com.akf.blueprints.core.layout;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.evolve.NextGeneration;
import com.akf.blueprints.core.layout.HousePlan.Side;
import com.akf.blueprints.core.layout.HousePlan.Wing;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.gene.KindSpec;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** T96〜T100：家の平面の形を広げる（R98〜R102、design.md 2.28）。 */
class WingShapeTest {
	static final Site BIG = PlanShapeTest.BIG;

	static Map<String, Integer> house(Object... kv) {
		Map<String, Integer> m = new HashMap<>(Map.of("width", 11, "depth", 9, "floors", 2, "eaves", 1));
		for (int i = 0; i < kv.length; i += 2) m.put((String) kv[i], (Integer) kv[i + 1]);
		return m;
	}

	static void checks(Map<String, Integer> m, Site site) {
		PlanShapeTest.assertChecksPass(PlanShapeTest.build(m, site));
	}

	// ---- T96 位置（R98） ----

	@Test
	void cornerWingsLineUpWithTheBodyCorner() {
		// 左の張り出しを前の角・後ろの角に：L字
		HousePlan front = PlanShapeTest.plan(house("wing_count", 1, "wing1_side", 0, "wing1_pos", 1), BIG);
		int[] b = HouseLayout.wingBox(front, front.wings.getFirst());
		assertEquals(front.z1(), b[3], "前の角にそろう");
		HousePlan back = PlanShapeTest.plan(house("wing_count", 1, "wing1_side", 0, "wing1_pos", 2), BIG);
		b = HouseLayout.wingBox(back, back.wings.getFirst());
		assertEquals(back.z0(), b[1], "後ろの角にそろう");
		// 後ろの張り出しは 1 左・2 右
		HousePlan left = PlanShapeTest.plan(house("wing_count", 1, "wing1_side", 2, "wing1_pos", 1), BIG);
		assertEquals(left.x0(), HouseLayout.wingBox(left, left.wings.getFirst())[0]);
		HousePlan right = PlanShapeTest.plan(house("wing_count", 1, "wing1_side", 2, "wing1_pos", 2), BIG);
		assertEquals(right.x1(), HouseLayout.wingBox(right, right.wings.getFirst())[2]);
		for (int side = 0; side <= 3; side++) {
			for (int pos = 0; pos <= 2; pos++) {
				for (int shape : new int[] {0, 1, 3, 4, 11}) checks(house("wing_count", 1, "wing1_side", side, "wing1_pos", pos, "wing1_height", 1, "roof_shape", shape), BIG);
			}
		}
	}

	@Test
	void twoBackWingsMakeAUShape() {
		Map<String, Integer> m = house("width", 15, "wing_count", 2, "wing1_side", 2, "wing1_pos", 1, "wing1_size", 0, "wing1_height", 1,
				"wing2_side", 2, "wing2_pos", 2, "wing2_size", 0, "wing2_height", 1);
		HousePlan p = PlanShapeTest.plan(m, BIG);
		assertEquals(2, p.wings.size(), "コの字");
		assertEquals(0, p.wings.get(0).offset);
		assertEquals(p.width - p.wings.get(1).len, p.wings.get(1).offset);
		checks(m, BIG);
	}

	@Test
	void clashingSecondWingMovesOrGoes() {
		// 同じ角：2つ目は反対の角へ
		HousePlan p = PlanShapeTest.plan(house("width", 15, "wing_count", 2, "wing1_side", 2, "wing1_pos", 1, "wing1_size", 0,
				"wing2_side", 2, "wing2_pos", 1, "wing2_size", 0), BIG);
		assertEquals(2, p.wings.size());
		assertEquals(2, p.wings.get(1).pos);
		// 真ん中どうし：前と同じく 2つ目を取る
		p = PlanShapeTest.plan(house("width", 15, "wing_count", 2, "wing1_side", 2, "wing2_side", 2), BIG);
		assertEquals(1, p.wings.size());
		// 反対の角でも重なる（狭い本体）：取る
		p = PlanShapeTest.plan(house("width", 7, "wing_count", 2, "wing1_side", 2, "wing1_pos", 1, "wing1_size", 2,
				"wing2_side", 2, "wing2_pos", 1, "wing2_size", 2), BIG);
		assertEquals(1, p.wings.size());
	}

	@Test
	void cornerAtTheTowerGoesBackToTheMiddle() {
		// 付ける物 1 番は塔（左前）。左の張り出しを前の角に寄せても真ん中に戻る
		Map<String, Integer> m = house("wing_count", 1, "wing1_side", 0, "wing1_pos", 1, "attach_kind", 1, "attach_place", 0);
		HousePlan p = PlanShapeTest.plan(m, BIG);
		if (p.tower()) assertEquals(0, p.wings.getFirst().pos);
		checks(m, BIG);
	}

	@Test
	void zeroPositionAndReachAreTheSameAsBefore() {
		SplittableRandom r = new SplittableRandom(96);
		for (int i = 0; i < 1500; i++) {
			Genome g = LayoutChecksTest.randomGenome(Layouts.COTTAGE.defaultSpec(), r);
			Site site = LayoutChecksTest.randomSite(r);
			Map<String, Integer> without = new HashMap<>(g.values());
			for (String n : List.of("wing1_pos", "wing2_pos", "wing1_reach", "wing2_reach")) without.remove(n);
			Map<String, Integer> zero = new HashMap<>(without);
			for (String n : List.of("wing1_pos", "wing2_pos", "wing1_reach", "wing2_reach")) zero.put(n, 0);
			assertEquals(GridDump.dump(PlanShapeTest.build(without, site).grid()), GridDump.dump(PlanShapeTest.build(zero, site).grid()), "#" + i);
		}
	}

	// ---- T97 出（R99） ----

	@Test
	void reachIsHalfOrAllOfTheBody() {
		HousePlan p0 = PlanShapeTest.plan(house("depth", 13, "wing_count", 1, "wing1_side", 0, "wing1_size", 0), BIG);
		HousePlan p1 = PlanShapeTest.plan(house("depth", 13, "wing_count", 1, "wing1_side", 0, "wing1_size", 0, "wing1_reach", 1), BIG);
		HousePlan p2 = PlanShapeTest.plan(house("depth", 13, "wing_count", 1, "wing1_side", 0, "wing1_size", 0, "wing1_reach", 2), BIG);
		assertEquals(HousePlan.MIN_WING_EXT, p0.wings.getFirst().ext);
		assertEquals(13 / 2, p1.wings.getFirst().ext);
		assertEquals(12, p2.wings.getFirst().ext);
		// 小さい本体でも、今の出より短くしない
		HousePlan small = PlanShapeTest.plan(house("width", 5, "depth", 5, "wing_count", 1, "wing1_side", 2, "wing1_size", 2, "wing1_reach", 1), BIG);
		assertEquals(HousePlan.MIN_WING_EXT + 2, small.wings.getFirst().ext);
		for (int reach = 0; reach <= 2; reach++) {
			for (int h = 0; h <= 3; h++) checks(house("depth", 13, "wing_count", 1, "wing1_side", 1, "wing1_reach", reach, "wing1_height", h, "wing1_pos", 2), BIG);
		}
	}

	@Test
	void reachStepsDownToFitTheSite() {
		Site narrow = new Site(17, 15, 30);
		HousePlan p = PlanShapeTest.plan(house("depth", 13, "wing_count", 1, "wing1_side", 0, "wing1_size", 0, "wing1_reach", 2), narrow);
		assertFalse(p.wings.isEmpty());
		assertTrue(p.wings.getFirst().reach < 2, "出を 1つずつ下げる");
		assertTrue(p.totalWidth() <= narrow.width());
		checks(house("depth", 13, "wing_count", 1, "wing1_side", 0, "wing1_size", 0, "wing1_reach", 2), narrow);
	}

	// ---- T98 出やすさ（R100） ----

	@Test
	void newIdeasHaveMoreFullWings() {
		KindSpec spec = Layouts.COTTAGE.defaultSpec();
		SplittableRandom r = new SplittableRandom(98);
		int wings = 0, full = 0;
		for (int i = 0; i < 3000; i++) {
			Genome g = NextGeneration.wild(spec, spec.defaults(), Set.of(), r);
			if (g.get("wing_count", 0) == 0) continue;
			wings++;
			if (g.get("wing1_height", 0) != 0) full++;
		}
		assertTrue(wings > 3000 / 2, "張り出しのある案が半分より多い：" + wings);
		assertTrue(full > wings * 2 / 3, "棟が 3分の2 より多い（前は半分）：" + full + "/" + wings);
	}

	// ---- T99 正面の棟（R101） ----

	@Test
	void frontWingStandsOutWithTheDoorBeside() {
		Map<String, Integer> m = house("width", 13, "wing_count", 1, "wing1_side", 3, "wing1_pos", 1, "wing1_size", 0, "roof_shape", 0, "ridge_dir", 0);
		HousePlan p = PlanShapeTest.plan(m, BIG);
		Wing w = p.frontWing();
		assertNotNull(w);
		assertTrue(w.full, "1階だけの正面の張り出しは棟にする");
		assertFalse(p.doorOnWing);
		assertTrue(p.doorAlong >= w.offset + w.len, "扉は棟にかからない所");
		Layout l = PlanShapeTest.build(m, BIG);
		PlanShapeTest.assertChecksPass(l);
		// 棟の屋根は本体と直角：正面の妻の三角の壁が、天井より上にある
		int[] b = HouseLayout.wingBox(p, w);
		int mx = (b[0] + b[2]) / 2;
		assertEquals(BuildingRole.WALL, l.grid().role(mx, p.ceilingY() + 1, b[3]), "正面の妻");
		assertEquals(p.doorZ() + 1, l.start().z());
	}

	@Test
	void frontWingTakesTheDoorWhenTheFrontIsFull() {
		Map<String, Integer> m = house("width", 7, "wing_count", 1, "wing1_side", 3, "wing1_size", 2, "porch", 2, "wing1_height", 0);
		HousePlan p = PlanShapeTest.plan(m, BIG);
		assertTrue(p.doorOnWing, "空きが 3 マスより狭い（Q69）");
		assertEquals(p.z1() + p.frontWing().ext, p.doorZ());
		assertEquals(0, p.porch, "ぶつかるポーチは取る");
		assertEquals(0, p.jetty);
		Layout l = PlanShapeTest.build(m, BIG);
		PlanShapeTest.assertChecksPass(l);
		assertEquals(BuildingRole.DOOR_LOWER, l.grid().role(p.x0() + p.doorAlong, p.foundation + 1, p.doorZ()));
		for (int shape = 0; shape <= 12; shape++) {
			for (int pos = 0; pos <= 2; pos++) checks(house("wing_count", 1, "wing1_side", 3, "wing1_pos", pos, "roof_shape", shape, "foundation", 1, "engawa", 1, "bay_window", 1), BIG);
		}
	}

	// ---- T100 高さ（R102） ----

	@Test
	void lowerAndHigherWings() {
		HousePlan low = PlanShapeTest.plan(house("floors", 3, "wing_count", 1, "wing1_side", 0, "wing1_height", 2), BIG);
		assertEquals(2, low.wingFloors(low.wings.getFirst()));
		HousePlan high = PlanShapeTest.plan(house("floors", 2, "wing_count", 1, "wing1_side", 0, "wing1_height", 3), BIG);
		assertEquals(3, high.wingFloors(high.wings.getFirst()));
		// 1階建ての「1階低い」は 1階だけ。正面なら本体と同じ
		assertEquals(0, PlanShapeTest.plan(house("floors", 1, "wing_count", 1, "wing1_side", 0, "wing1_height", 2), BIG).wings.getFirst().height);
		assertEquals(1, PlanShapeTest.plan(house("floors", 1, "wing_count", 1, "wing1_side", 3, "wing1_height", 2), BIG).wings.getFirst().height);
		// 4階建て・低い敷地の「1階高い」は本体と同じ
		assertEquals(1, PlanShapeTest.plan(house("floors", 4, "wing_count", 1, "wing1_side", 0, "wing1_height", 3), BIG).wings.getFirst().height);
		HousePlan low2 = PlanShapeTest.plan(house("floors", 2, "wing_count", 1, "wing1_side", 0, "wing1_height", 3), new Site(25, 25, 13));
		assertNotEquals(3, low2.wings.isEmpty() ? 0 : low2.wings.getFirst().height);
		// 1階高い棟のいちばん上の階へは、はしご
		Layout l = PlanShapeTest.build(house("floors", 2, "wing_count", 1, "wing1_side", 0, "wing1_height", 3), BIG);
		PlanShapeTest.assertChecksPass(l);
		boolean ladder = false;
		int[] b = HouseLayout.wingBox(high, high.wings.getFirst());
		for (int x = b[0]; x <= b[2]; x++) for (int z = b[1]; z <= b[3]; z++) ladder |= l.grid().role(x, high.floorY(2), z) == BuildingRole.LADDER;
		assertTrue(ladder);
		for (int side = 0; side <= 3; side++) {
			for (int h = 2; h <= 3; h++) {
				for (int shape : new int[] {0, 1, 2, 3, 5, 8, 10, 12}) {
					for (int floors = 1; floors <= 3; floors++) {
						checks(house("floors", floors, "wing_count", 2, "wing1_side", side, "wing1_height", h, "wing1_pos", 1, "wing1_reach", 1,
								"wing2_side", (side + 1) % 4, "wing2_height", 5 - h, "roof_shape", shape), BIG);
					}
				}
			}
		}
	}

	@Test
	void towerKeepsTallWingsLevel() {
		Map<String, Integer> m = house("floors", 2, "wing_count", 1, "wing1_side", 1, "wing1_height", 3, "attach_kind", 1);
		HousePlan p = PlanShapeTest.plan(m, BIG);
		if (p.tower()) assertEquals(1, p.wings.getFirst().height, "塔のある家の 1階高い棟は直す（Q72）");
		checks(m, BIG);
	}

	@Test
	void randomWingedHousesPassTheChecks() {
		SplittableRandom r = new SplittableRandom(100);
		for (int i = 0; i < 2000; i++) {
			Genome g = LayoutChecksTest.randomGenome(Layouts.COTTAGE.defaultSpec(), r).with("wing_count", 1 + r.nextInt(2)).with("plan", 0);
			Site site = LayoutChecksTest.randomSite(r);
			Layout l = Layouts.COTTAGE.build(g, site);
			var problems = BuildingChecks.of(l).check(l.grid());
			if (!problems.isEmpty()) fail("#" + i + " " + site + " " + g + " fixes=" + l.fixes() + "\n" + problems + "\n" + GridDump.dump(l.grid()));
		}
	}

	@Test
	void sidesHaveNames() {
		assertEquals(Side.FRONT, Side.values()[3]);
		assertEquals(HousePlan.Wall.FRONT, HousePlan.wallOf(Side.FRONT));
	}
}
