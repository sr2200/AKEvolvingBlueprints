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
import java.util.List;

/**
 * 橋の組み立て（R50、design.md 2.16）。正面（南）から奥（北）へ渡る。長さは敷地の奥行き。
 * 床の下は残す（川や谷をそのまま）。支えは地面の段（y＝0）まで。部屋は奥のはし。
 */
public final class BridgeLayout implements LayoutBuilder {
	public static final String ID = "bridge";
	public static final Site MIN_SITE = new Site(3, 7, 4);
	static final int MAX_PITCH = 6;
	/** 柱の間（支え 0）・屋根の柱の間。 */
	static final int POST_GAP = 5;

	private static final KindSpec SPEC = new KindSpec(ID, MaterialGenes.withColors(SmallKit.concat(List.of(
			GeneSpec.of("deck_width", "shape", 3, 7, 5),
			GeneSpec.of("deck_height", "shape", 1, 6, 3),
			new GeneSpec("support", "shape", 0, 2, 1, true),
			new GeneSpec("ramps", "shape", 0, 1, 0, true),
			new GeneSpec("railing", "shape", 0, 2, 1, true),
			new GeneSpec("roof_shape", "roof", 0, 2, 0, true),
			GeneSpec.of("roof_pitch", "roof", 1, 3, 1),
			GeneSpec.of("roof_trim", "roof", 0, 1, 0)),
			SmallKit.materials("wall", "frame", "roof_mat", "floor", "accent", "base_mat", "trim_mat", "wall_mix_mat"),
			List.of(GeneSpec.of("lights", "decoration", 0, 2, 1),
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

	@Override
	public Site minSite() {
		return MIN_SITE;
	}

	/** 橋を数で表したもの。 */
	public static final class Plan extends BuildingPlan {
		public int deckWidth;
		public int deckY;
		/** 支え（0 柱・1 アーチ1つ・2 アーチを連ねる）。 */
		public int support;
		/** 両はし（false 階段で地面へ・true 床の高さのまま敷地のふちまで）。 */
		public boolean level;
		/** 欄干（0 なし・1 フェンス・2 塀）。 */
		public int railing;
		/** 屋根（null ならなし）。 */
		public RoofShape roof;
		public int pitch;
		public boolean roofTrim;
		public int lights;
		public boolean banner;

		Plan(Genome g, Site site, MaterialLookup lookup) {
			super(g, site, lookup);
			deckWidth = gene(g, "deck_width", 5, 1, Site.MAX_SIDE);
			deckY = gene(g, "deck_height", 3, 1, Site.MAX_HEIGHT);
			support = Math.floorMod(g.get("support", 1), 3);
			level = Math.floorMod(g.get("ramps", 0), 2) == 1;
			railing = Math.floorMod(g.get("railing", 1), 3);
			roof = switch (Math.floorMod(g.get("roof_shape", 0), 3)) {
				case 1 -> RoofShape.GABLE;
				case 2 -> RoofShape.FLAT;
				default -> null;
			};
			pitch = gene(g, "roof_pitch", 1, 1, MAX_PITCH);
			roofTrim = g.get("roof_trim", 0) > 0;
			lights = gene(g, "lights", 1, 0, 2);
			banner = g.get("banner", 0) > 0;
		}

		/** 平らな床の南北のはし（z）。階段の時は、階段の分だけ内側。 */
		int deckZ0() {
			return level ? 0 : deckY;
		}

		int deckZ1() {
			return level ? site.depth() - 1 : site.depth() - 1 - deckY;
		}

		/** 屋根の軒の出（敷地に余りがあれば 1）。 */
		int eave() {
			return roof == RoofShape.GABLE && deckWidth + 2 <= site.width() ? 1 : 0;
		}

		int[][] levels() {
			return Roof.levels(roof, deckWidth + 2 * eave(), deckZ1() - deckZ0() + 1, pitch, false);
		}

		/** いちばん上のブロックの段。 */
		int topY() {
			// 床の上の1段（歩く所）は敷地の中に要る
			int top = Math.max(deckY + 1, deckY + (railing > 0 ? 1 : 0) + (lights > 0 ? 1 : 0));
			if (roof == RoofShape.FLAT) top = Math.max(top, deckY + 4);
			if (roof == RoofShape.GABLE) top = Math.max(top, deckY + 4 + Roof.max(levels()));
			return top;
		}

		List<String> fit() {
			List<String> fixes = new ArrayList<>();
			boolean siteChanged = false;
			if (deckWidth > site.width()) {
				deckWidth = Math.max(1, site.width());
				siteChanged = true;
			}
			// 階段の時：両はしの階段と、1マス以上の平らな床と、両はしの地面の1マスが入るように
			int maxY = level ? Integer.MAX_VALUE : Math.max(1, (site.depth() - 3) / 2);
			if (deckY > maxY) {
				deckY = maxY;
				siteChanged = true;
			}
			if (siteChanged) fixes.add("fit_site");
			// 床が 3 より狭いと、欄干・屋根の柱で歩く所がふさがる（見本の設計図のような範囲の外の値の時）
			if (deckWidth < 3) {
				railing = 0;
				roof = null;
			}
			boolean changed = false;
			for (int guard = 0; guard < Site.MAX_HEIGHT * 2 && topY() > site.height() - 1; guard++) {
				changed = true;
				if (roof == RoofShape.GABLE && pitch < MAX_PITCH && Roof.max(levels()) > 0) pitch++;
				else if (deckY > 1) deckY--;
				else if (roof != null) roof = null;
				else if (lights > 0) lights = 0;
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
		int w = p.deckWidth, dy = p.deckY, depth = site.depth();
		RoleGrid g = new RoleGrid(site.width(), site.height(), depth, KEEP);
		int x0 = (site.width() - w) / 2, x1 = x0 + w - 1, cx = x0 + w / 2;
		int a = p.deckZ0(), b = p.deckZ1();

		// 床（ふちは差し色）
		for (int z = a; z <= b; z++) for (int x = x0; x <= x1; x++) g.set(x, dy, z, x == x0 || x == x1 ? ACCENT : FLOOR);
		if (p.level) {
			// 両はしの土台（土手に合わせる）
			for (int z : new int[] {0, depth - 1}) for (int x = x0; x <= x1; x++) for (int y = 0; y < dy; y++) g.set(x, y, z, FOUNDATION);
		} else {
			// 両はしの階段（下は土台で埋める）と、その外の地面の1マス（敷石）
			for (int k = 1; k < dy; k++) {
				for (int x = x0; x <= x1; x++) {
					for (int y = 0; y < k; y++) {
						g.set(x, y, depth - 1 - k, FOUNDATION);
						g.set(x, y, k, FOUNDATION);
					}
					g.set(x, k, depth - 1 - k, Cell.of(STAIR, Dir.NORTH));
					g.set(x, k, k, Cell.of(STAIR, Dir.SOUTH));
				}
			}
			for (int x = x0; x <= x1; x++) {
				g.set(x, 0, 0, FOUNDATION);
				g.set(x, 0, depth - 1, FOUNDATION);
			}
		}

		// 支え：床の下だけ（はしの土台・階段の間）
		int s0 = p.level ? 1 : a, s1 = p.level ? depth - 2 : b;
		List<Integer> posts = new ArrayList<>();
		if (dy > 1 && s1 >= s0) {
			if (p.support == 0) {
				for (int z = s0; z <= s1; z += POST_GAP) posts.add(z);
				if (posts.getLast() != s1) posts.add(s1);
				for (int z : posts) for (int x : new int[] {x0, x1}) for (int y = 0; y < dy; y++) g.set(x, y, z, FOUNDATION);
			} else {
				int span = s1 - s0 + 1;
				int count = p.support == 1 ? 1 : Math.max(1, (span + 1) / (2 * dy + 1));
				int prev = s0 - 1;
				for (int i = 1; i <= count; i++) {
					int next = i == count ? s1 + 1 : s0 - 1 + (int) ((long) i * (span + 1) / count);
					arch(g, x0, x1, prev + 1, next - 1, dy);
					if (i < count) {
						for (int x = x0; x <= x1; x++) for (int y = 0; y < dy; y++) g.set(x, y, next, FOUNDATION);
						posts.add(next);
					}
					prev = next;
				}
			}
		}

		// 欄干（平らな床の両わき）
		BuildingRole rail = p.railing == 1 ? FENCE : p.railing == 2 ? WALL : null;
		if (rail != null) for (int z = a; z <= b; z++) for (int x : new int[] {x0, x1}) g.set(x, dy + 1, z, rail);

		// 屋根：床の両わきの柱、上に屋根
		if (p.roof != null) {
			List<Integer> roofPosts = new ArrayList<>();
			for (int z = a; z <= b; z += 4) roofPosts.add(z);
			if (roofPosts.getLast() != b) roofPosts.add(b);
			for (int z : roofPosts) for (int x : new int[] {x0, x1}) for (int y = dy + 1; y <= dy + 3; y++) g.set(x, y, z, FRAME);
			int e = p.eave(), base = dy + 4;
			if (p.roof == RoofShape.FLAT) {
				for (int z = a; z <= b; z++) for (int x = x0; x <= x1; x++) g.set(x, base, z, x == x0 || x == x1 ? FRAME : ROOF_EDGE);
			} else {
				int[][] lv = p.levels();
				for (int z = a; z <= b; z++) for (int x : new int[] {x0, x1}) g.set(x, base, z, FRAME);
				Roof.place(g, x0 - e, a, lv, base, p.roof);
				if (p.roofTrim) Roof.trim(g, x0 - e, a, lv, base);
			}
		}

		// 明かり：両はし・柱ごと。欄干か床のふちの上
		List<Integer> lampZ = new ArrayList<>();
		if (p.lights >= 1) {
			lampZ.add(a);
			lampZ.add(b);
		}
		if (p.lights >= 2) lampZ.addAll(posts);
		int lampY = dy + (rail != null ? 2 : 1);
		for (int z : lampZ) {
			// 屋根の柱に当たる時は、1つ内側（真ん中の方）
			int zz = z;
			if (g.inBounds(x0, lampY, z) && g.role(x0, lampY, z) != KEEP) zz = z < (a + b) / 2 ? z + 1 : z - 1;
			for (int x : new int[] {x0, x1}) {
				if (g.inBounds(x, lampY, zz) && g.role(x, lampY, zz) == KEEP && g.role(x, lampY - 1, zz).solid()) g.set(x, lampY, zz, DECOR_LAMP);
			}
		}
		// 旗：床のふちの外（真ん中）
		if (p.banner) {
			int zm = (a + b) / 2;
			if (g.inBounds(x0 - 1, dy, zm)) g.set(x0 - 1, dy, zm, Cell.of(DECOR_BANNER, Dir.WEST));
			if (g.inBounds(x1 + 1, dy, zm)) g.set(x1 + 1, dy, zm, Cell.of(DECOR_BANNER, Dir.EAST));
		}

		WallMix.apply(g, p.wallMix, p.materials, dy + 1);
		Weathering.apply(g, p.weathering, p.materials);
		DecorSupport.prune(g);

		// 出発点：正面のはし。部屋：奥のはしの、歩ける幅
		int lane0 = rail != null ? x0 + 1 : x0, lane1 = rail != null ? x1 - 1 : x1;
		Pos start = p.level ? new Pos(cx, dy + 1, depth - 1) : new Pos(cx, 1, depth - 1);
		List<Pos> room = new ArrayList<>();
		for (int x = p.level ? lane0 : x0; x <= (p.level ? lane1 : x1); x++) room.add(new Pos(x, p.level ? dy + 1 : 1, 0));
		return new Layout(g, start, List.of(room), List.of(), p.materials, fixes);
	}

	/**
	 * アーチ（z0〜z1 の床の下）。はしは地面の段まで埋め、真ん中ほど高く空ける（だ円に近い形。整数だけ）。
	 * 空けた所のすぐ上のマスが隣より1段高い時は、隣の方を向いた逆さの階段にする。
	 */
	static void arch(RoleGrid g, int x0, int x1, int z0, int z1, int dy) {
		int len = z1 - z0 + 1;
		if (len <= 0) return;
		int[] open = new int[len];
		int rise = dy - 1;
		for (int i = 0; i < len; i++) open[i] = archOpen(i, len, rise);
		// 1マスだけ高く空く所（てっぺんの切れ込み）は、隣にそろえる
		for (int i = 1; i < len - 1; i++) if (open[i] > open[i - 1] && open[i] > open[i + 1]) open[i] = Math.max(open[i - 1], open[i + 1]);
		for (int i = 0; i < len; i++) {
			int z = z0 + i;
			for (int x = x0; x <= x1; x++) {
				for (int y = open[i]; y < dy; y++) g.set(x, y, z, FOUNDATION);
				if (open[i] == 0 || open[i] >= dy) continue;
				// 隣（はしの方）が1段低く空いていれば、逆さの階段で角を丸める
				int lower = i < len - 1 - i ? i - 1 : i + 1;
				int nb = lower < 0 || lower >= len ? 0 : open[lower];
				if (nb == open[i] - 1) g.set(x, open[i], z, Cell.of(BRACKET, lower < i ? Dir.NORTH : Dir.SOUTH));
			}
		}
	}

	/**
	 * アーチの位置 {@code i}（0〜len−1）で、下から何段空けるか。はしの外（i＝−1・len）を 0、真ん中を {@code rise} にする
	 * だ円：(c/half)² + (o/rise)² ≤ 1 となるいちばん大きい o（c は真ん中からの距離）。
	 */
	static int archOpen(int i, int len, int rise) {
		if (rise <= 0) return 0;
		// 2倍して整数にする：half2 = len + 1、c2 = |2i + 1 − len|
		long half2 = len + 1, c2 = Math.abs(2L * i + 1 - len);
		int o = 0;
		while (o < rise) {
			long n = o + 1;
			if (c2 * c2 * rise * rise + n * n * half2 * half2 > half2 * half2 * rise * rise) break;
			o++;
		}
		return o;
	}
}
