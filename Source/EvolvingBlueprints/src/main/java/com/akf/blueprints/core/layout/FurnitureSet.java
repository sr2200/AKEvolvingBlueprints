package com.akf.blueprints.core.layout;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * 家具の組（R115・R116、design.md 2.32）。飾り（{@code decoration/<id>.json}）の {@code furniture} に書く。
 *
 * @param small   内装 1（小物）から、どの部屋にも置く物
 * @param minimal 内装 2（最低限）から、家全体に置く物
 * @param rooms   内装 3（ふつう）で、部屋の役割ごとに置く物（{@link #ROOM_ROLES}）
 */
public record FurnitureSet(List<Entry> small, List<Entry> minimal, Map<String, List<Entry>> rooms) {
	/** 部屋の役割（R116）。 */
	public static final List<String> ROOM_ROLES = List.of("bedroom", "kitchen", "study", "storage");

	/** 置く物。JSON の名前は小文字。 */
	public enum Item {
		BED(BuildingRole.FURN_BED_HEAD), CRAFTING_TABLE(BuildingRole.FURN_CRAFTING), FURNACE(BuildingRole.FURNACE), SMOKER(BuildingRole.FURN_SMOKER),
		CHEST(BuildingRole.FURN_CHEST), BARREL(BuildingRole.FURN_BARREL), BOOKSHELF(BuildingRole.FURN_BOOKSHELF), LECTERN(BuildingRole.FURN_LECTERN),
		POT(BuildingRole.FURN_POT), TABLE(BuildingRole.FURN_TABLE), CAULDRON(BuildingRole.FURN_CAULDRON), COMPOSTER(BuildingRole.FURN_COMPOSTER),
		CARPET(BuildingRole.CARPET);

		/** 置く役割（ベッドは頭の方。テーブルは椅子も置く）。 */
		public final BuildingRole role;

		Item(BuildingRole role) {
			this.role = role;
		}

		public String key() {
			return name().toLowerCase(Locale.ROOT);
		}

		public static Optional<Item> byKey(String key) {
			for (Item i : values()) if (i.key().equals(key)) return Optional.of(i);
			return Optional.empty();
		}
	}

	/** 置き場所の種類。 */
	public enum Place {
		WALL, CORNER, CENTER;

		public String key() {
			return name().toLowerCase(Locale.ROOT);
		}

		public static Optional<Place> byKey(String key) {
			for (Place p : values()) if (p.key().equals(key)) return Optional.of(p);
			return Optional.empty();
		}
	}

	/** 置く物1つ（{@code count} は 1〜8）。 */
	public record Entry(Item item, Place place, int count) {
		public Entry {
			count = Math.max(1, Math.min(8, count));
		}

		public static Entry of(Item item, Place place) {
			return new Entry(item, place, 1);
		}
	}

	public FurnitureSet {
		small = List.copyOf(small);
		minimal = List.copyOf(minimal);
		Map<String, List<Entry>> copy = new LinkedHashMap<>();
		rooms.forEach((k, v) -> copy.put(k, List.copyOf(v)));
		rooms = java.util.Collections.unmodifiableMap(copy);
	}

	/** 部屋の役割の置く物（書いていなければ空）。 */
	public List<Entry> room(String role) {
		return rooms.getOrDefault(role, List.of());
	}

	/** 同梱の既定（飾りに {@code furniture} が無い時）。 */
	public static final FurnitureSet DEFAULT = new FurnitureSet(
			List.of(Entry.of(Item.BOOKSHELF, Place.WALL), Entry.of(Item.BARREL, Place.CORNER), Entry.of(Item.POT, Place.CORNER)),
			List.of(Entry.of(Item.BED, Place.WALL), Entry.of(Item.CRAFTING_TABLE, Place.WALL), Entry.of(Item.FURNACE, Place.WALL),
					Entry.of(Item.CHEST, Place.WALL)),
			Map.of(
					"bedroom", List.of(Entry.of(Item.BED, Place.WALL), Entry.of(Item.CHEST, Place.WALL), Entry.of(Item.CARPET, Place.CENTER)),
					"kitchen", List.of(Entry.of(Item.FURNACE, Place.WALL), Entry.of(Item.SMOKER, Place.WALL), Entry.of(Item.CRAFTING_TABLE, Place.WALL),
							Entry.of(Item.TABLE, Place.CENTER)),
					"study", List.of(new Entry(Item.BOOKSHELF, Place.WALL, 3), Entry.of(Item.LECTERN, Place.WALL), Entry.of(Item.TABLE, Place.CENTER)),
					"storage", List.of(new Entry(Item.CHEST, Place.WALL, 2), new Entry(Item.BARREL, Place.CORNER, 2), Entry.of(Item.COMPOSTER, Place.CORNER),
							Entry.of(Item.CAULDRON, Place.WALL))));
}
