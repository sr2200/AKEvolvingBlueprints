package com.akf.blueprints.desk;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.evolve.Change;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.data.Definitions;
import com.akf.blueprints.data.KindDef;
import com.akf.blueprints.data.PaletteDef;
import com.akf.blueprints.data.TestDefinitions;
import com.akf.blueprints.desk.DeskState.Notice;
import com.akf.blueprints.item.BlueprintComponent;
import com.mojang.serialization.JsonOps;
import java.util.List;
import java.util.Optional;
import java.util.SplittableRandom;
import java.util.UUID;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** T23：机の記録と操作（design.md 2.6）。T37：案の数を設定にそろえる（R38）。選ぶ・次の世代へ・どれもいや・戻る・材料の組・種類・枠の設計図・設計図にする・保存。 */
class DeskStateTest {
	private static final Identifier COTTAGE = Identifier.fromNamespaceAndPath("ak_blueprints", "cottage");
	private static final Identifier TOWER = Identifier.fromNamespaceAndPath("ak_blueprints", "tower");
	private static final Identifier WELL = Identifier.fromNamespaceAndPath("ak_blueprints", "well");
	private static final Identifier PLAINS = Identifier.fromNamespaceAndPath("ak_blueprints", "plains");
	private static final Identifier DESERT = Identifier.fromNamespaceAndPath("ak_blueprints", "desert");

	private Definitions defs;
	private DeskState desk;
	private SplittableRandom random;

	@BeforeEach
	void setUp() {
		defs = TestDefinitions.bundled().definitions();
		desk = new DeskState();
		random = new SplittableRandom(5);
		desk.start(kind(COTTAGE), palette(PLAINS), random);
	}

	private KindDef kind(Identifier id) {
		return defs.kind(id).orElseThrow();
	}

	private PaletteDef palette(Identifier id) {
		return defs.palette(id).orElseThrow();
	}

	@Test
	void startMakesFirstGeneration() {
		DeskState.Snapshot s = desk.current();
		assertNotNull(s);
		assertEquals(DeskRules.settings().count(), s.candidates().size());
		assertEquals(0, s.generation());
		assertEquals(COTTAGE, s.kind());
		assertEquals(kind(COTTAGE).defaultSite(), desk.site());
		assertFalse(desk.canGoBack());
	}

	/** 見本の珍しい値（範囲の外の形の値）は、机の案で何世代たっても、作った設計図でも残る（段階7、2026-12-20）。材料は範囲に収める。 */
	@Test
	void sampleRareValuesSurviveGenerationsAndMaking() {
		Genome genes = kind(COTTAGE).spec().defaults().with("eaves", 3).with("wall", 999);
		BlueprintComponent sample = new BlueprintComponent(1, COTTAGE, PLAINS, genes, BlueprintComponent.SiteSize.of(desk.site()), "", Optional.empty(), 0,
				List.of(), true);
		desk.select(DeskRules.INPUT_SLOT, true);
		assertEquals(Optional.empty(), desk.next(defs, sample, random));
		for (int i = 0; i < 2; i++) {
			assertEquals(3, desk.current().candidates().getFirst().get("eaves", -1), "世代 " + desk.current().generation());
			desk.select(0, false);
			assertEquals(Optional.empty(), desk.next(defs, null, random));
		}
		assertEquals(3, desk.current().candidates().getFirst().get("eaves", -1), "2世代あと");
		BlueprintComponent made = desk.make(defs, 0, "", null).blueprint();
		assertEquals(3, made.genes().get("eaves", -1), "作った設計図");
		assertTrue(made.genes().get("wall", -1) < 999, "材料は範囲に収める");
	}

	@Test
	void selectTogglesPlusOne() {
		// 案の枠を押すと +1 と 0 を切りかえる（R78）。いくつでも選べ、選んだ順に並ぶ
		desk.select(0, false);
		desk.select(2, false);
		desk.select(3, false);
		assertEquals(List.of(0, 2, 3), desk.current().selected());
		assertEquals(1, desk.current().rating(2));
		desk.select(2, false);
		assertEquals(List.of(0, 3), desk.current().selected());
		assertEquals(0, desk.current().rating(2));
		desk.select(0, false);
		assertEquals(List.of(3), desk.current().selected());
		// 枠に設計図が無ければ、枠は選べない
		desk.select(DeskRules.INPUT_SLOT, false);
		assertEquals(List.of(3), desk.current().selected());
	}

	@Test
	void nextKeepsSelectedAndBackReturns() {
		DeskState.Snapshot before = desk.current();
		assertEquals(Optional.of(Notice.NO_SELECTION), desk.next(defs, null, random));
		desk.select(1, false);
		assertEquals(Optional.empty(), desk.next(defs, null, random));
		DeskState.Snapshot after = desk.current();
		assertEquals(1, after.generation());
		assertEquals(before.candidates().get(1), after.candidates().get(0), "the picked design stays in the first slot");
		assertEquals(List.of(), after.selected());
		assertTrue(desk.canGoBack());
		assertEquals(Optional.empty(), desk.back(defs));
		assertEquals(before.candidates(), desk.current().candidates());
		assertEquals(List.of(1), desk.current().selected(), "back restores how the designs were picked");
		assertEquals(Optional.of(Notice.NO_HISTORY), desk.back(defs));
	}

	@Test
	void firstReturnsToTheFirstGeneration() {
		assertEquals(Optional.of(Notice.NO_HISTORY), desk.first(defs));
		DeskState.Snapshot start = desk.current();
		desk.select(2, false);
		desk.next(defs, null, random);
		desk.reject(defs, random);
		desk.select(0, false);
		desk.next(defs, null, random);
		assertEquals(2, desk.current().generation());
		assertEquals(Optional.empty(), desk.first(defs));
		assertEquals(0, desk.current().generation());
		assertEquals(start.candidates(), desk.current().candidates());
		assertEquals(List.of(), desk.current().selected(), "first starts over: the picks are cleared");
		assertTrue(desk.current().ratingList().stream().allMatch(x -> x == 0), "first starts over: the ratings are cleared");
		assertFalse(desk.canGoBack(), "the later history is gone");
	}

