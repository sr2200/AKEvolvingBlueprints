package com.akf.blueprints.core.export;

/**
 * {@code .litematic} のブロックの並び（design.md 2.10）。一覧の番号を、決まったビット数ずつ {@code long} の並びに詰める。
 * 1つの番号が2つの {@code long} にまたがってよい（バニラのチャンクの詰め方とは違う）。ビット数は {@code max(2, 一覧の数を表せるビット数)}。
 */
public final class PackedIndexArray {
	private PackedIndexArray() {
	}

	/** 一覧の数 {@code paletteSize} の番号を表すビット数（2 以上）。 */
	public static int bitsFor(int paletteSize) {
		if (paletteSize < 1) throw new IllegalArgumentException("palette size " + paletteSize);
		return Math.max(2, 32 - Integer.numberOfLeadingZeros(paletteSize - 1));
	}

	/** 詰めた時の {@code long} の数。 */
	public static int longCount(int entries, int bits) {
		return (int) (((long) entries * bits + 63) / 64);
	}

	/** 番号の並びを詰める。番号は 0 以上、{@code 2^bits} 未満。 */
	public static long[] pack(int[] indices, int bits) {
		if (bits < 1 || bits > 32) throw new IllegalArgumentException("bits " + bits);
		long mask = (1L << bits) - 1;
		long[] out = new long[longCount(indices.length, bits)];
		for (int i = 0; i < indices.length; i++) {
			long value = indices[i];
			if (value < 0 || value > mask) throw new IllegalArgumentException("index " + value + " does not fit in " + bits + " bits");
			long start = (long) i * bits;
			int first = (int) (start >> 6);
			int offset = (int) (start & 63);
			out[first] |= value << offset;
			int last = (int) ((start + bits - 1) >> 6);
			if (last != first) out[last] |= value >>> (64 - offset);
		}
		return out;
	}

	/** 詰めた並びの {@code i} 番目を読む。 */
	public static int get(long[] packed, int bits, int i) {
		long mask = (1L << bits) - 1;
		long start = (long) i * bits;
		int first = (int) (start >> 6);
		int offset = (int) (start & 63);
		long value = packed[first] >>> offset;
		int last = (int) ((start + bits - 1) >> 6);
		if (last != first) value |= packed[last] << (64 - offset);
		return (int) (value & mask);
	}
}
