package com.akf.blueprints.core.layout;

import static com.akf.blueprints.core.layout.BuildingRole.*;

import com.akf.blueprints.core.shared.gene.GeneSpec;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.gene.KindSpec;
import com.akf.blueprints.core.shared.grid.Cell;
import com.akf.blueprints.core.shared.grid.Dir;
import com.akf.blueprints.core.shared.grid.Pos;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

/**
 * 物見やぐらの組み立て（R49、design.md 2.16）。4本の脚の上に台。台へは、奥の真ん中のはしごで上る。台のまわりに柵か壁、上に屋根。
 * 部屋は台の上の段。
 */
public final class WatchtowerLayout implements LayoutBuilder, Attachable {
	public static final String ID = "watchtower";
	public static final Site MIN_SITE = new Site(5, 5, 8);
	static final int MAX_PITCH = 6;
	/** 台の高さの下（台の下を歩ける：2段あく）。 */
	static final int MIN_DECK_Y = 3;

	private static final KindSpec SPEC = new KindSpec(ID, MaterialGenes.withColors(SmallKit.concat(List.of(
			GeneSpec.of("deck", "shape", 3, 9, 5),
			GeneSpec.of("deck_height", "shape", 3, 12, 5),
			new GeneSpec("legs", "shape", 0, 1, 0, true),
			new GeneSpec("walls", "shape", 0, 2, 0, true),
			GeneSpec.of("foundation", "shape", 0, 1, 0),
			new GeneSpec("roof_shape", "roof", 0, 3, 1, true),
			GeneSpec.of("roof_pitch", "roof", 1, 3, 1),
			GeneSpec.of("roof_trim", "roof", 0, 1, 0),
			new GeneSpec("eaves", "roof", 0, 2, 1, false, List.of(1, 3, 3))),
			SmallKit.materials("wall", "frame", "roof_mat", "floor", "glass", "base_mat", "trim_mat", "wall_mix_mat"),
			List.of(GeneSpec.of("lights", "decoration", 0, 1, 0),
					GeneSpec.of("banner", "decoration", 0, 1, 0),
					GeneSpec.of("wall_mix", "decoration", 0, 3, 0),
					GeneSpec.of("weathering", "decoration", 0, 2, 0)))));

	@Override
	public String id() {
		return ID;
	}

	@Override
	public KindSpec defaultSpec() {
		return SPEC;
	}

	/** 小屋に付ける時の読み方（R51、design.md 2.16「付ける物ごとの読み方」）。 */
	private static final List<Reading> READINGS = Arrays.asList(new Reading("deck", 3, 5, 7), new Reading("deck_height", 4, 6, 8), new Reading("walls", 0, 1, 2), new Reading("roof_shape", 0, 1, 2));

	@Override
	public Set<Attachment.Mode> attachModes() {
		return Set.of(Attachment.Mode.YARD);
	}

	@Override
	public List<Reading> attachReadings() {
		return READINGS;
	}

	@Override
	public Site minSite() {
		return MIN_SITE;
	}

	/** 物見やぐらを数で表したもの。 */
	public static final class Plan extends BuildingPlan {
		public int deck;
		public int deckY;
		/** 脚（0 まっすぐ・1 途中に梁）。 */
		public int legs;
		/** 台のまわり（0 柵・1 低い壁・2 窓のある壁）。 */
		public int walls;
		public boolean ground;
		/** 屋根（null ならなし）。 */
		public RoofShape roof;
		public int pitch;
		public boolean roofTrim;
		public int eaves;
		public boolean lights;
		public boolean banner;

		Plan(Genome g, Site site, MaterialLookup lookup) {
			super(g, site, lookup);
			deck = gene(g, "deck", 5, 3, Site.MAX_SIDE);
			deckY = gene(g, "deck_height", 5, MIN_DECK_Y, Site.MAX_HEIGHT);
			legs = gene(g, "legs", 0, 0, 1);
			walls = gene(g, "walls", 0, 0, 2);
			ground = g.get("foundation", 0) > 0;
			roof = switch (Math.floorMod(g.get("roof_shape", 1), 4)) {
				case 1 -> RoofShape.SPIRE;
				case 2 -> RoofShape.GABLE;
				case 3 -> RoofShape.FLAT;
				default -> null;
			};
			pitch = gene(g, "roof_pitch", 1, 1, MAX_PITCH);
			roofTrim = g.get("roof_trim", 0) > 0;
			eaves = gene(g, "eaves", 1, 0, 2);
			lights = g.get("lights", 0) > 0;
			banner = g.get("banner", 0) > 0;
		}

		int eavesUsed() {
			return roof == null ? 0 : eaves;
		}

		int[][] levels() {
			int rw = deck + 2 * eavesUsed();
			return Roof.levels(roof, rw, rw, pitch, true);
		}

		int topY() {
			if (roof == null) return deckY + (walls == 2 ? 2 : 1);
			return deckY + 4 + Roof.max(levels());
		}

		List<String> fit() {
			List<String> fixes = new ArrayList<>();
			int side = Math.min(site.width(), site.depth());
			boolean siteChanged = false;
			while (eavesUsed() > 0 && side - 2 * eaves < 3) {
				eaves--;
				siteChanged = true;
			}
			int s = Math.max(3, Math.min(deck, side - 2 * eavesUsed()));
			if (s != deck) {
				deck = s;
				siteChanged = true;
			}
			if (siteChanged) fixes.add("fit_site");
			boolean changed = false;
			for (int guard = 0; guard < Site.MAX_HEIGHT * 2 && topY() > site.height() - 1; guard++) {
				changed = true;
				if (roof != null && SmallKit.usesPitch(roof) && pitch < MAX_PITCH && Roof.max(levels()) > 0) pitch++;
				else if (deckY > MIN_DECK_Y) deckY--;
				else if (roof != null) roof = null;
				else if (walls == 2) walls = 1;
				else break;
			}
			if (changed) fixes.add("fit_height");
			return fixes;
		}
	}

