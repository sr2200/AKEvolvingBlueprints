package com.akf.blueprints.data;

import com.akf.blueprints.AkBlueprints;
import com.akf.blueprints.core.layout.LayoutBuilder;
import com.akf.blueprints.core.layout.Layouts;
import com.akf.blueprints.core.layout.MaterialGenes;
import com.akf.blueprints.core.layout.Site;
import com.akf.blueprints.core.layout.SiteFit;
import com.akf.blueprints.core.shared.gene.GeneSpec;
import com.akf.blueprints.core.shared.gene.KindSpec;
import com.akf.blueprints.data.DecorationDef.Slot;
import com.akf.blueprints.data.MaterialDef.Shape;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Function;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;

/**
 * データパックから読んだ定義の一式（種類・材料の組・材料の一式・飾り。design.md 7章）。変えられない。
 * {@link BlueprintData} が読み直すたびに、{@link #current()} をまるごと入れかえる。
 */
public final class Definitions {
	/** 合う材料の組が無い時・設計図の材料の組が無い時に使う組。 */
	public static final Identifier FALLBACK_PALETTE = AkBlueprints.id("plains");
	public static final Definitions EMPTY = new Definitions(Map.of(), Map.of(), Map.of(), Map.of());

	private static volatile Definitions current = EMPTY;

	private final Map<Identifier, KindDef> kinds;
	private final Map<Identifier, PaletteDef> palettes;
	private final Map<Identifier, MaterialDef> materials;
	private final Map<Identifier, DecorationDef> decorations;

	private Definitions(Map<Identifier, KindDef> kinds, Map<Identifier, PaletteDef> palettes, Map<Identifier, MaterialDef> materials,
			Map<Identifier, DecorationDef> decorations) {
		this.kinds = Collections.unmodifiableMap(new TreeMap<>(kinds));
		this.palettes = Collections.unmodifiableMap(new TreeMap<>(palettes));
		this.materials = Collections.unmodifiableMap(new TreeMap<>(materials));
		this.decorations = Collections.unmodifiableMap(new TreeMap<>(decorations));
	}

	public static Definitions current() {
		return current;
	}

	static void replace(Definitions definitions) {
		current = definitions;
	}

	/** ID の順の種類。 */
	public Collection<KindDef> kinds() {
		return kinds.values();
	}

	public Optional<KindDef> kind(Identifier id) {
		return Optional.ofNullable(kinds.get(id));
	}

	public Collection<PaletteDef> palettes() {
		return palettes.values();
	}

	public Optional<PaletteDef> palette(Identifier id) {
		return Optional.ofNullable(palettes.get(id));
	}

	/** 材料の組。無ければ平原の組、それも無ければ ID のいちばん前の組。1つも無ければ空。 */
	public Optional<PaletteDef> paletteOrFallback(Identifier id) {
		PaletteDef p = palettes.get(id);
		if (p != null) return Optional.of(p);
		p = palettes.get(FALLBACK_PALETTE);
		if (p != null) return Optional.of(p);
		return palettes.values().stream().findFirst();
	}

	/** バイオームに合う材料の組（{@code priority} の大きい方。同じなら ID の順）。無ければ平原の組（design.md 2.5）。 */
	public Optional<PaletteDef> paletteFor(Holder<Biome> biome) {
		return palettes.values().stream()
				.filter(p -> p.matches(biome))
				.max(Comparator.comparingInt(PaletteDef::priority).thenComparing(PaletteDef::id, Comparator.reverseOrder()))
				.or(() -> paletteOrFallback(FALLBACK_PALETTE));
	}

	public Map<Identifier, MaterialDef> materials() {
		return materials;
	}

	public Map<Identifier, DecorationDef> decorations() {
		return decorations;
	}

	// ---- 読み込み ----

	/** 読み込みの結果：定義の一式と、見つけたおかしな所（ログに出す）。 */
	public record Loaded(Definitions definitions, List<String> warnings) {
	}

