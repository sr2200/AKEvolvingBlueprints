package com.akf.blueprints.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** 見本の単体テスト（{@code core/} の純粋な計算）。 */
class RangesTest {
	@Test
	void clampsIntoTheRange() {
		assertEquals(0, Ranges.clamp(-5, 0, 100));
		assertEquals(50, Ranges.clamp(50, 0, 100));
		assertEquals(100, Ranges.clamp(101, 0, 100));
	}

	@Test
	void notANumberBecomesTheFallback() {
		assertEquals(0.5, Ranges.clamp(Double.NaN, 0, 1, 0.5));
		assertEquals(1.0, Ranges.clamp(3.0, 0, 1, 0.5));
	}

	@Test
	void rejectsAnUpsideDownRange() {
		assertThrows(IllegalArgumentException.class, () -> Ranges.clamp(1, 10, 0));
	}
}
