package com.akf.blueprints.core.evolve;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.evolve.NextGeneration.Refusal;
import com.akf.blueprints.core.evolve.NextGeneration.Result;
import com.akf.blueprints.core.evolve.NextGeneration.Settings;
import com.akf.blueprints.core.layout.LayoutAppearance;
import com.akf.blueprints.core.layout.LayoutBuilder;
import com.akf.blueprints.core.layout.Layouts;
import com.akf.blueprints.core.layout.MaterialLookup;
import com.akf.blueprints.core.layout.Site;
import com.akf.blueprints.core.shared.gene.GeneSpec;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.gene.KindSpec;
import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** T9：次の世代の案（R3・R7〜R10）。T37：案の数と見た目の違い（R38・R39）。 */
class NextGenerationTest {
	static final KindSpec COTTAGE = Layouts.COTTAGE.defaultSpec();
	static final KindSpec TOWER = Layouts.TOWER.defaultSpec();
	static final NextGeneration NO_WILD = new NextGeneration(new Settings(4, 0, 2, 20));
	static final NextGeneration DEFAULT = new NextGeneration(Settings.DEFAULT);
	static final int RUNS = 500;

	static Generation made(Result r) {
		return assertInstanceOf(Result.Made.class, r).generation();
	}

	static Refusal refused(Result r) {
		return assertInstanceOf(Result.Refused.class, r).reason();
	}

	static Candidate cottage(SplittableRandom r) {
		return new Candidate(COTTAGE, COTTAGE.random(r));
	}

	/** どの2つの違いも min 以上。 */
	static void assertDistinct(Generation g, int min) {
		for (int i = 0; i < g.size(); i++)
			for (int j = i + 1; j < g.size(); j++) {
				int d = NextGeneration.SIMILARITY.difference(COTTAGE, g.get(i).genome(), g.get(j).genome());
				assertTrue(d >= min, i + "," + j + " differ only by " + d);
			}
	}

	static void assertSameGroups(Genome a, Genome b, Set<String> groups) {
		for (GeneSpec s : COTTAGE.genes()) {
			if (groups.contains(s.group())) assertEquals(a.get(s.name(), 0), b.get(s.name(), 0), s.name());
		}
	}

	@Test
	void firstGenerationIsAllWildAndDistinct() {
		SplittableRandom r = new SplittableRandom(1);
		for (int i = 0; i < RUNS; i++) {
			Generation g = DEFAULT.first(COTTAGE, r);
			assertEquals(Settings.DEFAULT.count(), g.size());
			assertNull(g.parent());
			assertDistinct(g, 2);
		}
	}

	@Test
	void oneSelectedKeepsItInTheFirstSlot() {
		SplittableRandom r = new SplittableRandom(2);
		for (Change c : Change.values()) {
			for (int i = 0; i < RUNS; i++) {
				Candidate p = cottage(r);
				Generation g = made(NO_WILD.select(List.of(p), c, Set.of(), r));
				assertEquals(p, g.get(0));
				assertEquals(p, g.parent());
				assertEquals(-1, g.wildSlot());
				assertDistinct(g, 2);
			}
		}
	}

	@Test
	void twoSelectedGiveChildrenAndOneMutant() {
		SplittableRandom r = new SplittableRandom(3);
		for (int i = 0; i < RUNS; i++) {
			Candidate a = cottage(r), b = cottage(r);
			Generation g = made(NO_WILD.select(List.of(a, b), Change.SMALL, Set.of("roof"), r));
			assertEquals(a, g.parent());
			assertDistinct(g, 2);
			// 止めたまとまりは、どの案も1つ目の親のまま
			for (Candidate c : g.candidates()) assertSameGroups(a.genome(), c.genome(), Set.of("roof"));
		}
	}

