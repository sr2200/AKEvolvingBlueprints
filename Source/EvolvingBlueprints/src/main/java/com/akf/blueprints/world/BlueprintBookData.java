package com.akf.blueprints.world;

import com.akf.blueprints.AkBlueprints;
import com.akf.blueprints.item.BlueprintComponent;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * 設計図帳（design.md 6.3、R24）。ワールド全体で1つ（サーバーの保存データ {@code ak_blueprints_book}）。プレイヤーごとに、
 * お気に入りの設計図・作った設計図・建てた設計図を持つ。
 */
public final class BlueprintBookData extends SavedData {
	/** 作った設計図を覚える数（新しい順）。 */
	public static final int MADE_LIMIT = 100;
	/** 建てた設計図を覚える数（新しい順）。 */
	public static final int BUILT_LIMIT = 100;

	/** 作った設計図。{@code time} は作った時（1970 年からのミリ秒）。 */
	public record Made(String name, Identifier kind, int generation, boolean sample, long time) {
		public static final Codec<Made> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.STRING.optionalFieldOf("name", "").forGetter(Made::name),
				Identifier.CODEC.fieldOf("kind").forGetter(Made::kind),
				Codec.INT.optionalFieldOf("generation", 0).forGetter(Made::generation),
				Codec.BOOL.optionalFieldOf("sample", false).forGetter(Made::sample),
				Codec.LONG.fieldOf("time").forGetter(Made::time)
		).apply(i, Made::new));
	}

	/** 建てた設計図（遊ぶ人が載せる。R74。同じ名前・種類なら数を足す）。{@code time} は最初に載せた時。 */
	public record Built(String name, Identifier kind, boolean sample, int count, long time) {
		public static final Codec<Built> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.STRING.optionalFieldOf("name", "").forGetter(Built::name),
				Identifier.CODEC.fieldOf("kind").forGetter(Built::kind),
				Codec.BOOL.optionalFieldOf("sample", false).forGetter(Built::sample),
				Codec.INT.optionalFieldOf("count", 1).forGetter(Built::count),
				Codec.LONG.fieldOf("time").forGetter(Built::time)
		).apply(i, Built::new));
	}

	/**
	 * 1人分の記録。{@code grow} は世界に生やしてよい設計図（R121。お気に入りから選ぶ。お気に入りから外すと、ここからも外れる）。
	 */
	public record Book(List<BlueprintComponent> favorites, List<Made> made, List<Built> built, List<BlueprintComponent> grow) {
		public static final Book EMPTY = new Book(List.of(), List.of(), List.of(), List.of());
		public static final Codec<Book> CODEC = RecordCodecBuilder.create(i -> i.group(
				BlueprintComponent.CODEC.listOf().optionalFieldOf("favorites", List.of()).forGetter(Book::favorites),
				Made.CODEC.listOf().optionalFieldOf("made", List.of()).forGetter(Book::made),
				Built.CODEC.listOf().optionalFieldOf("built", List.of()).forGetter(Book::built),
				BlueprintComponent.CODEC.listOf().optionalFieldOf("grow", List.of()).forGetter(Book::grow)
		).apply(i, Book::new));

		public Book {
			favorites = List.copyOf(favorites);
			made = List.copyOf(made);
			built = List.copyOf(built);
			grow = List.copyOf(grow);
		}

		public Book(List<BlueprintComponent> favorites, List<Made> made, List<Built> built) {
			this(favorites, made, built, List.of());
		}
	}

	/** 世界に生やしてよい設計図の数の上（1人あたり。R121）。 */
	public static final int GROW_LIMIT = 8;

	/** お気に入りに入れた結果。 */
	public enum AddResult {
		ADDED, ALREADY, FULL
	}

	private static final Codec<BlueprintBookData> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.unboundedMap(UUIDUtil.STRING_CODEC, Book.CODEC).optionalFieldOf("players", Map.of()).forGetter(d -> d.players)
	).apply(i, BlueprintBookData::new));

	public static final SavedDataType<BlueprintBookData> TYPE = new SavedDataType<>(AkBlueprints.id("book"), BlueprintBookData::new, CODEC, null);

	private final Map<UUID, Book> players;

	public BlueprintBookData() {
		this(Map.of());
	}

	private BlueprintBookData(Map<UUID, Book> players) {
		this.players = new HashMap<>(players);
	}

	public static BlueprintBookData get(MinecraftServer server) {
		return server.getDataStorage().computeIfAbsent(TYPE);
	}

	public Book book(UUID player) {
		return players.getOrDefault(player, Book.EMPTY);
	}

	/** 作った設計図を記録する（新しいものを前に）。 */
	public void recordMade(UUID player, BlueprintComponent bp, long time) {
		Book b = book(player);
		List<Made> made = new ArrayList<>(b.made());
		made.addFirst(new Made(bp.name(), bp.kind(), bp.generation(), bp.sample(), time));
		while (made.size() > MADE_LIMIT) made.removeLast();
		put(player, new Book(b.favorites(), made, b.built(), b.grow()));
	}

	/** 建てた設計図を記録する（遊ぶ人が設計図帳で載せた時。R74）。同じ名前・種類があれば数を足して前に動かす。 */
	public void recordBuilt(UUID player, BlueprintComponent bp, long time) {
		Book b = book(player);
		List<Built> built = new ArrayList<>(b.built());
		Built entry = new Built(bp.name(), bp.kind(), bp.sample(), 1, time);
		for (int i = 0; i < built.size(); i++) {
			Built old = built.get(i);
			if (old.name().equals(bp.name()) && old.kind().equals(bp.kind()) && old.sample() == bp.sample()) {
				built.remove(i);
				entry = new Built(old.name(), old.kind(), old.sample(), old.count() + 1, old.time());
				break;
			}
		}
		built.addFirst(entry);
		while (built.size() > BUILT_LIMIT) built.removeLast();
		put(player, new Book(b.favorites(), b.made(), built, b.grow()));
	}

	/** 建てた設計図から外す（R74）。番号が外なら何もしない。 */
	public boolean removeBuilt(UUID player, int index) {
		Book b = book(player);
		if (index < 0 || index >= b.built().size()) return false;
		List<Built> built = new ArrayList<>(b.built());
		built.remove(index);
		put(player, new Book(b.favorites(), b.made(), built, b.grow()));
		return true;
	}

	/** お気に入りに入れる（後ろに足す）。同じ設計図があれば入れない。{@code limit} 個あれば入れない。 */
	public AddResult addFavorite(UUID player, BlueprintComponent bp, int limit) {
		Book b = book(player);
		if (b.favorites().contains(bp)) return AddResult.ALREADY;
		if (b.favorites().size() >= limit) return AddResult.FULL;
		List<BlueprintComponent> fav = new ArrayList<>(b.favorites());
		fav.add(bp);
		put(player, new Book(fav, b.made(), b.built(), b.grow()));
		return AddResult.ADDED;
	}

	/** お気に入りから外す。番号が外なら何もしない。 */
	public boolean removeFavorite(UUID player, int index) {
		Book b = book(player);
		if (index < 0 || index >= b.favorites().size()) return false;
		List<BlueprintComponent> fav = new ArrayList<>(b.favorites());
		BlueprintComponent removed = fav.remove(index);
		List<BlueprintComponent> grow = new ArrayList<>(b.grow());
		if (!fav.contains(removed)) grow.remove(removed);
		put(player, new Book(fav, b.made(), b.built(), grow));
		return true;
	}

	/** 世界に生やす結果。 */
	public enum GrowResult {
		ON, OFF, FULL, NONE
	}

	/** お気に入りの {@code index} 番を、世界に生やす設計図に入れる・外す（R121）。 */
	public GrowResult toggleGrow(UUID player, int index) {
		Book b = book(player);
		if (index < 0 || index >= b.favorites().size()) return GrowResult.NONE;
		BlueprintComponent bp = b.favorites().get(index);
		List<BlueprintComponent> grow = new ArrayList<>(b.grow());
		GrowResult r;
		if (grow.remove(bp)) {
			r = GrowResult.OFF;
		} else {
			if (grow.size() >= GROW_LIMIT) return GrowResult.FULL;
			grow.add(bp);
			r = GrowResult.ON;
		}
		put(player, new Book(b.favorites(), b.made(), b.built(), grow));
		return r;
	}

	/** 全員の、世界に生やしてよい設計図（R121）。 */
	public List<BlueprintComponent> allGrow() {
		List<BlueprintComponent> out = new ArrayList<>();
		for (Book b : players.values()) for (BlueprintComponent bp : b.grow()) if (!out.contains(bp)) out.add(bp);
		return out;
	}

	private void put(UUID player, Book book) {
		players.put(player, book);
		setDirty();
		WorldHouses.setPlayerBlueprints(allGrow());
	}
}
