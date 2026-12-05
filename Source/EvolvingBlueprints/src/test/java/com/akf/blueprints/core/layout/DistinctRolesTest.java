package com.akf.blueprints.core.layout;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.shared.gene.GeneSpec;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.gene.KindSpec;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** T41：材料の役割（R44）。壁と柱・梁、壁と縁取りが同じ材料にならない。 */
class DistinctRolesTest {
	static final KindSpec KIND = new KindSpec("test", List.of(
			GeneSpec.of("width", "shape", 5, 9, 7),
			GeneSpec.of("wall", "materials", 0, 3, 0),
			GeneSpec.of("frame", "materials", 0, 3, 0),
			GeneSpec.of("trim_mat", "materials", 0, 3, 0)));
	/** 壁の候補：0 oak・1 stone・2 brick・3 spruce。柱・梁・縁取りの候補：0 oak・1 oak・2 stone・3 spruce。 */
	static final MaterialLookup LOOKUP = (gene, i) -> {
		List<String> list = gene.equals("wall") ? List.of("oak", "stone", "brick", "spruce") : List.of("oak", "oak", "stone", "spruce");
		return i >= 0 && i < list.size() ? list.get(i) : null;
	};

	static Genome g(int wall, int frame, int trim) {
		return Genome.of(Map.of("width", 7, "wall", wall, "frame", frame, "trim_mat", trim));
	}

	@Test
	void sameMaterialMovesToTheNearestOther() {
		Genome out = DistinctRoles.apply(KIND, g(0, 1, 0), LOOKUP, Set.of());
		assertEquals(2, out.get("frame", -1), "+1 で stone");
		assertEquals(2, out.get("trim_mat", -1), "+1 は oak、−1 は範囲の外、+2 で stone");
		assertEquals(0, out.get("wall", -1), "壁は動かさない");
		assertEquals(7, out.get("width", -1));

		Genome stone = DistinctRoles.apply(KIND, g(1, 2, 3), LOOKUP, Set.of());
		assertEquals(3, stone.get("frame", -1), "+1 で spruce");
		assertEquals(3, stone.get("trim_mat", -1), "違えば動かさない");
	}

	@Test
	void differentMaterialsAreKept() {
		Genome g = g(2, 0, 3);
		assertEquals(g, DistinctRoles.apply(KIND, g, LOOKUP, Set.of()));
	}

	@Test
	void noOtherCandidateOrLockedMaterialsStays() {
		MaterialLookup allOak = (gene, i) -> "oak";
		Genome g = g(0, 1, 2);
		assertEquals(g, DistinctRoles.apply(KIND, g, allOak, Set.of()), "候補がみな同じなら動かない");
		Genome same = g(0, 0, 0);
		assertEquals(same, DistinctRoles.apply(KIND, same, LOOKUP, Set.of(MaterialGenes.GROUP)), "材料を止めていれば動かない");
		assertEquals(same, DistinctRoles.apply(KIND, same, MaterialLookup.NONE, Set.of()), "材料の組が分からなければ動かない");
	}
}
