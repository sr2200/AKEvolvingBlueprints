package com.akf.blueprints.core.export;

import static org.junit.jupiter.api.Assertions.*;

import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** T18：{@code .litematic} の詰め方。 */
class PackedIndexArrayTest {
	@Test
	void bitsPerPaletteSize() {
		assertEquals(2, PackedIndexArray.bitsFor(1));
		assertEquals(2, PackedIndexArray.bitsFor(2));
		assertEquals(2, PackedIndexArray.bitsFor(4));
		assertEquals(3, PackedIndexArray.bitsFor(5));
		assertEquals(3, PackedIndexArray.bitsFor(8));
		assertEquals(4, PackedIndexArray.bitsFor(9));
		assertEquals(5, PackedIndexArray.bitsFor(17));
		assertEquals(8, PackedIndexArray.bitsFor(256));
		assertEquals(9, PackedIndexArray.bitsFor(257));
		assertThrows(IllegalArgumentException.class, () -> PackedIndexArray.bitsFor(0));
	}

	@Test
	void knownLayoutWithStraddling() {
		// 3 ビットで 22 個 = 66 ビット：21 個目（番号 21）が 1 つ目と 2 つ目の long にまたがる
		int[] in = new int[22];
		for (int i = 0; i < in.length; i++) in[i] = i % 8;
		long[] packed = PackedIndexArray.pack(in, 3);
		assertEquals(2, packed.length);
		// 最初の long の下位ビットは 0,1,2,3… を 3 ビットずつ並べたもの
		assertEquals(0b0_000L | (1L << 3) | (2L << 6) | (3L << 9), packed[0] & 0xFFF);
		// 21 番目（値 5 = 0b101）は 63 ビット目から：下の1ビットが 1 つ目の最上位、残り 2 ビットが 2 つ目の下位
		assertTrue(packed[0] < 0, "top bit of the first long");
		assertEquals(0b10, packed[1] & 0b11);
		for (int i = 0; i < in.length; i++) assertEquals(in[i], PackedIndexArray.get(packed, 3, i), "index " + i);
	}

	@Test
	void roundTripsForManySizes() {
		SplittableRandom random = new SplittableRandom(18);
		for (int paletteSize : new int[] {1, 2, 3, 5, 17, 33, 100, 1000}) {
			int bits = PackedIndexArray.bitsFor(paletteSize);
			int[] in = new int[15 * 15 * 30 + random.nextInt(50)];
			for (int i = 0; i < in.length; i++) in[i] = random.nextInt(paletteSize);
			long[] packed = PackedIndexArray.pack(in, bits);
			assertEquals(PackedIndexArray.longCount(in.length, bits), packed.length);
			for (int i = 0; i < in.length; i++) assertEquals(in[i], PackedIndexArray.get(packed, bits, i));
		}
		assertThrows(IllegalArgumentException.class, () -> PackedIndexArray.pack(new int[] {4}, 2));
	}
}