	@Test
	void clearRemovesEveryRating() {
		desk.rate(1, 2);
		desk.rate(3, -1);
		desk.select(DeskRules.INPUT_SLOT, true);
		assertEquals(Optional.empty(), desk.clearRatings());
		assertTrue(desk.current().ratingList().stream().allMatch(x -> x == 0));
		assertEquals(List.of(), desk.current().selected());
	}

	@Test
	void crossTwoAndRejectAndAllLocked() {
		desk.select(0, false);
		desk.select(1, false);
		assertEquals(Optional.empty(), desk.next(defs, null, random));
		List<Genome> crossed = desk.current().candidates();
		assertEquals(Optional.empty(), desk.reject(defs, random));
		assertEquals(1, desk.current().generation(), "none of these does not count a generation");
		assertNotEquals(crossed, desk.current().candidates());
		desk.back(defs);
		assertEquals(crossed, desk.current().candidates());

		for (String g : desk.resolve(defs).orElseThrow().spec().groups()) desk.toggleLock(defs, g);
		desk.select(0, false);
		assertEquals(Optional.of(Notice.ALL_LOCKED), desk.next(defs, null, random));
		desk.toggleLock(defs, "roof");
		assertFalse(desk.locks().contains("roof"));
		desk.toggleLock(defs, "no_such_group");
		assertFalse(desk.locks().contains("no_such_group"));
	}

	@Test
	void lockedGroupStaysAndChangeIsKept() {
		desk.setChange(Change.LARGE);
		desk.toggleLock(defs, "roof");
		Genome parent = desk.current().candidates().get(0);
		desk.select(0, false);
		desk.next(defs, null, random);
		for (Genome g : desk.current().candidates()) {
			for (var gene : desk.resolve(defs).orElseThrow().spec().genesIn("roof")) {
				assertEquals(parent.get(gene.name(), -1), g.get(gene.name(), -1), gene.name());
			}
		}
		desk.back(defs);
		assertEquals(Change.LARGE, desk.change(), "back does not change the controls");
		assertTrue(desk.locks().contains("roof"));
	}

	/** T41：机で作った案は、壁と柱・梁・縁取りが同じ材料にならない（R44）。 */
	@Test
	void newCandidatesUseDistinctRoleMaterials() {
		for (int round = 0; round < 20; round++) {
			assertDistinctRoles("start");
			desk.select(0, false);
			desk.next(defs, null, random);
			assertDistinctRoles("next");
			desk.reject(defs, random);
			assertDistinctRoles("reject");
			desk.setPalette(defs, round % 2 == 0 ? DESERT : PLAINS);
			assertDistinctRoles("palette");
			desk.start(kind(round % 2 == 0 ? TOWER : COTTAGE), palette(round % 2 == 0 ? DESERT : PLAINS), random);
		}
	}

	private void assertDistinctRoles(String when) {
		DeskState.Resolved r = desk.resolve(defs).orElseThrow();
		List<Genome> all = desk.current().candidates();
		for (int i = 0; i < all.size(); i++) {
			Genome g = all.get(i);
			var lookup = r.palette().lookup().forGenome(g); // 色でしぼった候補（R63）
			if (when.equals("next") && i == 0) continue; // 選んだ案はそのまま残す
			String wall = lookup.material("wall", g.get("wall", 0));
			for (String other : List.of("frame", "trim_mat")) {
				String m = lookup.material(other, g.get(other, 0));
				boolean canDiffer = false;
				for (int k = 0; k < r.palette().count(other); k++) canDiffer |= !wall.equals(lookup.material(other, k));
				if (canDiffer) assertNotEquals(wall, m, when + " slot " + i + " " + other + " " + g);
			}
			int main = g.get("main_color", 0);
			if (main != 0) assertNotEquals(main, g.get("accent_color", 0), when + " slot " + i + " colors " + g);
		}
	}

	@Test
	void paletteChangeKeepsShape() {
		Genome before = desk.current().candidates().get(0);
		assertEquals(Optional.empty(), desk.setPalette(defs, DESERT));
		Genome after = desk.current().candidates().get(0);
		assertEquals(DESERT, desk.current().palette());
		for (var gene : desk.resolve(defs).orElseThrow().spec().genes()) {
			if (gene.group().equals("materials") && !com.akf.blueprints.core.layout.MaterialGenes.COLOR_GENES.contains(gene.name())) {
				assertTrue(after.get(gene.name(), -1) <= palette(DESERT).count(gene.name()) - 1, gene.name());
			} else {
				assertEquals(before.get(gene.name(), -1), after.get(gene.name(), -1), gene.name());
			}
		}
	}

	@Test
	void kindChangeStartsOver() {
		desk.select(0, false);
		desk.next(defs, null, random);
		desk.setSite(defs, 13, 13, 14);
		assertEquals(Optional.empty(), desk.setKind(defs, TOWER, random));
		assertEquals(TOWER, desk.current().kind());
		assertEquals(0, desk.current().generation());
		assertFalse(desk.canGoBack());
		assertEquals(kind(TOWER).defaultSite(), desk.site());
		assertEquals(PLAINS, desk.current().palette(), "the palette stays");
		assertEquals(Optional.of(Notice.NO_KIND), desk.setKind(defs, Identifier.fromNamespaceAndPath("x", "y"), random));
	}

	/** T55：種類のおすすめの様式（default_palette、R62）は、今の組がバイオームの組の時だけ使う。 */
	@Test
	void defaultPaletteOnlyReplacesBiomePalettes() {
		var kinds = TestDefinitions.read("kind");
		Identifier japanese = Identifier.fromNamespaceAndPath("ak_blueprints", "japanese");
		Identifier italian = Identifier.fromNamespaceAndPath("ak_blueprints", "italian");
		kinds.get(TOWER).getAsJsonObject().addProperty("default_palette", japanese.toString());
		Definitions d = TestDefinitions.build(kinds, TestDefinitions.read("palette"), TestDefinitions.read("material"), TestDefinitions.read("decoration"))
				.definitions();
		assertEquals(Optional.of(japanese), d.kind(TOWER).orElseThrow().defaultPalette());
		DeskState a = new DeskState();
		a.start(d.kind(COTTAGE).orElseThrow(), d.palette(PLAINS).orElseThrow(), random);
		a.setKind(d, TOWER, random);
		assertEquals(japanese, a.current().palette(), "バイオームの組なら、おすすめの様式にする");
		DeskState b = new DeskState();
		b.start(d.kind(COTTAGE).orElseThrow(), d.palette(italian).orElseThrow(), random);
		b.setKind(d, TOWER, random);
		assertEquals(italian, b.current().palette(), "様式を選んでいれば変えない");
		a.setKind(d, COTTAGE, random);
		assertEquals(japanese, a.current().palette(), "おすすめの無い種類では今の組のまま");
	}

