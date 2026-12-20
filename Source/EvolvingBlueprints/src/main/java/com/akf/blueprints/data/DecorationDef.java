package com.akf.blueprints.data;

import com.akf.blueprints.core.layout.FurnitureSet;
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
 * 飾り（{@code ak_blueprints/decoration/<id>.json}、design.md 7.4）。飾りの役割ごとのブロックの候補と、家具の組（R116）。
 *
 * @param id        飾りの ID
 * @param blocks    飾りの役割 → 候補（空のものは入れない）
 * @param furniture 家具の組（書いていなければ同梱の既定）
 */
public record DecorationDef(Identifier id, Map<Slot, List<Block>> blocks, FurnitureSet furniture) {
	/** 飾りの役割。JSON の項目名は小文字。 */
	public enum Slot {
		PLANTER, WINDOW_BOX, LIGHT, BANNER, CHIMNEY, LADDER,
		/** 段階11 で足した（design.md 7.4）。 */
		LAMP, CHAIN, BEACON, HAY, SAIL, AWNING, GOODS,
		/** 段階12 で足した（design.md 2.17・7.4）。 */
		LEAVES, SIGN, CLOCK, CROP, FURNACE,
		/** 段階27 で足した（R115、design.md 2.32）。 */
		BED, CARPET, POT;

		public String key() {
			return name().toLowerCase(Locale.ROOT);
		}

		public static Optional<Slot> byKey(String key) {
			for (Slot s : values()) if (s.key().equals(key)) return Optional.of(s);
			return Optional.empty();
		}

		/** 飾りが無い時・候補が空の時のブロック（1つ目）。 */
		public Block fallback() {
			return fallbacks().getFirst();
		}

		/** 飾りが無い時・候補が空の時の候補（しま・品物は2つ以上）。 */
		public List<Block> fallbacks() {
			return switch (this) {
				case AWNING -> List.of(Blocks.WOOL.pick(DyeColor.RED), Blocks.WOOL.pick(DyeColor.WHITE));
				case GOODS -> List.of(Blocks.BARREL, Blocks.PUMPKIN, Blocks.MELON);
				case CROP -> List.of(Blocks.WHEAT, Blocks.CARROTS, Blocks.POTATOES);
				default -> List.of(single());
			};
		}

		private Block single() {
			return switch (this) {
				case PLANTER -> Blocks.OAK_LEAVES;
				case WINDOW_BOX -> Blocks.FLOWERING_AZALEA_LEAVES;
				case LIGHT -> Blocks.WALL_TORCH;
				case BANNER -> Blocks.WALL_BANNER.pick(DyeColor.WHITE);
				case CHIMNEY -> Blocks.BRICKS;
				case LADDER -> Blocks.LADDER;
				case LAMP -> Blocks.LANTERN;
				case CHAIN -> Blocks.IRON_CHAIN;
				case BEACON -> Blocks.SEA_LANTERN;
				case HAY -> Blocks.HAY_BLOCK;
				case SAIL -> Blocks.WOOL.pick(DyeColor.WHITE);
				case AWNING -> Blocks.WOOL.pick(DyeColor.RED);
				case GOODS -> Blocks.BARREL;
				case LEAVES -> Blocks.OAK_LEAVES;
				case SIGN -> Blocks.OAK_WALL_SIGN;
				case CLOCK -> Blocks.TARGET;
				case CROP -> Blocks.WHEAT;
				case FURNACE -> Blocks.FURNACE;
				case BED -> Blocks.BED.pick(DyeColor.RED);
				case CARPET -> Blocks.CARPET.pick(DyeColor.RED);
				case POT -> Blocks.POTTED_POPPY;
			};
		}
	}

	/** 飾りの無い材料の組が使う、空の飾り。 */
	public static final DecorationDef NONE = new DecorationDef(Identifier.fromNamespaceAndPath("ak_blueprints", "none"), Map.of());

	/** 家具の組を書いていない飾り。 */
	public DecorationDef(Identifier id, Map<Slot, List<Block>> blocks) {
		this(id, blocks, FurnitureSet.DEFAULT);
	}

	public DecorationDef {
		EnumMap<Slot, List<Block>> copy = new EnumMap<>(Slot.class);
		blocks.forEach((slot, list) -> {
			if (!list.isEmpty()) copy.put(slot, List.copyOf(list));
		});
		blocks = Collections.unmodifiableMap(copy);
	}

	/** 置き場所の候補の数（書いていなければ決まった候補の数）。 */
	public int size(Slot slot) {
		List<Block> list = blocks.get(slot);
		return list == null ? slot.fallbacks().size() : list.size();
	}

	/** 候補から {@code pick} 番目（候補の数で割った余り）を選ぶ。候補が無ければ決まったブロック。 */
	public Block pick(Slot slot, int pick) {
		List<Block> list = blocks.get(slot);
		if (list == null) list = slot.fallbacks();
		return list.get(Math.floorMod(pick, list.size()));
	}
}
