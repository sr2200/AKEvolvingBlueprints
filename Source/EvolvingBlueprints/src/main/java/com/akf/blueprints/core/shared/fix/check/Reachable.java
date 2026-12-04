package com.akf.blueprints.core.shared.fix.check;

import com.akf.blueprints.core.shared.fix.CheckRule;
import com.akf.blueprints.core.shared.fix.Problem;
import com.akf.blueprints.core.shared.grid.Dir;
import com.akf.blueprints.core.shared.grid.Pos;
import com.akf.blueprints.core.shared.grid.Role;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/**
 * 歩ける：{@code start} から、部屋（{@code rooms}。位置の組）の立てる所すべてへ歩いて行ける。
 *
 * <ul>
 *   <li>立てる所：足元から {@code clearance} マス通れて、真下が上に立てるマス（{@link Role#walkable()}）か、自分か真下が上り下りできるマス</li>
 *   <li>動き方：横へ1マス、横へ1マス上がる（跳ぶ。頭の上がもう1マス空いている時）、横へ出て {@code maxDrop} マスまで下りる、はしごを上り下りする</li>
 *   <li>部屋の位置のうち、立てない所は数えない。ただし部屋ごとに1つは立てる所が要る</li>
 *   <li>{@code start} は立てなくてもよい（扉の前など）。格子の上の外は空気、横と下の外は通れない</li>
 * </ul>
 */
public final class Reachable implements CheckRule<RoleGrid> {
	public static final String ID = "reachable";

	private final Pos start;
	private final List<List<Pos>> rooms;
	private final int clearance;
	private final int maxDrop;

	public Reachable(Pos start, List<List<Pos>> rooms, int clearance, int maxDrop) {
		if (clearance < 1) throw new IllegalArgumentException("clearance < 1");
		this.start = start;
		this.rooms = List.copyOf(rooms);
		this.clearance = clearance;
		this.maxDrop = maxDrop;
	}

	@Override
	public String id() {
		return ID;
	}

	private static boolean passable(RoleGrid g, int x, int y, int z) {
		if (y >= g.height() && x >= 0 && z >= 0 && x < g.width() && z < g.depth()) return true;
		Role r = g.role(x, y, z);
		return r != null && r.passable();
	}

	private boolean clear(RoleGrid g, int x, int y, int z) {
		for (int i = 0; i < clearance; i++) {
			if (!passable(g, x, y + i, z)) return false;
		}
		return true;
	}

	/** 立てる所か。 */
	boolean standable(RoleGrid g, int x, int y, int z) {
		if (!g.inBounds(x, y, z) || !clear(g, x, y, z)) return false;
		if (g.role(x, y, z).climbable()) return true;
		if (y == 0) return false;
		Role below = g.role(x, y - 1, z);
		return below.walkable() || below.climbable();
	}

	/** {@code start} から行ける立てる所（印の並び。添え字は (y * depth + z) * width + x）。 */
	public boolean[] reach(RoleGrid g) {
		int w = g.width(), d = g.depth();
		boolean[] seen = new boolean[w * g.height() * d];
		ArrayDeque<Pos> queue = new ArrayDeque<>();
		if (g.inBounds(start)) {
			seen[(start.y() * d + start.z()) * w + start.x()] = true;
			queue.add(start);
		}
		List<Pos> next = new ArrayList<>(8);
		while (!queue.isEmpty()) {
			Pos p = queue.poll();
			next.clear();
			for (Dir dir : Dir.values()) {
				Pos q = p.offset(dir);
				if (standable(g, q.x(), q.y(), q.z())) {
					next.add(q);
				} else if (standable(g, q.x(), q.y() + 1, q.z()) && passable(g, p.x(), p.y() + clearance, p.z())) {
					next.add(q.above());
				} else if (clear(g, q.x(), q.y(), q.z())) {
					for (int k = 1; k <= maxDrop; k++) {
						if (!passable(g, q.x(), q.y() - k, q.z())) break;
						if (standable(g, q.x(), q.y() - k, q.z())) {
							next.add(q.offset(0, -k, 0));
							break;
						}
					}
				}
			}
			if (g.inBounds(p) && g.role(p).climbable() && standable(g, p.x(), p.y() + 1, p.z())) next.add(p.above());
			if (p.y() > 0 && g.role(p.x(), p.y() - 1, p.z()).climbable() && standable(g, p.x(), p.y() - 1, p.z())) next.add(p.below());
			for (Pos q : next) {
				int i = (q.y() * d + q.z()) * w + q.x();
				if (!seen[i]) {
					seen[i] = true;
					queue.add(q);
				}
			}
		}
		return seen;
	}

	@Override
	public List<Problem> check(RoleGrid g) {
		boolean[] seen = reach(g);
		int w = g.width(), d = g.depth();
		List<Problem> out = new ArrayList<>();
		for (int r = 0; r < rooms.size(); r++) {
			int standing = 0, missed = 0;
			Pos firstMissed = null;
			for (Pos p : rooms.get(r)) {
				if (!standable(g, p.x(), p.y(), p.z())) continue;
				standing++;
				if (!seen[(p.y() * d + p.z()) * w + p.x()]) {
					if (missed++ == 0) firstMissed = p;
				}
			}
			if (standing == 0) out.add(new Problem(ID, "room " + r + " has no place to stand", rooms.get(r).isEmpty() ? null : rooms.get(r).get(0)));
			else if (missed > 0) out.add(new Problem(ID, "room " + r + ": " + missed + " of " + standing + " places not reachable", firstMissed));
		}
		return out;
	}
}
