package com.akf.blueprints.core.evolve;

import com.akf.blueprints.core.shared.evolve.Crossover;
import com.akf.blueprints.core.shared.evolve.Mutation;
import com.akf.blueprints.core.shared.evolve.Preference;
import com.akf.blueprints.core.shared.evolve.Similarity;
import com.akf.blueprints.core.shared.gene.GeneSpec;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.gene.KindSpec;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.function.IntFunction;
import java.util.random.RandomGenerator;

/**
 * 次の世代の案の作り方（design.md 2.2・2.14、R3〜R10・R38・R39）。机の遊び方に合わせた所。乱数は外から渡す。
 *
 * <ul>
 * <li>1つ選ぶ：選んだ案そのもの（1枠目）＋ 野生の案1つ（R64）＋ 変えた案</li>
 * <li>2つ選ぶ：2つを掛け合わせた子（前の {@link #crossCount} 枠。R65）＋ 1つ目・2つ目の案を交互に変えた案</li>
 * <li>どれもいや：前の世代の親を「大きく」で変えた案（親が無ければ野生の案）</li>
 * </ul>
 * 作り直した案のうち1つを、確率 {@link Settings#wildChance()} で野生の案にする（1つ選んだ時は、確率が 0 でなければ必ず。R64）。案のどの2つも、遺伝子の違いが
 * {@link Settings#minDifference()} 以上、見た目の違い（{@link Appearance}）が {@link Settings#minVisible()}% 以上になるよう、
 * 足りない案を作り直す（最大 {@link Settings#maxRetries()} 回）。
 */
public final class NextGeneration {
	/** 材料のまとまり。番号の近い材料は見た目が近い。 */
	public static final String MATERIALS = "materials";
	/** 材料は「少し」「ふつう」でも ±1〜2 だけ動かす。 */
	static final Mutation MUTATION = new Mutation(Set.of(MATERIALS), 1, 2);
	/** 材料は番号の差が 2 以上の時だけ違うと数える。 */
	public static final Similarity SIMILARITY = new Similarity(Set.of(MATERIALS), 2);

	/**
	 * @param count         1つの世代の案の数（設定 {@code candidate_count}。R38）
	 * @param wildChance    野生の案が出る確率（設定 {@code wild_candidate_chance}）。0 で切る
	 * @param minDifference 案どうしの違いの最小（値の違う遺伝子の数。設定 {@code min_difference}）
	 * @param minVisible    案どうしの見た目の違いの最小（百分率。設定 {@code min_visible_difference}）。0 で比べない
	 * @param maxRetries    違いが足りない案を作り直す回数の上
	 */
	public record Settings(int count, double wildChance, int minDifference, int minVisible, int maxRetries) {
		public static final Settings DEFAULT = new Settings(6, 0.10, 2, 3, 20);

		/** 見た目を比べない時の作り方（2026-12-05 より前と同じ）。 */
		public Settings(int count, double wildChance, int minDifference, int maxRetries) {
			this(count, wildChance, minDifference, 0, maxRetries);
		}

		public Settings {
			if (count < 2) throw new IllegalArgumentException("count < 2");
			if (!(wildChance >= 0 && wildChance <= 1)) throw new IllegalArgumentException("wildChance out of range");
			if (minDifference < 0) throw new IllegalArgumentException("minDifference < 0");
			if (minVisible < 0 || minVisible > 100) throw new IllegalArgumentException("minVisible out of range");
			if (maxRetries < 0) throw new IllegalArgumentException("maxRetries < 0");
		}
	}

	/** 次の世代へ進めない訳（画面に出す）。 */
	public enum Refusal {
		/** 案を選んでいない */
		NO_SELECTION,
		/** 3つ以上選んでいる */
		TOO_MANY,
		/** 全部のまとまりを止めている（「全部止めています」） */
		ALL_LOCKED,
		/** 2つの親の種類が違う（「種類が違います」） */
		KIND_MISMATCH
	}

	/** 作った世代か、進めない訳。 */
	public sealed interface Result {
		record Made(Generation generation) implements Result {
		}

		record Refused(Refusal reason) implements Result {
		}
	}

	/** 新しく作った案の遺伝子の仕上げ（材料の役割など、R44）。似すぎの判定より前に当てる。 */
	@FunctionalInterface
	public interface Polish {
		Polish NONE = (kind, genome, locked) -> genome;

