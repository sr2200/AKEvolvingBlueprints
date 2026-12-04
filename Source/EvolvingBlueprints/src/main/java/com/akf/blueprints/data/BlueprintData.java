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
 * {@code data/<名前空間>/ak_blueprints/{kind,palette,material,decoration}/} を一度に読み、{@link Definitions} を入れかえる。
 */
public final class BlueprintData extends SimplePreparableReloadListener<BlueprintData.Raw> {
	/** 読んだだけの JSON（フォルダごと）。 */
	public record Raw(Map<Identifier, JsonElement> kinds, Map<Identifier, JsonElement> palettes, Map<Identifier, JsonElement> materials,
			Map<Identifier, JsonElement> decorations) {
	}

	public static void init() {
		ResourceLoader.get(PackType.SERVER_DATA).registerReloadListener(AkBlueprints.id("definitions"), new BlueprintData());
	}

	@Override
	protected Raw prepare(ResourceManager manager, ProfilerFiller profiler) {
		return new Raw(read(manager, "kind"), read(manager, "palette"), read(manager, "material"), read(manager, "decoration"));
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
		Definitions.Loaded loaded = Definitions.build(raw.kinds(), raw.palettes(), raw.materials(), raw.decorations(),
				id -> BuiltInRegistries.BLOCK.getOptional(id).orElse(null));
		loaded.warnings().forEach(w -> AkBlueprints.LOGGER.warn("Blueprint data: {}", w));
		Definitions defs = loaded.definitions();
		Definitions.replace(defs);
		AkBlueprints.LOGGER.info("Loaded {} kinds, {} palettes, {} materials, {} decorations",
				defs.kinds().size(), defs.palettes().size(), defs.materials().size(), defs.decorations().size());
	}
}
