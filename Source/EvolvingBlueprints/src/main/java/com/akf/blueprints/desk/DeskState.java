package com.akf.blueprints.desk;

import com.akf.blueprints.core.evolve.Candidate;
import com.akf.blueprints.core.evolve.Change;
import com.akf.blueprints.core.evolve.Generation;
import com.akf.blueprints.core.evolve.Graft;
import com.akf.blueprints.core.evolve.History;
import com.akf.blueprints.core.evolve.NextGeneration;
import com.akf.blueprints.core.evolve.Origin;
import com.akf.blueprints.core.layout.LayoutAppearance;
import com.akf.blueprints.core.layout.BuildingPlan;
import com.akf.blueprints.core.layout.DistinctRoles;
import com.akf.blueprints.core.layout.MaterialGenes;
import com.akf.blueprints.core.layout.MaterialLookup;
import com.akf.blueprints.core.layout.Site;
import com.akf.blueprints.core.shared.evolve.Preference;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.gene.KindSpec;
import com.akf.blueprints.data.Definitions;
import com.akf.blueprints.data.KindDef;
import com.akf.blueprints.data.MaterialDef;
import com.akf.blueprints.data.MaterialPicks;
import com.akf.blueprints.data.PaletteDef;
import com.akf.blueprints.item.BlueprintComponent;
import com.akf.blueprints.item.BlueprintComponent.Parent;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.Set;
import java.util.TreeSet;
import java.util.random.RandomGenerator;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/**
 * 設計図の机の記録と操作（design.md 2.6・6.2）。サーバーだけで使う。遺伝子は数のまま持ち、種類と材料の組は使う時に
 * {@link Definitions} から引く（データパックを読み直しても、古い定義を持ち続けないため）。
 * <p>操作はどれも、断った時に訳（{@link Notice}）を返す。
 */
public final class DeskState {
	/** 断った訳。画面の下に出す（翻訳キー {@code screen.ak_blueprints.desk.notice.<名前>}）。 */
	public enum Notice {
		NO_SELECTION, TOO_MANY, ALL_LOCKED, KIND_MISMATCH, NO_KIND, INPUT_UNKNOWN_KIND, NO_HISTORY, NOT_CANDIDATE, NO_PAPER, NO_INPUT, NO_MEMBERS, PICK_LIMIT, AVOID_LIMIT;

		public String key() {
			return "screen.ak_blueprints.desk.notice." + name().toLowerCase(Locale.ROOT);
		}

		static Notice of(NextGeneration.Refusal refusal) {
			return switch (refusal) {
				case NO_SELECTION -> NO_SELECTION;
				case TOO_MANY -> TOO_MANY;
				case ALL_LOCKED -> ALL_LOCKED;
				case KIND_MISMATCH -> KIND_MISMATCH;
			};
		}
	}

	/**
	 * 1つの世代（「戻る」で戻る単位）。
	 *
	 * @param kind       種類の ID
	 * @param palette    材料の組の ID
	 * @param generation 世代の数
	 * @param candidates 案の遺伝子
	 * @param parent     この世代の親（「どれもいや」で変える元）。無ければ空
	 * @param wildSlot   野生の案の枠（無ければ -1）
	 * @param selected   選んだ枠（選んだ順。{@link DeskRules#INPUT_SLOT} は枠の設計図）
	 * @param origins    枠ごとの生まれ（R35。{@link Origin#id()}）。前の版の机は空（「分からない」）
	 * @param ratings    枠ごとの評価（−2〜+2。R78）。前の版の机は空（選んだ枠を +1 として読む）
	 * @param themes     枠ごとのテーマ（変えたまとまり。R76）。テーマの枠でなければ空の文字
	 * @param preference この世代を作った時の好みの記録（R79。「戻る」で戻る）
	 */
	public record Snapshot(Identifier kind, Identifier palette, int generation, List<Genome> candidates, Optional<Genome> parent, int wildSlot,
			List<Integer> selected, List<String> origins, List<Integer> ratings, List<String> themes, Preference preference) {
		public static final Codec<Snapshot> CODEC = RecordCodecBuilder.create(i -> i.group(
				Identifier.CODEC.fieldOf("kind").forGetter(Snapshot::kind),
				Identifier.CODEC.fieldOf("palette").forGetter(Snapshot::palette),
				Codec.INT.optionalFieldOf("generation", 0).forGetter(Snapshot::generation),
				BlueprintComponent.GENOME_CODEC.listOf().fieldOf("candidates").forGetter(Snapshot::candidates),
				BlueprintComponent.GENOME_CODEC.optionalFieldOf("parent").forGetter(Snapshot::parent),
				Codec.INT.optionalFieldOf("wild_slot", -1).forGetter(Snapshot::wildSlot),
				Codec.INT.listOf().optionalFieldOf("selected", List.of()).forGetter(Snapshot::selected),
				Codec.STRING.listOf().optionalFieldOf("origins", List.of()).forGetter(Snapshot::origins),
				Codec.INT.listOf().optionalFieldOf("ratings", List.of()).forGetter(Snapshot::ratings),
				Codec.STRING.listOf().optionalFieldOf("themes", List.of()).forGetter(Snapshot::themes),
				PREFERENCE_CODEC.optionalFieldOf("preference", Preference.EMPTY).forGetter(Snapshot::preference)
		).apply(i, Snapshot::new));

		public Snapshot {
			candidates = List.copyOf(candidates);
			parent = parent == null ? Optional.empty() : parent;
			selected = List.copyOf(selected);
			origins = origins == null ? List.of() : List.copyOf(origins);
			ratings = ratings == null ? List.of() : List.copyOf(ratings);
			themes = themes == null ? List.of() : List.copyOf(themes);
			preference = preference == null ? Preference.EMPTY : preference;
		}

		/** 評価・テーマ・好みの記録の無い形（段階14 まで）。 */
		public Snapshot(Identifier kind, Identifier palette, int generation, List<Genome> candidates, Optional<Genome> parent, int wildSlot,
				List<Integer> selected, List<String> origins) {
			this(kind, palette, generation, candidates, parent, wildSlot, selected, origins, List.of(), List.of(), Preference.EMPTY);
		}

		Snapshot withSelected(List<Integer> newSelected) {
			return new Snapshot(kind, palette, generation, candidates, parent, wildSlot, newSelected, origins, ratings, themes, preference);
		}

		/** 評価を変えたもの。選んだ枠（＋の枠）も評価に合わせる。 */
		Snapshot withRatings(List<Integer> newRatings) {
			return new Snapshot(kind, palette, generation, candidates, parent, wildSlot, orderSelected(newRatings, selected, candidates.size()), origins,
					newRatings, themes, preference);
		}

		/** 評価と選びを全部外したもの（枠の設計図の選びも外す）。 */
		Snapshot cleared() {
			List<Integer> zeros = new ArrayList<>();
			for (int i = 0; i < candidates.size(); i++) zeros.add(0);
			return new Snapshot(kind, palette, generation, candidates, parent, wildSlot, List.of(), origins, zeros, themes, preference);
		}

		/** 案と親の遺伝子・材料の組を変えたもの（ほかはそのまま）。 */
		Snapshot withGenes(Identifier newPalette, List<Genome> newCandidates, Optional<Genome> newParent) {
			return new Snapshot(kind, newPalette, generation, newCandidates, newParent, wildSlot, selected, origins, ratings, themes, preference);
		}

		/** 枠の評価（−2〜+2）。前の版の机は、選んだ枠を +1 とする。 */
		public int rating(int slot) {
			if (slot < 0 || slot >= candidates.size()) return 0;
			if (ratings.isEmpty()) return selected.contains(slot) ? 1 : 0;
			return slot < ratings.size() ? Math.max(-2, Math.min(2, ratings.get(slot))) : 0;
		}

		/** 枠ごとの評価（枠の数にそろえる）。 */
		public List<Integer> ratingList() {
			List<Integer> out = new ArrayList<>();
			for (int i = 0; i < candidates.size(); i++) out.add(rating(i));
			return out;
		}

		/** 枠のテーマ（テーマの枠でなければ空の文字）。 */
		public String theme(int slot) {
			return slot >= 0 && slot < themes.size() ? themes.get(slot) : "";
		}

		/** 枠の生まれ（前の版の机・範囲の外は「分からない」）。 */
		public Origin origin(int slot) {
			return slot >= 0 && slot < origins.size() ? Origin.byId(origins.get(slot)) : Origin.UNKNOWN;
		}

		/** 枠ごとの生まれ（枠の数にそろえる）。 */
		public List<Origin> originList() {
			List<Origin> out = new ArrayList<>();
			for (int i = 0; i < candidates.size(); i++) out.add(origin(i));
			return out;
		}

		static List<String> ids(List<Origin> origins) {
			return origins.stream().map(Origin::id).toList();
		}
	}

