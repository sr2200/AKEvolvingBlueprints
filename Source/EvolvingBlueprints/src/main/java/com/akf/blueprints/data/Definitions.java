package com.akf.blueprints.data;

import com.akf.blueprints.AkBlueprints;
import com.akf.blueprints.core.layout.Attachment;
import com.akf.blueprints.core.layout.FurnitureSet;
import com.akf.blueprints.core.layout.HouseLayout;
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
	public static final Definitions EMPTY = new Definitions(Map.of(), Map.of(), Map.of(), Map.of(), List.of());

	private static volatile Definitions current = EMPTY;

	private final Map<Identifier, KindDef> kinds;
	/** {@code order} の順（同じなら ID の順）の種類。 */
	private final List<KindDef> orderedKinds;
	private final Map<Identifier, PaletteDef> palettes;
	private final Map<Identifier, MaterialDef> materials;
	private final Map<Identifier, DecorationDef> decorations;
	/** 色（番号の順。R63）。 */
	private final List<ColorDef> colors;

	private Definitions(Map<Identifier, KindDef> kinds, Map<Identifier, PaletteDef> palettes, Map<Identifier, MaterialDef> materials,
			Map<Identifier, DecorationDef> decorations, List<ColorDef> colors) {
		this.colors = List.copyOf(colors);
		this.kinds = Collections.unmodifiableMap(new TreeMap<>(kinds));
		this.orderedKinds = this.kinds.values().stream().sorted(Comparator.comparingInt(KindDef::order).thenComparing(KindDef::id)).toList();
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

	/** {@code order} の順（同じなら ID の順）の種類（段階11。机の最初の種類・一覧・コマンドの候補）。 */
	public List<KindDef> kinds() {
		return orderedKinds;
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

	/** 材料の組（{@link #paletteOrFallback(Identifier)}）に、机で選んだ材料を当てたもの（R84）。 */
	public Optional<PaletteDef> paletteOrFallback(Identifier id, MaterialPicks picks) {
		return paletteOrFallback(id).map(p -> picks.applyTo(p, materials));
	}

	/** 材料の組（{@link #palette(Identifier)}）に、机で選んだ材料を当てたもの（R84）。 */
	public Optional<PaletteDef> palette(Identifier id, MaterialPicks picks) {
		return palette(id).map(p -> picks.applyTo(p, materials));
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

	/** 色（番号の順。1 番が先頭。R63）。 */
	public List<ColorDef> colors() {
		return colors;
	}

	/** 色の番号の色。0（おまかせ）・無い番号は空。 */
	public Optional<ColorDef> color(int index) {
		return index >= 1 && index <= colors.size() ? Optional.of(colors.get(index - 1)) : Optional.empty();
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

		Site toSite(Site min, Site max) {
			return Site.clamp(width, depth, height, min, max);
		}

		/** そのままの敷地（Mod 全体の最小より小さければ例外）。 */
		Site exact() {
			if (width < Site.MIN_SIDE || depth < Site.MIN_SIDE || height < Site.MIN_HEIGHT) {
				throw new IllegalArgumentException("min_site smaller than " + Site.MIN_SIDE + "x" + Site.MIN_SIDE + "x" + Site.MIN_HEIGHT);
			}
			return new Site(width, depth, height);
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

	/** 遺伝子の {@code active_if}（段階11）。 */
	private record ActiveIfJson(String gene, int min) {
		static final Codec<ActiveIfJson> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.STRING.fieldOf("gene").forGetter(ActiveIfJson::gene),
				Codec.INT.fieldOf("min").forGetter(ActiveIfJson::min)
		).apply(i, ActiveIfJson::new));
	}

	private record GeneJson(String group, Optional<Integer> min, Optional<Integer> max, Optional<Integer> defaultValue, boolean swap,
			Optional<FitJson> fitSite, List<Integer> weights, Optional<ActiveIfJson> activeIf, Optional<Integer> impact) {
		static final Codec<GeneJson> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.STRING.fieldOf("group").forGetter(GeneJson::group),
				Codec.INT.optionalFieldOf("min").forGetter(GeneJson::min),
				Codec.INT.optionalFieldOf("max").forGetter(GeneJson::max),
				Codec.INT.optionalFieldOf("default").forGetter(GeneJson::defaultValue),
				Codec.BOOL.optionalFieldOf("swap", false).forGetter(GeneJson::swap),
				FitJson.CODEC.optionalFieldOf("fit_site").forGetter(GeneJson::fitSite),
				Codec.INT.listOf().optionalFieldOf("weights", List.of()).forGetter(GeneJson::weights),
				ActiveIfJson.CODEC.optionalFieldOf("active_if").forGetter(GeneJson::activeIf),
				// 効き目（R77）：書かなければ名前ごとの既定
				Codec.intRange(GeneSpec.IMPACT_SMALL, GeneSpec.IMPACT_LARGE).optionalFieldOf("impact").forGetter(GeneJson::impact)
		).apply(i, GeneJson::new));

		GeneSpec toSpec(String name) {
			// 使う条件（段階11）：知らない遺伝子を指したら、KindSpec が断る（その種類は読まない）
			GeneSpec.ActiveIf cond = activeIf.map(a -> new GeneSpec.ActiveIf(a.gene(), a.min())).orElse(null);
			// 範囲は材料の組で決まる。色の遺伝子（R63）は書いた範囲のまま
			int power = impact.orElse(com.akf.blueprints.core.layout.GeneImpacts.of(name));
			if (group.equals(MaterialGenes.GROUP) && !MaterialGenes.COLOR_GENES.contains(name)) return new GeneSpec(name, group, 0, 0, 0, swap, List.of(), cond, power);
			if (min.isEmpty() || max.isEmpty()) throw new IllegalArgumentException("gene " + name + " needs min and max");
			// 出やすさ（R45）：負の数・全部 0 は GeneSpec が断る（その種類は読まない）
			return new GeneSpec(name, group, min.get(), max.get(), defaultValue.orElse(min.get()), swap, weights, cond, power);
		}
	}

	/** 種類の {@code attachments} の1つ（段階11、R51）。 */
	private record AttachmentJson(Identifier kind, String mode) {
		static final Codec<AttachmentJson> CODEC = RecordCodecBuilder.create(i -> i.group(
				Identifier.CODEC.fieldOf("kind").forGetter(AttachmentJson::kind),
				Codec.STRING.fieldOf("mode").forGetter(AttachmentJson::mode)
		).apply(i, AttachmentJson::new));
	}

	/** 付ける物の種類の遺伝子（段階11、R51）。 */
	private static final String ATTACH_KIND = "attach_kind";

	private record KindJson(String layout, SiteJson defaultSite, SiteJson maxSite, Optional<SiteJson> minSite, int order, String category,
			List<AttachmentJson> attachments, Optional<Identifier> defaultPalette, String tab, boolean hidden) {
		static final Codec<KindJson> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.STRING.fieldOf("layout").forGetter(KindJson::layout),
				SiteJson.CODEC.fieldOf("default_site").forGetter(KindJson::defaultSite),
				SiteJson.CODEC.fieldOf("max_site").forGetter(KindJson::maxSite),
				SiteJson.CODEC.optionalFieldOf("min_site").forGetter(KindJson::minSite),
				Codec.INT.optionalFieldOf("order", KindDef.DEFAULT_ORDER).forGetter(KindJson::order),
				Codec.STRING.optionalFieldOf("category", KindDef.Category.MAIN.key()).forGetter(KindJson::category),
				AttachmentJson.CODEC.listOf().optionalFieldOf("attachments", List.of()).forGetter(KindJson::attachments),
				Identifier.CODEC.optionalFieldOf("default_palette").forGetter(KindJson::defaultPalette),
				Codec.STRING.optionalFieldOf("tab", KindDef.Tab.BASIC.key()).forGetter(KindJson::tab),
				Codec.BOOL.optionalFieldOf("hidden", false).forGetter(KindJson::hidden)
		).apply(i, KindJson::new));
	}

	private record PaletteJson(List<String> biomes, int priority, Optional<Identifier> decoration, Map<String, List<Identifier>> roles,
			String group, int order, Map<String, Map<String, List<Integer>>> weights, List<String> colors) {
		static final Codec<PaletteJson> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.STRING.listOf().optionalFieldOf("biomes", List.of()).forGetter(PaletteJson::biomes),
				Codec.INT.optionalFieldOf("priority", 0).forGetter(PaletteJson::priority),
				Identifier.CODEC.optionalFieldOf("decoration").forGetter(PaletteJson::decoration),
				Codec.unboundedMap(Codec.STRING, Identifier.CODEC.listOf()).fieldOf("roles").forGetter(PaletteJson::roles),
				// 様式（段階12、R62・R63）
				Codec.STRING.optionalFieldOf("group", PaletteDef.Group.BIOME.key()).forGetter(PaletteJson::group),
				Codec.INT.optionalFieldOf("order", PaletteDef.DEFAULT_ORDER).forGetter(PaletteJson::order),
				Codec.unboundedMap(Codec.STRING, Codec.unboundedMap(Codec.STRING, Codec.INT.listOf())).optionalFieldOf("weights", Map.of())
						.forGetter(PaletteJson::weights),
				Codec.STRING.listOf().optionalFieldOf("colors", List.of()).forGetter(PaletteJson::colors)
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

	/** 色（R63）。 */
	private record ColorJson(int index, String dye, List<Identifier> wall, List<Identifier> accent) {
		static final Codec<ColorJson> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.INT.fieldOf("index").forGetter(ColorJson::index),
				Codec.STRING.fieldOf("dye").forGetter(ColorJson::dye),
				Identifier.CODEC.listOf().fieldOf("wall").forGetter(ColorJson::wall),
				Identifier.CODEC.listOf().fieldOf("accent").forGetter(ColorJson::accent)
		).apply(i, ColorJson::new));
	}

	/**
	 * 色を読む。番号は 1 から抜けなく並べる：同じ番号の2つ目と、抜けた番号より後ろは読まない（ログに出す。T56）。
	 */
	private static List<ColorDef> colors(Map<Identifier, JsonElement> colorJson, Map<Identifier, MaterialDef> materials, List<String> warnings) {
		TreeMap<Integer, ColorDef> byIndex = new TreeMap<>();
		sorted(colorJson).forEach((id, json) -> parse("color", id, ColorJson.CODEC, json, warnings).ifPresent(c -> {
			net.minecraft.world.item.DyeColor dye = net.minecraft.world.item.DyeColor.byName(c.dye(), null);
			if (dye == null) {
				warnings.add("color " + id + ": unknown dye " + c.dye() + ", skipped");
				return;
			}
			if (byIndex.containsKey(c.index())) {
				warnings.add("color " + id + ": index " + c.index() + " is already used by " + byIndex.get(c.index()).id() + ", skipped");
				return;
			}
			try {
				byIndex.put(c.index(), new ColorDef(id, c.index(), dye, found("color " + id, c.wall(), materials, warnings),
						found("color " + id, c.accent(), materials, warnings)));
			} catch (IllegalArgumentException e) {
				warnings.add(e.getMessage() + ", skipped");
			}
		}));
		List<ColorDef> out = new ArrayList<>();
		for (ColorDef c : byIndex.values()) {
			if (c.index() != out.size() + 1) {
				warnings.add("color " + c.id() + ": index " + c.index() + " skips " + (out.size() + 1) + ", skipped with the rest");
				break;
			}
			out.add(c);
		}
		return out;
	}

	private static List<MaterialDef> found(String what, List<Identifier> ids, Map<Identifier, MaterialDef> materials, List<String> warnings) {
		List<MaterialDef> out = new ArrayList<>();
		for (Identifier m : ids) {
			MaterialDef def = materials.get(m);
			if (def == null) warnings.add(what + ": unknown material " + m);
			else out.add(def);
		}
		return out;
	}

	/**
	 * JSON から定義の一式を作る。おかしな所はその所だけ使わず、{@link Loaded#warnings()} に書く（design.md 7章）。
	 *
	 * @param blocks ブロックの ID → ブロック（知らない ID なら null）
	 */
	public static Loaded build(Map<Identifier, JsonElement> kindJson, Map<Identifier, JsonElement> paletteJson, Map<Identifier, JsonElement> materialJson,
			Map<Identifier, JsonElement> decorationJson, Function<Identifier, Block> blocks) {
		return build(kindJson, paletteJson, materialJson, decorationJson, Map.of(), blocks);
	}

	/** 色（{@code color/}。R63）もいっしょに読む。 */
	public static Loaded build(Map<Identifier, JsonElement> kindJson, Map<Identifier, JsonElement> paletteJson, Map<Identifier, JsonElement> materialJson,
			Map<Identifier, JsonElement> decorationJson, Map<Identifier, JsonElement> colorJson, Function<Identifier, Block> blocks) {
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
		sorted(decorationJson).forEach((id, raw) -> {
		// 家具の組（R116）は別に読む（ほかの項目はブロックの並び）
		JsonElement json = raw;
		FurnitureSet furniture = FurnitureSet.DEFAULT;
		if (raw instanceof JsonObject o && o.has("furniture")) {
			JsonObject copy = o.deepCopy();
			furniture = furniture(id, copy.remove("furniture"), warnings);
			json = copy;
		}
		FurnitureSet furnitureSet = furniture;
		parse("decoration", id, DECORATION_CODEC, json, warnings).ifPresent(map -> {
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
			decorations.put(id, new DecorationDef(id, slots, furnitureSet));
		});
		});

		List<ColorDef> colors = colors(colorJson, materials, warnings);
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
				PaletteDef.Group group = PaletteDef.Group.byKey(p.group()).orElseThrow(() -> new IllegalArgumentException("palette " + id + ": unknown group " + p.group()));
				palettes.put(id, new PaletteDef(id, p.biomes(), p.priority(), decoration, roles, group, p.order(), p.weights(), p.colors(), colors));
			} catch (IllegalArgumentException e) {
				warnings.add(e.getMessage() + ", skipped");
			}
		}));

		Map<Identifier, KindDef> kinds = new LinkedHashMap<>();
		Map<Identifier, List<AttachmentJson>> attachmentJson = new LinkedHashMap<>();
		sorted(kindJson).forEach((id, json) -> parse("kind", id, KindJson.CODEC, json, warnings).ifPresent(k -> {
			Optional<LayoutBuilder> builder = Layouts.byId(k.layout());
			if (builder.isEmpty()) {
				warnings.add("kind " + id + ": unknown layout " + k.layout() + ", skipped");
				return;
			}
			try {
				Map<String, SiteFit> fits = new LinkedHashMap<>();
				KindSpec spec = new KindSpec(id.toString(), genes(json, fits));
				KindDef.Category category = KindDef.Category.byKey(k.category())
						.orElseThrow(() -> new IllegalArgumentException("unknown category " + k.category()));
				// タブ（段階12、Q41）：知らないタブは「基本」
				KindDef.Tab tab = KindDef.Tab.byKey(k.tab()).orElseGet(() -> {
					warnings.add("kind " + id + ": unknown tab " + k.tab() + ", treated as basic");
					return KindDef.Tab.BASIC;
				});
				// Mod 全体の最大（Site.MAX_*）より大きい max_site は、そこまでにする
				Site max = k.maxSite().toSite(new Site(Site.MIN_SIDE, Site.MIN_SIDE, Site.MIN_HEIGHT), new Site(Site.MAX_SIDE, Site.MAX_SIDE, Site.MAX_HEIGHT));
				// min_site（段階11）：Mod 全体の最小より小さい・max_site より大きい値は読まない
				Site min = k.minSite().map(SiteJson::exact).orElse(Site.DEFAULT_MIN);
				if (k.minSite().isEmpty()) min = Site.clamp(min.width(), min.depth(), min.height(), new Site(Site.MIN_SIDE, Site.MIN_SIDE, Site.MIN_HEIGHT), max);
				if (min.width() > max.width() || min.depth() > max.depth() || min.height() > max.height()) {
					throw new IllegalArgumentException("min_site larger than max_site");
				}
				Site def = k.defaultSite().toSite(min, max);
				// おすすめの様式（段階12、R62）：無い組なら使わない
				Optional<Identifier> defaultPalette = k.defaultPalette();
				if (defaultPalette.isPresent() && !palettes.containsKey(defaultPalette.get())) {
					warnings.add("kind " + id + ": unknown default_palette " + defaultPalette.get());
					defaultPalette = Optional.empty();
				}
				kinds.put(id, new KindDef(id, builder.get(), spec, def, max, fits, min, k.order(), category, defaultPalette, tab, k.hidden()));
				if (!k.attachments().isEmpty() || spec.gene(ATTACH_KIND).isPresent()) attachmentJson.put(id, k.attachments());
			} catch (IllegalArgumentException | IllegalStateException e) {
				warnings.add("kind " + id + ": " + e.getMessage() + ", skipped");
			}
		}));
		// 2回目：付ける物（段階11、R51）。付ける種類が読めた後に決める
		attachmentJson.forEach((id, list) -> {
			KindDef k = kinds.get(id);
			try {
				kinds.put(id, withAttachments(k, list, kinds, warnings));
			} catch (IllegalArgumentException e) {
				kinds.remove(id);
				warnings.add("kind " + id + ": " + e.getMessage() + ", skipped");
			}
		});

		return new Loaded(new Definitions(kinds, palettes, materials, decorations, colors), List.copyOf(warnings));
	}

	/**
	 * 種類の {@code attachments} を手順に入れる（design.md 7.1）。無い種類・付けられない種類は「なし」にする（ログに出す）。
	 * 手順が付ける物を持てない・{@code attach_kind} の {@code max} が並びの数と違う時は、その種類を読まない（例外）。
	 */
	private static KindDef withAttachments(KindDef k, List<AttachmentJson> list, Map<Identifier, KindDef> kinds, List<String> warnings) {
		// 小屋か、付ける物を持つ小屋の使い回し（神社・寺。2026-12-20）
		HouseLayout house = k.builder() instanceof HouseLayout h ? h
				: k.builder() instanceof com.akf.blueprints.core.layout.PresetLayout pl && pl.hasAttachments() ? (HouseLayout) pl.base() : null;
		if (house == null) throw new IllegalArgumentException("layout " + k.builder().id() + " cannot have attachments");
		int max = k.spec().gene(ATTACH_KIND).map(GeneSpec::max).orElse(-1);
		if (max != list.size()) throw new IllegalArgumentException(ATTACH_KIND + " max " + max + " differs from attachments " + list.size());
		List<Attachment> out = new ArrayList<>();
		for (AttachmentJson a : list) {
			KindDef target = kinds.get(a.kind());
			Optional<Attachment.Mode> mode = Attachment.Mode.byKey(a.mode());
			Attachment made = null;
			if (target == null) warnings.add("kind " + k.id() + ": unknown attachment kind " + a.kind() + ", treated as none");
			else if (mode.isEmpty()) warnings.add("kind " + k.id() + ": unknown attachment mode " + a.mode() + ", treated as none");
			else {
				try {
					made = new Attachment(a.kind().toString(), mode.get(), target.builder());
				} catch (IllegalArgumentException e) {
					warnings.add("kind " + k.id() + ": " + e.getMessage() + ", treated as none");
				}
			}
			out.add(made);
		}
		com.akf.blueprints.core.layout.LayoutBuilder builder = k.builder() instanceof com.akf.blueprints.core.layout.PresetLayout pl
				? pl.withBase(house.withAttachments(out)) : house.withAttachments(out);
		return new KindDef(k.id(), builder, k.spec(), k.defaultSite(), k.maxSite(), k.siteFits(), k.minSite(), k.order(), k.category(),
				k.defaultPalette(), k.tab(), k.hidden());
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

	/** 家具の組の1行（R116）。 */
	private record FurnitureEntryJson(String item, Optional<String> place, Optional<Integer> count) {
		static final Codec<FurnitureEntryJson> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.STRING.fieldOf("item").forGetter(FurnitureEntryJson::item),
				Codec.STRING.optionalFieldOf("place").forGetter(FurnitureEntryJson::place),
				Codec.INT.optionalFieldOf("count").forGetter(FurnitureEntryJson::count)
		).apply(i, FurnitureEntryJson::new));
	}

	/** 家具の組（飾りの {@code furniture}、R116）。 */
	private record FurnitureJson(Optional<List<FurnitureEntryJson>> small, Optional<List<FurnitureEntryJson>> minimal,
			Optional<Map<String, List<FurnitureEntryJson>>> rooms) {
		static final Codec<FurnitureJson> CODEC = RecordCodecBuilder.create(i -> i.group(
				FurnitureEntryJson.CODEC.listOf().optionalFieldOf("small").forGetter(FurnitureJson::small),
				FurnitureEntryJson.CODEC.listOf().optionalFieldOf("minimal").forGetter(FurnitureJson::minimal),
				Codec.unboundedMap(Codec.STRING, FurnitureEntryJson.CODEC.listOf()).optionalFieldOf("rooms").forGetter(FurnitureJson::rooms)
		).apply(i, FurnitureJson::new));
	}

	/**
	 * 家具の組を読む。省いた項目は同梱の既定。知らない物・置き場所の行と、知らない部屋の役割は使わない（ログに出す）。
	 * 形が読めなければ同梱の既定。
	 */
	static FurnitureSet furniture(Identifier id, JsonElement json, List<String> warnings) {
		Optional<FurnitureJson> f = parse("decoration furniture", id, FurnitureJson.CODEC, json, warnings);
		if (f.isEmpty()) return FurnitureSet.DEFAULT;
		FurnitureSet d = FurnitureSet.DEFAULT;
		Map<String, List<FurnitureSet.Entry>> rooms = new LinkedHashMap<>(d.rooms());
		f.get().rooms().ifPresent(m -> m.forEach((role, list) -> {
			if (!FurnitureSet.ROOM_ROLES.contains(role)) warnings.add("decoration " + id + ": unknown room " + role);
			else rooms.put(role, entries(id, list, warnings));
		}));
		return new FurnitureSet(f.get().small().map(l -> entries(id, l, warnings)).orElse(d.small()),
				f.get().minimal().map(l -> entries(id, l, warnings)).orElse(d.minimal()), rooms);
	}

	private static List<FurnitureSet.Entry> entries(Identifier id, List<FurnitureEntryJson> list, List<String> warnings) {
		List<FurnitureSet.Entry> out = new ArrayList<>();
		for (FurnitureEntryJson e : list) {
			Optional<FurnitureSet.Item> item = FurnitureSet.Item.byKey(e.item());
			Optional<FurnitureSet.Place> place = FurnitureSet.Place.byKey(e.place().orElse("wall"));
			if (item.isEmpty() || place.isEmpty()) {
				warnings.add("decoration " + id + ": unknown furniture " + e.item() + " / " + e.place().orElse("wall"));
				continue;
			}
			out.add(new FurnitureSet.Entry(item.get(), place.get(), e.count().orElse(1)));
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
