package com.akf.blueprints.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;

/** 単体テスト用：Minecraft を起動して、同梱のデータパック（{@code data/ak_blueprints/ak_blueprints/}）を読む。 */
public final class TestDefinitions {
	private static final String DATA = "/data/ak_blueprints/ak_blueprints/";
	private static Definitions.Loaded bundled;

	private TestDefinitions() {
	}

	public static void boot() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	/** 同梱のデータを読んだ結果（1回だけ読む）。 */
	public static synchronized Definitions.Loaded bundled() {
		if (bundled == null) {
			boot();
			boot();
			bundled = Definitions.build(read("kind"), read("palette"), read("material"), read("decoration"), read("color"),
					id -> BuiltInRegistries.BLOCK.getOptional(id).orElse(null));
		}
		return bundled;
	}

	public static Definitions.Loaded build(Map<Identifier, JsonElement> kinds, Map<Identifier, JsonElement> palettes, Map<Identifier, JsonElement> materials,
			Map<Identifier, JsonElement> decorations) {
		boot();
		return Definitions.build(kinds, palettes, materials, decorations, id -> BuiltInRegistries.BLOCK.getOptional(id).orElse(null));
	}

	/** 同梱のフォルダの JSON（ID → 中身）。 */
	public static Map<Identifier, JsonElement> read(String folder) {
		URL url = TestDefinitions.class.getResource(DATA + folder);
		if (url == null) throw new IllegalStateException(folder + " is missing");
		Map<Identifier, JsonElement> out = new LinkedHashMap<>();
		try (Stream<Path> files = Files.list(Path.of(url.toURI()))) {
			for (Path file : files.filter(f -> f.toString().endsWith(".json")).sorted().toList()) {
				String name = file.getFileName().toString().replaceFirst("\\.json$", "");
				out.put(Identifier.fromNamespaceAndPath("ak_blueprints", name), JsonParser.parseString(Files.readString(file)));
			}
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		} catch (URISyntaxException e) {
			throw new IllegalStateException(e);
		}
		return out;
	}

	/** JSON の文字から1つ読む（テストで小さなデータを作る用）。 */
	public static Map<Identifier, JsonElement> one(String name, String json) {
		Map<Identifier, JsonElement> m = new LinkedHashMap<>();
		m.put(Identifier.fromNamespaceAndPath("test", name), JsonParser.parseString(json));
		return m;
	}
}