	private record SiteJson(int width, int depth, int height) {
		static final Codec<SiteJson> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.INT.fieldOf("width").forGetter(SiteJson::width),
				Codec.INT.fieldOf("depth").forGetter(SiteJson::depth),
				Codec.INT.fieldOf("height").forGetter(SiteJson::height)
		).apply(i, SiteJson::new));

		Site toSite(int maxW, int maxD, int maxH) {
			return new Site(Math.max(Site.MIN_SIDE, Math.min(maxW, width)), Math.max(Site.MIN_SIDE, Math.min(maxD, depth)),
					Math.max(Site.MIN_HEIGHT, Math.min(maxH, height)));
		}
	}

	/** 遺伝子の {@code fit_site}（{@link SiteFit}）。{@code at_least} を省くと遺伝子の範囲の下。 */
	private record FitJson(String axis, int minus, int per, Optional<Integer> atLeast) {
		static final Codec<FitJson> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.STRING.fieldOf("axis").forGetter(FitJson::axis),
				Codec.INT.optionalFieldOf("minus", 0).forGetter(FitJson::minus),
				Codec.INT.optionalFieldOf("per", 1).forGetter(FitJson::per),
				Codec.INT.optionalFieldOf("at_least").forGetter(FitJson::atLeast)
		).apply(i, FitJson::new));

		SiteFit toFit(String gene, int min) {
			SiteFit.Axis a;
			try {
				a = SiteFit.Axis.valueOf(axis.toUpperCase(java.util.Locale.ROOT));
			} catch (IllegalArgumentException e) {
				throw new IllegalArgumentException("gene " + gene + ": unknown fit_site axis " + axis);
			}
			if (per < 1) throw new IllegalArgumentException("gene " + gene + ": fit_site per < 1");
			return new SiteFit(a, minus, per, atLeast.orElse(min));
		}
	}

	private record GeneJson(String group, Optional<Integer> min, Optional<Integer> max, Optional<Integer> defaultValue, boolean swap,
			Optional<FitJson> fitSite, List<Integer> weights) {
		static final Codec<GeneJson> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.STRING.fieldOf("group").forGetter(GeneJson::group),
				Codec.INT.optionalFieldOf("min").forGetter(GeneJson::min),
				Codec.INT.optionalFieldOf("max").forGetter(GeneJson::max),
				Codec.INT.optionalFieldOf("default").forGetter(GeneJson::defaultValue),
				Codec.BOOL.optionalFieldOf("swap", false).forGetter(GeneJson::swap),
				FitJson.CODEC.optionalFieldOf("fit_site").forGetter(GeneJson::fitSite),
				Codec.INT.listOf().optionalFieldOf("weights", List.of()).forGetter(GeneJson::weights)
		).apply(i, GeneJson::new));

		GeneSpec toSpec(String name) {
			if (group.equals(MaterialGenes.GROUP)) return new GeneSpec(name, group, 0, 0, 0, swap); // 範囲は材料の組で決まる
			if (min.isEmpty() || max.isEmpty()) throw new IllegalArgumentException("gene " + name + " needs min and max");
			// 出やすさ（R45）：負の数・全部 0 は GeneSpec が断る（その種類は読まない）
			return new GeneSpec(name, group, min.get(), max.get(), defaultValue.orElse(min.get()), swap, weights);
		}
	}

	private record KindJson(String layout, SiteJson defaultSite, SiteJson maxSite) {
		static final Codec<KindJson> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.STRING.fieldOf("layout").forGetter(KindJson::layout),
				SiteJson.CODEC.fieldOf("default_site").forGetter(KindJson::defaultSite),
				SiteJson.CODEC.fieldOf("max_site").forGetter(KindJson::maxSite)
		).apply(i, KindJson::new));
	}

	private record PaletteJson(List<String> biomes, int priority, Optional<Identifier> decoration, Map<String, List<Identifier>> roles) {
		static final Codec<PaletteJson> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.STRING.listOf().optionalFieldOf("biomes", List.of()).forGetter(PaletteJson::biomes),
				Codec.INT.optionalFieldOf("priority", 0).forGetter(PaletteJson::priority),
				Identifier.CODEC.optionalFieldOf("decoration").forGetter(PaletteJson::decoration),
				Codec.unboundedMap(Codec.STRING, Identifier.CODEC.listOf()).fieldOf("roles").forGetter(PaletteJson::roles)
		).apply(i, PaletteJson::new));
	}

	private static final Codec<Map<String, Identifier>> MATERIAL_CODEC = Codec.unboundedMap(Codec.STRING, Identifier.CODEC);
	/** 材料の一式の、古びた時の材料の項目（R37）。 */
	private static final String WEATHERED = "weathered";

	/** 材料の一式1つ（weathered を除いた形の一覧）を読む。 */
	private static void parseMaterial(Identifier id, JsonElement json, Function<Identifier, Block> blocks, Map<Identifier, MaterialDef> materials,
			List<String> warnings) {
		parse("material", id, MATERIAL_CODEC, json, warnings).ifPresent(map -> {
			EnumMap<Shape, Block> shapes = new EnumMap<>(Shape.class);
			map.forEach((key, blockId) -> {
				Optional<Shape> shape = Shape.byKey(key);
				Block block = blocks.apply(blockId);
				if (shape.isEmpty()) warnings.add("material " + id + ": unknown shape " + key);
				else if (block == null) warnings.add("material " + id + ": unknown block " + blockId);
				else shapes.put(shape.get(), block);
			});
			if (!shapes.containsKey(Shape.BLOCK)) warnings.add("material " + id + ": no usable block, skipped");
			else materials.put(id, new MaterialDef(id, shapes));
		});
	}
	private static final Codec<Map<String, List<Identifier>>> DECORATION_CODEC = Codec.unboundedMap(Codec.STRING, Identifier.CODEC.listOf());

	/**
	 * JSON から定義の一式を作る。おかしな所はその所だけ使わず、{@link Loaded#warnings()} に書く（design.md 7章）。
	 *
	 * @param blocks ブロックの ID → ブロック（知らない ID なら null）
	 */
	public static Loaded build(Map<Identifier, JsonElement> kindJson, Map<Identifier, JsonElement> paletteJson, Map<Identifier, JsonElement> materialJson,
			Map<Identifier, JsonElement> decorationJson, Function<Identifier, Block> blocks) {
		List<String> warnings = new ArrayList<>();

		Map<Identifier, MaterialDef> materials = new LinkedHashMap<>();
		Map<Identifier, List<Identifier>> weatheredIds = new LinkedHashMap<>();
		sorted(materialJson).forEach((id, raw) -> {
			// weathered（古びた時の材料の並び、R37）は形ではないので、分けて読む
			JsonElement json = raw;
			if (raw.isJsonObject() && raw.getAsJsonObject().has(WEATHERED)) {
				JsonObject copy = raw.getAsJsonObject().deepCopy();
				JsonElement w = copy.remove(WEATHERED);
				Identifier.CODEC.listOf().parse(JsonOps.INSTANCE, w).resultOrPartial(e -> warnings.add("material " + id + ": weathered: " + e))
						.ifPresent(list -> weatheredIds.put(id, list));
				json = copy;
			}
			parseMaterial(id, json, blocks, materials, warnings);
		});
		// 2回目：weathered の ID を材料の一式にする（無い ID は飛ばす）
		weatheredIds.forEach((id, list) -> {
			MaterialDef m = materials.get(id);
			if (m == null) return;
			List<MaterialDef> found = new ArrayList<>();
			for (Identifier w : list) {
				MaterialDef d = materials.get(w);
				if (d == null) warnings.add("material " + id + ": unknown weathered material " + w);
				else found.add(d);
			}
			materials.put(id, new MaterialDef(id, m.blocks(), found));
		});

		Map<Identifier, DecorationDef> decorations = new LinkedHashMap<>();
		sorted(decorationJson).forEach((id, json) -> parse("decoration", id, DECORATION_CODEC, json, warnings).ifPresent(map -> {
			EnumMap<Slot, List<Block>> slots = new EnumMap<>(Slot.class);
			map.forEach((key, list) -> {
				Optional<Slot> slot = Slot.byKey(key);
				if (slot.isEmpty()) {
					warnings.add("decoration " + id + ": unknown slot " + key);
					return;
				}
				List<Block> found = new ArrayList<>();
				for (Identifier blockId : list) {
					Block block = blocks.apply(blockId);
					if (block == null) warnings.add("decoration " + id + ": unknown block " + blockId);
					else found.add(block);
				}
				slots.put(slot.get(), found);
			});
			decorations.put(id, new DecorationDef(id, slots));
		}));

		Map<Identifier, PaletteDef> palettes = new LinkedHashMap<>();
		sorted(paletteJson).forEach((id, json) -> parse("palette", id, PaletteJson.CODEC, json, warnings).ifPresent(p -> {
			Map<String, List<MaterialDef>> roles = new LinkedHashMap<>();
			p.roles().forEach((role, list) -> {
				if (!com.akf.blueprints.core.layout.BuildingPlan.MATERIAL_GENES.contains(role)) {
					warnings.add("palette " + id + ": unknown role " + role);
					return;
				}
				List<MaterialDef> found = new ArrayList<>();
				for (Identifier m : list) {
					MaterialDef def = materials.get(m);
					if (def == null) warnings.add("palette " + id + ": unknown material " + m);
					else found.add(def);
				}
				roles.put(role, found);
			});
			DecorationDef decoration = DecorationDef.NONE;
			if (p.decoration().isPresent()) {
				decoration = decorations.get(p.decoration().get());
				if (decoration == null) {
					warnings.add("palette " + id + ": unknown decoration " + p.decoration().get());
					decoration = DecorationDef.NONE;
				}
			}
			try {
				palettes.put(id, new PaletteDef(id, p.biomes(), p.priority(), decoration, roles));
			} catch (IllegalArgumentException e) {
				warnings.add(e.getMessage() + ", skipped");
			}
		}));

		Map<Identifier, KindDef> kinds = new LinkedHashMap<>();
		sorted(kindJson).forEach((id, json) -> parse("kind", id, KindJson.CODEC, json, warnings).ifPresent(k -> {
			Optional<LayoutBuilder> builder = Layouts.byId(k.layout());
			if (builder.isEmpty()) {
				warnings.add("kind " + id + ": unknown layout " + k.layout() + ", skipped");
				return;
			}
			try {
				Map<String, SiteFit> fits = new LinkedHashMap<>();
				KindSpec spec = new KindSpec(id.toString(), genes(json, fits));
				// Mod 全体の最大（Site.MAX_*）より大きい max_site は、そこまでにする
				Site max = k.maxSite().toSite(Site.MAX_SIDE, Site.MAX_SIDE, Site.MAX_HEIGHT);
				Site def = k.defaultSite().toSite(max.width(), max.depth(), max.height());
				kinds.put(id, new KindDef(id, builder.get(), spec, def, max, fits));
			} catch (IllegalArgumentException | IllegalStateException e) {
				warnings.add("kind " + id + ": " + e.getMessage() + ", skipped");
			}
		}));

		return new Loaded(new Definitions(kinds, palettes, materials, decorations), List.copyOf(warnings));
	}

	/** 種類の {@code genes}。JSON に書いた順に並べる（まとまりの順もこの順）。{@code fit_site} は {@code fits} に入れる。 */
	private static List<GeneSpec> genes(JsonElement json, Map<String, SiteFit> fits) {
		JsonElement genes = json.getAsJsonObject().get("genes");
		if (genes == null || !genes.isJsonObject()) throw new IllegalArgumentException("no genes");
		List<GeneSpec> out = new ArrayList<>();
		for (Map.Entry<String, JsonElement> e : ((JsonObject) genes).entrySet()) {
			GeneJson g = GeneJson.CODEC.parse(JsonOps.INSTANCE, e.getValue()).getOrThrow(msg -> new IllegalArgumentException("gene " + e.getKey() + ": " + msg));
			GeneSpec spec = g.toSpec(e.getKey());
			out.add(spec);
			if (g.fitSite().isPresent() && !spec.group().equals(MaterialGenes.GROUP)) fits.put(spec.name(), g.fitSite().get().toFit(spec.name(), spec.min()));
		}
		return out;
	}

	private static <T> Optional<T> parse(String what, Identifier id, Codec<T> codec, JsonElement json, List<String> warnings) {
		DataResult<T> r = codec.parse(JsonOps.INSTANCE, json);
		r.error().ifPresent(e -> warnings.add(what + " " + id + ": " + e.message() + ", skipped"));
		return r.result();
	}

	private static Map<Identifier, JsonElement> sorted(Map<Identifier, JsonElement> map) {
		return new TreeMap<>(map);
	}
}
