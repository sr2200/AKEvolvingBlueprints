package com.akf.blueprints.client;

import com.akf.blueprints.client.render.BlockMesh;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import com.akf.blueprints.data.Definitions;
import com.akf.blueprints.data.KindDef;
import com.akf.blueprints.data.PaletteDef;
import com.akf.blueprints.world.BuiltBlueprint;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import org.jspecify.annotations.Nullable;

/**
 * 案の遺伝子から、画面に出す立体（{@link BlockMesh}）を組み立てて覚えておく（design.md 4.1）。サーバーと同じ
 * {@link BuiltBlueprint} で組み立てる（R12）。遺伝子・材料の組・敷地が同じなら、作り直さない。クライアントのスレッドでだけ使う。
 */
public final class DeskMeshes {
	/** 覚えておく数（古いものから捨てる）。 */
	private static final int LIMIT = 48;

	/** 組み立てた案：立体・大きさ・要るブロックの数の目安。 */
	public record Built(BlockMesh mesh, int width, int depth, int height, int blocks) {
	}

	private record Key(Identifier kind, Identifier palette, int width, int depth, int height, Genome genome) {
	}

	private static final Map<Key, Optional<Built>> CACHE = new LinkedHashMap<>(64, 0.75F, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<Key, Optional<Built>> eldest) {
			return size() > LIMIT;
		}
	};

	private DeskMeshes() {
	}

	public static void clear() {
		CACHE.clear();
	}

	/** 組み立てた案。種類か材料の組が無ければ空。 */
	public static Optional<Built> get(Identifier kind, Identifier palette, int width, int depth, int height, Genome genome) {
		return CACHE.computeIfAbsent(new Key(kind, palette, width, depth, height, genome), DeskMeshes::build);
	}

	private static Optional<Built> build(Key key) {
		Definitions defs = ClientDefinitions.current();
		Optional<KindDef> kind = defs.kind(key.kind());
		Optional<PaletteDef> palette = defs.paletteOrFallback(key.palette());
		if (kind.isEmpty() || palette.isEmpty()) return Optional.empty();
		BuiltBlueprint b = BuiltBlueprint.build(kind.get(), palette.get(), key.genome(), key.width(), key.depth(), key.height(), false);
		RoleGrid grid = b.layout().grid();
		int w = grid.width(), h = grid.height(), d = grid.depth();
		BlockState[] states = new BlockState[w * h * d];
		for (int y = 0; y < h; y++) {
			for (int z = 0; z < d; z++) {
				for (int x = 0; x < w; x++) {
					BlockState s = b.resolver().state(grid.get(x, y, z));
					states[(y * d + z) * w + x] = s == null ? Blocks.AIR.defaultBlockState() : s;
				}
			}
		}
		connectPanes(states, w, h, d);
		BlockMesh mesh = BlockMesh.build(w, h, d, (x, y, z) -> x < 0 || y < 0 || z < 0 || x >= w || y >= h || z >= d
				? Blocks.AIR.defaultBlockState() : states[(y * d + z) * w + x]);
		int blocks = b.requiredMaterials().values().stream().mapToInt(Integer::intValue).sum();
		return Optional.of(new Built(mesh, w, d, h, blocks));
	}

	/** ガラス板を、格子の中のまわりを見てつなぐ（世界に置いた時と同じ見た目にする）。 */
	private static void connectPanes(BlockState[] states, int w, int h, int d) {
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

	private static @Nullable BlockState neighbor(BlockState[] states, int w, int h, int d, int x, int y, int z) {
		if (x < 0 || y < 0 || z < 0 || x >= w || y >= h || z >= d) return null;
		return states[(y * d + z) * w + x];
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
