package com.akf.blueprints.core.layout;

import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.Map;

/**
 * 壁に2つ目の材料を混ぜる（R42、design.md 2.14）。組み立ての最後（直す決まりの後、回す前）に、{@code WALL} の一部を
 * {@code WALL_MIX} にする。乱数は使わない：マスの位置と材料の遺伝子から作った数で決める（同じ遺伝子なら同じマス、R12）。
 */
public final class WallMix {
	/** 遺伝子の名前（0 なし・1 まだら・2 しま）。 */
	public static final String GENE = "wall_mix";
	public static final int NONE = 0;
	public static final int SPECKLE = 1;
	public static final int STRIPES = 2;
	/** しまの間隔（3段ごとに1段）。 */
	static final int STRIPE_EVERY = 3;

	private WallMix() {
	}

	/** {@code WALL} のマスを、混ぜ方 {@code mode}（遺伝子 {@value #GENE}）で {@code WALL_MIX} にする。0（か範囲の外）なら何もしない。 */
	public static void apply(RoleGrid g, int mode, Map<String, Integer> materials) {
		if (mode != SPECKLE && mode != STRIPES) return;
		int seed = materials.getOrDefault("wall", 0) * 31 + materials.getOrDefault("wall_mix_mat", 0);
		for (int x = 0; x < g.width(); x++) {
			for (int y = 0; y < g.height(); y++) {
				for (int z = 0; z < g.depth(); z++) {
					if (g.role(x, y, z) != BuildingRole.WALL) continue;
					if (mixed(mode, x, y, z, seed)) g.set(x, y, z, BuildingRole.WALL_MIX);
				}
			}
		}
	}

	/** そのマスに混ぜるか。まだらは約 4つに1つ、しまは {@value #STRIPE_EVERY} 段ごとに1段。 */
	static boolean mixed(int mode, int x, int y, int z, int seed) {
		return switch (mode) {
			case SPECKLE -> (hash(x, y, z, seed) & 3) == 0;
			case STRIPES -> Math.floorMod(y, STRIPE_EVERY) == 1;
			default -> false;
		};
	}

	/** 位置と seed から作る数（どの JVM でも同じ）。 */
	static int hash(int x, int y, int z, int seed) {
		int h = seed * 0x9E3779B9;
		h ^= x * 0x85EBCA6B;
		h = Integer.rotateLeft(h, 13) ^ y * 0xC2B2AE35;
		h = Integer.rotateLeft(h, 11) ^ z * 0x27D4EB2F;
		h ^= h >>> 15;
		h *= 0x2C1B3C6D;
		h ^= h >>> 12;
		return h;
	}
}
