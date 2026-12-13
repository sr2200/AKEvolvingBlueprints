package com.akf.blueprints.core.layout;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.layout.HousePlan.Side;
import com.akf.blueprints.core.layout.HousePlan.Wall;
import com.akf.blueprints.core.layout.HousePlan.Window;
import com.akf.blueprints.core.layout.HousePlan.Wing;
import com.akf.blueprints.core.layout.fix.AttachWings;
import com.akf.blueprints.core.layout.fix.ChimneyClear;
import com.akf.blueprints.core.layout.fix.DistinctMaterials;
import com.akf.blueprints.core.layout.fix.DoorFront;
import com.akf.blueprints.core.layout.fix.FitHeight;
import com.akf.blueprints.core.layout.fix.FitSite;
import com.akf.blueprints.core.layout.fix.FloorAccess;
import com.akf.blueprints.core.layout.fix.WindowSpacing;
import com.akf.blueprints.core.layout.fix.WindowsAvoid;
import com.akf.blueprints.core.layout.fix.WingRoofBelowBody;
import com.akf.blueprints.core.shared.gene.Genome;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** T6：小屋の直す決まりを1つずつ（R11）。 */
class HouseFixRulesTest {
	static final Site BIG = new Site(31, 31, 64);

	static HousePlan plan(Map<String, Integer> genes, Site site) {
		return HousePlan.fromGenome(Genome.of(genes), site, MaterialLookup.NONE);
	}

	@Test
	void tooWideShrinksEavesThenWingsThenTheBody() {
		HousePlan p = plan(Map.of("width", 13, "depth", 7, "eaves", 1, "wing_count", 1, "wing1_side", 0, "wing1_size", 2), new Site(16, 15, 20));
		assertEquals(1 + 13 + 5, p.totalWidth());
		assertTrue(new FitSite().apply(p));
		assertTrue(p.totalWidth() <= 16);
		assertEquals(0, p.eaves, "軒から縮める");
		assertEquals(13, p.width, "張り出しを縮めれば本体は縮めない");
		assertEquals(HousePlan.MIN_WING_EXT, p.wings.getFirst().ext);
		assertFalse(new FitSite().apply(p), "2回目は何も変えない");
	}

	/** T42：軒 2（R45）は、敷地が狭いと 1・0 に縮む。 */
	@Test
	void wideEavesShrinkOneByOne() {
		HousePlan p = plan(Map.of("width", 7, "depth", 7, "eaves", 2), new Site(10, 15, 20));
		assertEquals(2, p.eaves);
		assertEquals(11, p.totalWidth());
		assertTrue(new FitSite().apply(p));
		assertEquals(1, p.eaves, "1 だけ縮めれば入る");
		HousePlan q = plan(Map.of("width", 7, "depth", 7, "eaves", 2), new Site(8, 15, 20));
		new FitSite().apply(q);
		assertEquals(0, q.eaves);
		assertEquals(7, q.width, "軒を縮めれば本体は縮めない");
	}

	@Test
	void tooTallFlattensThePitchFirst() {
		HousePlan p = plan(Map.of("width", 13, "depth", 13, "floors", 3, "floor_height", 5, "roof_pitch", 1, "eaves", 0), new Site(15, 15, 20));
		assertTrue(p.totalHeight() > 20);
		assertTrue(new FitHeight().apply(p));
		assertTrue(p.totalHeight() <= 20);
		assertTrue(p.pitch > 1);
		assertEquals(3, p.floors, "傾きと階の高さで足りれば、階は減らさない");
	}

	@Test
	void aLooseWingIsPulledBackToTheBody() {
		HousePlan p = plan(Map.of("width", 7, "depth", 7), BIG);
		Wing w = new Wing(Side.LEFT, 3, 20, 9);
		p.wings.add(w);
		p.wings.add(new Wing(Side.LEFT, 3, 4, 0));
		assertTrue(new AttachWings().apply(p));
		assertEquals(1, p.wings.size(), "同じ側の2つ目は取る");
		assertEquals(7, w.len);
		assertEquals(0, w.offset);
	}