	@Test
	void siteIsClampedToKind() {
		// 種類の max_site と設定の max_* の小さい方まで
		com.akf.blueprints.core.layout.Site max = DeskRules.maxSite(kind(COTTAGE));
		desk.setSite(defs, 999, 1, 999);
		assertEquals(max.width(), desk.site().width());
		assertEquals(5, desk.site().depth());
		assertEquals(max.height(), desk.site().height());
		// T46：「−」は種類の min_site まで（小屋は省いているので 5×5×8）
		desk.setSite(defs, 1, 1, 1);
		assertEquals(kind(COTTAGE).minSite(), desk.site());
	}

	@Test
	void newCandidatesFitTheGeneRangeToTheSite() {
		// T39・T45：机の既定の敷地（R48 で 11×11×12）では、前と同じ範囲（幅・奥行き 13 まで、3階まで）で案を作る
		assertEquals(new com.akf.blueprints.core.layout.Site(11, 11, 16), desk.site(), "小屋の既定の敷地");
		for (int i = 0; i < 30; i++) {
			desk.start(kind(COTTAGE), palette(PLAINS), random);
			desk.reject(defs, random);
			for (Genome g : desk.current().candidates()) {
				assertTrue(g.get("width", 0) <= 13 && g.get("depth", 0) <= 13 && g.get("floors", 0) <= 3, g.toString());
			}
		}
	}

	/** T34：枠ごとの生まれを保存して読み直すと同じ。前の版の机（生まれが無い）は「分からない」（R35）。 */
	@Test
	void originsAreSavedAndOldDesksAreUnknown() {
		assertEquals(com.akf.blueprints.core.evolve.Origin.WILD, desk.current().origin(0));
		desk.select(2, false);
		desk.next(defs, null, random);
		assertEquals(com.akf.blueprints.core.evolve.Origin.KEPT, desk.current().origin(0));
		DeskState.Saved saved = desk.save().orElseThrow();
		var json = DeskState.Saved.MAP_CODEC.codec().encodeStart(JsonOps.INSTANCE, saved).getOrThrow();
		DeskState.Saved back = DeskState.Saved.MAP_CODEC.codec().parse(JsonOps.INSTANCE, json).getOrThrow();
		assertEquals(saved.current().origins(), back.current().origins());
		json.getAsJsonObject().getAsJsonObject("current").remove("origins");
		DeskState.Saved old = DeskState.Saved.MAP_CODEC.codec().parse(JsonOps.INSTANCE, json).getOrThrow();
		DeskState loaded = new DeskState();
		loaded.load(old);
		assertEquals(com.akf.blueprints.core.evolve.Origin.UNKNOWN, loaded.current().origin(0));
		assertEquals(com.akf.blueprints.core.evolve.Origin.UNKNOWN, loaded.current().origin(99));
	}

	/** T72：評価を付けて次の世代へ。一番高い案が1枠目に残り、＋の案が並ぶ。−と 0 だけなら「どれも嫌」と同じ（世代は進まない）。 */
	@Test
	void ratingsDriveTheNextGeneration() {
		DeskState.Snapshot before = desk.current();
		desk.rate(1, 1);
		desk.rate(3, 2);
		desk.rate(4, -2);
		assertEquals(List.of(3, 1), desk.current().selected(), "higher rating first");
		assertEquals(-2, desk.current().rating(4));
		desk.rate(9, 2); // 枠の外は何もしない
		assertEquals(Optional.empty(), desk.next(defs, null, random));
		assertEquals(before.candidates().get(3), desk.current().candidates().get(0));
		assertEquals(1, desk.current().generation());
		assertTrue(desk.current().preference().isEmpty(), "the first generation is all wild: nothing to learn");
		// −だけ：親から作り直す。世代の数は進まない。テーマの枠の評価を覚える
		int themed = 1;
		while (desk.current().theme(themed).isEmpty()) themed++; // 野生の枠を飛ばす
		String theme = desk.current().theme(themed);
		desk.rate(themed, -1);
		assertEquals(Optional.empty(), desk.next(defs, null, random));
		assertEquals(1, desk.current().generation());
		assertTrue(desk.current().preference().groupWeight(theme) > 1, "minus still means: show me more of this");
		assertEquals(1, desk.current().preference().dry());
		assertFalse(desk.current().originList().contains(com.akf.blueprints.core.evolve.Origin.KEPT));
		// 0 だけでは進めない
		assertEquals(Optional.of(Notice.NO_SELECTION), desk.next(defs, null, random));
	}

	/** T73・T74：好みの記録は保存して読み直しても同じ、「戻る」で戻り、種類を変えると消える。どれも嫌は全部 −1。前の版の選んだ枠は +1。 */
	@Test
	void preferenceIsSavedRestoredAndCleared() {
		desk.rate(0, 2);
		desk.next(defs, null, random);
		desk.rate(1, -2);
		desk.rate(2, 1);
		desk.next(defs, null, random);
		var pref = desk.current().preference();
		var json = DeskState.Saved.MAP_CODEC.codec().encodeStart(JsonOps.INSTANCE, desk.save().orElseThrow()).getOrThrow();
		DeskState loaded = new DeskState();
		loaded.load(DeskState.Saved.MAP_CODEC.codec().parse(JsonOps.INSTANCE, json).getOrThrow());
		assertEquals(pref, loaded.current().preference());
		assertEquals(desk.current().themes(), loaded.current().themes());
		var older = desk.current();
		desk.reject(defs, random);
		assertEquals(List.of(-1, -1, -1, -1, -1, -1), desk.back(defs).isEmpty() ? desk.current().ratingList() : List.of());
		assertEquals(older.preference(), desk.current().preference(), "back restores the preference");
		desk.setKind(defs, TOWER, random);
		assertTrue(desk.current().preference().isEmpty(), "kind change clears");
		// 前の版の机：評価が無く、選んだ枠がある → +1
		DeskState.Snapshot old = new DeskState.Snapshot(COTTAGE, PLAINS, 0, older.candidates(), Optional.empty(), -1, List.of(2), List.of());
		assertEquals(1, old.rating(2));
		assertEquals(0, old.rating(1));
	}

