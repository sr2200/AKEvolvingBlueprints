package com.akf.blueprints.lang;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/** 言語ファイル（{@code ja_jp.json}・{@code en_us.json}）がそろっているか。キー、値、埋め込む値（%s など）の数。 */
class LanguageFilesTest {
	private static final String MOD_ID = "ak_blueprints";
	private static final Pattern ARG = Pattern.compile("%(?:(\\d+)\\$)?[sd]");

	static JsonObject lang(String code) throws IOException {
		String path = "/assets/" + MOD_ID + "/lang/" + code + ".json";
		try (InputStream in = LanguageFilesTest.class.getResourceAsStream(path)) {
			assertNotNull(in, path + " is missing");
			return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
		}
	}

	@Test
	void bothFilesHaveTheSameKeys() throws IOException {
		JsonObject ja = lang("ja_jp");
		JsonObject en = lang("en_us");
		TreeSet<String> onlyJa = new TreeSet<>(ja.keySet());
		onlyJa.removeAll(en.keySet());
		TreeSet<String> onlyEn = new TreeSet<>(en.keySet());
		onlyEn.removeAll(ja.keySet());
		assertTrue(onlyJa.isEmpty() && onlyEn.isEmpty(), "only in ja_jp: " + onlyJa + "\nonly in en_us: " + onlyEn);
	}

	@Test
	void everyValueIsANonEmptyString() throws IOException {
		for (String code : List.of("ja_jp", "en_us")) {
			List<String> bad = new ArrayList<>();
			for (Map.Entry<String, JsonElement> e : lang(code).entrySet()) {
				JsonElement v = e.getValue();
				if (!v.isJsonPrimitive() || !v.getAsJsonPrimitive().isString() || v.getAsString().isBlank()) bad.add(e.getKey());
			}
			assertTrue(bad.isEmpty(), code + ": empty or not text: " + bad);
		}
	}

	/** キーはバニラと同じ形で、Mod ID が入っている（{@code <種類>.ak_blueprints.<名前>}）。ほかの Mod のキーとぶつからないように。 */
	@Test
	void everyKeyHasTheModId() throws IOException {
		List<String> bad = new ArrayList<>();
		for (String key : lang("ja_jp").keySet()) {
			if (!("." + key + ".").contains("." + MOD_ID + ".")) bad.add(key);
		}
		assertTrue(bad.isEmpty(), "keys without ." + MOD_ID + ".: " + bad);
	}

	/** 埋め込む値の数が同じ（片方だけ %s が多いと、表示が崩れるか値が出ない）。 */
	@Test
	void bothFilesTakeTheSameArguments() throws IOException {
		JsonObject ja = lang("ja_jp");
		JsonObject en = lang("en_us");
		List<String> bad = new ArrayList<>();
		for (String key : ja.keySet()) {
			if (!en.has(key)) continue;
			int a = arguments(ja.get(key).getAsString());
			int b = arguments(en.get(key).getAsString());
			if (a != b) bad.add(key + " (ja " + a + ", en " + b + ")");
		}
		assertTrue(bad.isEmpty(), "different arguments: " + bad);
	}

	/** 使う値の数（%s を順に、%2$s は番号で数える）。 */
	static int arguments(String text) {
		Matcher m = ARG.matcher(text.replace("%%", ""));
		int sequential = 0, highest = 0;
		while (m.find()) {
			if (m.group(1) != null) highest = Math.max(highest, Integer.parseInt(m.group(1)));
			else sequential++;
		}
		return Math.max(sequential, highest);
	}
}