	@Test
	void wingRoofStaysBelowTheBodyRoof() {
		HousePlan one = plan(Map.of("floors", 1, "wing_count", 1, "wing1_size", 2), BIG);
		assertTrue(new WingRoofBelowBody().apply(one));
		assertEquals(0, one.wingRoofCap, "1階建てなら張り出しの屋根は平ら");
		HousePlan two = plan(Map.of("floors", 2, "floor_height", 3, "wing_count", 1), BIG);
		new WingRoofBelowBody().apply(two);
		assertEquals(3, two.wingRoofCap);
	}

	@Test
	void nothingInFrontOfTheDoor() {
		HousePlan p = plan(Map.of("width", 7, "planters", 1, "porch", 1), BIG);
		p.placeOpenings();
		assertTrue(p.planters.contains(p.doorAlong));
		assertTrue(new DoorFront().apply(p));
		assertFalse(p.planters.contains(p.doorAlong));
		for (int a = p.porchStart(); a < p.porchStart() + p.porchWidth(); a++) assertFalse(p.planters.contains(a), "ポーチの上に植え込みは無い");
		p.width = 5;
		p.doorPos = 2;
		new DoorFront().apply(p);
		assertEquals(3, p.doorAlong, "扉は角にしない");
	}

	@Test
	void windowsOverTheDoorMoveOrGo() {
		HousePlan p = plan(Map.of("width", 9, "depth", 7), BIG);
		p.windows.clear();
		Window onDoor = new Window(Wall.FRONT, 0, p.doorAlong, 1, 1);
		Window onCorner = new Window(Wall.BACK, 0, 0, 2, 1);
		p.windows.addAll(List.of(onDoor, onCorner));
		assertTrue(new WindowsAvoid().apply(p));
		assertNotEquals(p.doorAlong, onDoor.along);
		assertTrue(onDoor.along >= 1 && onDoor.along <= 7);
		assertEquals(1, onCorner.along);

		// a window right beside the door also moves away (not adjacent to the door)
		p.windows.clear();
		Window beside = new Window(Wall.FRONT, 0, p.doorAlong - 1, 1, 1);
		p.windows.add(beside);
		assertTrue(new WindowsAvoid().apply(p));
		assertTrue(p.windows.isEmpty() || Math.abs(beside.along - p.doorAlong) >= 2, "扉のすぐ横に窓を置かない");

		p.windows.clear();
		p.windows.addAll(List.of(new Window(Wall.LEFT, 0, 1, 1, 1), new Window(Wall.LEFT, 0, 2, 1, 1), new Window(Wall.LEFT, 0, 4, 1, 1)));
		assertTrue(new WindowSpacing().apply(p));
		assertEquals(List.of(1, 4), p.windows.stream().map(w -> w.along).toList());
	}

	/** T40：窓は列ごとにずれる。ずらせない時は、ふさがれた階だけ取る（R43）。 */
	@Test
	void windowColumnsMoveTogetherOrLoseOnlyTheBlockedFloor() {
		HousePlan p = plan(Map.of("width", 9, "depth", 5, "floors", 2), BIG);
		p.windows.clear();
		Window down = new Window(Wall.FRONT, 0, p.doorAlong, 1, 1);
		Window up = new Window(Wall.FRONT, 1, p.doorAlong, 1, 1);
		p.windows.addAll(List.of(down, up));
		assertTrue(new WindowsAvoid().apply(p));
		assertNotEquals(p.doorAlong, down.along, "扉の上の窓はずれる");
		assertEquals(down.along, up.along, "2階の窓もいっしょにずれる");

		// 西の壁（長さ 5）：1階ははしごが along 1 をふさぐ。ずらす先は along 3 の列と近すぎる
		p.stairs = false;
		assertTrue(p.ladderOn(0));
		p.windows.clear();
		Window ladder0 = new Window(Wall.LEFT, 0, 1, 1, 1), ladder1 = new Window(Wall.LEFT, 1, 1, 1, 1);
		Window other0 = new Window(Wall.LEFT, 0, 3, 1, 1), other1 = new Window(Wall.LEFT, 1, 3, 1, 1);
		p.windows.addAll(List.of(ladder0, ladder1, other0, other1));
		assertTrue(new WindowsAvoid().apply(p));
		assertEquals(List.of(ladder1, other0, other1), p.windows, "ふさがれた1階の窓だけ取る");
		assertEquals(1, ladder1.along, "2階の窓は列のまま");
		assertTrue(BuildingChecks.house().passes(p));

		// 近すぎる列は、全部の階で後の列を取る
		p.windows.clear();
		p.windows.addAll(List.of(new Window(Wall.BACK, 0, 1, 1, 1), new Window(Wall.BACK, 1, 2, 1, 1), new Window(Wall.BACK, 0, 2, 1, 1)));
		assertTrue(new WindowSpacing().apply(p));
		assertEquals(List.of(1), p.windows.stream().map(w -> w.along).toList());
	}

