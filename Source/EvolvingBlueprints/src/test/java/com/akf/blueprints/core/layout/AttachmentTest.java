package com.akf.blueprints.core.layout;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.evolve.Candidate;
import com.akf.blueprints.core.evolve.Change;
import com.akf.blueprints.core.evolve.Generation;
import com.akf.blueprints.core.evolve.NextGeneration;
import com.akf.blueprints.core.shared.fix.Problem;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** T50：小屋の付ける物（R51、design.md 2.16）。組み立て・直す決まり・掛け合わせ。 */
class AttachmentTest {
	static final Site BIG = new Site(31, 31, 30);

	static Genome house(Map<String, Integer> extra) {
		Map<String, Integer> m = new HashMap<>(Map.of("width", 9, "depth", 9, "floors", 2, "eaves", 1));
		m.putAll(extra);
		return Genome.of(m);
	}

	static Genome attached(int kind, int place, int size, int height) {
		return house(Map.of("attach_kind", kind, "attach_place", place, "attach_size", size, "attach_height", height));
	}

	static HousePlan plan(Genome g, Site site) {
		return Layouts.COTTAGE.plan(g, site, MaterialLookup.NONE, new ArrayList<>());
	}

	static void assertPasses(Layout l, String what) {
		List<Problem> problems = BuildingChecks.of(l).check(l.grid());
		if (!problems.isEmpty()) fail(what + " fixes=" + l.fixes() + "\n" + problems + "\n" + GridDump.dump(l.grid()));
	}

	@Test
	void noAttachmentKeepsTheOldGrid() {
		// attach_kind 0 なら、ほかの付ける物の遺伝子があっても、前の版と同じ格子
		SplittableRandom r = new SplittableRandom(3);
		for (int i = 0; i < 300; i++) {
			Genome g = LayoutChecksTest.randomGenome(Layouts.COTTAGE.defaultSpec(), r).with("attach_kind", 0);
			Site site = LayoutChecksTest.randomSite(r);
			Genome old = g;
			for (String n : List.of("attach_kind", "attach_place", "attach_size", "attach_height", "attach_style", "attach_roof")) old = old.without(n);
			assertEquals(new HouseLayout().build(old, site).grid(), Layouts.COTTAGE.build(g, site).grid(), "#" + i);
		}
	}

	@Test
	void everyAttachmentAndPlacePassesTheChecks() {
		for (int kind = 1; kind <= 7; kind++) {
			for (int place = 0; place < 4; place++) {
				for (int size = 0; size < 3; size++) {
					for (int v = 0; v < 3; v++) {
						Genome g = house(Map.of("attach_kind", kind, "attach_place", place, "attach_size", size, "attach_height", v, "attach_style", v, "attach_roof", v));
						String what = "kind " + kind + " place " + place + " size " + size + " v " + v;
						HousePlan p = plan(g, BIG);
						assertNotNull(p.attach, what + "：広い敷地なら取らない");
						Layout l = Layouts.COTTAGE.build(g, BIG);
						assertPasses(l, what);
						if (p.tower()) {
							assertEquals(p.floors + 1, l.rooms().size(), what + "：塔の上の部屋");
							int[] b = p.towerBox();
							assertEquals(BuildingRole.LADDER, l.grid().role(p.attachLeft() ? b[0] + 1 : b[2] - 1, p.foundation + 1, (b[1] + b[3]) / 2), what);
						} else {
							// 庭の物は角にあり、本体のまわりと1マス空く
							int[] o = p.yardOrigin(), b = p.yardBox();
							int fw = b[2] - b[0] + 1, fd = b[3] - b[1] + 1;
							assertTrue(o[0] == 0 || o[0] + fw == BIG.width(), what);
							assertTrue(o[1] == 0 || o[1] + fd == BIG.depth(), what);
							int ex0 = p.x0() - p.leftExtent(), ex1 = ex0 + p.totalWidth() - 1, ez0 = p.z0() - p.backExtent(), ez1 = ez0 + p.totalDepth() - 1;
							boolean apartX = o[0] + fw + 1 <= ex0 || o[0] - ex1 >= 2;
							boolean apartZ = o[1] + fd + 1 <= ez0 || o[1] - ez1 >= 2;
							assertTrue(apartX || apartZ, what + " yard " + o[0] + "," + o[1] + " " + fw + "x" + fd + " house " + ex0 + ".." + ex1 + "," + ez0 + ".." + ez1);
						}
					}
				}
			}
		}
	}