	/** T70：机で作ったテーマの枠の案は、ほとんどが親と見た目が違う（変わらないまとまりは別のまとまりに切りかえる）。 */
	@Test
	void themedSlotsLookDifferentFromTheParent() {
		int themed = 0, same = 0;
		for (int gen = 0; gen < 25; gen++) {
			desk.rate(0, 1);
			desk.next(defs, null, random);
			DeskState.Snapshot s = desk.current();
			var r = desk.resolve(defs).orElseThrow();
			var look = new com.akf.blueprints.core.layout.LayoutAppearance(r.kind().builder(), desk.site(), r.palette().lookup());
			for (int i = 1; i < s.candidates().size(); i++) {
				if (s.theme(i).isEmpty()) continue;
				themed++;
				if (look.difference(s.parent().orElseThrow(), s.candidates().get(i)) == 0) same++;
			}
		}
		assertTrue(themed > 80, "themed " + themed);
		assertTrue(same * 10 < themed, same + " of " + themed + " themed designs look the same as the parent");
	}

	/** T56：机で色を選ぶと、全部の案と親がその色になり、突然変異で変わらず、保存して読み直しても残る（R63）。おまかせで外れる。 */
	@Test
	void chosenColorsStick() {
		desk.select(0, false);
		desk.next(defs, null, random);
		assertEquals(Optional.empty(), desk.setColor(defs, "main_color", 3));
		assertEquals(Optional.empty(), desk.setColor(defs, "accent_color", 3));
		for (Genome g : desk.current().candidates()) {
			assertEquals(3, g.get("main_color", 0));
			assertEquals(3, g.get("accent_color", 0), "両方選んだら同じでも動かさない");
		}
		assertEquals(3, desk.current().parent().orElseThrow().get("main_color", 0));
		desk.setColor(defs, "accent_color", 8);
		for (int round = 0; round < 10; round++) {
			desk.select(round % 4, false);
			desk.next(defs, null, random);
			desk.reject(defs, random);
			for (Genome g : desk.current().candidates()) {
				assertEquals(3, g.get("main_color", 0), "突然変異で変えない");
				assertEquals(8, g.get("accent_color", 0));
			}
		}
		var json = DeskState.Saved.MAP_CODEC.codec().encodeStart(JsonOps.INSTANCE, desk.save().orElseThrow()).getOrThrow();
		DeskState loaded = new DeskState();
		loaded.load(DeskState.Saved.MAP_CODEC.codec().parse(JsonOps.INSTANCE, json).getOrThrow());
		assertEquals(java.util.Map.of("main_color", 3, "accent_color", 8), loaded.fixedColors());
		loaded.setColor(defs, "main_color", 0);
		assertEquals(java.util.Map.of("accent_color", 8), loaded.fixedColors(), "おまかせで外れる");
		for (Genome g : loaded.current().candidates()) assertEquals(0, g.get("main_color", -1));
		json.getAsJsonObject().remove("fixed_colors");
		DeskState old = new DeskState();
		old.load(DeskState.Saved.MAP_CODEC.codec().parse(JsonOps.INSTANCE, json).getOrThrow());
		assertTrue(old.fixedColors().isEmpty(), "前の版の机は選んでいない");
	}

	/** T67：屋根の形を決めると、全部の案と親がその形になり、後の世代でも変わらず、保存しても残る。おまかせ（-1）で外れる（R72）。 */
	@Test
	void chosenRoofSticks() {
		desk.select(0, false);
		desk.next(defs, null, random);
		assertEquals(Optional.empty(), desk.setColor(defs, DeskState.ROOF_SHAPE, 5));
		for (Genome g : desk.current().candidates()) assertEquals(5, g.get("roof_shape", 0));
		assertEquals(5, desk.current().parent().orElseThrow().get("roof_shape", 0));
		for (int round = 0; round < 10; round++) {
			desk.select(round % 4, false);
			desk.select((round + 1) % 4, false);
			desk.next(defs, null, random);
			desk.reject(defs, random);
			for (Genome g : desk.current().candidates()) assertEquals(5, g.get("roof_shape", 0), "掛け合わせ・突然変異・野生の案でも変えない");
		}
		var json = DeskState.Saved.MAP_CODEC.codec().encodeStart(JsonOps.INSTANCE, desk.save().orElseThrow()).getOrThrow();
		DeskState loaded = new DeskState();
		loaded.load(DeskState.Saved.MAP_CODEC.codec().parse(JsonOps.INSTANCE, json).getOrThrow());
		assertEquals(java.util.Map.of("roof_shape", 5), loaded.fixedColors());
		loaded.setColor(defs, DeskState.ROOF_SHAPE, -1);
		assertTrue(loaded.fixedColors().isEmpty(), "おまかせで外れる");
	}

	/** T66：種類を変えると、止めるの印と決めた屋根の形・色が外れる（R66）。 */
	@Test
	void changingKindClearsLocksAndRoof() {
		desk.toggleLock(defs, "roof");
		desk.toggleLock(defs, "shape");
		desk.setColor(defs, DeskState.ROOF_SHAPE, 2);
		desk.setColor(defs, "main_color", 4);
		assertEquals(Optional.empty(), desk.setKind(defs, TOWER, random));
		assertTrue(desk.locks().isEmpty(), "止めるの印は外れる");
		assertTrue(desk.fixedColors().isEmpty(), "屋根の形も色も外れる");
	}

