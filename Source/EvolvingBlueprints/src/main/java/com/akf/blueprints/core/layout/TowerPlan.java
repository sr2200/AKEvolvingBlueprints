package com.akf.blueprints.core.layout;

import com.akf.blueprints.core.shared.gene.Genome;

/**
 * 塔を数で表したもの。塔は正面（扉）を南にした四角い箱（一辺 {@link #boxSide()}）の中で組み立て、
 * 扉の面の遺伝子だけ回して敷地の真ん中に置く。
 *
 * <p>高さ：土台は y = 0〜{@code foundation - 1}。階 k の床は {@link #floorY(int)}（4段ごと）。
 * いちばん上の床（屋上）は {@link #topY()}、屋根はその1つ上から。
 */
public final class TowerPlan extends BuildingPlan {
	public static final int MIN_GIRTH = 3;
	public static final int STORY = 4;
	public static final int MAX_PITCH = 6;

	/** 平面の形（0 四角・1 角を落とした四角・2 八角）。 */
	public int plan;
	public int girth;
	public int height;
	public int taper;
	/** 見張り台（0 なし・1 途中・2 てっぺん）。 */
	public int balcony;
	public RoofShape roof;
	public int pitch;
	/** 屋根のふちを柱と梁の材料で縁取るか。 */
	public boolean roofTrim;
	/** 屋根の軒の出（とんがり・切妻で 1。はみ出す時は 0）。 */
	public int roofEave = 1;
	/** 扉の面（0 南・1 西・2 北・3 東）。 */
	public int doorFace;
	public int slitGap;
	public boolean planters;
	public boolean lights;
	public boolean banner;

	// ---- 段階11 で足した項目（灯台・風車・門。design.md 2.16）。塔の種類では既定のまま（格子は変わらない） ----
	/** いちばん少ない階の数（灯台・風車は 2）。 */
	public int minFloors = 1;
	/** てっぺんの太さの下（細くなる段を、これより細くしない。灯台は灯を置くため 5）。 */
	public int minTopGirth = MIN_GIRTH;
	/** まわりの余りの下（風車は羽の面のため 2）。 */
	public int extraMargin;
	/** 灯室の高さ（いちばん上の階の上の段を窓にする。0 ならなし）。灯室があれば真ん中に灯。 */
	public int lampRoom;
	/** 回廊（いちばん上の階の床のまわり。灯台の回廊・風車の見張り台）。 */
	public boolean gallery;
	/** しま（0 なし・1 細い・2 太い）。壁を差し色の材料にする。 */
	public int stripes;

	private TowerPlan(Genome g, Site site, MaterialLookup lookup) {
		super(g, site, lookup);
	}

	public static TowerPlan fromGenome(Genome g, Site site, MaterialLookup lookup) {
		TowerPlan p = new TowerPlan(g, site, lookup);
		p.plan = gene(g, "plan", 0, 0, 2);
		p.girth = gene(g, "girth", 5, MIN_GIRTH, Site.MAX_SIDE);
		p.height = gene(g, "height", 12, 5, Site.MAX_HEIGHT);
		p.taper = gene(g, "taper", 0, 0, 3);
		p.balcony = gene(g, "balcony", 0, 0, 2);
		p.foundation = gene(g, "foundation", 0, 0, 3);
		p.roofTrim = g.get("roof_trim", 0) != 0;
		p.roof = switch (g.get("roof_shape", 0)) {
			case 1 -> RoofShape.FLAT;
			case 2 -> RoofShape.GABLE;
			case 3 -> RoofShape.DOME;
			case 4 -> RoofShape.ONION;
			default -> RoofShape.SPIRE;
		};
		p.pitch = gene(g, "roof_pitch", 1, 0, MAX_PITCH);
		p.doorFace = Math.floorMod(g.get("door_pos", 0), 4);
		p.slitGap = gene(g, "slit_gap", 3, 2, 8);
		p.planters = g.get("planters", 0) != 0;
		p.lights = g.get("lights", 0) != 0;
		p.banner = g.get("banner", 0) != 0;
		return p;
	}

	public int topY() {
		return height - 1;
	}

	public int floorY(int k) {
		return foundation + k * STORY;
	}

	/** 階の数（屋上は数えない）。 */
	public int floorCount() {
		return Math.max(1, (topY() - foundation) / STORY);
	}

	/** いちばん低い塔の高さ（1階分の部屋と屋上）。 */
	public int minHeight() {
		return foundation + Math.max(1, minFloors) * STORY + 1;
	}

	/** 細くなる段の数（太さと階の数で収めた値）。 */
	public int effectiveTaper() {
		return Math.max(0, Math.min(Math.min(taper, 2), Math.min((girth - minTopGirth) / 2, floorCount() - 1)));
	}

	/** 階 k の段（0 がいちばん下。上ほど細い）。 */
	public int segment(int k) {
		return k * (effectiveTaper() + 1) / floorCount();
	}

	public int topGirth() {
		return girth - 2 * effectiveTaper();
	}

	public int eave() {
		return roof == RoofShape.FLAT ? 0 : roofEave;
	}

	public boolean frontDecor() {
		return planters || lights || banner;
	}

	/** 塔のまわりに要る余り（軒・見張り台・踏み段。扉の前1マスはいつも要る）。 */
	public int margin() {
		return Math.max(Math.max(Math.max(eave(), balcony > 0 || gallery ? 1 : 0), foundation > 0 ? foundation + 1 : 1), extraMargin);
	}

	public int boxSide() {
		return girth + 2 * margin();
	}

	public int[][] roofLevels() {
		int s = topGirth() + 2 * eave();
		return Roof.levels(roof, s, s, pitch, true);
	}

	public int totalHeight() {
		if (roof == RoofShape.FLAT) return topY() + 2;
		return topY() + 1 + Roof.max(roofLevels()) + 1;
	}
}