	@Test
	void yardThingsAlsoPassTheirOwnChecks() {
		// 庭の物の部屋（あずまやの床など）は、その物の手前から地面を歩いて行く。物だけで組み立てた時の確かめが通る
		for (int kind = 2; kind <= 7; kind++) {
			for (int size = 0; size < 3; size++) {
				HousePlan p = plan(attached(kind, 0, size, 2), BIG);
				Layout l = p.yardLayout();
				assertNotNull(l);
				assertPasses(l, "kind " + kind + " size " + size);
			}
		}
	}

	@Test
	void towerRaisesTheHeightAndShrinksToFit() {
		HousePlan low = plan(attached(1, 0, 1, 0), BIG), high = plan(attached(1, 0, 1, 2), BIG);
		assertEquals(low.towerRoomY() + 4, high.towerRoomY(), "高い塔は上の部屋が4上");
		assertEquals(low.roofTopY(), low.towerRoomY(), "低い塔は屋根のてっぺんと同じ");
		// 高さが足りなければ、塔を低く → 取る
		Site justHouse = new Site(31, 31, low.houseHeight());
		HousePlan cut = plan(attached(1, 0, 1, 2), justHouse);
		assertNull(cut.attach, "本体の高さしか無ければ取る");
		HousePlan lowered = plan(attached(1, 0, 1, 2), new Site(31, 31, low.towerHeight()));
		assertNotNull(lowered.attach);
		assertEquals(0, lowered.attachHeight, "低くして入れる");
	}

	@Test
	void narrowSitesMoveThenShrinkThenDrop() {
		// とても広い所：本体は真ん中
		HousePlan wide = plan(attached(4, 0, 2, 1), new Site(48, 48, 30));
		assertEquals((48 - wide.totalWidth()) / 2, wide.x0() - wide.leftExtent());
		int tw = wide.totalWidth(), td = wide.totalDepth();
		int fw2 = wide.yardBox()[2] - wide.yardBox()[0] + 1;
		HousePlan small = plan(attached(4, 0, 0, 1), BIG);
		int fw0 = small.yardBox()[2] - small.yardBox()[0] + 1;
		assertTrue(fw0 < fw2);
		// 本体を反対の側へ寄せると入る敷地（奥行きは本体だけ。横で分ける）
		Site shift = new Site(tw + fw2 + 1, td + 1, 30);
		HousePlan moved = plan(attached(4, 0, 2, 1), shift);
		assertNotNull(moved.attach);
		assertEquals(2, moved.attachSize);
		assertTrue(moved.x0() - moved.leftExtent() > (shift.width() - moved.totalWidth()) / 2, "右へ寄せた");
		assertTrue(Layouts.COTTAGE.build(attached(4, 0, 2, 1), shift).fixes().contains("fit_site"));
		// もっと狭いと小さくする
		HousePlan smaller = plan(attached(4, 0, 2, 1), new Site(tw + fw0 + 1, td + 1, 30));
		assertNotNull(smaller.attach);
		assertEquals(0, smaller.attachSize, "いちばん小さいあずまやにする");
		// それでも入らなければ取る
		assertNull(plan(attached(4, 0, 2, 1), new Site(tw + 2, td + 1, 30)).attach);
		// 塔：幅が足りなければ小さく → 取る（ほかを縮める前に）
		HousePlan t = plan(attached(1, 0, 2, 0), BIG);
		HousePlan tSmall = plan(attached(1, 0, 2, 0), new Site(t.totalWidth() - 2, 31, 30));
		assertEquals(1, tSmall.attachSize);
		assertEquals(t.eaves, tSmall.eaves, "軒より先に塔を縮める");
	}

