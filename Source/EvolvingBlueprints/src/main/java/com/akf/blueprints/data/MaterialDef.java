package com.akf.blueprints.data;

import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;

/**
 * 材料の一式（{@code ak_blueprints/material/<id>.json}、design.md 7.3）。形ごとに使うブロック。{@code block} は必ずある。
 *
 * @param id        材料の ID
 * @param blocks    形 → ブロック
 * @param weathered 古びた時に代わりに使う材料の一式（R37、design.md 2.13・7.3）。空なら古びない
 */
public record MaterialDef(Identifier id, Map<Shape, Block> blocks, List<MaterialDef> weathered) {
	/** 材料の形。JSON の項目名は小文字。 */
	public enum Shape {
		BLOCK, STAIRS, SLAB, PILLAR, PANE, DOOR, TRAPDOOR,
		/** 段階11 で足した（design.md 7.3）。 */
		FENCE, FENCE_GATE;

		public String key() {
			return name().toLowerCase(Locale.ROOT);
		}

		public static Optional<Shape> byKey(String key) {
			for (Shape s : values()) if (s.key().equals(key)) return Optional.of(s);
			return Optional.empty();
		}
	}

	public MaterialDef {
		EnumMap<Shape, Block> copy = new EnumMap<>(Shape.class);
		copy.putAll(blocks);
		if (!copy.containsKey(Shape.BLOCK)) throw new IllegalArgumentException("material has no block: " + id);
		blocks = Collections.unmodifiableMap(copy);
		weathered = weathered == null ? List.of() : List.copyOf(weathered);
	}

	public MaterialDef(Identifier id, Map<Shape, Block> blocks) {
		this(id, blocks, List.of());
	}

	/** 古びた時の材料（{@code variant} 番目。無ければこの材料）。 */
	public MaterialDef aged(int variant) {
		return weathered.isEmpty() ? this : weathered.get(Math.floorMod(variant, weathered.size()));
	}

	/** その形のブロック。無ければ空。 */
	public Optional<Block> get(Shape shape) {
		return Optional.ofNullable(blocks.get(shape));
	}

	/** その形のブロック。無ければ {@code block}（階段・ハーフブロック・柱・ガラス板の代わり）。 */
	public Block getOrBlock(Shape shape) {
		return blocks.getOrDefault(shape, blocks.get(Shape.BLOCK));
	}
}