		Genome apply(KindSpec kind, Genome genome, Set<String> locked);
	}

	private final Settings settings;
	private final Appearance appearance;
	private final Polish polish;
	private final Graft graft;

	public NextGeneration(Settings settings) {
		this(settings, Appearance.NONE);
	}

	/** @param appearance 見た目の比べ方（R39）。{@link Settings#minVisible()} が 0 なら使わない */
	public NextGeneration(Settings settings, Appearance appearance) {
		this(settings, appearance, Polish.NONE);
	}

	/** @param polish 新しく作った案の仕上げ（R44）。残す案（選んだ案・今の案）には当てない */
	public NextGeneration(Settings settings, Appearance appearance, Polish polish) {
		this(settings, appearance, polish, Graft.NONE);
	}

	/** @param graft ちがう種類どうしの掛け合わせ（R51。小屋の種類の時、付けられる種類と掛け合わせる） */
	public NextGeneration(Settings settings, Appearance appearance, Polish polish, Graft graft) {
		this.settings = settings;
		this.appearance = appearance;
		this.polish = polish;
		this.graft = graft;
	}

	public Settings settings() {
		return settings;
	}

	/** 最初の世代（机を置いた時・種類を変えた時）：全部が野生の案。 */
	public Generation first(KindSpec kind, RandomGenerator random) {
		List<Genome> genomes = fill(kind, List.of(), i -> kind.random(random), -1, null, Set.of(), random);
		return new Generation(wrap(kind, genomes), null, -1, origins(genomes.size(), -1, i -> Origin.WILD));
	}

	/**
	 * 選んだ案（1つか2つ。机の枠に入れた設計図も、選んだ案として渡す）から、次の世代を作る。
	 * 2つの時は、1つ目の親の種類の案になる。
	 */
	public Result select(List<Candidate> selected, Change change, Set<String> locked, RandomGenerator random) {
		if (selected.isEmpty()) return new Result.Refused(Refusal.NO_SELECTION);
		if (selected.size() > 2) return new Result.Refused(Refusal.TOO_MANY);
		Candidate a = selected.get(0);
		KindSpec kind = a.kind();
		if (Mutation.selectable(kind, locked).isEmpty()) return new Result.Refused(Refusal.ALL_LOCKED);
		int count = settings.count();
		if (selected.size() == 1) {
			// 選んだ案を 1枠目に残し、1つを野生の案（R64）、残りを変えた案にする
			int wild = settings.wildChance() > 0 ? random.nextInt(1, count) : -1;
			List<Genome> genomes = fill(kind, List.of(a.genome()), i -> MUTATION.mutate(kind, a.genome(), change.strength(), locked, random), wild, i -> a.genome(), locked, random);
			return new Result.Made(new Generation(wrap(kind, genomes), a, wild, origins(genomes.size(), wild, i -> i == 0 ? Origin.KEPT : Origin.MUTATED)));
		}
		Candidate b = selected.get(1);
		if (!Crossover.canCross(a.kind(), b.kind())) {
			// 小屋と付けられる種類（R51）：子は小屋（どちらを先に選んでも）
			if (graft.canGraft(a.kind(), b.kind())) return grafted(a, b, change, locked, random);
			if (graft.canGraft(b.kind(), a.kind())) return grafted(b, a, change, locked, random);
			return new Result.Refused(Refusal.KIND_MISMATCH);
		}
		// 掛け合わせた子を前の枠に、残りは1つ目・2つ目の案を交互に変えた案（R65）
		int crosses = crossCount(count);
		int wild = wildSlot(crosses, random);
		IntFunction<Origin> origin = i -> i < crosses ? Origin.CROSSED : (i - crosses) % 2 == 0 ? Origin.MUTATED : Origin.MUTATED_SECOND;
		// 2つ目の案を変える時も、止めたまとまりは1つ目の案のもの
		Genome second = keepLocked(kind, b.genome(), a.genome(), locked);
		List<Genome> genomes = fill(kind, List.of(), i -> switch (origin.apply(i)) {
			case CROSSED -> Crossover.cross(kind, a.genome(), b.genome(), locked, random);
			case MUTATED_SECOND -> MUTATION.mutate(kind, second, change.strength(), locked, random);
			default -> MUTATION.mutate(kind, a.genome(), change.strength(), locked, random);
		}, wild, i -> a.genome(), locked, random);
		return new Result.Made(new Generation(wrap(kind, genomes), a, wild, origins(genomes.size(), wild, origin)));
	}