	@Test
	void towerMovesAwayFromWingsAndChimneys() {
		// 左の張り出し（真ん中）とぶつかる → 右前へ
		HousePlan wing = plan(house(Map.of("attach_kind", 1, "attach_place", 0, "attach_size", 2, "wing_count", 1, "wing1_side", 0, "wing1_size", 0)), BIG);
		assertNotNull(wing.attach);
		assertEquals(1, wing.attachPlace, "反対の側の同じ角");
		// 左の煙突（奥のはし）とぶつかる → 左前へ
		HousePlan chimney = plan(house(Map.of("attach_kind", 1, "attach_place", 2, "chimney", 1)), BIG);
		assertNotNull(chimney.attach);
		assertEquals(0, chimney.attachPlace, "同じ側の反対の角");
		// 両側の張り出しとぶつかれば取る
		HousePlan both = plan(house(Map.of("attach_kind", 1, "wing_count", 2, "wing1_side", 0, "wing2_side", 1, "wing1_size", 2, "wing2_size", 2)), BIG);
		assertNull(both.attach);
		// 窓は塔と共にする壁に出ない
		HousePlan t = plan(attached(1, 0, 2, 0), BIG);
		int[] b = t.towerBox();
		for (HousePlan.Window w : t.windows) {
			if (w.wall != HousePlan.Wall.LEFT) continue;
			assertTrue(w.end() < b[1] - t.z0() || w.along > b[3] - t.z0(), "窓 " + w.along);
		}
	}

	@Test
	void towerIsSolidWhereTheEavesWere() {
		// 塔の箱の中に、本体の屋根のマスが残らない（軒を切る）
		HousePlan p = plan(attached(1, 1, 2, 1), BIG);
		RoleGrid g = Layouts.COTTAGE.build(attached(1, 1, 2, 1), BIG).grid();
		int[] b = p.towerBox();
		for (int x = b[0] + 1; x <= b[2]; x++) {
			for (int z = b[1]; z <= b[3]; z++) {
				for (int y = p.ceilingY() + 1; y <= p.towerTopY(); y++) {
					BuildingRole r = (BuildingRole) g.role(x, y, z);
					assertNotEquals(BuildingRole.ROOF, r, x + "," + y + "," + z);
					assertNotEquals(BuildingRole.ROOF_EDGE, r, x + "," + y + "," + z);
				}
			}
		}
	}

	@Test
	void crossingCottageAndTowerGivesACottageWithATower() {
		// 案の種類の ID は、データの種類の ID（ak_blueprints:tower など）
		var cottage = new com.akf.blueprints.core.shared.gene.KindSpec("ak_blueprints:cottage", Layouts.COTTAGE.defaultSpec().genes());
		var tower = new com.akf.blueprints.core.shared.gene.KindSpec("ak_blueprints:tower", Layouts.TOWER.defaultSpec().genes());
		var well = new com.akf.blueprints.core.shared.gene.KindSpec("ak_blueprints:well", Layouts.WELL.defaultSpec().genes());
		NextGeneration next = new NextGeneration(NextGeneration.Settings.DEFAULT, com.akf.blueprints.core.evolve.Appearance.NONE,
				NextGeneration.Polish.NONE, Layouts.COTTAGE);
		Candidate house = new Candidate(cottage, cottage.defaults().with("width", 11));
		Candidate t = new Candidate(tower, tower.defaults().with("girth", 3).with("plan", 1).with("roof_shape", 1));
		for (List<Candidate> pair : List.of(List.of(house, t), List.of(t, house))) {
			var result = next.select(pair, Change.NORMAL, Set.of(), new SplittableRandom(1));
			Generation g = ((NextGeneration.Result.Made) result).generation();
			assertEquals(cottage.id(), g.get(0).kind().id(), "子は小屋");
			Genome first = g.get(0).genome();
			assertEquals(11, first.get("width", 0), "1つ目は小屋の親のまま");
			assertEquals(1, first.get("attach_kind", 0));
			assertEquals(0, first.get("attach_size", -1), "太さ 3 → 小");
			assertEquals(1, first.get("attach_style", -1), "角を落とした四角");
			assertEquals(2, first.get("attach_roof", -1), "平ら");
			assertEquals(house, g.parent());
		}
		// 付ける物を止めていれば、うつさない
		var locked = next.select(List.of(house, t), Change.NORMAL, Set.of(HouseLayout.ATTACHMENT), new SplittableRandom(1));
		assertEquals(0, ((NextGeneration.Result.Made) locked).generation().get(0).genome().get("attach_kind", -1));
		// 小屋以外の2つは掛け合わせない
		assertEquals(new NextGeneration.Result.Refused(NextGeneration.Refusal.KIND_MISMATCH),
				next.select(List.of(t, new Candidate(well, well.defaults())), Change.NORMAL, Set.of(), new SplittableRandom(1)));
		// 井戸を付けると、井戸の大きさ・縁・形・屋根を近い値にする
		Candidate w = new Candidate(well, well.defaults().with("size", 7).with("rim_height", 2).with("plan", 1).with("roof_shape", 2));
		Genome withWell = ((NextGeneration.Result.Made) next.select(List.of(house, w), Change.NORMAL, Set.of(), new SplittableRandom(1))).generation().get(0).genome();
		assertEquals(List.of(2, 2, 1, 1, 2), List.of(withWell.get("attach_kind", 0), withWell.get("attach_size", 0), withWell.get("attach_height", 0),
				withWell.get("attach_style", 0), withWell.get("attach_roof", 0)));
	}

