package com.akf.blueprints.world;

import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import org.jspecify.annotations.Nullable;

/**
 * 組み立てた設計図の、ブロックの状態の並び（向きを変えない形）。並ぶ順は x → z → y（{@code (y × 奥行き + z) × 幅 + x}）。
 * {@code KEEP} の所（何でもよい所）は空気にする。ガラス板は、並びの中のまわりを見てつなぐ（世界に置いた時と同じ形）。
 * 机の画面の立体と、{@code .litematic} の書き出しで使う（design.md 2.10）。
 *
 * @param banners 旗の模様（並びの番号 → 模様。R54）。模様の無い旗は入れない
 */
public record BlueprintStates(int width, int height, int depth, BlockState[] states, Map<Integer, PaletteResolver.BannerLayer> banners) {
	public BlueprintStates {
		banners = Map.copyOf(banners);
	}

	public BlueprintStates(int width, int height, int depth, BlockState[] states) {
		this(width, height, depth, states, Map.of());
	}

	public static BlueprintStates of(BuiltBlueprint built) {
		RoleGrid grid = built.layout().grid();
		int w = grid.width(), h = grid.height(), d = grid.depth();
		BlockState[] states = new BlockState[w * h * d];
		Map<Integer, PaletteResolver.BannerLayer> banners = new TreeMap<>();
		for (int y = 0; y < h; y++) {
			for (int z = 0; z < d; z++) {
				for (int x = 0; x < w; x++) {
					BlockState s = built.resolver().state(grid.get(x, y, z));
					int i = (y * d + z) * w + x;
					states[i] = s == null ? Blocks.AIR.defaultBlockState() : s;
					PaletteResolver.BannerLayer b = built.resolver().banner(grid.get(x, y, z));
					if (b != null) banners.put(i, b);
				}
			}
		}
		connectPanes(states, w, h, d);
		return new BlueprintStates(w, h, d, states, banners);
	}

	public int index(int x, int y, int z) {
		return (y * depth + z) * width + x;
	}

	/** 並びの外なら空気。 */
	public BlockState get(int x, int y, int z) {
		if (x < 0 || y < 0 || z < 0 || x >= width || y >= height || z >= depth) return Blocks.AIR.defaultBlockState();
		return states[index(x, y, z)];
	}

	private static @Nullable BlockState neighbor(BlockState[] states, int w, int h, int d, int x, int y, int z) {
		if (x < 0 || y < 0 || z < 0 || x >= w || y >= h || z >= d) return null;
		return states[(y * d + z) * w + x];
	}

	/** ガラス板を、並び（x → z → y の順）の中のまわりを見てつなぐ。半透明の表示でも使う。 */
	public static void connectPanes(BlockState[] states, int w, int h, int d) {
		for (int y = 0; y < h; y++) {
			for (int z = 0; z < d; z++) {
				for (int x = 0; x < w; x++) {
					int i = (y * d + z) * w + x;
					BlockState s = states[i];
					if (!(s.getBlock() instanceof IronBarsBlock bars)) continue;
					for (Direction dir : Direction.Plane.HORIZONTAL) {
						BlockState n = neighbor(states, w, h, d, x + dir.getStepX(), y, z + dir.getStepZ());
						boolean connect = n != null && bars.attachsTo(n, n.isSolidRender());
						s = s.setValue(property(dir), connect);
					}
					states[i] = s;
				}
			}
		}
	}

	private static BooleanProperty property(Direction dir) {
		return switch (dir) {
			case NORTH -> CrossCollisionBlock.NORTH;
			case SOUTH -> CrossCollisionBlock.SOUTH;
			case EAST -> CrossCollisionBlock.EAST;
			default -> CrossCollisionBlock.WEST;
		};
	}
}