	/** 評価を付けた案（R78）。評価は −2〜+2 に収める。 */
	public record Rated(Candidate candidate, int rating) {
		public Rated {
			java.util.Objects.requireNonNull(candidate, "candidate");
			rating = Math.max(-2, Math.min(2, rating));
		}
	}

	/**
	 * 評価から次の世代を作る（R76・R78・Q54、design.md 2.20）。
	 * <ul>
	 * <li>1枠目：一番高い評価の案をそのまま残す（同じ点なら前のもの）</li>
	 * <li>＋が2つ以上：上から2つを掛け合わせた案（{@link #crossCount} − 1 枠、1つ以上）</li>
	 * <li>野生の案：ふだん1つ、＋の付かない世代が2回続いたら2つ（4案の時は確率で1つまで）</li>
	 * <li>残り：テーマの枠。好みの記録の重みでまとまりを選び、そのまとまりだけを変える。親は上から2つの案を評価の重みで選ぶ</li>
	 * </ul>
	 * ＋の案が無ければ、今の世代の親から「大きく」でテーマの枠を作る（「どれも嫌」。親を残さない）。
	 *
	 * @param rated      評価を付けた案（並びは同じ点の時の順。0 の案も入れてよい）
	 * @param current    今の世代（＋の案が無い時に使う）
	 * @param preference 好みの記録（この世代の評価を覚えた後のもの）
	 */
	public Result evolve(List<Rated> rated, Generation current, Change change, Set<String> locked, Preference preference, RandomGenerator random) {
		List<Rated> plus = rated.stream().filter(r -> r.rating() > 0).sorted(Comparator.comparingInt(Rated::rating).reversed()).toList();
		if (plus.isEmpty()) {
			if (rated.stream().noneMatch(r -> r.rating() != 0)) return new Result.Refused(Refusal.NO_SELECTION);
			return disliked(current, locked, preference, random);
		}
		Candidate a = plus.get(0).candidate();
		KindSpec kind = a.kind();
		for (Rated r : plus) {
			if (Crossover.canCross(kind, r.candidate().kind())) continue;
			// 小屋と付けられる種類（R51）・種類の違う設計図：2つの時だけ、今までの「2つ選ぶ」と同じ
			if (plus.size() == 2) return select(List.of(a, plus.get(1).candidate()), change, locked, random);
			return new Result.Refused(Refusal.KIND_MISMATCH);
		}
		if (Mutation.selectable(kind, locked).isEmpty()) return new Result.Refused(Refusal.ALL_LOCKED);
		int count = settings.count();
		Candidate b = plus.size() >= 2 ? plus.get(1).candidate() : null;
		int crosses = b == null ? 0 : Math.max(1, crossCount(count) - 1);
		int wilds = Math.min(wildCount(preference, random), Math.max(0, count - 2 - crosses));
		int themedCount = count - 1 - crosses - wilds;
		// 枠ごとの作り方：0 残す、1〜 掛け合わせ、残りはテーマの枠（そのうち野生の枠を散らす）
		Origin[] origin = new Origin[count];
		origin[0] = Origin.KEPT;
		for (int i = 1; i <= crosses; i++) origin[i] = Origin.CROSSED;
		List<Integer> rest = new ArrayList<>();
		for (int i = 1 + crosses; i < count; i++) rest.add(i);
		for (int w = 0; w < wilds; w++) origin[rest.remove(random.nextInt(rest.size()))] = Origin.WILD;
		double wa = Preference.parentWeight(plus.get(0).rating());
		double wb = b == null ? 0 : Preference.parentWeight(plus.get(1).rating());
		for (int i : rest) origin[i] = b != null && random.nextDouble() * (wa + wb) >= wa ? Origin.MUTATED_SECOND : Origin.MUTATED;
		String[] themes = new String[count];
		List<String> picked = pickThemes(kind, a.genome(), locked, preference, themedCount, random);
		for (int k = 0; k < rest.size(); k++) themes[rest.get(k)] = picked.isEmpty() ? null : picked.get(k % picked.size());
		Genome second = b == null ? null : keepLocked(kind, b.genome(), a.genome(), locked);
		IntFunction<Genome> base = i -> origin[i] == Origin.MUTATED_SECOND ? second : a.genome();
		IntFunction<String> theme = switcher(kind, base, locked, preference, themes, random);
		IntFunction<Genome> maker = i -> switch (origin[i]) {
			case CROSSED -> Crossover.cross(kind, a.genome(), b.genome(), locked, random);
			case WILD -> wild(kind, a.genome(), locked, random);
			default -> MUTATION.mutate(kind, base.apply(i), theme.apply(i), change.themeStrength(), locked, preference, random);
		};
		List<Genome> genomes = fill(kind, List.of(a.genome()), maker, -1, null, locked, random, null);
		actualThemes(kind, genomes, base, origin, themes);
		return new Result.Made(made(kind, genomes, a, origin, themes));
	}

