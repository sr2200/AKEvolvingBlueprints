package com.akf.blueprints.core.shared.grid;

import java.util.Arrays;
import java.util.Objects;

/**
 * 役割の格子。幅（x）× 高さ（y）× 奥行き（z）。マスには役割だけを入れ、ブロックはまだ決めない。
 * 外に書こうとしたマスは書かずに数える（{@link #dropped()}。確かめ {@code InBounds} が見る）。
 */
public final class RoleGrid {
	private final int width;
	private final int height;
	private final int depth;
	private final Cell fill;
	private final Cell[] cells;
	private int dropped;

	/** 全部のマスを {@code fill} にした格子。 */
	public RoleGrid(int width, int height, int depth, Role fill) {
		if (width < 1 || height < 1 || depth < 1) throw new IllegalArgumentException("size < 1");
		this.width = width;
		this.height = height;
		this.depth = depth;
		this.fill = Cell.of(fill);
		this.cells = new Cell[width * height * depth];
		Arrays.fill(cells, this.fill);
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

	/** 最初に入れた役割（例：もとのブロックを残す）。 */
	public Role fillRole() {
		return fill.role();
	}

	public boolean inBounds(int x, int y, int z) {
		return x >= 0 && y >= 0 && z >= 0 && x < width && y < height && z < depth;
	}

	public boolean inBounds(Pos p) {
		return inBounds(p.x(), p.y(), p.z());
	}

	private int index(int x, int y, int z) {
		return (y * depth + z) * width + x;
	}

	/** マス。外なら null。 */
	public Cell get(int x, int y, int z) {
		return inBounds(x, y, z) ? cells[index(x, y, z)] : null;
	}

	public Cell get(Pos p) {
		return get(p.x(), p.y(), p.z());
	}

	/** マスの役割。外なら null。 */
	public Role role(int x, int y, int z) {
		Cell c = get(x, y, z);
		return c == null ? null : c.role();
	}

	public Role role(Pos p) {
		return role(p.x(), p.y(), p.z());
	}

	/** マスを書く。外なら書かずに数え、false を返す。 */
	public boolean set(int x, int y, int z, Cell cell) {
		Objects.requireNonNull(cell, "cell");
		if (!inBounds(x, y, z)) {
			dropped++;
			return false;
		}
		cells[index(x, y, z)] = cell;
		return true;
	}

	public boolean set(int x, int y, int z, Role role) {
		return set(x, y, z, Cell.of(role));
	}

	public boolean set(Pos p, Cell cell) {
		return set(p.x(), p.y(), p.z(), cell);
	}

	/** 外に書こうとした数。 */
	public int dropped() {
		return dropped;
	}

	public RoleGrid copy() {
		RoleGrid g = new RoleGrid(width, height, depth, fill.role());
		System.arraycopy(cells, 0, g.cells, 0, cells.length);
		g.dropped = dropped;
		return g;
	}

	/** 上から見て回した格子。幅と奥行きは入れかわることがある。マスの向きも回す。 */
	public RoleGrid rotated(Rotation rotation) {
		if (rotation == Rotation.NONE) return copy();
		RoleGrid g = new RoleGrid(rotation.width(width, depth), height, rotation.depth(width, depth), fill.role());
		for (int y = 0; y < height; y++) {
			for (int z = 0; z < depth; z++) {
				for (int x = 0; x < width; x++) {
					Pos p = rotation.apply(new Pos(x, y, z), width, depth);
					g.cells[g.index(p.x(), p.y(), p.z())] = cells[index(x, y, z)].rotate(rotation);
				}
			}
		}
		g.dropped = dropped;
		return g;
	}

	/** 全部のマスを、y → z → x の順に見る。 */
	public void forEach(CellVisitor visitor) {
		for (int y = 0; y < height; y++) {
			for (int z = 0; z < depth; z++) {
				for (int x = 0; x < width; x++) visitor.visit(x, y, z, cells[index(x, y, z)]);
			}
		}
	}

	@FunctionalInterface
	public interface CellVisitor {
		void visit(int x, int y, int z, Cell cell);
	}

	@Override
	public boolean equals(Object o) {
		return o instanceof RoleGrid g && width == g.width && height == g.height && depth == g.depth
				&& fill.equals(g.fill) && Arrays.equals(cells, g.cells);
	}

	@Override
	public int hashCode() {
		return Objects.hash(width, height, depth, Arrays.hashCode(cells));
	}
}
