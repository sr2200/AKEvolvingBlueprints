package com.akf.blueprints.data;

import com.akf.blueprints.core.layout.BuildingPlan;
import com.akf.blueprints.core.layout.MaterialGenes;
import com.akf.blueprints.core.layout.MaterialLookup;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.gene.KindSpec;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;

/**
 * 材料の組（{@code ak_blueprints/palette/<id>.json}、design.md 7.2）。
 *
 * @param id         材料の組の ID
 * @param biomes     最初の材料の組に選ぶバイオーム（ID か、{@code #} を付けたタグ）
 * @param priority   合う組が2つ以上の時、大きい方を選ぶ
 * @param decoration 使う飾り（無ければ {@link DecorationDef#NONE}）
 * @param roles      材料の遺伝子の名前（{@link BuildingPlan#MATERIAL_GENES}）→ 材料の候補（見た目の近い順。空でない）。
 *                   {@link BuildingPlan#MATERIAL_FALLBACK} の役割は省ける（代わりの役割の候補を使う）
 * @param group      机の一覧の列（段階12、R62）
 * @param order      列の中の順（小さい順。省くと {@link #DEFAULT_ORDER}）
 * @param weights    様式の出やすさ：種類の ID → 遺伝子 → 重み（自由に選ぶ時、種類の重みに代わる。R62）
 * @param colors     自由に選ぶ時に出してよい色の ID（空なら全部。R63）
 * @param colorTable 色の一覧（番号の順。読み込みで付ける。R63）。空なら色の遺伝子は効かない
 * @param picks      机で選んだ材料（材料の遺伝子 → 材料。R84）。{@link #picked} で付ける。{@code roles} はもう選んだ材料でしぼってある
 * @param avoid      机で「使わない」にした材料（材料の遺伝子 → 材料。R89）。{@link #picked} で付ける。{@code roles} からはもう外してある
 */
