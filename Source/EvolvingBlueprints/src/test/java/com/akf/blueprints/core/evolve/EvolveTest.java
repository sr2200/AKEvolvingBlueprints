package com.akf.blueprints.core.evolve;

import static com.akf.blueprints.core.evolve.NextGenerationTest.COTTAGE;
import static com.akf.blueprints.core.evolve.NextGenerationTest.cottage;
import static com.akf.blueprints.core.evolve.NextGenerationTest.made;
import static com.akf.blueprints.core.evolve.NextGenerationTest.refused;
import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.evolve.NextGeneration.Rated;
import com.akf.blueprints.core.evolve.NextGeneration.Refusal;
import com.akf.blueprints.core.evolve.NextGeneration.Settings;
import com.akf.blueprints.core.shared.evolve.Preference;
import com.akf.blueprints.core.shared.gene.GeneSpec;
import com.akf.blueprints.core.shared.gene.Genome;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** T70：テーマの枠（R76）。T72：評価から次の世代（R78）。野生の案の数（Q54）。design.md 2.20。 */
class EvolveTest {
	static final int RUNS = 200;

	static List<Rated> rate(Generation g, int... ratings) {
		List<Rated> out = new ArrayList<>();
		for (int i = 0; i < ratings.length; i++) out.add(new Rated(g.get(i), ratings[i]));
		return out;
	}

	static Generation first(NextGeneration gen, SplittableRandom r) {
		return gen.first(COTTAGE, r);
	}

	/** テーマの枠の案は、親とそのまとまりの遺伝子だけが違う。 */
	static void assertOnlyTheme(Genome parent, Genome child, String theme) {
		for (GeneSpec s : COTTAGE.genes()) {
			if (s.group().equals(theme)) continue;
			assertEquals(parent.get(s.name(), s.defaultValue()), child.get(s.name(), s.defaultValue()), theme + " changed " + s.name());
		}
	}

	@Test
	void onePlusKeepsItThemesTheRestAndAddsOneWild() {
		NextGeneration gen = new NextGeneration(Settings.DEFAULT);
		SplittableRandom r = new SplittableRandom(1);
		for (int i = 0; i < RUNS; i++) {
			Generation now = first(gen, r);
			Generation g = made(gen.evolve(rate(now, 0, 0, 1, 0, -1, 0), now, Change.NORMAL, Set.of(), Preference.EMPTY, r));
			assertEquals(now.get(2), g.get(0));
			assertEquals(now.get(2), g.parent());
			assertEquals(Origin.KEPT, g.origin(0));
			int wild = 0;
			for (int s = 1; s < g.size(); s++) {
				if (g.origin(s) == Origin.WILD) {
					wild++;
					assertEquals("", g.theme(s));
					continue;
				}
				assertEquals(Origin.MUTATED, g.origin(s));
				assertFalse(g.theme(s).isEmpty());
				assertOnlyTheme(g.parent().genome(), g.get(s).genome(), g.theme(s));
			}
			assertEquals(1, wild, "R64: one wild candidate");
		}
	}

	@Test
	void plusIsLikeTheOldOneSelectLayout() {
		// T72：+1 を1つだけ付けた時は、前の版の「1つ選ぶ」と同じ割り振り（残す・野生1つ・残りは親を変えた案）
		NextGeneration gen = new NextGeneration(new Settings(6, 0.1, 2, 20));
		SplittableRandom r = new SplittableRandom(2);
		Generation now = first(gen, r);
		Generation g = made(gen.evolve(rate(now, 1, 0, 0, 0, 0, 0), now, Change.SMALL, Set.of(), Preference.EMPTY, r));
		assertEquals(Origin.KEPT, g.origin(0));
		assertEquals(1, g.origins().stream().filter(o -> o == Origin.WILD).count());
		assertEquals(4, g.origins().stream().filter(o -> o == Origin.MUTATED).count());
	}

	@Test
	void highestRatingIsKeptAndTwoPlusCross() {
		NextGeneration gen = new NextGeneration(Settings.DEFAULT);
		SplittableRandom r = new SplittableRandom(3);
		for (int i = 0; i < RUNS; i++) {
			Generation now = first(gen, r);
			Generation g = made(gen.evolve(rate(now, 1, 0, 2, 0, 0, 1), now, Change.NORMAL, Set.of(), Preference.EMPTY, r));
			assertEquals(now.get(2), g.get(0), "the +2 one stays");
			// 6案：掛け合わせは crossCount(6) − 1 = 2
			assertEquals(Origin.CROSSED, g.origin(1));
			assertEquals(Origin.CROSSED, g.origin(2));
			for (int s = 3; s < g.size(); s++) {
				Origin o = g.origin(s);
				assertTrue(o == Origin.MUTATED || o == Origin.MUTATED_SECOND || o == Origin.WILD, o.toString());
				// 2つ目の親は、同じ点なら前の枠（+1 の 0枠目）
				Genome base = o == Origin.MUTATED_SECOND ? now.get(0).genome() : now.get(2).genome();
				if (o != Origin.WILD) assertOnlyTheme(base, g.get(s).genome(), g.theme(s));
			}
		}
	}

