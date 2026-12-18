package com.akf.blueprints.core.layout;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.shared.fix.Problem;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** T91〜T95・T102・T103：屋根の形に幅を出す（R93〜R97・R104・R105、design.md 2.27）。 */
class RoofVarietyTest {
	private static final Site SITE = new Site(19, 17, 30);
	private static final List<String> NEW_GENES = List.of("roof_cap", "gable_eaves", "ridge_offset", "knee_wall");

	/** 平屋の切妻の小屋（棟は横向き）に、{@code kv} の遺伝子を重ねる。 */
	private static Genome cottage(Object... kv) {
		Map<String, Integer> m = new HashMap<>(Map.of("width", 9, "depth", 9, "floors", 1, "roof_shape", 0, "ridge_dir", 0, "roof_pitch", 1,
				"eaves", 1, "attach_kind", 0, "wing_count", 0, "plan", 0));
		for (int i = 0; i < kv.length; i += 2) m.put((String) kv[i], (Integer) kv[i + 1]);
		Genome g = Layouts.COTTAGE.defaultSpec().defaults();
		for (Map.Entry<String, Integer> e : m.entrySet()) g = g.with(e.getKey(), e.getValue());
		return g;
	}

	private static HousePlan plan(Genome g) {
		return Layouts.COTTAGE.plan(g, SITE, MaterialLookup.NONE, new ArrayList<>());
	}

	private static Layout build(LayoutBuilder b, Genome g, Site site) {
		Layout l = b.build(g, site);
		List<Problem> problems = BuildingChecks.of(l).check(l.grid());
		assertTrue(problems.isEmpty(), () -> b.id() + " " + g + " fixes=" + l.fixes() + "\n" + problems + "\n" + GridDump.dump(l.grid()));
		return l;
	}

	/** 足した遺伝子を取った設計図（前の版）。 */
	private static Genome withoutNewGenes(Genome g) {
		Map<String, Integer> m = new HashMap<>(g.values());
		// roof_cap は残す：roof_cap を持たない設計図は、敷地に入れるために平らにする手順を使わない（前の版と同じ格子。段階24 で決めた）
		NEW_GENES.stream().filter(n -> !n.equals("roof_cap")).forEach(m::remove);
		return Genome.of(m);
	}

	// ---- T91 急な屋根（R93） ----

	@Test
	void steepPitchRisesTwoStepsPerCell() {
		assertArrayEquals(new int[] {0, 2, 4, 6, 4, 2, 0}, Roof.levels(RoofShape.GABLE, 1, 7, 0, true)[0]);
		assertArrayEquals(new int[] {0, 2, 4, 2, 0}, Roof.levels(RoofShape.HIP, 5, 5, 0, true)[2]);
		assertEquals(0, Roof.steps(0, 0));
		assertEquals(-2, Roof.steps(-1, 0));
		assertEquals(-1, Roof.steps(-1, 2), "負の距離は切り捨て");
	}

	/** 傾き 1〜3 の表は前の式（距離 ÷ 傾き）と同じ。 */
	@Test
	void pitchOneToThreeIsUnchanged() {
		for (int p = 1; p <= 3; p++) {
			for (int w = 3; w <= 13; w++) {
				for (int d = 3; d <= 13; d += 2) {
					int[][] gable = Roof.levels(RoofShape.GABLE, w, d, p, true), hip = Roof.levels(RoofShape.HIP, w, d, p, false);
					for (int i = 0; i < w; i++) {
						for (int j = 0; j < d; j++) {
							int dx = Math.min(i, w - 1 - i), dz = Math.min(j, d - 1 - j);
							assertEquals(dz / p, gable[i][j]);
							assertEquals(Math.min(dx, dz) / p, hip[i][j]);
						}
					}
				}
			}
		}
	}

	@Test
	void steepCottageIsTallerAndPassesTheChecks() {
		HousePlan steep = plan(cottage("roof_pitch", 0)), normal = plan(cottage("roof_pitch", 1));
		assertEquals(0, steep.pitch);
		assertTrue(Roof.max(steep.mergedRoof()) >= 2 * Roof.max(normal.mergedRoof()) - 1);
		build(Layouts.COTTAGE, cottage("roof_pitch", 0), SITE);
	}

	@Test
	void steepRoofGoesBackToOneOnALowSite() {
		HousePlan p = Layouts.COTTAGE.plan(cottage("roof_pitch", 0, "floors", 2), new Site(19, 17, 11), MaterialLookup.NONE, new ArrayList<>());
		assertTrue(p.pitch >= 1);
		assertTrue(p.houseHeight() <= 11);
	}

	// ---- T92 屋根の高さの上限（R94） ----