public record PaletteDef(Identifier id, List<String> biomes, int priority, DecorationDef decoration, Map<String, List<MaterialDef>> roles,
		Group group, int order, Map<String, Map<String, List<Integer>>> weights, List<String> colors, List<ColorDef> colorTable,
		Map<String, List<MaterialDef>> picks, Map<String, List<MaterialDef>> avoid) {
	/** {@code order} を省いた時の値。 */
	public static final int DEFAULT_ORDER = 1000;

	/** 机の一覧の列（{@code group}。段階12、R62）。 */
	public enum Group {
		/** バイオームの組（最初の材料の組に選ばれる）。 */
		BIOME,
		/** アジアの様式。 */
		ASIA,
		/** ヨーロッパの様式。 */
		EUROPE,
		/** そのほかの様式。 */
		OTHER;

		public String key() {
			return name().toLowerCase(Locale.ROOT);
		}

		public static Optional<Group> byKey(String key) {
			for (Group g : values()) if (g.key().equals(key)) return Optional.of(g);
			return Optional.empty();
		}
	}

	/** 段階12 より前の項目だけの組（バイオームの列・順は既定・重みと色なし）。 */
	public PaletteDef(Identifier id, List<String> biomes, int priority, DecorationDef decoration, Map<String, List<MaterialDef>> roles) {
		this(id, biomes, priority, decoration, roles, Group.BIOME, DEFAULT_ORDER, Map.of(), List.of(), List.of());
	}

	/** 使わない材料の無い組（段階19 の形）。 */
	public PaletteDef(Identifier id, List<String> biomes, int priority, DecorationDef decoration, Map<String, List<MaterialDef>> roles,
			Group group, int order, Map<String, Map<String, List<Integer>>> weights, List<String> colors, List<ColorDef> colorTable,
			Map<String, List<MaterialDef>> picks) {
		this(id, biomes, priority, decoration, roles, group, order, weights, colors, colorTable, picks, Map.of());
	}

	/** 材料を選んでいない組（段階18 までの形）。 */
	public PaletteDef(Identifier id, List<String> biomes, int priority, DecorationDef decoration, Map<String, List<MaterialDef>> roles,
			Group group, int order, Map<String, Map<String, List<Integer>>> weights, List<String> colors, List<ColorDef> colorTable) {
		this(id, biomes, priority, decoration, roles, group, order, weights, colors, colorTable, Map.of());
	}

	/** 色の一覧の無い組（段階12c の形）。 */
	public PaletteDef(Identifier id, List<String> biomes, int priority, DecorationDef decoration, Map<String, List<MaterialDef>> roles,
			Group group, int order, Map<String, Map<String, List<Integer>>> weights, List<String> colors) {
		this(id, biomes, priority, decoration, roles, group, order, weights, colors, List.of());
	}

	public PaletteDef {
		biomes = List.copyOf(biomes);
		colors = List.copyOf(colors);
		colorTable = List.copyOf(colorTable);
		Map<String, List<MaterialDef>> p = new LinkedHashMap<>();
		if (picks != null) picks.forEach((gene, list) -> {
			if (list != null && !list.isEmpty()) p.put(gene, List.copyOf(list));
		});
		picks = Collections.unmodifiableMap(p);
		Map<String, List<MaterialDef>> av = new LinkedHashMap<>();
		if (avoid != null) avoid.forEach((gene, list) -> {
			if (list != null && !list.isEmpty()) av.put(gene, List.copyOf(list));
		});
		avoid = Collections.unmodifiableMap(av);
		Map<String, Map<String, List<Integer>>> w = new LinkedHashMap<>();
		weights.forEach((kind, genes) -> {
			Map<String, List<Integer>> m = new LinkedHashMap<>();
			genes.forEach((gene, list) -> {
				int sum = 0;
				for (int v : list) {
					if (v < 0) throw new IllegalArgumentException("palette " + id + ": negative weight for " + kind + " " + gene);
					sum += v;
				}
				if (list.isEmpty() || sum == 0) throw new IllegalArgumentException("palette " + id + ": all weights are 0 for " + kind + " " + gene);
				m.put(gene, List.copyOf(list));
			});
			w.put(kind, Collections.unmodifiableMap(m));
		});
		weights = Collections.unmodifiableMap(w);
		Map<String, List<MaterialDef>> copy = new LinkedHashMap<>();
		for (String role : BuildingPlan.MATERIAL_GENES) {
			List<MaterialDef> list = roles.get(role);
			if ((list == null || list.isEmpty()) && BuildingPlan.MATERIAL_FALLBACK.containsKey(role)) list = copy.get(BuildingPlan.MATERIAL_FALLBACK.get(role));
			if (list == null || list.isEmpty()) throw new IllegalArgumentException("palette " + id + " has no " + role);
			copy.put(role, List.copyOf(list));
		}
		roles = Collections.unmodifiableMap(copy);
	}

	/** 材料の遺伝子の候補の数。 */
	public int count(String role) {
		List<MaterialDef> list = roles.get(role);
		return list == null ? 0 : list.size();
	}

	/** 材料。番号が候補の外なら、いちばん近い候補（design.md 2.5）。 */
	public MaterialDef material(String role, int index) {
		List<MaterialDef> list = roles.get(role);
		if (list == null) throw new IllegalArgumentException("unknown material gene: " + role);
		return list.get(Math.max(0, Math.min(list.size() - 1, index)));
	}

	/** 直す決まり（壁と屋根が同じ材料にならない）が使う、番号 → 材料の ID。候補の外は null。遺伝子の色でしぼれる（R63）。 */
	public MaterialLookup lookup() {
		return new MaterialLookup() {
			@Override
			public String material(String gene, int index) {
				List<MaterialDef> list = roles.get(gene);
				return list == null || index < 0 || index >= list.size() ? null : list.get(index).id().toString();
			}

			@Override
			public MaterialLookup forGenome(Genome genome) {
				PaletteDef c = colored(genome);
				return c == PaletteDef.this ? this : c.lookup();
			}

			@Override
			public com.akf.blueprints.core.layout.FurnitureSet furniture() {
				return decoration.furniture();
			}
		};
	}

	/** 色の番号の色（無ければ null）。 */
	public ColorDef color(int index) {
		return index >= 1 && index <= colorTable.size() ? colorTable.get(index - 1) : null;
	}

	/**
	 * 遺伝子の色（{@code main_color}・{@code accent_color}）で、壁と差し色の候補をしぼった組（R63、design.md 2.17）。
	 * 組の候補と色の候補の両方にある材料にしぼり、両方に無ければ色の候補にする（色を優先。Q38）。
	 * 並びの数は元のまま（しぼった並びをくり返す）なので、材料の遺伝子の番号は、しぼった並びの数で割った余りで当たる。
	 * 色がおまかせなら自分のまま。
	 */
	public PaletteDef colored(Genome genome) {
		ColorDef main = color(genome.get(MaterialGenes.MAIN_COLOR, 0));
		ColorDef accent = color(genome.get(MaterialGenes.ACCENT_COLOR, 0));
		if (main == null && accent == null) return this;
		Map<String, List<MaterialDef>> r = new LinkedHashMap<>(roles);
		if (main != null) {
			// 壁の材料を選んでいれば、選んだ材料を優先する（選んだうち色に合う物。無ければ色は効かない。R84）
			List<MaterialDef> picked = picks.get("wall");
			// 使わない材料（R89）は色の候補からも外す（全部外れる時は外さない）
			if (picked == null) r.put("wall", narrow(roles.get("wall"), without(main.wall(), avoid.getOrDefault("wall", List.of()))));
			else {
				List<MaterialDef> both = picked.stream().filter(main.wall()::contains).toList();
				if (!both.isEmpty()) r.put("wall", repeat(both, roles.get("wall").size()));
			}
		}
		if (accent != null) r.put("accent", narrow(roles.get("accent"), accent.accent()));
		return new PaletteDef(id, biomes, priority, decoration, r, group, order, weights, colors, colorTable, picks, avoid);
	}

	/**
	 * 机で選んだ材料（R84、design.md 2.23）で候補をしぼった組。選んだ遺伝子の候補を、選んだ材料の並びのくり返しにする（並びの数は元のまま。
	 * 色と同じく、遺伝子の範囲は変わらない）。材料の組に無い材料もそのまま使う。何も選んでいなければ自分のまま。
	 *
	 * @param chosen 材料の遺伝子 → 選んだ材料（{@link MaterialPicks#resolve}）
	 */
	public PaletteDef picked(Map<String, List<MaterialDef>> chosen) {
		return picked(chosen, Map.of());
	}

	/**
	 * 使う材料（{@link #picked(Map)}）と使わない材料（R89、design.md 2.26）でしぼった組。使う材料を選んでいない遺伝子は、候補から使わない材料を外し、
	 * 残りのくり返しにする（並びの数は元のまま）。全部外れてしまう時は外さない。使う材料を選んだ遺伝子は、使う材料が先（使わない材料は効かない）。
	 *
	 * @param avoided 材料の遺伝子 → 使わない材料（{@link MaterialPicks#resolveAvoid}）
	 */
	public PaletteDef picked(Map<String, List<MaterialDef>> chosen, Map<String, List<MaterialDef>> avoided) {
		if (chosen.isEmpty() && avoided.isEmpty()) return this;
		Map<String, List<MaterialDef>> r = new LinkedHashMap<>(roles);
		chosen.forEach((gene, list) -> {
			List<MaterialDef> now = roles.get(gene);
			if (now != null && !list.isEmpty()) r.put(gene, repeat(list, now.size()));
		});
		avoided.forEach((gene, list) -> {
			List<MaterialDef> now = roles.get(gene);
			if (now == null || chosen.containsKey(gene)) return;
			List<MaterialDef> rest = without(now, list);
			if (rest != now) r.put(gene, repeat(rest, now.size()));
		});
		return new PaletteDef(id, biomes, priority, decoration, r, group, order, weights, colors, colorTable, chosen, avoided);
	}

	/** {@code list} から {@code avoid} を外した並び。何も外れない・全部外れる時は {@code list} のまま。 */
	private static List<MaterialDef> without(List<MaterialDef> list, List<MaterialDef> avoid) {
		if (avoid.isEmpty()) return list;
		List<MaterialDef> rest = list.stream().filter(m -> !avoid.contains(m)).toList();
		return rest.isEmpty() || rest.size() == list.size() ? list : rest;
	}

	private static List<MaterialDef> repeat(List<MaterialDef> list, int size) {
		List<MaterialDef> out = new ArrayList<>(size);
		for (int i = 0; i < size; i++) out.add(list.get(i % list.size()));
		return out;
	}

	private static List<MaterialDef> narrow(List<MaterialDef> palette, List<MaterialDef> color) {
		List<MaterialDef> both = new ArrayList<>();
		for (MaterialDef m : palette) if (color.contains(m)) both.add(m);
		if (both.isEmpty()) both = color;
		return repeat(both, palette.size());
	}

	/**
	 * 材料の遺伝子の範囲を、この組の候補の数にした種類の遺伝子の一覧。様式の出やすさ（{@code weights}）があれば、その遺伝子の重みを代える
	 * （重みは自由に選ぶ時だけ効く。R62、design.md 2.17）。
	 */
	public KindSpec specFor(KindSpec kind) {
		KindSpec spec = MaterialGenes.specFor(kind, this::count);
		Map<String, List<Integer>> w = new LinkedHashMap<>(colorWeights(spec));
		w.putAll(weightsFor(kind.id()));
		return w.isEmpty() ? spec : spec.withWeights(w);
	}

	/**
	 * 様式の色（{@code colors}）：自由に選ぶ時に、書いた色とおまかせだけが出る重み（おまかせは色の数の2倍）。書いていなければ空（R63）。
	 */
	private Map<String, List<Integer>> colorWeights(KindSpec spec) {
		if (colors.isEmpty() || colorTable.isEmpty()) return Map.of();
		Map<String, List<Integer>> out = new LinkedHashMap<>();
		for (String name : MaterialGenes.COLOR_GENES) {
			spec.gene(name).ifPresent(g -> {
				List<Integer> list = new ArrayList<>();
				int allowed = 0;
				for (int i = 1; i <= g.max(); i++) {
					ColorDef c = color(i);
					boolean ok = c != null && (colors.contains(c.id().toString()) || colors.contains(c.id().getPath()));
					list.add(ok ? 1 : 0);
					if (ok) allowed++;
				}
				list.addFirst(Math.max(1, 2 * allowed));
				out.put(name, list);
			});
		}
		return out;
	}

	/** 種類（ID。名前空間を省いた書き方も合う）の様式の出やすさ。 */
	public Map<String, List<Integer>> weightsFor(String kindId) {
		Map<String, List<Integer>> exact = weights.get(kindId);
		if (exact != null) return exact;
		for (Map.Entry<String, Map<String, List<Integer>>> e : weights.entrySet()) {
			String key = e.getKey();
			if ((!key.contains(":") || !kindId.contains(":")) && path(key).equals(path(kindId))) return e.getValue();
		}
		return Map.of();
	}

	private static String path(String id) {
		int i = id.indexOf(':');
		return i < 0 ? id : id.substring(i + 1);
	}

	/** バイオームが {@code biomes} のどれかに合うか。 */
	public boolean matches(Holder<Biome> biome) {
		for (String entry : biomes) {
			if (entry.startsWith("#")) {
				Identifier tag = Identifier.tryParse(entry.substring(1));
				if (tag != null && biome.is(TagKey.create(Registries.BIOME, tag))) return true;
			} else {
				Identifier biomeId = Identifier.tryParse(entry);
				if (biomeId != null && biome.is(biomeId)) return true;
			}
		}
		return false;
	}

	public Optional<Identifier> decorationId() {
		return decoration == DecorationDef.NONE ? Optional.empty() : Optional.of(decoration.id());
	}
}