	@Test
	void twoSelectedSplitCrossesAndBothMutants() {
		// T65（R65）：掛け合わせは案の数の半分（切り捨て。1つ以上）、残りは1つ目・2つ目を交互に変えた案。
		// 掛け合わせた子は、止めていないまとまりが2つ以上なら、どちらの親ともまとまりごと同じにならない
		assertEquals(2, NextGeneration.crossCount(4));
		assertEquals(3, NextGeneration.crossCount(6));
		assertEquals(4, NextGeneration.crossCount(9));
		assertEquals(1, NextGeneration.crossCount(2));
		SplittableRandom r = new SplittableRandom(31);
		for (int count : new int[] {4, 6, 9}) {
			NextGeneration gen = new NextGeneration(new Settings(count, 0, 2, 20));
			int crosses = NextGeneration.crossCount(count);
			for (int i = 0; i < RUNS; i++) {
				Candidate a = cottage(r), b = cottage(r);
				Generation g = made(gen.select(List.of(a, b), Change.NORMAL, Set.of(), r));
				for (int s = 0; s < count; s++) {
					Origin want = s < crosses ? Origin.CROSSED : (s - crosses) % 2 == 0 ? Origin.MUTATED : Origin.MUTATED_SECOND;
					assertEquals(want, g.origin(s), "count=" + count + " slot=" + s);
					if (s >= crosses) continue;
					Genome c = g.get(s).genome();
					boolean fromA = false, fromB = false;
					for (String group : COTTAGE.groups()) {
						boolean sameA = true, sameB = true;
						for (GeneSpec spec : COTTAGE.genesIn(group)) {
							int v = c.get(spec.name(), spec.defaultValue());
							sameA &= v == a.genome().get(spec.name(), spec.defaultValue());
							sameB &= v == b.genome().get(spec.name(), spec.defaultValue());
						}
						if (sameA && !sameB) fromA = true;
						if (sameB && !sameA) fromB = true;
					}
					// 似すぎの判定で作り直すので、親がまとまりごと同じ時もある。違うまとまりがあれば両方から
					if (!a.genome().equals(b.genome())) assertTrue(fromA || fromB, "どちらかの親から受け継ぐ");
				}
			}
		}
	}

	@Test
	void crossTakesFromBothParents() {
		// T65（R65）：Crossover.cross は、止めていないまとまりが2つ以上なら、両方の親から1つ以上受け継ぐ
		SplittableRandom r = new SplittableRandom(32);
		for (int i = 0; i < RUNS * 5; i++) {
			Genome a = cottage(r).genome(), b = cottage(r).genome();
			Genome c = com.akf.blueprints.core.shared.evolve.Crossover.cross(COTTAGE, a, b, Set.of(), r);
			int fromA = 0, fromB = 0;
			for (String group : COTTAGE.groups()) {
				boolean sameA = true;
				for (GeneSpec spec : COTTAGE.genesIn(group)) sameA &= c.get(spec.name(), spec.defaultValue()) == a.get(spec.name(), spec.defaultValue());
				boolean sameB = true;
				for (GeneSpec spec : COTTAGE.genesIn(group)) sameB &= c.get(spec.name(), spec.defaultValue()) == b.get(spec.name(), spec.defaultValue());
				if (sameA && !sameB) fromA++;
				if (sameB && !sameA) fromB++;
			}
			boolean allDiffer = COTTAGE.groups().stream().allMatch(group -> COTTAGE.genesIn(group).stream()
					.anyMatch(spec -> a.get(spec.name(), spec.defaultValue()) != b.get(spec.name(), spec.defaultValue())));
			if (allDiffer) assertTrue(fromA >= 1 && fromB >= 1, "a=" + fromA + " b=" + fromB);
		}
	}

	@Test
	void lockedGroupsStayInEveryCandidateEvenWild() {
		NextGeneration alwaysWild = new NextGeneration(new Settings(4, 1, 2, 20));
		SplittableRandom r = new SplittableRandom(4);
		Set<String> locked = Set.of("shape", "materials");
		for (int i = 0; i < RUNS; i++) {
			Candidate p = cottage(r);
			Generation g = made(alwaysWild.select(List.of(p), Change.LARGE, locked, r));
			assertTrue(g.wildSlot() >= 1, "残した案は野生にしない");
			for (Candidate c : g.candidates()) assertSameGroups(p.genome(), c.genome(), locked);
		}
	}

	@Test
	void wildChanceIsRoughlyTheSetting() {
		NextGeneration half = new NextGeneration(new Settings(4, 0.5, 2, 20));
		SplittableRandom r = new SplittableRandom(5);
		int wild = 0, runs = 2000;
		// 1つ選んだ時は、確率が 0 でなければ必ず1つ（R64）
		for (int i = 0; i < RUNS; i++) {
			Generation g = made(half.select(List.of(cottage(r)), Change.NORMAL, Set.of(), r));
			assertTrue(g.wildSlot() >= 1, "1つ選んだ時は必ず野生の案");
			assertEquals(Origin.WILD, g.origin(g.wildSlot()));
		}
		// 2つ選んだ時は確率で
		for (int i = 0; i < runs; i++) {
			if (made(half.select(List.of(cottage(r), cottage(r)), Change.NORMAL, Set.of(), r)).wildSlot() >= 0) wild++;
		}
		assertTrue(wild > runs * 0.45 && wild < runs * 0.55, "wild=" + wild);
		for (int i = 0; i < RUNS; i++) {
			assertEquals(-1, made(NO_WILD.select(List.of(cottage(r)), Change.NORMAL, Set.of(), r)).wildSlot(), "0 で切る");
		}
	}