	@Test
	void windowColumnsCheckFindsAnOffsetWindow() {
		HousePlan p = plan(Map.of("width", 9, "depth", 7, "floors", 2), BIG);
		p.windows.clear();
		p.windows.addAll(List.of(new Window(Wall.BACK, 0, 2, 2, 1), new Window(Wall.BACK, 1, 3, 2, 1)));
		assertFalse(BuildingChecks.house().passes(p), "列からずれた窓");
		p.windows.get(1).along = 2;
		assertTrue(BuildingChecks.house().passes(p));
		p.windows.get(1).along = 5;
		assertTrue(BuildingChecks.house().passes(p), "重ならなければ別の列");
	}

	@Test
	void upperFloorsGetStairsOrALadder() {
		HousePlan wide = plan(Map.of("width", 9, "floors", 2, "floor_height", 3), BIG);
		new FloorAccess().apply(wide);
		assertTrue(wide.stairs);
		HousePlan narrow = plan(Map.of("width", 5, "floors", 2, "floor_height", 3), BIG);
		assertTrue(new FloorAccess().apply(narrow));
		assertFalse(narrow.stairs);
		assertTrue(narrow.ladderOn(0));

		HousePlan back = plan(Map.of("width", 9, "floors", 2, "floor_height", 3, "wing_count", 1, "wing1_side", 2, "wing1_size", 2), BIG);
		new AttachWings().apply(back);
		back.placeOpenings();
		Wing w = back.wings.getFirst();
		w.opening = 7;
		new FloorAccess().apply(back);
		assertTrue(back.stairs);
		assertTrue(w.opening <= back.width - 2 - back.floorHeight, "奥の張り出しの出入口は階段の下を避ける");
	}

	@Test
	void chimneyMovesAwayFromAWing() {
		HousePlan p = plan(Map.of("width", 9, "depth", 9, "chimney", 1, "wing_count", 1, "wing1_side", 0), BIG);
		new AttachWings().apply(p);
		p.placeOpenings();
		p.wings.getFirst().offset = 0;
		p.wings.getFirst().len = 4;
		assertTrue(new ChimneyClear().apply(p));
		assertEquals(Side.LEFT, p.chimney);
		assertEquals(7, p.chimneyAlong);
		p.wings.getFirst().len = 9;
		assertTrue(new ChimneyClear().apply(p));
		assertNull(p.chimney);
	}

	@Test
	void wallAndRoofAreNotTheSameMaterial() {
		List<String> walls = List.of("oak", "spruce");
		List<String> roofs = List.of("spruce", "dark_oak", "oak");
		MaterialLookup lookup = (gene, i) -> {
			List<String> l = gene.equals("wall") ? walls : roofs;
			return i >= 0 && i < l.size() ? l.get(i) : null;
		};
		HousePlan p = HousePlan.fromGenome(Genome.of(Map.of("wall", 1, "roof_mat", 0)), BIG, lookup);
		assertTrue(new DistinctMaterials().apply(p));
		assertEquals(1, p.materials.get("roof_mat"));
		HousePlan ok = HousePlan.fromGenome(Genome.of(Map.of("wall", 0, "roof_mat", 0)), BIG, lookup);
		assertFalse(new DistinctMaterials().apply(ok));
	}
}