	/** ＋の案が無い時（「どれも嫌」など。R80）：今の世代の親から「大きく」でテーマの枠を作る。親が無ければ全部を野生の案にする。 */
	private Result disliked(Generation current, Set<String> locked, Preference preference, RandomGenerator random) {
		Candidate parent = current.parent();
		if (parent == null) return reject(current, locked, random);
		KindSpec kind = parent.kind();
		if (Mutation.selectable(kind, locked).isEmpty()) return new Result.Refused(Refusal.ALL_LOCKED);
		int count = settings.count();
		int wilds = Math.min(wildCount(preference, random), count - 1);
		Origin[] origin = new Origin[count];
		List<Integer> rest = new ArrayList<>();
		for (int i = 0; i < count; i++) rest.add(i);
		for (int w = 0; w < wilds; w++) origin[rest.remove(random.nextInt(rest.size()))] = Origin.WILD;
		for (int i : rest) origin[i] = Origin.MUTATED;
		String[] themes = new String[count];
		List<String> picked = pickThemes(kind, parent.genome(), locked, preference, rest.size(), random);
		for (int k = 0; k < rest.size(); k++) themes[rest.get(k)] = picked.isEmpty() ? null : picked.get(k % picked.size());
		IntFunction<Genome> base = i -> parent.genome();
		IntFunction<String> theme = switcher(kind, base, locked, preference, themes, random);
		IntFunction<Genome> maker = i -> origin[i] == Origin.WILD ? wild(kind, parent.genome(), locked, random)
				: MUTATION.mutate(kind, parent.genome(), theme.apply(i), Change.LARGE.themeStrength(), locked, preference, random);
		// 親は残さないが、親とも見た目の違いを比べる
		List<Genome> genomes = fill(kind, List.of(), maker, -1, null, locked, random, parent.genome());
		actualThemes(kind, genomes, base, origin, themes);
		return new Result.Made(made(kind, genomes, parent, origin, themes));
	}

	/** 作り直しの何回目から、テーマの枠で別のまとまりを試すか（見た目が変わらないまとまりで枠をむだにしないため）。 */
	static final int SWITCH_AFTER = 5;

	/**
	 * テーマの枠のまとまりを返す関数。同じ枠を {@link #SWITCH_AFTER} 回作り直したら、それからは作るたびに好みの記録の重みで選び直す
	 * （例：付ける物が敷地に入らず、見た目が変わらない時）。
	 */
	private static IntFunction<String> switcher(KindSpec kind, IntFunction<Genome> base, Set<String> locked, Preference preference, String[] themes,
			RandomGenerator random) {
		int[] tries = new int[themes.length];
		return i -> {
			if (themes[i] == null) return null;
			if (++tries[i] <= SWITCH_AFTER) return themes[i];
			List<String> other = pickThemes(kind, base.apply(i), locked, preference, 1, random);
			return other.isEmpty() ? themes[i] : other.getFirst();
		};
	}

	/** テーマの枠のテーマを、実際に変わったまとまりにする（変わったまとまりが1つの時。変わっていなければ決めたまま）。 */
	private static void actualThemes(KindSpec kind, List<Genome> genomes, IntFunction<Genome> base, Origin[] origin, String[] themes) {
		for (int i = 0; i < themes.length; i++) {
			if (themes[i] == null || origin[i] == Origin.WILD || origin[i] == Origin.CROSSED || origin[i] == Origin.KEPT) continue;
			Set<String> changed = new java.util.LinkedHashSet<>();
			Genome from = base.apply(i);
			for (GeneSpec g : kind.genes()) {
				if (from.get(g.name(), g.defaultValue()) != genomes.get(i).get(g.name(), g.defaultValue())) changed.add(g.group());
			}
			if (changed.size() == 1) themes[i] = changed.iterator().next();
		}
	}