	@Test
	void rejectDropsTheParentAndRebuildsFromIt() {
		SplittableRandom r = new SplittableRandom(6);
		for (int i = 0; i < RUNS; i++) {
			Candidate p = cottage(r);
			Generation g = made(NO_WILD.select(List.of(p), Change.SMALL, Set.of(), r));
			Generation again = made(NO_WILD.reject(g, Set.of("roof"), r));
			assertEquals(p, again.parent(), "親は覚えたまま（続けて「どれもいや」ができる）");
			for (Candidate c : again.candidates()) {
				assertNotEquals(p.genome(), c.genome(), "前の親は残さない");
				assertSameGroups(p.genome(), c.genome(), Set.of("roof"));
			}
			assertDistinct(again, 2);
		}
	}

	@Test
	void rejectOnTheFirstGenerationMakesNewWildCandidates() {
		SplittableRandom r = new SplittableRandom(7);
		Generation first = DEFAULT.first(COTTAGE, r);
		Generation again = made(DEFAULT.reject(first, Set.of("materials"), r));
		assertNull(again.parent());
		for (int i = 0; i < first.size(); i++) assertSameGroups(first.get(i).genome(), again.get(i).genome(), Set.of("materials"));
		assertDistinct(again, 2);
	}

	@Test
	void refusals() {
		SplittableRandom r = new SplittableRandom(8);
		Candidate a = cottage(r);
		Set<String> all = Set.copyOf(COTTAGE.groups());
		assertEquals(Refusal.NO_SELECTION, refused(DEFAULT.select(List.of(), Change.SMALL, Set.of(), r)));
		assertEquals(Refusal.TOO_MANY, refused(DEFAULT.select(List.of(a, a, a), Change.SMALL, Set.of(), r)));
		assertEquals(Refusal.ALL_LOCKED, refused(DEFAULT.select(List.of(a), Change.SMALL, all, r)));
		assertEquals(Refusal.ALL_LOCKED, refused(DEFAULT.reject(DEFAULT.first(COTTAGE, r), all, r)));
		Candidate tower = new Candidate(TOWER, TOWER.random(r));
		assertEquals(Refusal.KIND_MISMATCH, refused(DEFAULT.select(List.of(a, tower), Change.SMALL, Set.of(), r)));
		// 枠に入れた設計図だけを選べば、その種類の案になる
		Generation g = made(DEFAULT.select(List.of(tower), Change.SMALL, Set.of(), r));
		for (Candidate c : g.candidates()) assertEquals("tower", c.kind().id());
	}

	@Test
	void sameSeedGivesTheSameGeneration() {
		Candidate p = new Candidate(COTTAGE, COTTAGE.defaults());
		assertEquals(made(DEFAULT.select(List.of(p), Change.NORMAL, Set.of(), new SplittableRandom(9))),
				made(DEFAULT.select(List.of(p), Change.NORMAL, Set.of(), new SplittableRandom(9))));
	}

	@Test
	void backReturnsThePreviousGenerations() {
		SplittableRandom r = new SplittableRandom(10);
		History<Generation> history = new History<>(2);
		Generation g1 = DEFAULT.first(COTTAGE, r);
		history.push(g1);
		Generation g2 = made(DEFAULT.select(List.of(g1.get(2)), Change.SMALL, Set.of(), r));
		history.push(g2);
		Generation g3 = made(DEFAULT.select(List.of(g2.get(1)), Change.SMALL, Set.of(), r));
		history.push(g3);
		assertEquals(2, history.size(), "古いものから捨てる");
		assertEquals(g3, history.back().orElseThrow());
		assertEquals(g2, history.back().orElseThrow());
		assertFalse(history.canGoBack());
		assertTrue(history.back().isEmpty());

		// 最初へ：覚えている中でいちばん前に戻り、覚えは空になる
		history.push(g1);
		history.push(g2);
		history.push(g3);
		assertEquals(g2, history.first().orElseThrow(), "捨てたものより前には戻らない");
		assertFalse(history.canGoBack());
		assertTrue(history.first().isEmpty());

		History<Generation> none = new History<>(0);
		none.push(g1);
		assertFalse(none.canGoBack(), "0 なら戻れない");
		assertEquals(List.of(g2, g3), new History<>(2, List.of(g1, g2, g3)).entries());
	}

