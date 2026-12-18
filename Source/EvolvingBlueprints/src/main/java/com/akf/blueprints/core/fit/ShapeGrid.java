package com.akf.blueprints.core.fit;

import com.akf.blueprints.core.shared.grid.Pos;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import com.akf.blueprints.core.shared.grid.Rotation;
import java.util.Arrays;

/**
 * 形の種類（{@link ShapeClass}）の格子。並ぶ順は x → z → y（{@code (y × 奥行き + z) × 幅 + x}。{@code .litematic} と同じ）。
 * 正面（扉の面）は南（z の大きい方）。
 */
public final class ShapeGrid {
	private final int width;
	private final int height;
	private final int depth;
	private final byte[] cells;

	public ShapeGrid(int width, int height, int depth) {
		this(width, height, depth, new byte[Math.max(0, width) * Math.max(0, height) * Math.max(0, depth)]);
	}

	private ShapeGrid(int width, int height, int depth, byte[] cells) {
		if (width < 0 || height < 0 || depth < 0) throw new IllegalArgumentException("size " + width + "x" + height + "x" + depth);
		this.width = width;
		this.height = height;
		this.depth = depth;
		this.cells = cells;
	}

	/** 組み立てた役割の格子の形。 */
	public static ShapeGrid of(RoleGrid grid) {
		ShapeGrid out = new ShapeGrid(grid.width(), grid.height(), grid.depth());
		for (int y = 0; y < grid.height(); y++) {
			for (int z = 0; z < grid.depth(); z++) {
				for (int x = 0; x < grid.width(); x++) out.set(x, y, z, ShapeClass.ofRole(grid.role(x, y, z)));
			}
		}
		return out;
	}

	public int width() {
		return width;
	}

	public int height() {
		return height;
	}

	public int depth() {
		return depth;
	}

	public boolean inBounds(int x, int y, int z) {
		return x >= 0 && y >= 0 && z >= 0 && x < width && y < height && z < depth;
	}

	public int index(int x, int y, int z) {
		return (y * depth + z) * width + x;
	}

	/** 格子の外なら 0（空）。 */
	public int code(int x, int y, int z) {
		return inBounds(x, y, z) ? cells[index(x, y, z)] : 0;
	}

	public ShapeClass get(int x, int y, int z) {
		return ShapeClass.of(code(x, y, z));
	}

	public void set(int x, int y, int z, ShapeClass c) {
		cells[index(x, y, z)] = c.code();
	}

	/** 「空」でないマスの数。 */
	public int filled() {
		int n = 0;
		for (byte b : cells) if (b != 0) n++;
		return n;
	}

	public int count(ShapeClass c) {
		int n = 0;
		for (byte b : cells) if (b == c.code()) n++;
		return n;
	}

	/** 「空」でないマスの箱 {@code {x0, y0, z0, x1, y1, z1}}。全部が空なら null。 */
	public int[] bounds() {
		int x0 = width, y0 = height, z0 = depth, x1 = -1, y1 = -1, z1 = -1;
		for (int y = 0; y < height; y++) {
			for (int z = 0; z < depth; z++) {
				for (int x = 0; x < width; x++) {
					if (cells[index(x, y, z)] == 0) continue;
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

	/** 「空」でないマスの箱だけにした格子（全部が空なら大きさ 0）。 */
	public ShapeGrid trimmed() {
		int[] b = bounds();
		if (b == null) return new ShapeGrid(0, 0, 0);
		if (b[0] == 0 && b[1] == 0 && b[2] == 0 && b[3] == width - 1 && b[4] == height - 1 && b[5] == depth - 1) return this;
		ShapeGrid out = new ShapeGrid(b[3] - b[0] + 1, b[4] - b[1] + 1, b[5] - b[2] + 1);
		for (int y = 0; y < out.height; y++) {
			for (int z = 0; z < out.depth; z++) {
				for (int x = 0; x < out.width; x++) out.cells[out.index(x, y, z)] = cells[index(x + b[0], y + b[1], z + b[2])];
			}
		}
		return out;
	}

	/** 上から見て回した格子（{@link Rotation#apply(Pos, int, int)} と同じ回し方）。 */
	public ShapeGrid rotated(Rotation rotation) {
		if (rotation == Rotation.NONE) return this;
		ShapeGrid out = new ShapeGrid(rotation.width(width, depth), height, rotation.depth(width, depth));
		for (int y = 0; y < height; y++) {
			for (int z = 0; z < depth; z++) {
				for (int x = 0; x < width; x++) {
					Pos p = rotation.apply(new Pos(x, y, z), width, depth);
					out.cells[out.index(p.x(), y, p.z())] = cells[index(x, y, z)];
				}
			}
		}
		return out;
	}

	@Override
	public boolean equals(Object o) {
		return o instanceof ShapeGrid g && g.width == width && g.height == height && g.depth == depth && Arrays.equals(g.cells, cells);
	}

	@Override
	public int hashCode() {
		return Arrays.hashCode(cells) * 31 + (width * 961 + height * 31 + depth);
	}
}
