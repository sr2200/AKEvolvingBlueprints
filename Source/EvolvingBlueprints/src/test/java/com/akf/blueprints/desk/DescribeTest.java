package com.akf.blueprints.desk;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.evolve.GenomeDiff.Change;
import com.akf.blueprints.core.evolve.Origin;
import com.akf.blueprints.core.shared.gene.GeneSpec;
import com.akf.blueprints.data.KindDef;
import com.akf.blueprints.data.TestDefinitions;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

/** T34：案の説明の文の翻訳キー（R35）。同梱の種類のすべての遺伝子に、文のキーがある。 */
class DescribeTest {
	static JsonObject lang(String code) throws Exception {
		try (var in = DescribeTest.class.getResourceAsStream("/assets/ak_blueprints/lang/" + code + ".json")) {
			return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
		}
	}

	@Test
	void everyBundledGeneHasItsOwnSentence() throws Exception {
		for (String code : List.of("ja_jp", "en_us")) {
			JsonObject l = lang(code);
			List<String> missing = new ArrayList<>();
			for (KindDef kind : TestDefinitions.bundled().definitions().kinds()) {
				String path = kind.id().getPath();
				for (GeneSpec g : kind.spec().genes()) {
					int lo = g.min(), hi = Math.max(g.min() + 1, g.max());
					// 上げる・下げる両方の向きで、まとまりの文（「〜が変わった」）にならない
					for (Change c : List.of(new Change(g.name(), g.group(), lo, hi, g.swap(), g.max() - g.min() + 1),
							new Change(g.name(), g.group(), hi, lo, g.swap(), g.max() - g.min() + 1))) {
						String key = Describe.changeKey(path, c, l::has);
						if (key.equals(Describe.PREFIX + "group")) missing.add(path + "." + g.name());
					}
					// 入れ替えの遺伝子は、値の名前が全部ある
					if (g.swap()) for (int v = g.min(); v <= g.max(); v++) if (!l.has(Describe.valueKey(path, g.name(), v))) missing.add(Describe.valueKey(path, g.name(), v));
				}
			}
			assertTrue(missing.isEmpty(), code + ": " + missing);
			for (String k : List.of("kept", "wild", "crossed", "no_change", "group")) assertTrue(l.has(Describe.PREFIX + k), k);
		}
	}

	@Test
	void linesFollowTheOrigin() throws Exception {
		var kind = TestDefinitions.bundled().definitions().kinds().stream().filter(k -> k.id().getPath().equals("cottage")).findFirst().orElseThrow();
		var spec = kind.spec();
		var parent = spec.defaults();
		var child = parent.with("roof_shape", 1).with("width", 9);
		java.util.function.Predicate<String> all = lang("ja_jp")::has;
		java.util.function.BiFunction<String, Integer, Component> name = (g, i) -> Component.literal(g + i);
		assertEquals(List.of(), Describe.lines("cottage", spec, Origin.UNKNOWN, parent, child, c -> true, all, name), "分からない時は出さない");
		assertEquals("describe.ak_blueprints.kept", key(Describe.lines("cottage", spec, Origin.KEPT, parent, parent, c -> true, all, name).getFirst()));
		assertEquals("describe.ak_blueprints.wild", key(Describe.lines("cottage", spec, Origin.WILD, parent, child, c -> true, all, name).getFirst()));
		List<Component> mutated = Describe.lines("cottage", spec, Origin.MUTATED, parent, child, c -> true, all, name);
		assertEquals(List.of("describe.ak_blueprints.width.up", "describe.ak_blueprints.roof_shape.changed"), mutated.stream().map(DescribeTest::key).toList());
		List<Component> crossed = Describe.lines("cottage", spec, Origin.CROSSED, parent, child, c -> !c.gene().equals("width"), all, name);
		assertEquals(List.of("describe.ak_blueprints.crossed", "describe.ak_blueprints.roof_shape.changed"), crossed.stream().map(DescribeTest::key).toList(),
				"見えない違いは出さない");
		assertEquals(List.of("describe.ak_blueprints.no_change"),
				Describe.lines("cottage", spec, Origin.MUTATED, parent, child, c -> false, all, name).stream().map(DescribeTest::key).toList());
		assertEquals(List.of(), Describe.lines("cottage", spec, Origin.MUTATED, null, child, c -> true, all, name), "最初の世代は出さない");
		assertEquals(List.of(), Describe.lines("cottage", spec, Origin.WILD, null, child, c -> true, all, name), "最初の世代の野生の案も出さない");
	}

	private static String key(Component c) {
		return ((TranslatableContents) c.getContents()).getKey();
	}
}
