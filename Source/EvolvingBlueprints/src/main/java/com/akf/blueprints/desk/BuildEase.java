package com.akf.blueprints.desk;

/**
 * 建てやすさの目安（I27、2026-12-20）：要る材料の種類の数を「少ない・ふつう・多い」にする。点数にはせず、机の案の説明に出すだけ
 * （案の並びには使わない）。建築のコツの「色は3色ほど」に近いのが「少ない」。
 */
public final class BuildEase {
	/** これ以下なら「少ない」。 */
	public static final int FEW = 4;
	/** これ以下なら「ふつう」（より多ければ「多い」）。 */
	public static final int NORMAL = 8;

	private BuildEase() {
	}

	/** 材料の種類の数の目安：0 少ない・1 ふつう・2 多い。 */
	public static int level(int materialKinds) {
		return materialKinds <= FEW ? 0 : materialKinds <= NORMAL ? 1 : 2;
	}

	/** 目安の言語ファイルのキー。 */
	public static String key(int materialKinds) {
		return "screen.ak_blueprints.desk.card.ease." + switch (level(materialKinds)) {
			case 0 -> "few";
			case 1 -> "normal";
			default -> "many";
		};
	}
}
