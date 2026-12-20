package com.akf.blueprints.config;

import com.akf.blueprints.AkBlueprints;
import com.akf.blueprints.core.Ranges;
import com.akf.blueprints.core.layout.Site;
import com.google.gson.FieldNamingPolicy;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 設定 {@code config/ak_blueprints.json}（Docs/design.md 5章）。Gson だけで読み書きし、YACL には依存しない。
 * ファイルの項目名は snake_case（フィールド {@code wildCandidateChance} → {@code wild_candidate_chance}）。
 * <p>
 * 遊びの結果を決める項目はサーバーの設定を使う。{@code ghost_*} はクライアントの設定を使う（表示だけ）。
 * <p>
 * 項目を足す時：ここのフィールド・{@link #clamp()}、{@code client/config/ConfigScreen}、言語ファイル 2つ、README の「設定」、
 * Docs/design.md の「設定」、{@code src/dist/README.txt}。
 */
public final class ModConfig {
	/** 1つの世代の案の数に選べる数（R38）。 */
	public static final int[] CANDIDATE_COUNTS = {4, 6, 9};
	public static final int DEFAULT_CANDIDATE_COUNT = 6;
	public static final double DEFAULT_WILD_CANDIDATE_CHANCE = 0.10;
	public static final int DEFAULT_MIN_DIFFERENCE = 2;
	public static final int MIN_MIN_DIFFERENCE = 0;
	public static final int MAX_MIN_DIFFERENCE = 10;
	public static final int DEFAULT_MIN_VISIBLE_DIFFERENCE = 3;
	public static final int MIN_MIN_VISIBLE_DIFFERENCE = 0;
	public static final int MAX_MIN_VISIBLE_DIFFERENCE = 30;
	public static final int DEFAULT_HISTORY_LIMIT = 50;
	public static final int MIN_HISTORY_LIMIT = 0;
	public static final int MAX_HISTORY_LIMIT = 200;
	public static final int DEFAULT_MAX_SIDE = 31;
	public static final int MIN_MAX_SIDE = 5;
	/** 上は Mod 全体の敷地の最大（{@link Site#MAX_SIDE}）。 */
	public static final int MAX_MAX_SIDE = Site.MAX_SIDE;
	public static final int DEFAULT_MAX_HEIGHT = 30;
	public static final int MIN_MAX_HEIGHT = 8;
	public static final int MAX_MAX_HEIGHT = Site.MAX_HEIGHT;
	public static final int DEFAULT_PAPER_COST = 1;
	public static final int MIN_PAPER_COST = 0;
	public static final int MAX_PAPER_COST = 16;
	public static final double DEFAULT_COMPLETION_RATIO = 1.0;
	public static final double MIN_COMPLETION_RATIO = 0.5;
	public static final double MAX_COMPLETION_RATIO = 1.0;
	public static final boolean DEFAULT_KEEP_MARKER_AFTER_COMPLETE = false;
	public static final double DEFAULT_AUTO_BUILD_SPEED = 2.0;
	public static final double MIN_AUTO_BUILD_SPEED = 0.0;
	public static final double MAX_AUTO_BUILD_SPEED = 20.0;
	public static final int DEFAULT_GROUND_FILL_DEPTH = 16;
	public static final int MIN_GROUND_FILL_DEPTH = 0;
	public static final int MAX_GROUND_FILL_DEPTH = 64;
	/** 印を置く場所：正面の真ん中（R86）。 */
	public static final String MARKER_FRONT_CENTER = "front_center";
	/** 印を置く場所：正面の左の角（前の版の場所）。 */
	public static final String MARKER_FRONT_LEFT = "front_left";
	public static final String DEFAULT_MARKER_POSITION = MARKER_FRONT_CENTER;
	public static final int DEFAULT_FAVORITE_LIMIT = 30;
	public static final int MIN_FAVORITE_LIMIT = 0;
	public static final int MAX_FAVORITE_LIMIT = 200;
	public static final double DEFAULT_SAMPLE_LOOT_CHANCE = 0.15;
	public static final boolean DEFAULT_WORLD_HOUSES = true;
	public static final double DEFAULT_GHOST_OPACITY = 0.5;
	public static final double MIN_GHOST_OPACITY = 0.1;
	public static final double MAX_GHOST_OPACITY = 1.0;
	public static final int DEFAULT_GHOST_DISTANCE = 48;
	public static final int MIN_GHOST_DISTANCE = 8;
	public static final int MAX_GHOST_DISTANCE = 128;

	private static final Gson GSON = new GsonBuilder()
			.setFieldNamingPolicy(FieldNamingPolicy.LOWER_CASE_WITH_UNDERSCORES)
			.setPrettyPrinting()
			.disableHtmlEscaping()
			.create();

	private static volatile ModConfig current = new ModConfig();

	/** 1つの世代の案の数（4・6・9。R38）。 */
	public int candidateCount = DEFAULT_CANDIDATE_COUNT;
	/** 案のうち1つが野生の案になる確率（0〜1。0 で切る。R9）。 */
	public double wildCandidateChance = DEFAULT_WILD_CANDIDATE_CHANCE;
	/** 案どうしの違いの最小（値の違う遺伝子の数。R10）。 */
	public int minDifference = DEFAULT_MIN_DIFFERENCE;
	/** 案どうしの見た目の違いの最小（違うマスの百分率。0 で切る。R39）。 */
	public int minVisibleDifference = DEFAULT_MIN_VISIBLE_DIFFERENCE;
	/** 机が覚える世代の数（戻る。R7）。 */
	public int historyLimit = DEFAULT_HISTORY_LIMIT;
	/** 敷地の上限の最大（幅）。種類の {@code max_site} と小さい方を使う（R1、Q3）。 */
	public int maxWidth = DEFAULT_MAX_SIDE;
	/** 敷地の上限の最大（奥行き）。 */
	public int maxDepth = DEFAULT_MAX_SIDE;
	/** 敷地の上限の最大（高さ）。 */
	public int maxHeight = DEFAULT_MAX_HEIGHT;
	/** 設計図にする時の紙の数（R16）。 */
	public int paperCost = DEFAULT_PAPER_COST;
	/** 完成とする、合っているブロックの割合（R21、Q5）。 */
	public double completionRatio = DEFAULT_COMPLETION_RATIO;
	/** 完成した後も印を残す（R21、Q6）。 */
	public boolean keepMarkerAfterComplete = DEFAULT_KEEP_MARKER_AFTER_COMPLETE;
	/** 材料の箱から自動で建てる速さ（1秒に置くブロックの数。0 で使わない。R85）。 */
	public double autoBuildSpeed = DEFAULT_AUTO_BUILD_SPEED;
	/** 建築の印を置く場所（{@link #MARKER_FRONT_CENTER}・{@link #MARKER_FRONT_LEFT}。R86）。 */
	public String markerPosition = DEFAULT_MARKER_POSITION;
	/** 斜面に合わせて土台を下へ伸ばす深さの上限（ブロック。0 で伸ばさない。R118）。 */
	public int groundFillDepth = DEFAULT_GROUND_FILL_DEPTH;
	/** お気に入りの数（R24、Q15）。 */
	public int favoriteLimit = DEFAULT_FAVORITE_LIMIT;
	/** 宝箱に見本の設計図が入る確率（0〜1。0 で切る。R23）。 */
	public double sampleLootChance = DEFAULT_SAMPLE_LOOT_CHANCE;
	/** 新しく生まれる土地に、まれに設計図の家が建つ（R121）。 */
	public boolean worldHouses = DEFAULT_WORLD_HOUSES;
	/** 半透明の濃さ（クライアントだけ。R19・R20）。 */
	public double ghostOpacity = DEFAULT_GHOST_OPACITY;
	/** 半透明の形を描く距離（ブロック。クライアントだけ。R20）。 */
	public int ghostDistance = DEFAULT_GHOST_DISTANCE;

	/** 使っている設定。 */
	public static ModConfig get() {
		return current;
	}

	public static Path path() {
		return FabricLoader.getInstance().getConfigDir().resolve(AkBlueprints.MOD_ID + ".json");
	}

	/**
	 * ファイルを読んで使う設定にする。無ければ既定の値で作る。壊れていれば既定の値で動き、ファイルは上書きしない
	 * （書きかけの手直しを消さないため）。読めた時は、足りない項目も入れて全項目を書き直す。
	 */
	public static ModConfig load() {
		Path file = path();
		ModConfig config;
		if (!Files.exists(file)) {
			config = new ModConfig();
			write(file, config);
			AkBlueprints.LOGGER.info("Created {}", file);
		} else {
			try {
				config = parse(Files.readString(file, StandardCharsets.UTF_8));
				write(file, config);
			} catch (IOException | JsonParseException e) {
				AkBlueprints.LOGGER.error("Could not read {}, using defaults", file, e);
				config = new ModConfig();
			}
		}
		current = config;
		return config;
	}

	/** 範囲を直して保存し、使う設定にする（設定画面の「保存」）。 */
	public static void save(ModConfig config) {
		config.clamp();
		write(path(), config);
		current = config;
	}

	/** JSON の文字列から読む。足りない項目は既定の値。範囲は直す。空なら既定の値。 */
	public static ModConfig parse(String json) {
		ModConfig config = GSON.fromJson(json, ModConfig.class);
		if (config == null) config = new ModConfig();
		return config.clamp();
	}

	public String toJson() {
		return GSON.toJson(this);
	}

	/** 写し（設定画面は写しを書きかえ、「保存」の時だけ使う設定にする）。 */
	public ModConfig copy() {
		return GSON.fromJson(toJson(), ModConfig.class);
	}

	/** 範囲の外の値を収める。数でない値（NaN）は既定の値にする。 */
	public ModConfig clamp() {
		candidateCount = nearestCandidateCount(candidateCount);
		wildCandidateChance = Ranges.clamp(wildCandidateChance, 0.0, 1.0, DEFAULT_WILD_CANDIDATE_CHANCE);
		minDifference = Ranges.clamp(minDifference, MIN_MIN_DIFFERENCE, MAX_MIN_DIFFERENCE);
		minVisibleDifference = Ranges.clamp(minVisibleDifference, MIN_MIN_VISIBLE_DIFFERENCE, MAX_MIN_VISIBLE_DIFFERENCE);
		historyLimit = Ranges.clamp(historyLimit, MIN_HISTORY_LIMIT, MAX_HISTORY_LIMIT);
		maxWidth = Ranges.clamp(maxWidth, MIN_MAX_SIDE, MAX_MAX_SIDE);
		maxDepth = Ranges.clamp(maxDepth, MIN_MAX_SIDE, MAX_MAX_SIDE);
		maxHeight = Ranges.clamp(maxHeight, MIN_MAX_HEIGHT, MAX_MAX_HEIGHT);
		paperCost = Ranges.clamp(paperCost, MIN_PAPER_COST, MAX_PAPER_COST);
		completionRatio = Ranges.clamp(completionRatio, MIN_COMPLETION_RATIO, MAX_COMPLETION_RATIO, DEFAULT_COMPLETION_RATIO);
		autoBuildSpeed = Ranges.clamp(autoBuildSpeed, MIN_AUTO_BUILD_SPEED, MAX_AUTO_BUILD_SPEED, DEFAULT_AUTO_BUILD_SPEED);
		if (!MARKER_FRONT_CENTER.equals(markerPosition) && !MARKER_FRONT_LEFT.equals(markerPosition)) markerPosition = DEFAULT_MARKER_POSITION;
		groundFillDepth = Ranges.clamp(groundFillDepth, MIN_GROUND_FILL_DEPTH, MAX_GROUND_FILL_DEPTH);
		favoriteLimit = Ranges.clamp(favoriteLimit, MIN_FAVORITE_LIMIT, MAX_FAVORITE_LIMIT);
		sampleLootChance = Ranges.clamp(sampleLootChance, 0.0, 1.0, DEFAULT_SAMPLE_LOOT_CHANCE);
		ghostOpacity = Ranges.clamp(ghostOpacity, MIN_GHOST_OPACITY, MAX_GHOST_OPACITY, DEFAULT_GHOST_OPACITY);
		ghostDistance = Ranges.clamp(ghostDistance, MIN_GHOST_DISTANCE, MAX_GHOST_DISTANCE);
		return this;
	}

	/** 選べる案の数（{@link #CANDIDATE_COUNTS}）のうち、いちばん近い数。同じだけ近ければ大きい方。 */
	public static int nearestCandidateCount(int n) {
		int best = CANDIDATE_COUNTS[0];
		for (int c : CANDIDATE_COUNTS) {
			if (Math.abs(c - n) <= Math.abs(best - n)) best = c;
		}
		return best;
	}

	private static void write(Path file, ModConfig config) {
		try {
			Files.createDirectories(file.getParent());
			Files.writeString(file, config.toJson(), StandardCharsets.UTF_8);
		} catch (IOException e) {
			AkBlueprints.LOGGER.error("Could not write {}", file, e);
		}
	}
}
