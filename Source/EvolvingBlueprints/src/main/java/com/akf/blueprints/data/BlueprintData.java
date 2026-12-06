package com.akf.blueprints.data;

import com.akf.blueprints.AkBlueprints;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.LinkedHashMap;
import java.util.Map;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/**
 * データパックの読み込み（design.md 7章）。サーバーの起動時と {@code /reload} で、
 * {@code data/<名前空間>/ak_blueprints/{kind,palette,material,decoration,color}/} を一度に読み、{@link Definitions} を入れかえる。
 */
public final class BlueprintData extends SimplePreparableReloadListener<BlueprintData.Raw> {
	/** 読んだだけの JSON（フォルダごと）。 */
	public record Raw(Map<Identifier, JsonElement> kinds, Map<Identifier, JsonElement> palettes, Map<Identifier, JsonElement> materials,
			Map<Identifier, JsonElement> decorations, Map<Identifier, JsonElement> colors) {
		/** 色の無い形（段階12c まで）。 */
		public Raw(Map<Identifier, JsonElement> kinds, Map<Identifier, JsonElement> palettes, Map<Identifier, JsonElement> materials,
				Map<Identifier, JsonElement> decorations) {
			this(kinds, palettes, materials, decorations, Map.of());
		}
	}

	/** 読んだ JSON の文字（フォルダごと）。クライアントに送る（{@code net/DefinitionsS2C}）。 */
	public record Texts(Map<Identifier, String> kinds, Map<Identifier, String> palettes, Map<Identifier, String> materials,
			Map<Identifier, String> decorations, Map<Identifier, String> colors) {
		public static final Texts EMPTY = new Texts(Map.of(), Map.of(), Map.of(), Map.of(), Map.of());

		public static Texts of(Raw raw) {
			return new Texts(text(raw.kinds()), text(raw.palettes()), text(raw.materials()), text(raw.decorations()), text(raw.colors()));
		}

		private static Map<Identifier, String> text(Map<Identifier, JsonElement> map) {
			Map<Identifier, String> out = new LinkedHashMap<>();
			map.forEach((id, json) -> out.put(id, json.toString()));
			return Map.copyOf(out);
		}

		/** 文字から読み直す（クライアント）。読めないファイルは飛ばす。 */
		public Raw parse() {
			return new Raw(json(kinds), json(palettes), json(materials), json(decorations), json(colors));
		}

		private static Map<Identifier, JsonElement> json(Map<Identifier, String> map) {
			Map<Identifier, JsonElement> out = new LinkedHashMap<>();
			map.forEach((id, text) -> {
				try {
					out.put(id, JsonParser.parseString(text));
				} catch (Exception e) {
					AkBlueprints.LOGGER.warn("Blueprint data {}: cannot read ({}), skipped", id, e.getMessage());
				}
			});
			return out;
		}
	}

	private static volatile Texts lastTexts = Texts.EMPTY;

	/** いちばん最近読んだ JSON の文字。 */
	public static Texts lastTexts() {
		return lastTexts;
	}

	public static void init() {
		ResourceLoader.get(PackType.SERVER_DATA).registerReloadListener(AkBlueprints.id("definitions"), new BlueprintData());
	}

	@Override
	protected Raw prepare(ResourceManager manager, ProfilerFiller profiler) {
		return new Raw(read(manager, "kind"), read(manager, "palette"), read(manager, "material"), read(manager, "decoration"), read(manager, "color"));
	}

	private static Map<Identifier, JsonElement> read(ResourceManager manager, String folder) {
		FileToIdConverter converter = FileToIdConverter.json(AkBlueprints.MOD_ID + "/" + folder);
		Map<Identifier, JsonElement> out = new LinkedHashMap<>();
		for (Map.Entry<Identifier, Resource> e : converter.listMatchingResources(manager).entrySet()) {
			Identifier id = converter.fileToId(e.getKey());
			try (Reader reader = e.getValue().openAsReader()) {
				out.put(id, JsonParser.parseReader(reader));
			} catch (Exception ex) {
				AkBlueprints.LOGGER.warn("Blueprint data {} {}: cannot read ({}), skipped", folder, id, ex.getMessage());
			}
		}
		return out;
	}

	@Override
	protected void apply(Raw raw, ResourceManager manager, ProfilerFiller profiler) {
		Definitions.Loaded loaded = Definitions.build(raw.kinds(), raw.palettes(), raw.materials(), raw.decorations(), raw.colors(),
				id -> BuiltInRegistries.BLOCK.getOptional(id).orElse(null));
		loaded.warnings().forEach(w -> AkBlueprints.LOGGER.warn("Blueprint data: {}", w));
		Definitions defs = loaded.definitions();
		Definitions.replace(defs);
		lastTexts = Texts.of(raw);
		AkBlueprints.LOGGER.info("Loaded {} kinds, {} palettes, {} materials, {} decorations, {} colors",
				defs.kinds().size(), defs.palettes().size(), defs.materials().size(), defs.decorations().size(), defs.colors().size());
	}
}
