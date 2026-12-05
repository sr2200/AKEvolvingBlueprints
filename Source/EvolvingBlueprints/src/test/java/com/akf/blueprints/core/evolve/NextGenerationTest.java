package com.akf.blueprints.core.evolve;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.evolve.NextGeneration.Refusal;
import com.akf.blueprints.core.evolve.NextGeneration.Result;
import com.akf.blueprints.core.evolve.NextGeneration.Settings;
import com.akf.blueprints.core.layout.Layouts;
import com.akf.blueprints.core.shared.gene.GeneSpec;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.gene.KindSpec;
import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** T9：次の4案（R3・R7〜R10）。 */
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
			assertEquals(4, g.size());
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
		for (int i = 0; i < runs; i++) {
			if (made(half.select(List.of(cottage(r)), Change.NORMAL, Set.of(), r)).wildSlot() >= 0) wild++;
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
		for (int i = 0; i < 4; i++) assertSameGroups(first.get(i).genome(), again.get(i).genome(), Set.of("materials"));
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
}