	/** T45：前に保存した机の敷地は、既定が変わっても変わらない（R48）。 */
	@Test
	void savedDeskKeepsItsSite() {
		desk.setSite(defs, 9, 9, 12);
		DeskState.Saved saved = desk.save().orElseThrow();
		DeskState loaded = new DeskState();
		loaded.load(saved);
		assertEquals(new com.akf.blueprints.core.layout.Site(9, 9, 12), loaded.site());
		loaded.setKind(defs, TOWER, random);
		loaded.setKind(defs, COTTAGE, random);
		assertEquals(new com.akf.blueprints.core.layout.Site(11, 11, 16), loaded.site(), "種類を変えると新しい既定");
	}

	@Test
	void makeUsesGivenCandidate() {
		// T75：送った番号の案を使い、評価は見ない（R81）。案の外の番号は断る
		assertEquals(Notice.NOT_CANDIDATE, desk.make(defs, -1, "x", null).notice());
		assertEquals(Notice.NOT_CANDIDATE, desk.make(defs, desk.current().candidates().size(), "x", null).notice());
		assertEquals(Notice.NOT_CANDIDATE, desk.make(defs, DeskRules.INPUT_SLOT, "x", null).notice());
		desk.select(0, false);
		BlueprintComponent.Author author = new BlueprintComponent.Author(UUID.randomUUID(), "Alex");
		DeskState.Result r = desk.make(defs, 2, "  My house  ", author);
		assertNull(r.notice());
		BlueprintComponent bp = r.blueprint();
		assertEquals(COTTAGE, bp.kind());
		assertEquals(PLAINS, bp.palette());
		assertEquals(desk.current().candidates().get(2), bp.genes());
		assertEquals("My house", bp.name());
		assertEquals(desk.site().width(), bp.site().width());
		assertEquals(Optional.of(author), bp.author());
		assertEquals("a".repeat(DeskRules.NAME_LIMIT), desk.make(defs, 2, "a".repeat(80), null).blueprint().name());
	}

	@Test
	void inputBlueprintAsFirstParent() {
		Genome tower = palette(DESERT).specFor(kind(TOWER).spec()).random(new SplittableRandom(9));
		BlueprintComponent input = new BlueprintComponent(BlueprintComponent.DATA_VERSION, TOWER, DESERT, tower, new BlueprintComponent.SiteSize(11, 11, 24),
				"Lookout", Optional.of(new BlueprintComponent.Author(UUID.randomUUID(), "Sam")), 7,
				List.of(new BlueprintComponent.Parent("Old", "Kim"), new BlueprintComponent.Parent("Older", "Lee")), false);
		desk.select(DeskRules.INPUT_SLOT, true);
		assertEquals(Optional.empty(), desk.next(defs, input, random));
		assertEquals(TOWER, desk.current().kind());
		assertEquals(DESERT, desk.current().palette());
		assertEquals(8, desk.current().generation(), "the larger generation plus one");
		assertEquals(tower, desk.current().candidates().get(0));
		assertEquals(11, desk.site().width());
		assertEquals(List.of(new BlueprintComponent.Parent("Lookout", "Sam"), new BlueprintComponent.Parent("Old", "Kim")), desk.lineage());

		// 種類の違う案と枠の設計図は掛け合わせられない（どちらも小屋でない組。T50）
		desk.setKind(defs, WELL, random);
		desk.select(0, false);
		desk.select(DeskRules.INPUT_SLOT, true);
		assertEquals(Optional.of(Notice.KIND_MISMATCH), desk.next(defs, input, random));
		// 枠が空になったら、その選びは外れる
		desk.inputRemoved();
		assertEquals(List.of(0), desk.current().selected());
	}

	@Test
	void cottageAndTowerMakeAHouseWithATower() {
		// T50：小屋と付けられる種類（塔）を掛け合わせると、子は小屋で、付ける物が塔になる。どちらを先に選んでも同じ
		Genome tower = palette(DESERT).specFor(kind(TOWER).spec()).defaults().with("girth", 7).with("plan", 2).with("roof_shape", 3);
		BlueprintComponent input = new BlueprintComponent(BlueprintComponent.DATA_VERSION, TOWER, DESERT, tower, new BlueprintComponent.SiteSize(11, 11, 24),
				"Lookout", Optional.empty(), 3, List.of(), false);
		for (boolean inputFirst : List.of(true, false)) {
			setUp();
			Genome house = desk.current().candidates().get(0);
			if (inputFirst) desk.select(DeskRules.INPUT_SLOT, true);
			desk.select(0, false);
			if (!inputFirst) desk.select(DeskRules.INPUT_SLOT, true);
			assertEquals(Optional.empty(), desk.next(defs, input, random));
			assertEquals(COTTAGE, desk.current().kind(), "子は小屋");
			assertEquals(PLAINS, desk.current().palette(), "小屋の材料の組");
			List<Genome> cs = desk.current().candidates();
			Genome first = cs.get(0);
			assertEquals(1, first.get("attach_kind", 0), "塔");
			assertEquals(2, first.get("attach_size", 0), "太さ 7 → 大");
			assertEquals(2, first.get("attach_style", 0), "八角");
			assertEquals(1, first.get("attach_roof", 0), "ドーム");
			assertEquals(house.get("width", -1), first.get("width", -2), "1つ目は小屋の親のまま");
			for (int i = 0; i < cs.size() - 1; i++) {
				if (desk.current().wildSlot() != i) assertEquals(1, cs.get(i).get("attach_kind", 0), "枠 " + i);
			}
		}

		// 付ける物のまとまりを止めていれば、うつさない
		setUp();
		desk.toggleLock(defs, com.akf.blueprints.core.layout.HouseLayout.ATTACHMENT);
		Genome house = desk.current().candidates().get(0);
		desk.select(0, false);
		desk.select(DeskRules.INPUT_SLOT, true);
		assertEquals(Optional.empty(), desk.next(defs, input, random));
		assertEquals(house.get("attach_kind", 0), desk.current().candidates().get(0).get("attach_kind", -1));
	}