	@Test
	void roofCapFlattensTheTop() {
		int full = Roof.max(plan(cottage("roof_cap", 0)).mergedRoof());
		assertTrue(full >= 3);
		assertEquals(Math.max(1, full * 2 / 3), Roof.max(plan(cottage("roof_cap", 1)).mergedRoof()));
		assertEquals(Math.max(1, full / 2), Roof.max(plan(cottage("roof_cap", 2)).mergedRoof()));
		for (int cap = 1; cap <= 2; cap++) {
			RoleGrid g = build(Layouts.COTTAGE, cottage("roof_cap", cap, "roof_trim", 1), SITE).grid();
			assertNotNull(g);
		}
		// 平らな屋根・丸い屋根では使わない
		assertEquals(Roof.max(plan(cottage("roof_shape", 11)).mergedRoof()), Roof.max(plan(cottage("roof_shape", 11, "roof_cap", 2)).mergedRoof()));
	}

	// ---- T93 妻側の出（R95） ----

	@Test
	void gableEavesWidenOnlyTheRidgeEnds() {
		HousePlan same = plan(cottage("gable_eaves", 0)), deep = plan(cottage("gable_eaves", 2)), shallow = plan(cottage("gable_eaves", 1));
		int[] o = same.bodyRoofOrigin();
		assertEquals(same.x0() - 1, o[0]);
		assertEquals(deep.x0() - 2, deep.bodyRoofOrigin()[0], "棟が横向き：左右のはしが妻側");
		assertEquals(deep.z0() - 1, deep.bodyRoofOrigin()[1], "軒の側はそのまま");
		assertEquals(shallow.x0(), shallow.bodyRoofOrigin()[0]);
		assertEquals(same.roofLevels()[0].length, deep.roofLevels()[0].length);
		assertEquals(same.roofLevels().length + 2, deep.roofLevels().length);
		build(Layouts.COTTAGE, cottage("gable_eaves", 2), SITE);
		build(Layouts.COTTAGE, cottage("gable_eaves", 1, "ridge_dir", 1), SITE);
		// 寄棟（妻側が無い）では変わらない
		assertEquals(Layouts.COTTAGE.build(cottage("roof_shape", 1), SITE).grid(), Layouts.COTTAGE.build(cottage("roof_shape", 1, "gable_eaves", 2), SITE).grid());
	}

	// ---- T94 棟をずらす（R96） ----

	@Test
	void ridgeOffsetMovesTheRidgeAndLowersTheLongSide() {
		HousePlan center = plan(cottage()), front = plan(cottage("ridge_offset", 1)), back = plan(cottage("ridge_offset", 2));
		assertEquals(0, center.ridgeShift());
		assertTrue(front.ridgeShift() > 0, "前（南）へ");
		assertTrue(back.ridgeShift() < 0, "後ろ（北）へ");
		int[][] lv = front.roofLevels();
		int mid = lv.length / 2;
		// 棟（いちばん高い所）は南へ寄り、北（長い側）の軒先は壁の上より低い
		int ridge = 0;
		for (int j = 0; j < lv[mid].length; j++) if (lv[mid][j] > lv[mid][ridge]) ridge = j;
		assertTrue(ridge > (lv[mid].length - 1) / 2);
		assertTrue(lv[mid][0] < 0 && lv[mid][0] >= Roof.MIN_SHIFTED);
		assertEquals(0, lv[mid][lv[mid].length - 1], "短い側の軒先は今のまま");
		build(Layouts.COTTAGE, cottage("ridge_offset", 1), SITE);
		build(Layouts.COTTAGE, cottage("ridge_offset", 2, "ridge_dir", 1, "floors", 2), SITE);
		// 寄棟・狭い屋根ではずらさない
		assertEquals(0, plan(cottage("ridge_offset", 1, "roof_shape", 1)).ridgeShift());
		assertEquals(0, plan(cottage("ridge_offset", 1, "depth", 4, "eaves", 0)).ridgeShift());
	}

	// ---- T95 屋根の付け根（R97） ----

	@Test
	void kneeWallRaisesTheRoof() {
		HousePlan flat = plan(cottage()), raised = plan(cottage("knee_wall", 2));
		assertEquals(flat.roofBase() + 2, raised.roofBase());
		RoleGrid g = build(Layouts.COTTAGE, cottage("knee_wall", 2), SITE).grid();
		int c = raised.ceilingY();
		for (int y = c + 1; y <= c + 2; y++) {
			assertEquals(BuildingRole.FRAME, g.role(raised.x0(), y, raised.z0()), "四隅は柱");
			assertEquals(BuildingRole.WALL, g.role(raised.x0() + 2, y, raised.z0()), "ふちは壁");
		}
		// 敷地に入らなければ 0 に戻す
		HousePlan low = Layouts.COTTAGE.plan(cottage("knee_wall", 2, "floors", 2), new Site(19, 17, 13), MaterialLookup.NONE, new ArrayList<>());
		assertTrue(low.houseHeight() <= 13);
	}