	@Test
	void noPlusRebuildsFromTheParentWithoutKeepingIt() {
		NextGeneration gen = new NextGeneration(Settings.DEFAULT);
		SplittableRandom r = new SplittableRandom(4);
		Generation now = first(gen, r);
		// 0 だけでは進めない
		assertEquals(Refusal.NO_SELECTION, refused(gen.evolve(rate(now, 0, 0, 0, 0, 0, 0), now, Change.NORMAL, Set.of(), Preference.EMPTY, r)));
		// 親の無い最初の世代：全部野生
		Generation wild = made(gen.evolve(rate(now, -1, 0, 0, 0, 0, 0), now, Change.NORMAL, Set.of(), Preference.EMPTY, r));
		assertTrue(wild.origins().stream().allMatch(o -> o == Origin.WILD));
		// 親がある時：親から「大きく」でテーマの枠。親は残さない
		Generation next = made(gen.evolve(rate(now, 0, 1, 0, 0, 0, 0), now, Change.NORMAL, Set.of(), Preference.EMPTY, r));
		Generation g = made(gen.evolve(rate(next, -1, -1, -1, -1, -1, -1), next, Change.NORMAL, Set.of(), Preference.EMPTY, r));
		assertEquals(next.parent(), g.parent());
		assertFalse(g.origins().contains(Origin.KEPT));
		for (int s = 0; s < g.size(); s++) {
			if (g.origin(s) != Origin.WILD) assertOnlyTheme(next.parent().genome(), g.get(s).genome(), g.theme(s));
		}
	}

	@Test
	void wildCountFollowsDryGenerationsAndCount() {
		SplittableRandom r = new SplittableRandom(5);
		NextGeneration six = new NextGeneration(Settings.DEFAULT);
		Generation now = first(six, r);
		Preference dry = new Preference(java.util.Map.of(), java.util.Map.of(), java.util.Map.of(), java.util.Map.of(), 2);
		Generation g = made(six.evolve(rate(now, 1, 0, 0, 0, 0, 0), now, Change.NORMAL, Set.of(), dry, r));
		assertEquals(2, g.origins().stream().filter(o -> o == Origin.WILD).count(), "two dry generations → two wild");
		// 確率 0 なら出さない
		NextGeneration none = new NextGeneration(new Settings(6, 0, 2, 20));
		Generation n = made(none.evolve(rate(now, 1, 0, 0, 0, 0, 0), now, Change.NORMAL, Set.of(), dry, r));
		assertFalse(n.origins().contains(Origin.WILD));
		// 4案は確率で1つまで
		NextGeneration four = new NextGeneration(new Settings(4, 1.0, 2, 20));
		Generation f = four.first(COTTAGE, r);
		Generation g4 = made(four.evolve(rate(f, 1, 0, 0, 0), f, Change.NORMAL, Set.of(), dry, r));
		assertEquals(1, g4.origins().stream().filter(o -> o == Origin.WILD).count());
	}

	@Test
	void lockedGroupsAreNeverThemesAndHeavyGroupsGetMoreSlots() {
		NextGeneration gen = new NextGeneration(new Settings(9, 0, 0, 0, 0));
		SplittableRandom r = new SplittableRandom(6);
		Preference roof = Preference.EMPTY;
		Genome parent = cottage(r).genome();
		for (int i = 0; i < 4; i++) roof = roof.learn(COTTAGE, List.of(new Preference.Rated(parent, parent, -2, "roof")));
		int roofSlots = 0, total = 0;
		for (int i = 0; i < RUNS; i++) {
			Generation now = gen.first(COTTAGE, r);
			Generation g = made(gen.evolve(rate(now, 1, 0, 0, 0, 0, 0, 0, 0, 0), now, Change.NORMAL, Set.of("shape"), roof, r));
			for (int s = 1; s < g.size(); s++) {
				assertNotEquals("shape", g.theme(s));
				total++;
				if (g.theme(s).equals("roof")) roofSlots++;
			}
		}
		// まとまりは6つ（形を止めて5つ）。屋根に重みがあると、5分の1より多い
		assertTrue(roofSlots > total / 4, roofSlots + " of " + total);
	}

	@Test
	void smallKindsRepeatThemes() {
		// まとまりが少ない種類でも、案の数がそろう
		NextGeneration gen = new NextGeneration(new Settings(9, 0, 0, 0, 0));
		SplittableRandom r = new SplittableRandom(7);
		var lamp = com.akf.blueprints.core.layout.Layouts.STREETLAMP.defaultSpec();
		Generation now = gen.first(lamp, r);
		List<Rated> rated = new ArrayList<>();
		for (int i = 0; i < now.size(); i++) rated.add(new Rated(now.get(i), i == 0 ? 2 : 0));
		Generation g = made(gen.evolve(rated, now, Change.NORMAL, Set.of(), Preference.EMPTY, r));
		assertEquals(9, g.size());
		for (int s = 1; s < g.size(); s++) assertTrue(lamp.groups().contains(g.theme(s)), g.theme(s));
	}
}