	@Test
	void remapMaterialsById() {
		PaletteDef from = palette(PLAINS);
		PaletteDef to = palette(DESERT);
		for (String gene : List.of("wall", "frame", "roof_mat", "floor", "glass", "accent")) {
			for (int i = 0; i < from.count(gene); i++) {
				Genome g = DeskState.remapMaterials(Genome.EMPTY.with(gene, i), from, to);
				Identifier id = from.material(gene, i).id();
				int j = g.get(gene, -1);
				boolean inTarget = to.roles().get(gene).stream().anyMatch(m -> m.id().equals(id));
				if (inTarget) assertEquals(id, to.material(gene, j).id(), gene + " " + i);
				else assertEquals(i, j, "kept when the target has no such material");
			}
		}
	}

	@Test
	void fitCountFollowsTheSetting() {
		com.akf.blueprints.config.ModConfig config = com.akf.blueprints.config.ModConfig.get();
		int saved = config.candidateCount;
		try {
			// 4案の世代を作ってから、設定を 9 に：開くと 9案になり、今の案・番号・選び方は残る
			config.candidateCount = 4;
			desk.select(0, false);
			desk.next(defs, null, random);
			desk.select(2, false);
			DeskState.Snapshot before = desk.current();
			assertEquals(4, before.candidates().size());
			assertFalse(desk.fitCount(defs, random), "same count: nothing to do");

			config.candidateCount = 9;
			assertTrue(desk.fitCount(defs, random));
			DeskState.Snapshot nine = desk.current();
			assertEquals(9, nine.candidates().size());
			assertEquals(before.candidates(), nine.candidates().subList(0, 4));
			assertEquals(before.generation(), nine.generation());
			assertEquals(before.parent(), nine.parent());
			assertEquals(List.of(2), nine.selected());
			assertTrue(desk.canGoBack(), "history is kept");

			// 9 から 4 へ：選んだ案は残り、選び方は新しい番号になる
			desk.select(2, false);
			desk.select(7, false);
			Genome chosen = nine.candidates().get(7);
			config.candidateCount = 4;
			assertTrue(desk.fitCount(defs, random));
			DeskState.Snapshot four = desk.current();
			assertEquals(4, four.candidates().size());
			assertEquals(nine.candidates().subList(0, 3), four.candidates().subList(0, 3));
			assertEquals(chosen, four.candidates().get(3));
			assertEquals(List.of(3), four.selected());
		} finally {
			config.candidateCount = saved;
		}
	}

	@Test
	void saveAndLoad() {
		desk.select(0, false);
		desk.next(defs, null, random);
		desk.toggleLock(defs, "shape");
		desk.setChange(Change.SMALL);
		desk.select(3, false);
		DeskState.Saved saved = desk.save().orElseThrow();
		var json = DeskState.Saved.MAP_CODEC.codec().encodeStart(JsonOps.INSTANCE, saved).getOrThrow();
		DeskState.Saved read = DeskState.Saved.MAP_CODEC.codec().parse(JsonOps.INSTANCE, json).getOrThrow();
		assertEquals(saved, read);
		DeskState copy = new DeskState();
		copy.load(read);
		assertEquals(desk.current(), copy.current());
		assertEquals(desk.site(), copy.site());
		assertEquals(desk.locks(), copy.locks());
		assertEquals(Change.SMALL, copy.change());
		assertTrue(copy.canGoBack());
		assertTrue(json.toString().contains("\"site_limit\""), json.toString());
		assertTrue(json.toString().contains("\"mutation_strength\""), json.toString());
	}

	/** T79：使う材料（R84）を選ぶと今の案に効き、保存しても残り、設計図にも写る。種類を変えても残る。正しくない物と 17 個目は断る。 */
	@Test
	void materialPicksStick() {
		Identifier oak = Identifier.fromNamespaceAndPath("ak_blueprints", "oak");
		Identifier glass = Identifier.fromNamespaceAndPath("ak_blueprints", "glass");
		assertEquals(Optional.empty(), desk.setPick(defs, "wall", oak, true));
		assertEquals(Optional.empty(), desk.setPick(defs, "door", oak, true));
		assertEquals(Optional.empty(), desk.setPick(defs, "wall", glass, true));
		assertEquals(java.util.List.of(oak), desk.materialPicks().get("wall"));
		assertFalse(desk.materialPicks().picks().containsKey("door"));
		var r = desk.resolve(defs).orElseThrow();
		for (int i = 0; i < r.palette().count("wall"); i++) assertEquals(oak, r.palette().material("wall", i).id());
		assertEquals(desk.materialPicks(), desk.make(defs, 0, "", null).blueprint().materialPicks(), "設計図に写る");

		var json = DeskState.Saved.MAP_CODEC.codec().encodeStart(JsonOps.INSTANCE, desk.save().orElseThrow()).getOrThrow();
		DeskState loaded = new DeskState();
		loaded.load(DeskState.Saved.MAP_CODEC.codec().parse(JsonOps.INSTANCE, json).getOrThrow());
		assertEquals(desk.materialPicks(), loaded.materialPicks());
		json.getAsJsonObject().remove("material_picks");
		DeskState old = new DeskState();
		old.load(DeskState.Saved.MAP_CODEC.codec().parse(JsonOps.INSTANCE, json).getOrThrow());
		assertTrue(old.materialPicks().isEmpty(), "前の版の机は選んでいない");

		desk.setKind(defs, TOWER, random);
		assertEquals(java.util.List.of(oak), desk.materialPicks().get("wall"), "種類を変えても残る");
		desk.select(0, false);
		assertEquals(Optional.empty(), desk.next(defs, null, random));
		var r2 = desk.resolve(defs).orElseThrow();
		for (int i = 0; i < r2.palette().count("wall"); i++) assertEquals(oak, r2.palette().material("wall", i).id());

		var pickable = defs.materials().values().stream().filter(com.akf.blueprints.data.MaterialPicks::pickable).map(m -> m.id()).toList();
		for (int i = 0; i < com.akf.blueprints.data.MaterialPicks.LIMIT; i++) desk.setPick(defs, "floor", pickable.get(i), true);
		assertEquals(Optional.of(DeskState.Notice.PICK_LIMIT), desk.setPick(defs, "floor", pickable.get(com.akf.blueprints.data.MaterialPicks.LIMIT), true));
		assertEquals(Optional.empty(), desk.clearPicks(defs, "floor"));
		assertTrue(desk.materialPicks().get("floor").isEmpty());
		desk.setPick(defs, "wall", oak, false);
		assertTrue(desk.materialPicks().isEmpty());
	}