	/** 足した遺伝子（roof_cap のほか）が無い設計図は、0 の設計図と同じ格子になる（T93・T95）。 */
	@Test
	void oldBlueprintsKeepTheirGrid() {
		SplittableRandom r = new SplittableRandom(23);
		for (int i = 0; i < 300; i++) {
			Genome g = LayoutChecksTest.randomGenome(Layouts.COTTAGE.defaultSpec(), r);
			for (String n : NEW_GENES) g = g.with(n, 0);
			if (Math.floorMod(g.get("roof_shape", 0), 13) >= 11 || g.get("roof_pitch", 1) <= 0) g = g.with("roof_shape", 0).with("roof_pitch", 1);
			Site site = LayoutChecksTest.randomSite(r);
			assertEquals(Layouts.COTTAGE.build(g, site).grid(), Layouts.COTTAGE.build(withoutNewGenes(g), site).grid(), "#" + i);
		}
	}

	/** 足した遺伝子を乱数で入れても、確かめがすべて通る。 */
	@Test
	void randomRoofsPassTheChecks() {
		SplittableRandom r = new SplittableRandom(93);
		for (int i = 0; i < 1500; i++) {
			Genome g = LayoutChecksTest.randomGenome(Layouts.COTTAGE.defaultSpec(), r).with("roof_cap", r.nextInt(3)).with("gable_eaves", r.nextInt(3))
					.with("ridge_offset", r.nextInt(3)).with("knee_wall", r.nextInt(3)).with("roof_pitch", r.nextInt(4));
			Site site = LayoutChecksTest.randomSite(r);
			Layout l = Layouts.COTTAGE.build(g, site);
			List<Problem> problems = BuildingChecks.of(l).check(l.grid());
			if (!problems.isEmpty()) fail("#" + i + " " + site + " " + g + " fixes=" + l.fixes() + "\n" + problems + "\n" + GridDump.dump(l.grid()));
		}
	}

	// ---- T102 かまぼこ屋根（R104） ----

	@Test
	void vaultIsAHalfCircleAcrossTheRidge() {
		int[][] lv = Roof.levels(RoofShape.VAULT, 5, 11, 1, true);
		for (int i = 0; i < 5; i++) assertArrayEquals(new int[] {0, 3, 4, 4, 4, 5, 4, 4, 4, 3, 0}, lv[i], "棟の向きには同じ段");
		assertArrayEquals(new int[] {0, 1, 2, 2, 2, 2, 2, 2, 2, 1, 0}, Roof.levels(RoofShape.VAULT, 5, 11, 2, true)[0], "傾き 2 は半分の高さ");
		assertArrayEquals(Roof.levels(RoofShape.VAULT, 5, 11, 1, true)[0], Roof.levels(RoofShape.VAULT, 5, 11, 0, true)[0], "傾き 0 は 1 と同じ");
	}

	@Test
	void vaultBuildsOnCottageBarnGarageAndGreenhouse() {
		build(Layouts.COTTAGE, cottage("roof_shape", 11), SITE);
		build(Layouts.COTTAGE, cottage("roof_shape", 11, "ridge_dir", 1, "floors", 2, "knee_wall", 1, "gable_eaves", 2), SITE);
		build(Layouts.BARN, Layouts.BARN.defaultSpec().defaults().with("roof_shape", 3), new Site(15, 17, 20));
		build(Presets.GARAGE, Presets.GARAGE.defaultSpec().defaults().with("roof_shape", 2), new Site(13, 15, 14));
		build(Presets.GREENHOUSE, Presets.GREENHOUSE.defaultSpec().defaults().with("roof_shape", 2), new Site(13, 15, 14));
		assertNotEquals(Layouts.COTTAGE.build(cottage(), SITE).grid(), Layouts.COTTAGE.build(cottage("roof_shape", 11), SITE).grid());
	}

	// ---- T103 建物のドーム（R105） ----

	/** 正方形のドームは前の式（四角のふちからの距離で半径 r の円）と同じ（塔・あずまやの格子は変わらない）。 */
	@Test
	void squareDomeIsUnchanged() {
		for (int s = 1; s <= 17; s++) {
			int[][] lv = Roof.levels(RoofShape.DOME, s, s, 1, true);
			int r = s / 2;
			for (int i = 0; i < s; i++) {
				for (int j = 0; j < s; j++) {
					int m = Math.min(Math.min(i, s - 1 - i), Math.min(j, s - 1 - j)), c = Math.max(0, r - m);
					assertEquals((int) Math.sqrt((double) (r * r - c * c)), lv[i][j], s + " " + i + "," + j);
				}
			}
		}
	}

	@Test
	void rectangleDomeIsAnEllipse() {
		int[][] lv = Roof.levels(RoofShape.DOME, 9, 15, 1, true, 0, true);
		int max = Roof.max(lv), top = 0;
		for (int[] col : lv) for (int v : col) if (v == max) top++;
		assertEquals(4, max);
		assertTrue(top <= 3, "てっぺんは真ん中の1か所か1列（前の形は長い向きに平らに続いた）：" + top);
		assertTrue(Roof.max(Roof.levels(RoofShape.DOME, 9, 15, 2, true, 0, true)) < max, "傾き 2 は低いドーム");
		build(Layouts.COTTAGE, cottage("roof_shape", 12, "width", 9, "depth", 13), SITE);
		build(Layouts.COTTAGE, cottage("roof_shape", 12, "knee_wall", 2, "wing_count", 1, "wing1_height", 1), SITE);
	}
}
