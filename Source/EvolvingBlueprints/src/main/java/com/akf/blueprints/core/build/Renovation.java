package com.akf.blueprints.core.build;

import com.akf.blueprints.core.layout.BuildingRole;
import com.akf.blueprints.core.layout.MemberRole;
import com.akf.blueprints.core.shared.grid.Cell;
import com.akf.blueprints.core.shared.grid.Pos;
import com.akf.blueprints.core.shared.grid.Role;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.function.BiPredicate;

/**
 * 改築（R120、ideas.md の I15）：前の設計図の格子と新しい設計図の格子を、世界の同じ場所に重ねた1つの格子にする。
 * 印の表示・数え・自動で建てるは、この格子をふつうの設計図と同じに使う。
 *
 * <table>
 *   <caption>マスの決め方</caption>
 *   <tr><th>新しい設計図</th><th>前の設計図</th><th>結果</th></tr>
 *   <tr><td>ブロック</td><td>同じブロック</td><td>残す（そのままの所は出さず、数えない）</td></tr>
 *   <tr><td>ブロック</td><td>ほか</td><td>新しいブロック（足す・置きかえる所）</td></tr>
 *   <tr><td>空気</td><td>ブロック</td><td>空気（壊す所）</td></tr>
 *   <tr><td>空気</td><td>空気</td><td>残す（前の部屋の中。遊ぶ人が置いた家具などを壊さない）</td></tr>
 *   <tr><td>空気</td><td>残す・外</td><td>空気（新しく広げた所。ふつうと同じ）</td></tr>
 *   <tr><td>残す・外</td><td>ブロック</td><td>空気（前の家にだけある所を壊す）</td></tr>
 *   <tr><td>残す・外</td><td>空気・残す・外</td><td>残す</td></tr>
 * </table>
 */
public final class Renovation {
	private Renovation() {
	}

	/**
	 * 重ねた格子と、その北西の下の角。
	 *
	 * @param grid   重ねた格子
	 * @param origin 格子の (0,0,0) の世界での位置（2つの格子と同じ座標で）
	 */
	public record Merged(RoleGrid grid, Pos origin) {
	}

	/**
	 * 前の格子 {@code before}（北西の下の角が {@code beforeAt}）と新しい格子 {@code after}（{@code afterAt}）を重ねる。
	 * どちらも置く向きに回した後の格子。座標は同じ物差しなら何でもよい（世界の座標を渡す）。
	 *
	 * @param same 新しいマスと前のマスが同じブロックになるか（材料の組が違うと、同じ役割でも違うブロックになる）
	 */
	public static Merged merge(RoleGrid before, Pos beforeAt, RoleGrid after, Pos afterAt, BiPredicate<Cell, Cell> same) {
		int x0 = Math.min(beforeAt.x(), afterAt.x()), y0 = Math.min(beforeAt.y(), afterAt.y()), z0 = Math.min(beforeAt.z(), afterAt.z());
		int x1 = Math.max(beforeAt.x() + before.width(), afterAt.x() + after.width());
		int y1 = Math.max(beforeAt.y() + before.height(), afterAt.y() + after.height());
		int z1 = Math.max(beforeAt.z() + before.depth(), afterAt.z() + after.depth());
		RoleGrid out = new RoleGrid(x1 - x0, y1 - y0, z1 - z0, BuildingRole.KEEP);
		for (int y = 0; y < out.height(); y++) {
			for (int z = 0; z < out.depth(); z++) {
				for (int x = 0; x < out.width(); x++) {
					Cell n = after.get(x + x0 - afterAt.x(), y + y0 - afterAt.y(), z + z0 - afterAt.z());
					Cell o = before.get(x + x0 - beforeAt.x(), y + y0 - beforeAt.y(), z + z0 - beforeAt.z());
					out.set(x, y, z, cell(n, o, same));
				}
			}
		}
		return new Merged(out, new Pos(x0, y0, z0));
	}

	/** 1つのマス（{@code after}・{@code before} は、格子の外なら null）。 */
	static Cell cell(Cell after, Cell before, BiPredicate<Cell, Cell> same) {
		Kind n = kind(after), o = kind(before);
		if (n == Kind.BLOCK) return o == Kind.BLOCK && same.test(after, before) ? Cell.of(BuildingRole.KEEP) : after;
		if (n == Kind.AIR) return o == Kind.AIR ? Cell.of(BuildingRole.KEEP) : after;
		return o == Kind.BLOCK ? Cell.of(BuildingRole.AIR) : Cell.of(BuildingRole.KEEP);
	}

	private enum Kind {
		BLOCK, AIR, KEEP
	}

	private static Kind kind(Cell c) {
		if (c == null) return Kind.KEEP;
		Role r = c.role();
		BuildingRole b = r instanceof BuildingRole br ? br : MemberRole.base(r);
		if (b == BuildingRole.KEEP) return Kind.KEEP;
		if (b == BuildingRole.AIR) return Kind.AIR;
		return Kind.BLOCK;
	}
}