	@Test
	void changeIdsRoundTrip() {
		for (Change c : Change.values()) assertEquals(c, Change.byId(c.id()).orElseThrow());
		assertTrue(Change.byId("huge").isEmpty());
	}

	/** T37：案の数は設定のとおり（4・6・9）。 */
	@Test
	void countFollowsTheSettings() {
		SplittableRandom r = new SplittableRandom(70);
		for (int n : new int[] {4, 6, 9}) {
			NextGeneration ng = new NextGeneration(new Settings(n, 0.1, 2, 20));
			Generation first = ng.first(COTTAGE, r);
			assertEquals(n, first.size());
			assertEquals(n, made(ng.select(List.of(first.get(0)), Change.NORMAL, Set.of(), r)).size());
			assertEquals(n, made(ng.select(List.of(first.get(0), first.get(1)), Change.NORMAL, Set.of(), r)).size());
			assertEquals(n, made(ng.reject(first, Set.of(), r)).size());
		}
	}

	/** T37：見た目で比べると、「少し」「ふつう」でも親と同じ見た目の子がほとんど出ない（5% 未満）。 */
	@Test
	void childrenLookDifferentFromTheParent() {
		Site site = new Site(9, 9, 12);
		for (LayoutBuilder b : Layouts.all()) {
			KindSpec spec = b.defaultSpec();
			for (Change c : List.of(Change.SMALL, Change.NORMAL)) {
				SplittableRandom r = new SplittableRandom(71);
				LayoutAppearance look = new LayoutAppearance(b, site, MaterialLookup.NONE);
				NextGeneration ng = new NextGeneration(new Settings(6, 0, 2, 3, 20), look);
				int same = 0, total = 0;
				for (int i = 0; i < 100; i++) {
					Candidate p = new Candidate(spec, spec.random(r));
					Generation g = made(ng.select(List.of(p), c, Set.of(), r));
					for (int k = 1; k < g.size(); k++) {
						total++;
						if (look.difference(p.genome(), g.get(k).genome()) == 0) same++;
					}
				}
				assertTrue(same * 20 < total, b.id() + " " + c + ": " + same + " / " + total);
			}
		}
	}

	@Test
	void resizeAddsChildrenOfTheParentOrWildOnes() {
		SplittableRandom r = new SplittableRandom(21);
		NextGeneration four = new NextGeneration(new Settings(4, 0, 2, 20));
		NextGeneration nine = new NextGeneration(new Settings(9, 0, 2, 20));
		for (int i = 0; i < 100; i++) {
			// 親のいる世代：今の4案は残り、足した5案は親を変えた案（止めたまとまりは親のまま）
			Candidate p = cottage(r);
			Generation g = made(four.select(List.of(p), Change.NORMAL, Set.of(), r));
			NextGeneration.Resized grown = nine.resize(g, Change.NORMAL, Set.of("shape"), List.of(), r);
			assertEquals(9, grown.generation().size());
			assertEquals(g.candidates(), grown.generation().candidates().subList(0, 4));
			assertEquals(List.of(0, 1, 2, 3, -1, -1, -1, -1, -1), grown.from());
			assertEquals(p, grown.generation().parent());
			for (int k = 4; k < 9; k++) assertSameGroups(p.genome(), grown.generation().get(k).genome(), Set.of("shape"));
			assertDistinct(grown.generation(), 2);

			// 最初の世代：足すのは野生の案
			Generation first = four.first(COTTAGE, r);
			Generation firstNine = nine.resize(first, Change.NORMAL, Set.of(), List.of(), r).generation();
			assertEquals(9, firstNine.size());
			assertNull(firstNine.parent());
		}
	}

	@Test
	void resizeKeepsSelectedSlotsWhenShrinking() {
		SplittableRandom r = new SplittableRandom(22);
		NextGeneration nine = new NextGeneration(new Settings(9, 0, 2, 20));
		NextGeneration four = new NextGeneration(new Settings(4, 0, 2, 20));
		Generation g = nine.first(COTTAGE, r);
		NextGeneration.Resized shrunk = four.resize(g, Change.NORMAL, Set.of(), List.of(8, 5), r);
		assertEquals(List.of(0, 1, 5, 8), shrunk.from());
		assertEquals(List.of(g.get(0), g.get(1), g.get(5), g.get(8)), shrunk.generation().candidates());
		// 同じ数なら、そのまま
		assertEquals(g.candidates(), nine.resize(g, Change.NORMAL, Set.of(), List.of(), r).generation().candidates());
	}
}