	private static Generation made(KindSpec kind, List<Genome> genomes, Candidate parent, Origin[] origin, String[] themes) {
		int wildSlot = -1;
		List<String> ts = new ArrayList<>();
		for (int i = 0; i < origin.length; i++) {
			if (origin[i] == Origin.WILD && wildSlot < 0) wildSlot = i;
			ts.add(themes[i] == null ? "" : themes[i]);
		}
		return new Generation(wrap(kind, genomes), parent, wildSlot, List.of(origin), ts);
	}

	/** 野生の案の数（Q54）：確率が 0 なら 0。4案以下は確率で1つまで。ほかは1つ、＋の付かない世代が2回続いたら2つ。 */
	private int wildCount(Preference preference, RandomGenerator random) {
		if (settings.wildChance() <= 0) return 0;
		if (settings.count() <= 4) return random.nextDouble() < settings.wildChance() ? 1 : 0;
		return preference.dry() >= 2 ? 2 : 1;
	}

	/**
	 * テーマの枠のまとまりを {@code n} 個選ぶ（R76・R79）。止めたまとまりと、変えられる遺伝子の無いまとまりは選ばない。
	 * 好みの記録の重みで選び、選んだまとまりはその世代の中で重みを半分にする（同じまとまりばかりにならないように）。
	 */
	static List<String> pickThemes(KindSpec kind, Genome genome, Set<String> locked, Preference preference, int n, RandomGenerator random) {
		Set<String> usable = new java.util.LinkedHashSet<>();
		for (GeneSpec g : Mutation.selectable(kind, locked, genome)) usable.add(g.group());
		List<String> groups = kind.groups().stream().filter(usable::contains).toList();
		List<String> out = new ArrayList<>();
		if (groups.isEmpty()) return out;
		double[] w = new double[groups.size()];
		for (int i = 0; i < w.length; i++) w[i] = preference.groupWeight(groups.get(i));
		for (int k = 0; k < n; k++) {
			double total = 0;
			for (double x : w) total += x;
			double t = random.nextDouble() * total;
			int pick = w.length - 1;
			for (int i = 0; i < w.length; i++) {
				t -= w[i];
				if (t < 0) {
					pick = i;
					break;
				}
			}
			out.add(groups.get(pick));
			w[pick] /= 2;
		}
		return out;
	}

	/** 2つ選んだ時の、掛け合わせた子の数（R65、Q50）：案の数の半分（切り捨て）。1つ以上、案の数 − 1 まで。 */
	public static int crossCount(int count) {
		return Math.max(1, Math.min(count - 1, count / 2));
	}

	/**
	 * 小屋と付けられる種類の掛け合わせ（R51、design.md 2.16）。1枠目は小屋の親に付ける物をうつした案、
	 * 次からは小屋の親を「少し」で変えた案に付ける物をうつした案、最後の枠は小屋の親を変えた案。
	 * 付ける物のまとまりを止めていれば、うつさない。
	 */
	private Result grafted(Candidate host, Candidate part, Change change, Set<String> locked, RandomGenerator random) {
		KindSpec kind = host.kind();
		if (Mutation.selectable(kind, locked).isEmpty()) return new Result.Refused(Refusal.ALL_LOCKED);
		int count = settings.count();
		boolean keep = locked.contains(graft.graftGroup());
		IntFunction<Genome> maker = i -> {
			if (i == count - 1) return MUTATION.mutate(kind, host.genome(), change.strength(), locked, random);
			Genome base = i == 0 ? host.genome() : MUTATION.mutate(kind, host.genome(), Change.SMALL.strength(), locked, random);
			return keep ? base : graft.graft(base, part, i);
		};
		int wild = wildSlot(0, random);
		List<Genome> genomes = fill(kind, List.of(), maker, wild, i -> host.genome(), locked, random);
		return new Result.Made(new Generation(wrap(kind, genomes), host, wild, origins(genomes.size(), wild, i -> i < count - 1 ? Origin.CROSSED : Origin.MUTATED)));
	}

