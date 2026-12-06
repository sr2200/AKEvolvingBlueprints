package com.akf.blueprints.core.evolve;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.evolve.GenomeDiff.Change;
import com.akf.blueprints.core.shared.gene.Genome;
import java.util.List;
import org.junit.jupiter.api.Test;

/** T58：案の比較のまとまりごとの違い（R56、design.md 2.17）。 */
class GroupDiffTest {
	@Test
	void allGroupsAreListedInOrder() {
		Genome a = GenomeDiffTest.KIND.defaults();
		List<GroupDiff> same = GroupDiff.of(GenomeDiffTest.KIND, a, a, c -> true, GenomeDiff.LIMIT);
		assertEquals(List.of("shape", "roof", "materials", "openings", "decoration"), same.stream().map(GroupDiff::group).toList(),
				"変わらないまとまりも、形 → 屋根 → 材料 → 窓と扉 → 飾り の順に出す");
		assertTrue(same.stream().noneMatch(GroupDiff::changed));
	}

	@Test
	void changedGroupsHoldTheirChanges() {
		Genome a = GenomeDiffTest.KIND.defaults();
		Genome b = a.with("width", 9).with("plan", 2).with("roof_pitch", 2).with("lights", 1);
		List<GroupDiff> d = GroupDiff.of(GenomeDiffTest.KIND, a, b, c -> true, 1);
		GroupDiff shape = d.get(0);
		assertTrue(shape.changed());
		assertEquals(List.of("plan"), shape.changes().stream().map(Change::gene).toList(), "まとまりごとに limit 個まで");
		assertTrue(d.get(1).changed(), "屋根");
		assertFalse(d.get(2).changed(), "材料は同じ");
		assertFalse(d.get(3).changed(), "窓と扉は同じ");
		assertTrue(d.get(4).changed(), "飾り");
	}

	@Test
	void invisibleChangesAreNotCounted() {
		Genome a = GenomeDiffTest.KIND.defaults();
		Genome b = a.with("roof_shape", 1).with("width", 9);
		List<GroupDiff> d = GroupDiff.of(GenomeDiffTest.KIND, a, b, c -> !c.gene().equals("roof_shape"), GenomeDiff.LIMIT);
		assertTrue(d.get(0).changed());
		assertFalse(d.get(1).changed(), "見えない違いだけのまとまりは「同じ」");
		assertTrue(d.get(1).changes().isEmpty());
	}
}
