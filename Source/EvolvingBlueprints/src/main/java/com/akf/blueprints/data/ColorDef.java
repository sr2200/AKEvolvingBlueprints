package com.akf.blueprints.data;

import java.util.List;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.DyeColor;

/**
 * 色（{@code ak_blueprints/color/<id>.json}、R63・R54、design.md 2.17・7章）。メインの色・差し色の遺伝子の番号が指す。
 *
 * @param id     色の ID
 * @param index  遺伝子の番号（1 から。抜け・重なりは読まない）
 * @param dye    旗・日よけに使う染料の色
 * @param wall   壁の材料の候補（メインの色）
 * @param accent 差し色の材料の候補（色の付く材料）
 */
public record ColorDef(Identifier id, int index, DyeColor dye, List<MaterialDef> wall, List<MaterialDef> accent) {
	public ColorDef {
		if (index < 1) throw new IllegalArgumentException("color " + id + ": index < 1");
		wall = List.copyOf(wall);
		accent = List.copyOf(accent);
		if (wall.isEmpty() || accent.isEmpty()) throw new IllegalArgumentException("color " + id + ": no wall or accent material");
	}

	/** 色の遺伝子が使う役割（壁・差し色）の候補。それ以外の役割は空。 */
	public List<MaterialDef> candidates(String role) {
		return switch (role) {
			case "wall" -> wall;
			case "accent" -> accent;
			default -> List.of();
		};
	}

	/** 翻訳キー（{@code color.<名前空間>.<名前>}）。 */
	public String translationKey() {
		return "color." + id.getNamespace() + "." + id.getPath();
	}
}