	/** T86：使わない材料（R89）を選ぶと今の案から外れ、保存しても残り、設計図にも写る。正しくない物と 65 個目は断る。 */
	@Test
	void avoidedMaterialsStick() {
		var r0 = desk.resolve(defs).orElseThrow();
		Identifier first = r0.palette().material("wall", 0).id();
		Identifier glass = Identifier.fromNamespaceAndPath("ak_blueprints", "glass");
		assertEquals(Optional.empty(), desk.setAvoid(defs, "wall", first, true));
		assertEquals(Optional.empty(), desk.setAvoid(defs, "door", first, true));
		assertEquals(Optional.empty(), desk.setAvoid(defs, "wall", glass, true));
		assertEquals(java.util.List.of(first), desk.materialPicks().avoided("wall"));
		var r = desk.resolve(defs).orElseThrow();
		boolean any = false;
		for (int i = 0; i < r0.palette().count("wall"); i++) any |= !r0.palette().material("wall", i).id().equals(first);
		if (any) for (int i = 0; i < r.palette().count("wall"); i++) assertNotEquals(first, r.palette().material("wall", i).id());
		assertEquals(desk.materialPicks(), desk.make(defs, 0, "", null).blueprint().materialPicks(), "設計図に写る");

		var json = DeskState.Saved.MAP_CODEC.codec().encodeStart(JsonOps.INSTANCE, desk.save().orElseThrow()).getOrThrow();
		DeskState loaded = new DeskState();
		loaded.load(DeskState.Saved.MAP_CODEC.codec().parse(JsonOps.INSTANCE, json).getOrThrow());
		assertEquals(desk.materialPicks(), loaded.materialPicks());

		var pickable = defs.materials().values().stream().filter(com.akf.blueprints.data.MaterialPicks::pickable).map(m -> m.id()).toList();
		int limit = com.akf.blueprints.data.MaterialPicks.AVOID_LIMIT;
		if (pickable.size() > limit) {
			for (int i = 0; i < limit; i++) desk.setAvoid(defs, "floor", pickable.get(i), true);
			assertEquals(limit, desk.materialPicks().avoided("floor").size());
			assertEquals(Optional.of(DeskState.Notice.AVOID_LIMIT), desk.setAvoid(defs, "floor", pickable.get(limit), true));
		}
		assertEquals(Optional.empty(), desk.clearPicks(defs, "floor"));
		assertTrue(desk.materialPicks().avoided("floor").isEmpty());
		desk.setAvoid(defs, "wall", first, false);
		assertTrue(desk.materialPicks().isEmpty());
	}

	// ---- T101・T104 「形」のタブ（R103・R106・R107） ----

	/** T104：階の数を選ぶと、全部の案と親がその階の数になり、後の世代でも変わらない。幅は変わりうる。保存しても残る。おまかせで外れる。 */
	@Test
	void chosenFloorsStickButWidthStillMoves() {
		desk.select(0, false);
		desk.next(defs, null, random);
		assertEquals(Optional.empty(), desk.setShape(defs, ShapeColumns.FLOORS, 2));
		for (Genome g : desk.current().candidates()) assertEquals(2, g.get("floors", 0));
		assertEquals(2, desk.current().parent().orElseThrow().get("floors", 0));
		java.util.Set<Integer> widths = new java.util.HashSet<>();
		for (int round = 0; round < 12; round++) {
			desk.select(round % 4, false);
			desk.select((round + 1) % 4, false);
			desk.next(defs, null, random);
			desk.reject(defs, random);
			for (Genome g : desk.current().candidates()) {
				assertEquals(2, g.get("floors", 0), "掛け合わせ・突然変異・野生の案でも変えない");
				widths.add(g.get("width", 0));
			}
		}
		assertTrue(widths.size() > 1, "幅は変わりうる");
		var json = DeskState.Saved.MAP_CODEC.codec().encodeStart(JsonOps.INSTANCE, desk.save().orElseThrow()).getOrThrow();
		DeskState loaded = new DeskState();
		loaded.load(DeskState.Saved.MAP_CODEC.codec().parse(JsonOps.INSTANCE, json).getOrThrow());
		assertEquals(java.util.Map.of("floors", 2), loaded.fixedShape());
		loaded.setShape(defs, ShapeColumns.FLOORS, -1);
		assertTrue(loaded.fixedShape().isEmpty(), "おまかせで外れる");
	}

	/** T104：大きさ・煙突・ポーチは範囲の中。種類を変えると外れる。前の版の保存データ（fixed_shape が無い）も読める。 */
	@Test
	void sizeChimneyAndPorchStayInTheirRanges() {
		desk.setShape(defs, ShapeColumns.SIZE, 0);
		desk.setShape(defs, ShapeColumns.CHIMNEY, 0);
		desk.setShape(defs, ShapeColumns.PORCH, 1);
		var spec = kind(COTTAGE).fitToSite(kind(COTTAGE).spec(), desk.site());
		int wMin = spec.gene("width").orElseThrow().min(), wMax = spec.gene("width").orElseThrow().max();
		int third = Math.max(1, (wMax - wMin + 1 + 2) / 3);
		for (int round = 0; round < 6; round++) {
			desk.select(0, false);
			desk.next(defs, null, random);
			for (Genome g : desk.current().candidates()) {
				assertTrue(g.get("width", 0) < wMin + third, "小さい：下の3分の1");
				assertEquals(0, g.get("chimney", 0));
				assertTrue(g.get("porch", 0) >= 1);
			}
		}
		assertEquals(Optional.empty(), desk.setKind(defs, TOWER, random));
		assertTrue(desk.fixedShape().isEmpty(), "種類を変えると外れる");
		var json = DeskState.Saved.MAP_CODEC.codec().encodeStart(JsonOps.INSTANCE, desk.save().orElseThrow()).getOrThrow().getAsJsonObject();
		json.remove("fixed_shape");
		DeskState old = new DeskState();
		old.load(DeskState.Saved.MAP_CODEC.codec().parse(JsonOps.INSTANCE, json).getOrThrow());
		assertTrue(old.fixedShape().isEmpty());
	}