	/** 鐘つき堂・茶室を庭に置ける（小屋・寺）。神社は鳥居・石灯籠（2026-12-20）。 */
	@Test
	void bellTowerAndTeaHouseGoInTheYard() {
		Layout plain = Layouts.COTTAGE.build(house(Map.of()), BIG);
		Layout bell = Layouts.COTTAGE.build(attached(10, 0, 1, 1), BIG);
		assertPasses(bell, "鐘つき堂");
		assertTrue(SmallKindsTest.count(bell.grid(), BuildingRole.DECOR_BELL) > 0, "庭に鐘");
		Layout tea = Layouts.COTTAGE.build(attached(11, 3, 1, 1), BIG);
		assertPasses(tea, "茶室");
		assertTrue(SmallKindsTest.count(tea.grid(), BuildingRole.DOOR_LOWER) > SmallKindsTest.count(plain.grid(), BuildingRole.DOOR_LOWER), "茶室の扉");

		Layout temple = Presets.TEMPLE.build(SmallKindsTest.with(Presets.TEMPLE, "attach_kind", 2, "attach_place", 1), BIG);
		assertPasses(temple, "寺の鐘つき堂");
		assertTrue(SmallKindsTest.count(temple.grid(), BuildingRole.DECOR_BELL) > 0, "寺の庭に鐘");
		Layout shrine = Presets.SHRINE.build(SmallKindsTest.with(Presets.SHRINE, "attach_kind", 1), BIG);
		assertPasses(shrine, "神社の鳥居");
		assertNotEquals(Presets.SHRINE.build(SmallKindsTest.with(Presets.SHRINE, "attach_kind", 0), BIG).grid(), shrine.grid(), "鳥居が建つ");
		// 掛け合わせ（同梱のデータの種類）：寺の案に鐘つき堂の案を付けられ、神社・宿には付けられない
		var defs = com.akf.blueprints.data.TestDefinitions.bundled().definitions();
		java.util.function.Function<String, com.akf.blueprints.data.KindDef> kind = id -> defs
				.kind(net.minecraft.resources.Identifier.fromNamespaceAndPath("ak_blueprints", id)).orElseThrow();
		var bellSpec = kind.apply("bell_tower_jp").spec();
		for (String host : List.of("temple", "shrine", "inn", "cottage")) {
			var k = kind.apply(host);
			boolean can = com.akf.blueprints.core.evolve.Graft.of(k.builder()).canGraft(k.spec(), bellSpec);
			assertEquals(host.equals("temple") || host.equals("cottage"), can, host);
		}
	}
}
