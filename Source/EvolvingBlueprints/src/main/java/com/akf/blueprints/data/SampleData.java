package com.akf.blueprints.data;

import com.akf.blueprints.AkBlueprints;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.RandomSource;
import net.minecraft.util.profiling.ProfilerFiller;

/**
 * 見本の設計図の読み込み（{@code data/<名前空間>/ak_blueprints/sample/}、design.md 7.4）。サーバーだけが使う（宝箱）ので、
 * クライアントには送らない。種類が見つかるかは、使う時に確かめる。
 */
public final class SampleData extends SimplePreparableReloadListener<List<SampleDef>> {
	private static volatile List<SampleDef> current = List.of();

	public static List<SampleDef> current() {
		return current;
	}

	/** 重みで1つ選ぶ。1つも無ければ空。 */
	public static Optional<SampleDef> pick(List<SampleDef> samples, RandomSource random) {
		int total = samples.stream().mapToInt(SampleDef::weight).sum();
		if (total <= 0) return Optional.empty();
		int r = random.nextInt(total);
		for (SampleDef s : samples) {
			r -= s.weight();
			if (r < 0) return Optional.of(s);
		}
		return Optional.empty();
	}

	public static void init() {
		ResourceLoader.get(PackType.SERVER_DATA).registerReloadListener(AkBlueprints.id("samples"), new SampleData());
	}

	@Override
	protected List<SampleDef> prepare(ResourceManager manager, ProfilerFiller profiler) {
		FileToIdConverter converter = FileToIdConverter.json(AkBlueprints.MOD_ID + "/sample");
		List<SampleDef> out = new ArrayList<>();
		for (Map.Entry<Identifier, Resource> e : converter.listMatchingResources(manager).entrySet()) {
			Identifier id = converter.fileToId(e.getKey());
			try (Reader reader = e.getValue().openAsReader()) {
				JsonElement json = JsonParser.parseReader(reader);
				out.add(SampleDef.parse(id, json));
			} catch (Exception ex) {
				AkBlueprints.LOGGER.warn("Blueprint sample {}: cannot read ({}), skipped", id, ex.getMessage());
			}
		}
		out.sort(Comparator.comparing(SampleDef::id));
		return out;
	}

	@Override
	protected void apply(List<SampleDef> samples, ResourceManager manager, ProfilerFiller profiler) {
		current = List.copyOf(samples);
		AkBlueprints.LOGGER.info("Loaded {} sample blueprints", samples.size());
	}
}