	/** T104：敷地を低くすると、選んだ階の数は範囲の端に寄る。学校のように値が1つの列は選べない。 */
	@Test
	void lowSiteMovesFloorsToTheEdgeAndFixedColumnsAreOff() {
		desk.setSite(defs, 15, 15, 8);
		desk.setShape(defs, ShapeColumns.FLOORS, 4);
		var fitted = kind(COTTAGE).fitToSite(kind(COTTAGE).spec(), desk.site());
		int top = fitted.gene("floors").orElseThrow().max();
		assertTrue(top < 4);
		for (Genome g : desk.current().candidates()) assertEquals(top, g.get("floors", 0));
		assertTrue(ShapeColumns.values(defs.kind(Identifier.fromNamespaceAndPath("ak_blueprints", "school")).orElseThrow().spec(), ShapeColumns.FLOORS).isEmpty());
		assertTrue(ShapeColumns.values(kind(TOWER).spec(), ShapeColumns.PLAN_SHAPE).isEmpty(), "張り出しの無い種類");
	}

	/** T101：平面の形を選ぶと、形ごとに遺伝子が表のとおりにそろい、新しい案でも変わらない。張り出しの数は選べなくなる。 */
	@Test
	void planShapesSetTheWingGenes() {
		desk.setSite(defs, 25, 25, 20);
		java.util.Map<Integer, java.util.function.Predicate<Genome>> expect = java.util.Map.of(
				ShapeColumns.BOX, g -> g.get("wing_count", 0) == 0 && g.get("plan", 0) == 0,
				ShapeColumns.L, g -> g.get("wing_count", 0) == 1 && g.get("wing1_side", 0) <= 1 && g.get("wing1_pos", 0) >= 1 && g.get("wing1_height", 0) >= 1,
				ShapeColumns.T, g -> g.get("wing_count", 0) == 1 && g.get("wing1_side", 0) == 2 && g.get("wing1_pos", 0) == 0,
				ShapeColumns.U, g -> g.get("wing_count", 0) == 2 && g.get("wing1_pos", 0) == 1 && g.get("wing2_pos", 0) == 2 && g.get("wing2_side", 0) == 2
						&& g.get("wing1_height", 0) == g.get("wing2_height", 0),
				ShapeColumns.CROSS, g -> g.get("wing_count", 0) == 2 && g.get("wing1_side", 0) == 0 && g.get("wing2_side", 0) == 1,
				ShapeColumns.COURT, g -> g.get("plan", 0) == 1,
				ShapeColumns.FRONT_L, g -> g.get("wing_count", 0) == 1 && g.get("wing1_side", 0) == 3 && g.get("wing1_pos", 0) >= 1);
		for (var e : expect.entrySet()) {
			assertEquals(Optional.empty(), desk.setShape(defs, ShapeColumns.PLAN_SHAPE, e.getKey()));
			for (Genome g : desk.current().candidates()) assertTrue(e.getValue().test(g), "形 " + e.getKey() + " " + g);
			desk.select(0, false);
			desk.select(1, false);
			desk.next(defs, null, random);
			desk.reject(defs, random);
			for (Genome g : desk.current().candidates()) assertTrue(e.getValue().test(g), "新しい案でも 形 " + e.getKey() + " " + g);
		}
		desk.setShape(defs, ShapeColumns.WING_COUNT, 2);
		assertFalse(desk.fixedShape().containsKey(ShapeColumns.WING_COUNT), "平面の形を選んでいる時は張り出しの数を選べない");
	}

	// ---- T109 取り込み（R108〜R110、design.md 2.29） ----

	@Test
	void importPutsClampedCandidatesWithoutParent() {
		Genome wild = Genome.of(java.util.Map.of("width", 999, "floors", -5, "no_such_gene", 3));
		assertTrue(desk.importCandidates(defs, COTTAGE, PLAINS, 500, 3, 999, List.of(wild, desk.current().candidates().get(1)), "my house", random).isEmpty());
		DeskState.Snapshot s = desk.current();
		assertEquals(0, s.generation());
		assertTrue(s.parent().isEmpty(), "親は無い");
		assertEquals(DeskRules.settings().count(), s.candidates().size(), "机の案の数にそろえる");
		assertEquals(com.akf.blueprints.core.evolve.Origin.IMPORTED, s.origin(0));
		assertEquals(com.akf.blueprints.core.evolve.Origin.IMPORTED, s.origin(1));
		var spec = palette(PLAINS).specFor(kind(COTTAGE).spec());
		assertEquals(spec.gene("width").orElseThrow().max(), s.candidates().get(0).get("width", 0), "範囲に収める");
		assertEquals(spec.gene("floors").orElseThrow().min(), s.candidates().get(0).get("floors", 0));
		assertFalse(s.candidates().get(0).has("no_such_gene"));
		assertEquals(DeskRules.clampSite(kind(COTTAGE), 500, 3, 999), desk.site(), "敷地も上限に収める");
		assertEquals("my house.litematic", desk.lineage().getFirst().name());
		assertTrue(desk.canGoBack(), "同じ種類なら前の世代に戻れる（Q77）");
	}

	@Test
	void importOfAnotherKindClearsHistory() {
		desk.select(0, false);
		desk.next(defs, null, random);
		assertTrue(desk.canGoBack());
		Genome g = palette(PLAINS).specFor(kind(TOWER).spec()).defaults();
		assertTrue(desk.importCandidates(defs, TOWER, PLAINS, 9, 9, 20, List.of(g), "tower", random).isEmpty());
		assertEquals(TOWER, desk.current().kind());
		assertFalse(desk.canGoBack(), "違う種類なら記録は消える");
		// 無い種類・隠した種類は断る
		assertTrue(desk.importCandidates(defs, Identifier.fromNamespaceAndPath("ak_blueprints", "nothing"), PLAINS, 9, 9, 20, List.of(g), "x", random).isPresent());
		defs.kinds().stream().filter(KindDef::hidden).findFirst().ifPresent(hidden ->
				assertTrue(desk.importCandidates(defs, hidden.id(), PLAINS, 9, 9, 20, List.of(g), "x", random).isPresent(), hidden.id().toString()));
		assertEquals(TOWER, desk.current().kind());
	}
}
