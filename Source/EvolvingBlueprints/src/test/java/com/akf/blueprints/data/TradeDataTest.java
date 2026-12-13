package com.akf.blueprints.data;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.item.BlueprintComponent;
import com.akf.blueprints.world.BuiltBlueprint;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.io.InputStream;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

/**
 * T88：AK Trade Expansion との連携のデータ（design.md 8章、R90・R91）。見本の設計図の商品が見本とそろい、設計図として読めて組み立てられる。
 * 設計士の事務所の定義がその商品をすべて売り、Trade Expansion が無い時は読まれない。
 */
class TradeDataTest {
	private static final String TRADE = "/data/ak_blueprints/ak_trade_expansion/";

	private static List<Path> files(String folder) throws IOException, URISyntaxException {
		var url = TradeDataTest.class.getResource(TRADE + folder);
		assertNotNull(url, folder + " is missing");
		try (Stream<Path> s = Files.list(Path.of(url.toURI()))) {
			return s.filter(f -> f.toString().endsWith(".json")).sorted().toList();
		}
	}

	private static JsonObject json(Path file) throws IOException {
		return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
	}

	private static void onlyWithTradeExpansion(JsonObject o, String what) {
		var conditions = o.getAsJsonArray("fabric:load_conditions");
		assertNotNull(conditions, what + " has no load conditions");
		JsonObject c = conditions.get(0).getAsJsonObject();
		assertEquals("fabric:all_mods_loaded", c.get("condition").getAsString(), what);
		assertEquals("ak_trade_expansion", c.getAsJsonArray("values").get(0).getAsString(), what);
	}

	@Test
	void sampleGoodsMatchTheSamples() throws Exception {
		Definitions defs = TestDefinitions.bundled().definitions();
		Map<Identifier, JsonElement> samples = TestDefinitions.read("sample");
		List<Path> goods = files("goods");
		assertEquals(samples.size(), goods.size(), "one goods per sample");
		for (Path file : goods) {
			JsonObject g = json(file);
			String id = file.getFileName().toString().replaceFirst("\\.json$", "");
			onlyWithTradeExpansion(g, id);
			assertEquals("ak_blueprints:blueprint", g.get("item").getAsString(), id);
			assertTrue(g.get("buy").getAsBoolean(), id + " cannot be bought");
			assertFalse(g.get("sell").getAsBoolean(), id + " can be sold (sample blueprints from chests would not match)");
			assertTrue(id.startsWith("sample_"), id);
			JsonElement sample = samples.get(Identifier.fromNamespaceAndPath("ak_blueprints", id.substring("sample_".length())));
			assertNotNull(sample, id + " has no sample");
			BlueprintComponent bp = BlueprintComponent.CODEC.parse(JsonOps.INSTANCE, g.getAsJsonObject("components").get("ak_blueprints:blueprint"))
					.getOrThrow(AssertionError::new);
			SampleDef def = SampleDef.parse(Identifier.fromNamespaceAndPath("ak_blueprints", id), sample);
			BlueprintComponent fromSample = def.toBlueprint(defs).orElseThrow();
			assertTrue(bp.sample(), id + " is not a sample");
			assertEquals(fromSample.kind(), bp.kind(), id);
			assertEquals(fromSample.palette(), bp.palette(), id);
			assertEquals(fromSample.site(), bp.site(), id);
			assertEquals(fromSample.name(), bp.name(), id);
			BuiltBlueprint a = BuiltBlueprint.build(bp, defs).orElseThrow();
			BuiltBlueprint b = BuiltBlueprint.build(fromSample, defs).orElseThrow();
			assertEquals(b.genome(), a.genome(), id + " builds another house than its sample");
		}
	}

	@Test
	void architectSellsEverySample() throws Exception {
		JsonObject f = json(files("facility").getFirst());
		onlyWithTradeExpansion(f, "architect");
		assertEquals("ak_blueprints:architect", f.get("kind").getAsString());
		assertEquals("ak_blueprints:architect", f.get("structure").getAsString());
		List<String> sold = new ArrayList<>();
		f.getAsJsonObject("bonus").getAsJsonArray("goods").forEach(e -> sold.add(e.getAsString()));
		List<String> goods = new ArrayList<>();
		for (Path file : files("goods")) goods.add("ak_blueprints:" + file.getFileName().toString().replaceFirst("\\.json$", ""));
		assertEquals(goods, sold);
		JsonObject ja;
		try (InputStream in = TradeDataTest.class.getResourceAsStream("/assets/ak_blueprints/lang/ja_jp.json")) {
			ja = JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
		}
		for (String key : List.of("", ".effect", ".effect.0", ".branch.a", ".branch.b", ".branch.a.desc", ".branch.b.desc")) {
			assertTrue(ja.has("facility.ak_blueprints.architect" + key), "facility.ak_blueprints.architect" + key + " is not translated");
		}
		for (String style : List.of("plains", "desert", "savanna", "snowy", "taiga")) {
			assertNotNull(TradeDataTest.class.getResource("/data/ak_blueprints/structure/facility/" + style + "/architect.nbt"), style + " look is missing");
		}
	}
}