	public Plan plan(Genome genome, Site site, MaterialLookup materials, List<String> fixes) {
		Plan p = new Plan(genome, site, materials);
		fixes.addAll(p.fit());
		return p;
	}

	@Override
	public Layout build(Genome genome, Site site, MaterialLookup materials) {
		List<String> fixes = new ArrayList<>();
		Plan p = plan(genome, site, materials, fixes);
		int d = p.deck, dy = p.deckY, e = p.eavesUsed();
		RoleGrid g = new RoleGrid(site.width(), site.height(), site.depth(), KEEP);
		int x0 = (site.width() - d) / 2, z0 = (site.depth() - d) / 2;
		int x1 = x0 + d - 1, z1 = z0 + d - 1, cx = x0 + d / 2, cz = z0 + d / 2;

		// 地面と、台の下の空気
		for (int x = x0; x <= x1; x++) {
			for (int z = z0; z <= z1; z++) {
				g.set(x, 0, z, p.ground ? FOUNDATION : FLOOR);
				for (int y = 1; y < dy; y++) g.set(x, y, z, AIR);
			}
		}
		// 脚
		for (int x : new int[] {x0, x1}) for (int z : new int[] {z0, z1}) for (int y = 1; y < dy; y++) g.set(x, y, z, FRAME);
		if (p.legs == 1 && dy >= 6) ring(g, x0, z0, x1, z1, dy / 2, FRAME);
		// はしご（奥の真ん中。後ろに柱）
		for (int y = 1; y < dy; y++) g.set(cx, y, z0, FRAME);
		for (int y = 1; y <= dy; y++) g.set(cx, y, z0 + 1, Cell.of(LADDER, Dir.SOUTH));
		// 台
		for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) if (!(x == cx && z == z0 + 1)) g.set(x, dy, z, FLOOR);
		// 台の上の空気
		int[][] lv = p.roof == null ? null : p.levels();
		for (int x = x0 + 1; x < x1; x++) {
			for (int z = z0 + 1; z < z1; z++) {
				int top = lv == null ? dy + 2 : dy + 3 + lv[x - x0 + e][z - z0 + e];
				for (int y = dy + 1; y <= top; y++) if (g.inBounds(x, y, z)) g.set(x, y, z, AIR);
			}
		}
		// まわり
		switch (p.walls) {
			case 1 -> ring(g, x0, z0, x1, z1, dy + 1, WALL);
			case 2 -> {
				ring(g, x0, z0, x1, z1, dy + 1, WALL);
				ring(g, x0, z0, x1, z1, dy + 2, WALL);
				int mid = d / 2;
				g.set(x0 + mid, dy + 2, z0, WINDOW);
				g.set(x0 + mid, dy + 2, z1, WINDOW);
				g.set(x0, dy + 2, z0 + mid, WINDOW);
				g.set(x1, dy + 2, z0 + mid, WINDOW);
			}
			default -> ring(g, x0, z0, x1, z1, dy + 1, FENCE);
		}
		// 屋根：角の柱・梁・屋根。屋根の下のふちは壁でふさぐ
		if (lv != null) {
			for (int x : new int[] {x0, x1}) for (int z : new int[] {z0, z1}) for (int y = dy + 1; y <= dy + 2; y++) g.set(x, y, z, FRAME);
			ring(g, x0, z0, x1, z1, dy + 3, FRAME);
			for (int x = x0; x <= x1; x++) {
				for (int z = z0; z <= z1; z++) {
					if (x != x0 && x != x1 && z != z0 && z != z1) continue;
					for (int y = dy + 4; y <= dy + 3 + lv[x - x0 + e][z - z0 + e]; y++) g.set(x, y, z, WALL);
				}
			}
			Roof.place(g, x0 - e, z0 - e, lv, dy + 4, p.roof);
			if (p.roofTrim) Roof.trim(g, x0 - e, z0 - e, lv, dy + 4);
		}
		if (p.lights) {
			for (int x : new int[] {x0, x1}) if (g.inBounds(x, 2, z1 + 1) && dy > 2) g.set(x, 2, z1 + 1, Cell.of(DECOR_LIGHT, Dir.SOUTH));
		}
		if (p.banner && g.inBounds(cx, dy, z1 + 1)) g.set(cx, dy, z1 + 1, Cell.of(DECOR_BANNER, Dir.SOUTH));

		List<Pos> room = new ArrayList<>();
		for (int x = x0 + 1; x < x1; x++) for (int z = z0 + 1; z < z1; z++) room.add(new Pos(x, dy + 1, z));
		List<Pos> inside = p.walls == 2 && lv != null ? room : List.of();
		WallMix.apply(g, p.wallMix, p.materials, dy + 1);
		Weathering.apply(g, p.weathering, p.materials);
		DecorSupport.prune(g);
		return new Layout(g, new Pos(cx, 1, Math.min(z1 + 1, site.depth() - 1)), List.of(room), inside, p.materials, fixes);
	}

	/** 台のふちを1周、{@code role} にする。 */
	private static void ring(RoleGrid g, int x0, int z0, int x1, int z1, int y, BuildingRole role) {
		for (int x = x0; x <= x1; x++) {
			for (int z = z0; z <= z1; z++) {
				if (x == x0 || x == x1 || z == z0 || z == z1) g.set(x, y, z, Cell.of(role));
			}
		}
	}
}
