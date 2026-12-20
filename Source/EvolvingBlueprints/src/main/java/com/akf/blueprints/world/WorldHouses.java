package com.akf.blueprints.world;

import com.akf.blueprints.AkBlueprints;
import com.akf.blueprints.data.Definitions;
import com.akf.blueprints.data.SampleData;
import com.akf.blueprints.data.SampleDef;
import com.akf.blueprints.item.BlueprintComponent;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;

/**
 * 世界に生える家の候補（R121、design.md 2.33）：見本の設計図と、遊ぶ人が設計図帳で「世界に生やす」にした設計図。
 * ワールド生成は別のスレッドで動くので、遊ぶ人の設計図はサーバーのスレッドで写しておき、生成からはそれを読む。
 */
public final class WorldHouses {
	/** 1軒だけでは建てられない種類（水が要る・ほかの設計図をまとめる）。 */
	public static final Set<Identifier> EXCLUDED_KINDS = Set.of(AkBlueprints.id("bridge"), AkBlueprints.id("harbor"), AkBlueprints.id("watermill"),
			AkBlueprints.id("village"));

	private static volatile List<BlueprintComponent> players = List.of();

	private WorldHouses() {
	}

	public static void init() {
		ServerLifecycleEvents.SERVER_STARTED.register(server -> setPlayerBlueprints(BlueprintBookData.get(server).allGrow()));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> setPlayerBlueprints(List.of()));
	}

	/** 遊ぶ人の設計図を写す（サーバーのスレッドから）。 */
	public static void setPlayerBlueprints(List<BlueprintComponent> list) {
		players = List.copyOf(list.stream().filter(bp -> !EXCLUDED_KINDS.contains(bp.kind())).toList());
	}

	/** 遊ぶ人の設計図（テスト用）。 */
	public static List<BlueprintComponent> playerBlueprints() {
		return players;
	}

	/**
	 * 1つ選ぶ。遊ぶ人の設計図があれば半分の割合でそこから、無ければ見本から（見本は重みで）。どちらも無ければ空。
	 */
	public static Optional<BlueprintComponent> pick(RandomSource random, Definitions defs) {
		List<BlueprintComponent> own = players;
		if (!own.isEmpty() && random.nextBoolean()) return Optional.of(own.get(random.nextInt(own.size())));
		List<SampleDef> samples = new ArrayList<>(SampleData.current());
		Optional<BlueprintComponent> sample = SampleData.pick(samples, random).flatMap(s -> s.toBlueprint(defs));
		if (sample.isPresent() && !EXCLUDED_KINDS.contains(sample.get().kind())) return sample;
		return own.isEmpty() ? Optional.empty() : Optional.of(own.get(random.nextInt(own.size())));
	}
}
