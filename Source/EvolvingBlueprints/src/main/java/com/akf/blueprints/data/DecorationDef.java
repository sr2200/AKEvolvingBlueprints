package com.akf.blueprints.data;

import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * 飾り（{@code ak_blueprints/decoration/<id>.json}、design.md 7.4）。飾りの役割ごとのブロックの候補。
 *
 * @param id     飾りの ID
 * @param blocks 飾りの役割 → 候補（空のものは入れない）
 */
public record DecorationDef(Identifier id, Map<Slot, List<Block>> blocks) {
	/** 飾りの役割。JSON の項目名は小文字。 */
	public enum Slot {
		PLANTER, WINDOW_BOX, LIGHT, BANNER, CHIMNEY, LADDER;

		public String key() {
			return name().toLowerCase(Locale.ROOT);
		}

		public static Optional<Slot> byKey(String key) {
			for (Slot s : values()) if (s.key().equals(key)) return Optional.of(s);
			return Optional.empty();
		}

		/** 飾りが無い時・候補が空の時のブロック。 */
		public Block fallback() {
			return switch (this) {
				case PLANTER -> Blocks.OAK_LEAVES;
				case WINDOW_BOX -> Blocks.FLOWERING_AZALEA_LEAVES;
				case LIGHT -> Blocks.WALL_TORCH;
				case BANNER -> Blocks.WALL_BANNER.pick(DyeColor.WHITE);
				case CHIMNEY -> Blocks.BRICKS;
				case LADDER -> Blocks.LADDER;
			};
		}
	}

	/** 飾りの無い材料の組が使う、空の飾り。 */
	public static final DecorationDef NONE = new DecorationDef(Identifier.fromNamespaceAndPath("ak_blueprints", "none"), Map.of());

	public DecorationDef {
		EnumMap<Slot, List<Block>> copy = new EnumMap<>(Slot.class);
		blocks.forEach((slot, list) -> {
			if (!list.isEmpty()) copy.put(slot, List.copyOf(list));
		});
		blocks = Collections.unmodifiableMap(copy);
	}

	/** 候補から {@code pick} 番目（候補の数で割った余り）を選ぶ。候補が無ければ決まったブロック。 */
	public Block pick(Slot slot, int pick) {
		List<Block> list = blocks.get(slot);
		if (list == null) return slot.fallback();
		return list.get(Math.floorMod(pick, list.size()));
	}
}
