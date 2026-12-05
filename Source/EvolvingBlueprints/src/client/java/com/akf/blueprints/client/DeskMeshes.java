package com.akf.blueprints.client;

import com.akf.blueprints.client.render.BlockMesh;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.data.Definitions;
import com.akf.blueprints.data.KindDef;
import com.akf.blueprints.data.PaletteDef;
import com.akf.blueprints.world.BlueprintStates;
import com.akf.blueprints.world.BuiltBlueprint;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.Identifier;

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
		BlueprintStates st = BlueprintStates.of(b);
		int w = st.width(), h = st.height(), d = st.depth();
		BlockMesh mesh = BlockMesh.build(w, h, d, st::get);
		int blocks = b.requiredMaterials().values().stream().mapToInt(Integer::intValue).sum();
		return Optional.of(new Built(mesh, w, d, h, blocks));
	}
}