	/** 数を名前にした地図の鍵（JSON の鍵は文字なので）。 */
	private static final Codec<Integer> INT_KEY = Codec.STRING.comapFlatMap(str -> {
		try {
			return DataResult.success(Integer.parseInt(str));
		} catch (NumberFormatException e) {
			return DataResult.error(() -> "not a number: " + str);
		}
	}, String::valueOf);

	/** 好みの記録の保存の形（R79、design.md 6.2）。 */
	public static final Codec<Preference> PREFERENCE_CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.unboundedMap(Codec.STRING, Codec.DOUBLE).optionalFieldOf("groups", Map.of()).forGetter(Preference::groups),
			Codec.unboundedMap(Codec.STRING, Codec.DOUBLE).optionalFieldOf("directions", Map.of()).forGetter(Preference::directions),
			Codec.unboundedMap(Codec.STRING, Codec.unboundedMap(INT_KEY, Codec.DOUBLE)).optionalFieldOf("values", Map.of()).forGetter(Preference::values),
			Codec.unboundedMap(Codec.STRING, Codec.unboundedMap(INT_KEY, Codec.INT)).optionalFieldOf("bans", Map.of()).forGetter(Preference::bans),
			Codec.INT.optionalFieldOf("dry", 0).forGetter(Preference::dry)
	).apply(i, Preference::new));

	/**
	 * 選んだ枠（＋の枠）の並び：評価の高い順。同じ点なら前の並び（選んだ順）、それから枠の番号の順。枠の設計図（前の並びにあれば）は +1 として並べる。
	 */
	static List<Integer> orderSelected(List<Integer> ratings, List<Integer> previous, int size) {
		List<Integer> slots = new ArrayList<>();
		for (int i = 0; i < size; i++) if (i < ratings.size() && ratings.get(i) > 0) slots.add(i);
		if (previous.contains(DeskRules.INPUT_SLOT)) slots.add(DeskRules.INPUT_SLOT);
		java.util.function.ToIntFunction<Integer> score = s -> s == DeskRules.INPUT_SLOT ? 1 : ratings.get(s);
		java.util.function.ToIntFunction<Integer> prevOrder = s -> {
			int k = previous.indexOf(s);
			return k < 0 ? Integer.MAX_VALUE : k;
		};
		slots.sort(java.util.Comparator.<Integer>comparingInt(s -> -score.applyAsInt(s)).thenComparingInt(prevOrder).thenComparingInt(s -> s));
		return List.copyOf(slots);
	}

	/**
	 * 保存する形（ブロックエンティティ、design.md 6.2）。
	 *
	 * @param fixedColors 机で選んだ色（色の遺伝子の名前 → 番号。R63）。突然変異で変えない
	 * @param materialPicks 机で選んだ材料（R84）
	 * @param fixedShape 「形」のタブで選んだ物（列 → 番号。R103・R106。{@link ShapeColumns}）
	 */
	public record Saved(Snapshot current, BlueprintComponent.SiteSize siteLimit, List<String> locks, String change, List<Snapshot> history,
			List<Parent> lineage, Map<String, Integer> fixedColors, MaterialPicks materialPicks, Map<String, Integer> fixedShape) {
		public static final MapCodec<Saved> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
				Snapshot.CODEC.fieldOf("current").forGetter(Saved::current),
				BlueprintComponent.SiteSize.CODEC.fieldOf("site_limit").forGetter(Saved::siteLimit),
				Codec.STRING.listOf().optionalFieldOf("locks", List.of()).forGetter(Saved::locks),
				Codec.STRING.optionalFieldOf("mutation_strength", Change.NORMAL.id()).forGetter(Saved::change),
				Snapshot.CODEC.listOf().optionalFieldOf("history", List.of()).forGetter(Saved::history),
				Parent.CODEC.listOf().optionalFieldOf("lineage", List.of()).forGetter(Saved::lineage),
				Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("fixed_colors", Map.of()).forGetter(Saved::fixedColors),
				MaterialPicks.CODEC.optionalFieldOf("material_picks", MaterialPicks.EMPTY).forGetter(Saved::materialPicks),
				Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("fixed_shape", Map.of()).forGetter(Saved::fixedShape)
		).apply(i, Saved::new));

		public Saved {
			fixedColors = Map.copyOf(fixedColors);
			materialPicks = materialPicks == null ? MaterialPicks.EMPTY : materialPicks;
			fixedShape = fixedShape == null ? Map.of() : Map.copyOf(fixedShape);
		}

		/** 「形」のタブで選んでいない形（段階23 まで）。 */
		public Saved(Snapshot current, BlueprintComponent.SiteSize siteLimit, List<String> locks, String change, List<Snapshot> history,
				List<Parent> lineage, Map<String, Integer> fixedColors, MaterialPicks materialPicks) {
			this(current, siteLimit, locks, change, history, lineage, fixedColors, materialPicks, Map.of());
		}

		/** 材料を選んでいない形（段階18 まで）。 */
		public Saved(Snapshot current, BlueprintComponent.SiteSize siteLimit, List<String> locks, String change, List<Snapshot> history,
				List<Parent> lineage, Map<String, Integer> fixedColors) {
			this(current, siteLimit, locks, change, history, lineage, fixedColors, MaterialPicks.EMPTY);
		}

		/** 色を選んでいない形（段階12c まで）。 */
		public Saved(Snapshot current, BlueprintComponent.SiteSize siteLimit, List<String> locks, String change, List<Snapshot> history,
				List<Parent> lineage) {
			this(current, siteLimit, locks, change, history, lineage, Map.of());
		}
	}

	/** 引いた種類と材料の組。{@code spec} は材料の遺伝子の範囲を組に合わせた一覧。 */
	public record Resolved(KindDef kind, PaletteDef palette, KindSpec spec) {
		static Resolved of(KindDef kind, PaletteDef palette) {
			return new Resolved(kind, palette, palette.specFor(kind.spec()));
		}
	}

	/**
	 * 次の世代の作り方（設定をその時に読む）。見た目は、その世代の種類・材料の組・敷地で組み立てて比べる（R39）。
	 * 新しい案は、選んだ色にし（R63）、壁と柱・梁・縁取りを違う材料に、メインの色と差し色を違う色にする（R44）。
	 */
	private NextGeneration next(Resolved r, Site site) {
		Map<String, Integer> fixed = Map.copyOf(fixedColors), shape = Map.copyOf(fixedShape);
		return new NextGeneration(DeskRules.settings(), new LayoutAppearance(r.kind().builder(), site, r.palette().lookup()),
				(kind, genome, locked) -> DistinctRoles.apply(kind, withColors(kind, ShapeColumns.apply(kind, genome, shape), fixed), r.palette().lookup(), locked,
						fixed.keySet()),
				Graft.of(r.kind().builder()));
	}

	/** 選んだ色・屋根の形を遺伝子に入れる（種類にその遺伝子があれば。範囲に収める。R63・R72）。 */
	private static Genome withColors(KindSpec kind, Genome genome, Map<String, Integer> fixed) {
		Genome out = genome;
		for (Map.Entry<String, Integer> e : fixed.entrySet()) {
			Optional<com.akf.blueprints.core.shared.gene.GeneSpec> g = kind.gene(e.getKey());
			if (g.isPresent()) out = out.with(e.getKey(), g.get().clamp(e.getValue()));
		}
		return out;
	}

	private @Nullable Snapshot current;
	private Site site = new Site(9, 9, 12);
	private final Set<String> locks = new TreeSet<>();
	private Change change = Change.NORMAL;
	private History<Snapshot> history = new History<>(DeskRules.historyLimit());
	private List<Parent> lineage = List.of();
	/** 机で決められる遺伝子：色（R63）と屋根の形（R72）。 */
	public static final String ROOF_SHAPE = "roof_shape";
	public static final List<String> FIXABLE_GENES = List.of(MaterialGenes.MAIN_COLOR, MaterialGenes.ACCENT_COLOR, ROOF_SHAPE);

	/** 机で選んだ色と屋根の形（遺伝子の名前 → 値。R63・R72）。おまかせは入れない。保存の名前は前の版と同じ {@code fixed_colors}。 */
	private final Map<String, Integer> fixedColors = new TreeMap<>();
	/** 「形」のタブで選んだ物（列 → 番号。R103・R106。{@link ShapeColumns}）。おまかせは入れない。 */
	private final Map<String, Integer> fixedShape = new TreeMap<>();
	/** 机で選んだ材料（R84）。種類・材料の組を変えても残す。 */
	private MaterialPicks materialPicks = MaterialPicks.EMPTY;

	// ---- 読む ----

	/**
	 * 掛け合わせた世代の2つ目の親（案の比較の「親を切りかえる」。R56）。前の世代で2つ目に選んだ案（同じ種類で、枠の設計図でない時）。
	 * 掛け合わせた案が無い世代・記録に前の世代が無い時は空。記録は「戻る」で戻した時も、その世代を作った時の選び方を持っている。
	 */
	public Optional<Genome> secondParent() {
		if (current == null || current.parent().isEmpty()) return Optional.empty();
		List<com.akf.blueprints.core.evolve.Origin> origins = current.originList();
		if (!origins.contains(com.akf.blueprints.core.evolve.Origin.CROSSED) && !origins.contains(com.akf.blueprints.core.evolve.Origin.MUTATED_SECOND)) return Optional.empty();
		List<Snapshot> entries = history.entries();
		if (entries.isEmpty()) return Optional.empty();
		Snapshot prev = entries.getLast();
		if (!prev.kind().equals(current.kind()) || prev.selected().size() < 2) return Optional.empty();
		int slot = prev.selected().get(1);
		return slot >= 0 && slot < prev.candidates().size() ? Optional.of(prev.candidates().get(slot)) : Optional.empty();
	}

	/** 机で選んだ色（色の遺伝子の名前 → 番号）。 */
	public Map<String, Integer> fixedColors() {
		return Map.copyOf(fixedColors);
	}

	/** 「形」のタブで選んだ物（列 → 番号）。 */
	public Map<String, Integer> fixedShape() {
		return Map.copyOf(fixedShape);
	}

	/** 新しい案の範囲：敷地に合わせ（fit_site）、さらに「形」のタブで選んだ範囲に狭めた一覧（R107）。 */
	private KindSpec shaped(KindDef kind, KindSpec spec, Site site) {
		KindSpec fitted = kind.fitToSite(spec, site);
		return fitted.withRanges(ShapeColumns.ranges(fitted, fixedShape));
	}

	/** 机で選んだ材料（R84）。 */
	public MaterialPicks materialPicks() {
		return materialPicks;
	}

	public boolean started() {
		return current != null;
	}

	/** 今の世代。始めていなければ null。 */
	public @Nullable Snapshot current() {
		return current;
	}

	public Site site() {
		return site;
	}

	public Set<String> locks() {
		return Set.copyOf(locks);
	}

	public Change change() {
		return change;
	}

	public boolean canGoBack() {
		return history.canGoBack();
	}

	public List<Parent> lineage() {
		return lineage;
	}

	/** 今の種類と材料の組を引く。種類が無ければ空（材料の組が無ければ平原の組）。 */
	public Optional<Resolved> resolve(Definitions defs) {
		if (current == null) return Optional.empty();
		Optional<KindDef> kind = defs.kind(current.kind());
		Optional<PaletteDef> palette = defs.paletteOrFallback(current.palette(), materialPicks);
		if (kind.isEmpty() || palette.isEmpty()) return Optional.empty();
		return Optional.of(Resolved.of(kind.get(), palette.get()));
	}

	// ---- 操作 ----

	/** 最初の世代を作る（机を最初に開いた時・種類を変えた時）。敷地は種類の既定、記録は消す。 */
	public void start(KindDef kind, PaletteDef palette, RandomGenerator random) {
		Resolved r = Resolved.of(kind, palette);
		site = DeskRules.clampSite(kind, kind.defaultSite().width(), kind.defaultSite().depth(), kind.defaultSite().height());
		Generation g = next(r, site).first(shaped(r.kind(), r.spec(), site), random);
		current = snapshot(r, 0, g);
		history.clear();
		lineage = List.of();
	}

	/**
	 * 今の世代の案の数を、設定 {@code candidate_count} にそろえる（R38。机を開いた時、design.md 2.14）。
	 * 世代の番号・選び方（残った枠）・「戻る」の記録はそのまま。
	 *
	 * @return 変えたか
	 */
	public boolean fitCount(Definitions defs, RandomGenerator random) {
		if (current == null || current.candidates().size() == DeskRules.settings().count()) return false;
		Optional<Resolved> desk = resolve(defs);
		if (desk.isEmpty()) return false;
		Resolved r = desk.get();
		NextGeneration.Resized resized = next(r, site).resize(generation(r, site), change, locks, current.selected(), random);
		List<Integer> from = resized.from();
		List<Integer> sel = current.selected().stream()
				.map(s -> s == DeskRules.INPUT_SLOT ? s : from.indexOf(s))
				.filter(s -> s >= 0)
				.toList();
		Generation g = resized.generation();
		List<Integer> ratings = new ArrayList<>();
		List<String> themes = new ArrayList<>();
		for (int s : from) {
			ratings.add(s < 0 ? 0 : current.rating(s));
			themes.add(s < 0 ? "" : current.theme(s));
		}
		current = new Snapshot(current.kind(), current.palette(), current.generation(), g.candidates().stream().map(Candidate::genome).toList(),
				g.parentIfAny().map(Candidate::genome), g.wildSlot(), sel, Snapshot.ids(g.origins()), ratings, themes, current.preference());
		return true;
	}

	/**
	 * 枠を選ぶ・外す（design.md 4.1・2.20）。案の枠は、評価が＋なら 0 に、そうでなければ +1 にする（R78）。
	 * 枠の設計図は +1 として選ぶ・外す。
	 */
	public Optional<Notice> select(int slot, boolean hasInput) {
		if (current == null) return Optional.of(Notice.NO_KIND);
		if (slot >= 0 && slot < current.candidates().size()) return rate(slot, current.rating(slot) > 0 ? 0 : 1);
		if (slot != DeskRules.INPUT_SLOT || !hasInput) return Optional.empty();
		List<Integer> sel = new ArrayList<>(current.selected());
		if (!sel.remove(Integer.valueOf(slot))) sel.add(slot);
		current = current.withSelected(orderSelected(current.ratingList(), sel, current.candidates().size()));
		return Optional.empty();
	}

	/** 案の枠に評価（−2〜+2）を付ける（R78）。 */
	public Optional<Notice> rate(int slot, int rating) {
		if (current == null) return Optional.of(Notice.NO_KIND);
		if (slot < 0 || slot >= current.candidates().size()) return Optional.empty();
		List<Integer> ratings = new ArrayList<>(current.ratingList());
		ratings.set(slot, Math.max(-2, Math.min(2, rating)));
		current = current.withRatings(ratings);
		return Optional.empty();
	}

	/** 評価を全部外す（クリア）：案の評価を 0 にし、枠の設計図の選びも外す。 */
	public Optional<Notice> clearRatings() {
		if (current == null) return Optional.of(Notice.NO_KIND);
		current = current.cleared();
		return Optional.empty();
	}

	/** 枠の設計図が無くなった時、その選びを外す。 */
	public void inputRemoved() {
		if (current == null || !current.selected().contains(DeskRules.INPUT_SLOT)) return;
		List<Integer> sel = new ArrayList<>(current.selected());
		sel.remove(Integer.valueOf(DeskRules.INPUT_SLOT));
		current = current.withSelected(sel);
	}

	/** 次の世代へ（R3・R4・R18）。{@code input} は枠の設計図（無ければ null）。 */
	public Optional<Notice> next(Definitions defs, @Nullable BlueprintComponent input, RandomGenerator random) {
		Optional<Resolved> desk = resolve(defs);
		if (desk.isEmpty()) return Optional.of(Notice.NO_KIND);
		Resolved r = desk.get();
		List<Integer> sel = current.selected().stream().filter(s -> s != DeskRules.INPUT_SLOT || input != null).toList();
		List<Integer> ratings = current.ratingList();
		if (sel.isEmpty()) {
			// ＋の案が無い：−の評価があれば「どれも嫌」と同じ（0 の案には −1 を付けない。R78）
			if (ratings.stream().allMatch(x -> x == 0)) return Optional.of(Notice.NO_SELECTION);
			return dislike(r, ratings, random);
		}

		// 1つ目の親が枠の設計図なら、種類・材料の組をその設計図のものにする
		Resolved target = r;
		boolean inputFirst = sel.getFirst() == DeskRules.INPUT_SLOT;
		if (sel.size() == 2 && sel.contains(DeskRules.INPUT_SLOT)) {
			// 小屋と付けられる種類（R51、design.md 2.16）：子は小屋なので、小屋の方の種類・材料の組・敷地にする
			Optional<KindDef> k = defs.kind(input.kind());
			if (k.isPresent() && !k.get().id().equals(r.kind().id())) {
				if (Graft.of(r.kind().builder()).canGraft(r.kind().spec(), k.get().spec())) inputFirst = false;
				else if (Graft.of(k.get().builder()).canGraft(k.get().spec(), r.kind().spec())) inputFirst = true;
			}
		}
		if (inputFirst) {
			Optional<KindDef> k = defs.kind(input.kind());
			Optional<PaletteDef> p = defs.paletteOrFallback(input.palette(), materialPicks); // 子は机で選んだ材料（R84）
			if (k.isEmpty() || p.isEmpty()) return Optional.of(Notice.INPUT_UNKNOWN_KIND);
			target = Resolved.of(k.get(), p.get());
		}
		Site nextSite = inputFirst ? DeskRules.clampSite(target.kind(), input.site().width(), input.site().depth(), input.site().height())
				: DeskRules.clampSite(target.kind(), site.width(), site.depth(), site.height());
		// 新しい案は、遺伝子の範囲の上を次の敷地に合わせて作る（fit_site。親の遺伝子はそのまま）
		List<Candidate> parents = new ArrayList<>();
		for (int slot : sel) {
			if (slot == DeskRules.INPUT_SLOT) {
				Optional<KindDef> k = defs.kind(input.kind());
				Optional<PaletteDef> p = defs.paletteOrFallback(input.palette(), input.materialPicks()); // 設計図の材料を、机の組の番号に直す
				if (k.isEmpty() || p.isEmpty()) return Optional.of(Notice.INPUT_UNKNOWN_KIND);
				KindSpec spec = target.palette().specFor(k.get().spec());
				Genome g = remapMaterials(input.genes(), p.get(), target.palette());
				parents.add(new Candidate(shaped(k.get(), spec, nextSite), spec.normalize(g, input.sample() ? gene -> true : MaterialGenes.RARE)));
			} else {
				KindSpec spec = target.palette().specFor(r.kind().spec());
				Genome g = remapMaterials(current.candidates().get(slot), r.palette(), target.palette());
				parents.add(new Candidate(shaped(r.kind(), spec, nextSite), spec.normalize(g, MaterialGenes.RARE)));
			}
		}
		// 評価を付けた案（＋の案は並べた順。R78）と、好みの記録（R79）
		List<NextGeneration.Rated> rated = new ArrayList<>();
		for (int k = 0; k < sel.size(); k++) rated.add(new NextGeneration.Rated(parents.get(k), sel.get(k) == DeskRules.INPUT_SLOT ? 1 : ratings.get(sel.get(k))));
		Preference pref = learned(r, ratings);
		if (sel.getFirst() != DeskRules.INPUT_SLOT && current.origin(sel.getFirst()) == Origin.WILD) pref = pref.halved();
		if (!target.kind().id().equals(r.kind().id())) pref = Preference.EMPTY;
		NextGeneration.Result result = next(target, nextSite).evolve(rated, generation(r, site), change, locks, pref, random);
		if (result instanceof NextGeneration.Result.Refused(NextGeneration.Refusal reason)) return Optional.of(Notice.of(reason));
		Generation g = ((NextGeneration.Result.Made) result).generation();

		boolean usedInput = sel.contains(DeskRules.INPUT_SLOT);
		int number = current.generation() + 1;
		if (usedInput) number = Math.max(current.generation(), input.generation()) + 1;
		history.push(current.withSelected(sel));
		current = snapshot(target, number, g, pref);
		site = nextSite;
		if (usedInput) {
			List<Parent> l = new ArrayList<>();
			l.add(new Parent(input.name(), input.author().map(BlueprintComponent.Author::name).orElse("")));
			l.addAll(input.parents());
			lineage = List.copyOf(l.subList(0, Math.min(DeskRules.LINEAGE_LIMIT, l.size())));
		}
		return Optional.empty();
	}

	/** どれも嫌（R8・R80）：全部の案に −1 を付けて進めるのと同じ。作り直す前の世代も「戻る」で戻れる。 */
	public Optional<Notice> reject(Definitions defs, RandomGenerator random) {
		Optional<Resolved> desk = resolve(defs);
		if (desk.isEmpty()) return Optional.of(Notice.NO_KIND);
		List<Integer> ratings = new ArrayList<>();
		for (int i = 0; i < current.candidates().size(); i++) ratings.add(-1);
		return dislike(desk.get(), ratings, random);
	}

	/** ＋の案が無い時：評価を覚え、今の世代の親から作り直す（世代の数は進めない。R80）。 */
	private Optional<Notice> dislike(Resolved r, List<Integer> ratings, RandomGenerator random) {
		Generation now = generation(r, site);
		Preference pref = learned(r, ratings);
		List<NextGeneration.Rated> rated = new ArrayList<>();
		for (int i = 0; i < now.size(); i++) rated.add(new NextGeneration.Rated(now.get(i), ratings.get(i)));
		NextGeneration.Result result = next(r, site).evolve(rated, now, change, locks, pref, random);
		if (result instanceof NextGeneration.Result.Refused(NextGeneration.Refusal reason)) return Optional.of(Notice.of(reason));
		history.push(current.withRatings(ratings));
		current = snapshot(r, current.generation(), ((NextGeneration.Result.Made) result).generation(), pref);
		return Optional.empty();
	}

	/**
	 * 今の世代の評価を覚えた好みの記録（R79）。テーマの枠はそのまとまりに、親を変えた案は遺伝子の向きと値に数える。
	 * 掛け合わせた案・野生の案は、まとまりにも遺伝子にも数えない。
	 */
	private Preference learned(Resolved r, List<Integer> ratings) {
		Genome parent = current.parent().orElse(null);
		Genome second = secondParent().orElse(null);
		List<Preference.Rated> list = new ArrayList<>();
		for (int i = 0; i < current.candidates().size(); i++) {
			Genome p = switch (current.origin(i)) {
				case MUTATED, KEPT -> parent;
				case MUTATED_SECOND -> second;
				default -> null;
			};
			list.add(new Preference.Rated(p, current.candidates().get(i), i < ratings.size() ? ratings.get(i) : 0, current.theme(i)));
		}
		return current.preference().learn(r.spec(), list);
	}

	/** 戻る（R7）：1つ前の世代と、その時の選び方・種類・材料の組に戻す。 */
	public Optional<Notice> back(Definitions defs) {
		Optional<Snapshot> prev = history.back();
		if (prev.isEmpty()) return Optional.of(Notice.NO_HISTORY);
		current = prev.get();
		resolve(defs).ifPresent(r -> site = DeskRules.clampSite(r.kind(), site.width(), site.depth(), site.height()));
		return Optional.empty();
	}

	/** 最初へ（R7）：覚えている中でいちばん前の世代に一度に戻す。それより後の記録は消える。その世代で付けた評価も外す（一からやり直すため）。 */
	public Optional<Notice> first(Definitions defs) {
		Optional<Snapshot> oldest = history.first();
		if (oldest.isEmpty()) return Optional.of(Notice.NO_HISTORY);
		current = oldest.get().cleared();
		resolve(defs).ifPresent(r -> site = DeskRules.clampSite(r.kind(), site.width(), site.depth(), site.height()));
		return Optional.empty();
	}

	/** まとまりを止める・止めない（R6）。種類に無いまとまりは何もしない。 */
	public void toggleLock(Definitions defs, String group) {
		Optional<Resolved> r = resolve(defs);
		if (r.isEmpty() || !r.get().spec().groups().contains(group)) return;
		if (!locks.remove(group)) locks.add(group);
	}

	/** 変化の大きさ（R5）。 */
	public void setChange(Change newChange) {
		change = newChange;
	}

	/**
	 * 種類を変える：その種類の最初の世代から始める（記録は消える、design.md 2.6）。材料の組は今のまま。
	 * ただし、今の組がバイオームの組で、種類におすすめの様式（{@code default_palette}）があれば、その組にする（R62、design.md 2.17）。
	 */
	public Optional<Notice> setKind(Definitions defs, Identifier kindId, RandomGenerator random) {
		Optional<KindDef> kind = defs.kind(kindId);
		if (kind.isEmpty()) return Optional.of(Notice.NO_KIND);
		if (current != null && current.kind().equals(kindId)) return Optional.empty();
		Optional<PaletteDef> palette = defs.paletteOrFallback(current == null ? Definitions.FALLBACK_PALETTE : current.palette());
		if (palette.isEmpty()) return Optional.of(Notice.NO_KIND);
		if (palette.get().group() == PaletteDef.Group.BIOME && kind.get().defaultPalette().isPresent()) {
			Optional<PaletteDef> style = defs.palette(kind.get().defaultPalette().get());
			if (style.isPresent()) palette = style;
		}
		palette = palette.map(p -> materialPicks.applyTo(p, defs.materials())); // 選んだ材料は種類を変えても残す（R84）
		// 止めるの印と、決めた屋根の形・色を外す（R66。屋根の形の番号の意味は種類ごとに違う。色はおまかせを初めの値とする）。最初の世代に使わないよう、作る前に
		locks.clear();
		fixedColors.clear();
		fixedShape.clear();
		start(kind.get(), palette.get(), random);
		return Optional.empty();
	}

	/**
	 * 材料の組を変える：案と親の材料の遺伝子を、新しい組の範囲に収める（形は変えない、design.md 2.5）。
	 * 壁と柱・梁・縁取りが同じ材料になれば直す（R44。材料を止めていれば直さない）。
	 */
	public Optional<Notice> setPalette(Definitions defs, Identifier paletteId) {
		Optional<Resolved> desk = resolve(defs);
		Optional<PaletteDef> palette = defs.palette(paletteId, materialPicks);
		if (desk.isEmpty() || palette.isEmpty()) return Optional.of(Notice.NO_KIND);
		if (current.palette().equals(paletteId)) return Optional.empty();
		KindSpec spec = palette.get().specFor(desk.get().kind().spec());
		MaterialLookup lookup = palette.get().lookup();
		List<Genome> candidates = current.candidates().stream().map(g -> DistinctRoles.apply(spec, spec.normalize(g, MaterialGenes.RARE), lookup, locks, fixedColors.keySet())).toList();
		Optional<Genome> parent = current.parent().map(g -> DistinctRoles.apply(spec, spec.normalize(g, MaterialGenes.RARE), lookup, locks, fixedColors.keySet()));
		current = current.withGenes(paletteId, candidates, parent);
		return Optional.empty();
	}

	/**
	 * 色を選ぶ（R63、design.md 2.17）：今の世代の全部の案と親の {@code gene}（{@code main_color}・{@code accent_color}）を {@code value} にし、
	 * それからは突然変異で変えない。0（おまかせ）なら選びを外す（案は 0 にする）。メインと差し色が同じになれば、選んでいない方を動かす。
	 */
	public Optional<Notice> setColor(Definitions defs, String gene, int value) {
		if (gene.equals(ROOF_SHAPE)) return setRoof(defs, value);
		if (!MaterialGenes.COLOR_GENES.contains(gene)) return Optional.empty();
		Optional<Resolved> desk = resolve(defs);
		if (desk.isEmpty()) return Optional.of(Notice.NO_KIND);
		int v = Math.max(0, Math.min(MaterialGenes.COLOR_COUNT, value));
		if (v == 0) fixedColors.remove(gene);
		else fixedColors.put(gene, v);
		KindSpec spec = desk.get().spec();
		if (spec.gene(gene).isEmpty()) return Optional.empty();
		MaterialLookup lookup = desk.get().palette().lookup();
		Set<String> fixed = fixedColors.keySet();
		java.util.function.UnaryOperator<Genome> set = g -> DistinctRoles.apply(spec, spec.normalize(g, MaterialGenes.RARE).with(gene, v), lookup, locks, fixed);
		current = current.withGenes(current.palette(), current.candidates().stream().map(set).toList(), current.parent().map(set));
		return Optional.empty();
	}

	/**
	 * 屋根の形を決める（R72、design.md 2.18）：今の世代の全部の案と親の {@code roof_shape} を {@code value} にし、それからは新しい案でも
	 * 同じ値にする。負の値（おまかせ）なら外す（案はそのまま）。種類に屋根の形が無ければ何もしない。
	 */
	private Optional<Notice> setRoof(Definitions defs, int value) {
		Optional<Resolved> desk = resolve(defs);
		if (desk.isEmpty()) return Optional.of(Notice.NO_KIND);
		KindSpec spec = desk.get().spec();
		Optional<com.akf.blueprints.core.shared.gene.GeneSpec> gene = spec.gene(ROOF_SHAPE);
		if (gene.isEmpty()) return Optional.empty();
		if (value < 0) {
			fixedColors.remove(ROOF_SHAPE);
			return Optional.empty();
		}
		int v = gene.get().clamp(value);
		fixedColors.put(ROOF_SHAPE, v);
		java.util.function.UnaryOperator<Genome> set = g -> spec.normalize(g, MaterialGenes.RARE).with(ROOF_SHAPE, v);
		current = current.withGenes(current.palette(), current.candidates().stream().map(set).toList(), current.parent().map(set));
		return Optional.empty();
	}

	/**
	 * 「形」のタブで選ぶ（R103・R106・R107、design.md 2.28）：列 {@code column} を番号 {@code value} にし、今の世代の全部の案と親の遺伝子を、
	 * その範囲に収める。それからは新しい案もその範囲の中で作る。負の値（おまかせ）なら外す（案はそのまま）。選べない番号は何もしない。
	 */
	public Optional<Notice> setShape(Definitions defs, String column, int value) {
		if (!ShapeColumns.isColumn(column)) return Optional.empty();
		Optional<Resolved> desk = resolve(defs);
		if (desk.isEmpty()) return Optional.of(Notice.NO_KIND);
		if (value < 0) {
			fixedShape.remove(column);
			return Optional.empty();
		}
		KindSpec spec = desk.get().spec();
		if (!ShapeColumns.values(spec, column).contains(value)) return Optional.empty();
		// 平面の形を選んでいる時は、張り出しの数は選べない（平面の形が決める）
		if (column.equals(ShapeColumns.WING_COUNT) && fixedShape.containsKey(ShapeColumns.PLAN_SHAPE)) return Optional.empty();
		fixedShape.put(column, value);
		if (column.equals(ShapeColumns.PLAN_SHAPE)) fixedShape.remove(ShapeColumns.WING_COUNT);
		KindSpec narrowed = shaped(desk.get().kind(), spec, site);
		Map<String, Integer> shape = Map.copyOf(fixedShape);
		java.util.function.UnaryOperator<Genome> set = g -> ShapeColumns.apply(narrowed, spec.normalize(g, MaterialGenes.RARE), shape);
		current = current.withGenes(current.palette(), current.candidates().stream().map(set).toList(), current.parent().map(set));
		return Optional.empty();
	}

	/**
	 * 使う材料を1つ選ぶ・外す（R84、design.md 2.23）。{@code part} は {@link MaterialPicks#PARTS}。材料の一式に無い・ガラスなら何もしない。
	 * 1つの所に {@link MaterialPicks#LIMIT} を超えて選ぶ時は断る。変えたら今の世代の案と親に、材料の役割（R44）を当て直す。
	 */
	public Optional<Notice> setPick(Definitions defs, String part, Identifier material, boolean add) {
		if (!MaterialPicks.PARTS.contains(part)) return Optional.empty();
		MaterialDef m = defs.materials().get(material);
		if (add && (m == null || !MaterialPicks.pickable(m))) return Optional.empty();
		if (add && !materialPicks.get(part).contains(material) && materialPicks.get(part).size() >= MaterialPicks.LIMIT) return Optional.of(Notice.PICK_LIMIT);
		return changePicks(defs, materialPicks.with(part, material, add));
	}

	/**
	 * 使わない材料を1つ足す・外す（R89、design.md 2.26）。足すと、その所の使う材料からは外れる。材料の一式に無い・ガラスなら何もしない。
	 * 1つの所に {@link MaterialPicks#AVOID_LIMIT} を超えて足す時は断る。
	 */
	public Optional<Notice> setAvoid(Definitions defs, String part, Identifier material, boolean add) {
		if (!MaterialPicks.PARTS.contains(part)) return Optional.empty();
		MaterialDef m = defs.materials().get(material);
		if (add && (m == null || !MaterialPicks.pickable(m))) return Optional.empty();
		if (add && !materialPicks.avoided(part).contains(material) && materialPicks.avoided(part).size() >= MaterialPicks.AVOID_LIMIT) {
			return Optional.of(Notice.AVOID_LIMIT);
		}
		return changePicks(defs, materialPicks.withAvoid(part, material, add));
	}

	/** 1つの所の選んだ材料（使う・使わない）を全部外す（おまかせ。R84・R89）。 */
	public Optional<Notice> clearPicks(Definitions defs, String part) {
		return changePicks(defs, materialPicks.cleared(part));
	}

	private Optional<Notice> changePicks(Definitions defs, MaterialPicks picks) {
		if (picks.equals(materialPicks)) return Optional.empty();
		materialPicks = picks;
		Optional<Resolved> desk = resolve(defs);
		if (desk.isEmpty()) return Optional.empty();
		KindSpec spec = desk.get().spec();
		MaterialLookup lookup = desk.get().palette().lookup();
		java.util.function.UnaryOperator<Genome> fix = g -> DistinctRoles.apply(spec, spec.normalize(g, MaterialGenes.RARE), lookup, locks, fixedColors.keySet());
		current = current.withGenes(current.palette(), current.candidates().stream().map(fix).toList(), current.parent().map(fix));
		return Optional.empty();
	}

	/**
	 * 取り込んだ建物の近い案を、今の世代にする（R108〜R110、design.md 2.29「机に入れる」）。遺伝子は種類と材料の組の範囲に収め、敷地は上限に収める。
	 * 同じ種類なら、今の世代を「戻る」の記録に残す。違う種類なら、種類を変えた時と同じく記録・止める印・決めた色と形を消す（Q77）。
	 * 世代は 0、親は無し、生まれは全部「取り込み」。親の記録には、ファイルの名前を入れる。案の数が机の数より少なければ、{@link #fitCount} で足す。
	 *
	 * @param genomes 近い順の遺伝子（1つ以上）
	 * @param file    ファイルの名前（{@link DeskRules#NAME_LIMIT} 文字まで）
	 */
	public Optional<Notice> importCandidates(Definitions defs, Identifier kindId, Identifier paletteId, int width, int depth, int height, List<Genome> genomes,
			String file, RandomGenerator random) {
		Optional<KindDef> kind = defs.kind(kindId);
		if (kind.isEmpty() || kind.get().hidden() || genomes.isEmpty()) return Optional.of(Notice.NO_KIND);
		Optional<PaletteDef> palette = defs.palette(paletteId, materialPicks).or(() -> defs.paletteOrFallback(
				current == null ? Definitions.FALLBACK_PALETTE : current.palette(), materialPicks));
		if (palette.isEmpty()) return Optional.of(Notice.NO_KIND);
		Resolved r = Resolved.of(kind.get(), palette.get());
		if (current != null && current.kind().equals(kindId)) {
			history.push(current);
		} else {
			history.clear();
			locks.clear();
			fixedColors.clear();
			fixedShape.clear();
		}
		site = DeskRules.clampSite(kind.get(), width, depth, height);
		List<Genome> candidates = genomes.stream().limit(DeskRules.MAX_COUNT).map(g -> r.spec().normalize(g, false)).toList(); // 取り込んだ案は範囲に収める
		List<String> origins = candidates.stream().map(g -> Origin.IMPORTED.id()).toList();
		current = new Snapshot(kind.get().id(), palette.get().id(), 0, candidates, Optional.empty(), -1, List.of(), origins, List.of(), List.of(),
				Preference.EMPTY);
		String name = file == null ? "" : file.strip();
		if (name.length() > DeskRules.NAME_LIMIT) name = name.substring(0, DeskRules.NAME_LIMIT);
		lineage = List.of(new Parent(name + ".litematic", ""));
		fitCount(defs, random);
		return Optional.empty();
	}

	/** 敷地の上限を変える（種類の範囲に収める）。遺伝子は変えない。 */
	public void setSite(Definitions defs, int width, int depth, int height) {
		resolve(defs).ifPresent(r -> site = DeskRules.clampSite(r.kind(), width, depth, height));
	}

	/**
	 * 設計図にする（R16）。画面で大きくした案（{@code slot}）を使い、評価は見ない（R81）。紙は使う側が確かめて取る。
	 *
	 * @param slot 案の番号
	 * @return 設計図の付加情報か、断った訳
	 */
	public Result make(Definitions defs, int slot, String name, BlueprintComponent.@Nullable Author author) {
		Optional<Resolved> desk = resolve(defs);
		if (desk.isEmpty()) return new Result(null, Notice.NO_KIND);
		if (slot < 0 || slot >= current.candidates().size()) return new Result(null, Notice.NOT_CANDIDATE);
		Resolved r = desk.get();
		Genome genome = r.spec().normalize(current.candidates().get(slot), MaterialGenes.RARE);
		String trimmed = name == null ? "" : name.strip();
		if (trimmed.length() > DeskRules.NAME_LIMIT) trimmed = trimmed.substring(0, DeskRules.NAME_LIMIT);
		BlueprintComponent bp = new BlueprintComponent(BlueprintComponent.DATA_VERSION, r.kind().id(), r.palette().id(), genome,
				BlueprintComponent.SiteSize.of(site), trimmed, Optional.ofNullable(author), current.generation(), lineage, false, List.of(), materialPicks);
		return new Result(bp, null);
	}

	/** {@link #make} の結果。どちらか一方が null。 */
	public record Result(@Nullable BlueprintComponent blueprint, @Nullable Notice notice) {
	}

	// ---- 保存 ----

	public Optional<Saved> save() {
		if (current == null) return Optional.empty();
		return Optional.of(new Saved(current, BlueprintComponent.SiteSize.of(site), List.copyOf(locks), change.id(), history.entries(), lineage,
				fixedColors, materialPicks, fixedShape));
	}

	public void load(Saved saved) {
		current = saved.current();
		BlueprintComponent.SiteSize s = saved.siteLimit();
		site = new Site(Math.max(Site.MIN_SIDE, s.width()), Math.max(Site.MIN_SIDE, s.depth()), Math.max(Site.MIN_HEIGHT, s.height()));
		locks.clear();
		locks.addAll(saved.locks());
		change = Change.byId(saved.change()).orElse(Change.NORMAL);
		history = new History<>(DeskRules.historyLimit(), saved.history());
		lineage = List.copyOf(saved.lineage());
		fixedColors.clear();
		saved.fixedColors().forEach((gene, v) -> {
			if (MaterialGenes.COLOR_GENES.contains(gene) ? v > 0 : gene.equals(ROOF_SHAPE) && v >= 0) fixedColors.put(gene, v);
		});
		materialPicks = saved.materialPicks();
		fixedShape.clear();
		saved.fixedShape().forEach((column, v) -> {
			if (ShapeColumns.isColumn(column) && v >= 0) fixedShape.put(column, v);
		});
	}

	// ---- 中で使う ----

	/**
	 * 今の世代を、core の世代の形にする（種類は今の材料の組に合わせ、範囲の上を敷地に合わせた一覧。遺伝子は狭める前の範囲に収める）。
	 */
	private Generation generation(Resolved r, Site site) {
		KindSpec fitted = shaped(r.kind(), r.spec(), site);
		List<Candidate> cs = current.candidates().stream().map(g -> new Candidate(fitted, r.spec().normalize(g, MaterialGenes.RARE))).toList();
		Candidate parent = current.parent().map(g -> new Candidate(fitted, r.spec().normalize(g, MaterialGenes.RARE))).orElse(null);
		int wild = current.wildSlot() < cs.size() ? current.wildSlot() : -1;
		return new Generation(cs, parent, wild, current.originList(), current.themes());
	}

	private static Snapshot snapshot(Resolved r, int number, Generation g) {
		return snapshot(r, number, g, Preference.EMPTY);
	}

	private static Snapshot snapshot(Resolved r, int number, Generation g, Preference preference) {
		return new Snapshot(r.kind().id(), r.palette().id(), number, g.candidates().stream().map(Candidate::genome).toList(),
				g.parentIfAny().map(Candidate::genome), g.wildSlot(), List.of(), Snapshot.ids(g.origins()), List.of(), g.themes(), preference);
	}

	/**
	 * 材料の遺伝子を、材料の ID で別の材料の組の番号に直す（design.md 2.6）。同じ材料が無い遺伝子はそのまま（後で範囲に収める）。
	 */
	public static Genome remapMaterials(Genome genome, PaletteDef from, PaletteDef to) {
		if (from.roles().equals(to.roles())) return genome; // 同じ組でも、選んだ材料（R84）が違えば直す
		Genome out = genome;
		for (String gene : BuildingPlan.MATERIAL_GENES) {
			if (!genome.has(gene)) continue;
			MaterialDef m = from.material(gene, genome.get(gene, 0));
			List<MaterialDef> list = to.roles().get(gene);
			for (int i = 0; i < list.size(); i++) {
				if (list.get(i).id().equals(m.id())) {
					out = out.with(gene, i);
					break;
				}
			}
		}
		return out;
	}
}
