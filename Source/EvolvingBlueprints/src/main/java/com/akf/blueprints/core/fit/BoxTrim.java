package com.akf.blueprints.core.fit;

/**
 * 取り込んだ建物の箱を決める（design.md 2.29「読み方」）。空気だけの外まわりを外し、いちばん下の段がほぼ地面なら外す（Q79）。
 * マスは並びの番号（{@code (y × 奥行き + z) × 幅 + x}）で指す。
 */
public final class BoxTrim {
	/** いちばん下の段を地面として外す、地面のマスの割合。 */
	public static final double GROUND_SHARE = 0.9;

	/** マスの調べ方。 */
	public interface Cells {
		/** 空気でない。 */
		boolean filled(int index);

		/** 地面のブロック（土・草・砂・石・砂利など）。 */
		boolean ground(int index);
	}

	/**
	 * 建物の箱。
	 *
	 * @param x0           西のはし（含む）
	 * @param groundRemoved いちばん下の段を地面として外した
	 */
	public record Box(int x0, int y0, int z0, int x1, int y1, int z1, boolean groundRemoved) {
		public int width() {
			return x1 - x0 + 1;
		}

		public int height() {
			return y1 - y0 + 1;
		}

		public int depth() {
			return z1 - z0 + 1;
		}
	}

	private BoxTrim() {
	}

	/** 建物の箱。空気だけなら null。 */
	public static Box box(int width, int height, int depth, Cells cells) {
		int[] b = bounds(width, height, depth, cells, 0);
		if (b == null) return null;
		// いちばん下の段がほぼ全部地面なら外す（上に何か残る時だけ）
		if (b[4] > b[1]) {
			int n = 0, ground = 0;
			for (int z = b[2]; z <= b[5]; z++) {
				for (int x = b[0]; x <= b[3]; x++) {
					n++;
					if (cells.ground((b[1] * depth + z) * width + x)) ground++;
				}
			}
			if (ground >= n * GROUND_SHARE) {
				int[] above = bounds(width, height, depth, cells, b[1] + 1);
				if (above != null) return new Box(above[0], above[1], above[2], above[3], above[4], above[5], true);
			}
		}
		return new Box(b[0], b[1], b[2], b[3], b[4], b[5], false);
	}

	/** {@code fromY} から上の、空気でないマスの箱 {@code {x0, y0, z0, x1, y1, z1}}。無ければ null。 */
	static int[] bounds(int width, int height, int depth, Cells cells, int fromY) {
		int x0 = width, y0 = height, z0 = depth, x1 = -1, y1 = -1, z1 = -1;
		for (int y = fromY; y < height; y++) {
			for (int z = 0; z < depth; z++) {
				for (int x = 0; x < width; x++) {
					if (!cells.filled((y * depth + z) * width + x)) continue;
					x0 = Math.min(x0, x);
					y0 = Math.min(y0, y);
					z0 = Math.min(z0, z);
					x1 = Math.max(x1, x);
					y1 = Math.max(y1, y);
					z1 = Math.max(z1, z);
				}
			}
		}
		return x1 < 0 ? null : new int[] {x0, y0, z0, x1, y1, z1};
	}
}