	/**
	 * 「どれもいや」（R8）：今の世代の親を「大きく」で変えた案に作り直す。前の親は残さない。
	 * 親が無い（最初の世代）時は、全部を野生の案にする（止めたまとまりは、同じ枠の今の案のまま）。
	 */
	public Result reject(Generation current, Set<String> locked, RandomGenerator random) {
		Candidate parent = current.parent();
		KindSpec kind = parent != null ? parent.kind() : current.get(0).kind();
		if (Mutation.selectable(kind, locked).isEmpty()) return new Result.Refused(Refusal.ALL_LOCKED);
		if (parent == null) {
			IntFunction<Genome> base = i -> current.get(Math.min(i, current.size() - 1)).genome();
			List<Genome> genomes = fill(kind, List.of(), i -> wild(kind, base.apply(i), locked, random), -1, null, locked, random);
			return new Result.Made(new Generation(wrap(kind, genomes), null, -1, origins(genomes.size(), -1, i -> Origin.WILD)));
		}
		int wild = wildSlot(0, random);
		List<Genome> genomes = fill(kind, List.of(), i -> MUTATION.mutate(kind, parent.genome(), Change.LARGE.strength(), locked, random), wild, i -> parent.genome(), locked, random);
		return new Result.Made(new Generation(wrap(kind, genomes), parent, wild, origins(genomes.size(), wild, i -> Origin.MUTATED)));
	}

	/**
	 * 今の世代の案の数を、設定の数（{@link Settings#count()}）にそろえる（R38。設定を変えた後に机を開いた時、design.md 2.14）。
	 *
	 * @param current  今の世代
	 * @param change   変化の大きさ（増やす時、親を変える強さ）
	 * @param locked   止めたまとまり
	 * @param selected 選んでいる枠（減らす時に残す）
	 * @return そろえた世代と、新しい枠ごとの元の枠の番号（足した案は -1）。数が同じなら今の世代のまま
	 */
	public Resized resize(Generation current, Change change, Set<String> locked, List<Integer> selected, RandomGenerator random) {
		int count = settings.count();
		int size = current.size();
		List<Integer> from = new ArrayList<>();
		if (count <= size) {
			// 選んだ枠を先に、残りは前から。並びは元の順のまま
			java.util.TreeSet<Integer> keep = new java.util.TreeSet<>();
			for (int s : selected) {
				if (s >= 0 && s < size && keep.size() < count) keep.add(s);
			}
			for (int i = 0; i < size && keep.size() < count; i++) keep.add(i);
			from.addAll(keep);
			List<Candidate> cs = from.stream().map(current::get).toList();
			List<Origin> os = from.stream().map(current::origin).toList();
			return new Resized(new Generation(cs, current.parent(), from.indexOf(current.wildSlot()), os), List.copyOf(from));
		}
		// 今の案は全部残し、後ろに足す：親がいれば親を変えた案、いなければ野生の案
		Candidate parent = current.parent();
		KindSpec kind = parent != null ? parent.kind() : current.get(0).kind();
		List<Genome> kept = current.candidates().stream().map(Candidate::genome).toList();
		IntFunction<Genome> maker = parent != null
				? i -> MUTATION.mutate(kind, parent.genome(), change.strength(), locked, random)
				: i -> wild(kind, kept.get(i % kept.size()), locked, random);
		List<Genome> genomes = fill(kind, kept, maker, -1, null, locked, random);
		for (int i = 0; i < genomes.size(); i++) from.add(i < size ? i : -1);
		List<Candidate> cs = new ArrayList<>(current.candidates());
		for (int i = size; i < genomes.size(); i++) cs.add(new Candidate(kind, genomes.get(i)));
		List<Origin> os = new ArrayList<>(current.origins());
		for (int i = size; i < genomes.size(); i++) os.add(parent != null ? Origin.MUTATED : Origin.WILD);
		return new Resized(new Generation(cs, parent, current.wildSlot(), os), List.copyOf(from));
	}

	/** {@link #resize} の結果。{@code from} は新しい枠ごとの元の枠の番号（足した案は -1）。 */
	public record Resized(Generation generation, List<Integer> from) {
	}

	/** 野生の案：全部の遺伝子を範囲の中から新しく選ぶ。止めたまとまりは {@code base} のまま。 */
	public static Genome wild(KindSpec kind, Genome base, Set<String> locked, RandomGenerator random) {
		Genome g = kind.random(random);
		for (GeneSpec s : kind.genes()) {
			if (locked.contains(s.group())) g = g.with(s.name(), base.get(s.name(), s.defaultValue()));
		}
		return g;
	}

	/** {@code genome} の止めたまとまりを {@code from} のものにする。 */
	private static Genome keepLocked(KindSpec kind, Genome genome, Genome from, Set<String> locked) {
		Genome out = genome;
		for (GeneSpec s : kind.genes()) {
			if (locked.contains(s.group())) out = out.with(s.name(), from.get(s.name(), s.defaultValue()));
		}
		return out;
	}

		/** 野生の案にする枠（{@code kept} 番から後のどれか）。出なければ -1。 */
	private int wildSlot(int kept, RandomGenerator random) {
		if (settings.wildChance() <= 0 || random.nextDouble() >= settings.wildChance()) return -1;
		return random.nextInt(kept, settings.count());
	}

	/**
	 * 残す案の後ろに、作った案を足していく。前の案との違いが足りなければ作り直し、一番違う案を使う。
	 *
	 * @param wildSlot 野生の案にする枠（-1 なら無し）
	 * @param wildBase 野生の案の止めたまとまりの元（{@code wildSlot} が -1 なら使わない）
	 * @param locked   止めたまとまり（野生の案で {@code wildBase} のままにする。仕上げにも渡す）
	 */
	private List<Genome> fill(KindSpec kind, List<Genome> kept, IntFunction<Genome> maker, int wildSlot, IntFunction<Genome> wildBase, Set<String> locked, RandomGenerator random) {
		return fill(kind, kept, maker, wildSlot, wildBase, locked, random, null);
	}

	/** @param alsoCompare 見た目の違いを、前の案のほかにも比べる案（残さない親。無ければ null） */
	private List<Genome> fill(KindSpec kind, List<Genome> kept, IntFunction<Genome> maker, int wildSlot, IntFunction<Genome> wildBase, Set<String> locked, RandomGenerator random,
			Genome alsoCompare) {
		List<Genome> out = new ArrayList<>(kept);
		for (int i = kept.size(); i < settings.count(); i++) {
			final int slot = i;
			IntFunction<Genome> make = slot == wildSlot ? s -> wild(kind, wildBase.apply(s), locked, random) : maker;
			Genome best = null;
			long bestScore = -1;
			for (int t = 0; t <= settings.maxRetries(); t++) {
				Genome g = polish.apply(kind, make.apply(slot), locked);
				int d = SIMILARITY.minDifference(kind, g, out);
				int v = alsoCompare == null ? minVisible(g, out) : Math.min(minVisible(g, out), minVisible(g, List.of(alsoCompare)));
				boolean geneOk = d >= settings.minDifference();
				boolean visibleOk = v >= settings.minVisible();
				// 見た目の違いが足りている案を先に、次に遺伝子の違いが足りている案、その中で違いの大きい案
				long score = (visibleOk ? 4_000_000L : 0) + (geneOk ? 2_000_000L : 0) + v * 10_000L + Math.min(d, 9_999);
				if (score > bestScore) {
					best = g;
					bestScore = score;
				}
				if (geneOk && visibleOk) break;
			}
			out.add(best);
		}
		return out;
	}

	/** 前の案のどれとも比べた、見た目の違いのいちばん小さい値（前の案が無ければ 100）。比べない設定なら 100。 */
	private int minVisible(Genome g, List<Genome> others) {
		if (settings.minVisible() <= 0) return 100;
		int min = 100;
		for (Genome o : others) {
			min = Math.min(min, appearance.difference(g, o));
			if (min == 0) break;
		}
		return min;
	}

	/** 枠ごとの生まれ。野生の枠は {@link Origin#WILD}、ほかは {@code made}。 */
	private static List<Origin> origins(int size, int wildSlot, IntFunction<Origin> made) {
		List<Origin> out = new ArrayList<>(size);
		for (int i = 0; i < size; i++) out.add(i == wildSlot ? Origin.WILD : made.apply(i));
		return out;
	}

	private static List<Candidate> wrap(KindSpec kind, List<Genome> genomes) {
		return genomes.stream().map(g -> new Candidate(kind, g)).toList();
	}
}
