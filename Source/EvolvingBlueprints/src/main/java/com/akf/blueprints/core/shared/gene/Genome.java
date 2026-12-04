package com.akf.blueprints.core.shared.gene;

import java.util.Collections;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;

/**
 * 遺伝子の値（名前 → 整数）。変えられない。並び順に頼らないので、後で遺伝子を足しても古いデータを読める。
 * 値は整数だけ（サーバーとクライアントで計算がずれないように）。
 */
public final class Genome {
	public static final Genome EMPTY = new Genome(new TreeMap<>());

	private final SortedMap<String, Integer> values;

	private Genome(SortedMap<String, Integer> values) {
		this.values = Collections.unmodifiableSortedMap(values);
	}

	public static Genome of(Map<String, Integer> values) {
		TreeMap<String, Integer> copy = new TreeMap<>();
		values.forEach((k, v) -> copy.put(requireName(k), v));
		return new Genome(copy);
	}

	private static String requireName(String name) {
		if (name == null || name.isBlank()) throw new IllegalArgumentException("gene name is blank");
		return name;
	}

	/** 値。無ければ {@code fallback}。 */
	public int get(String name, int fallback) {
		Integer v = values.get(name);
		return v == null ? fallback : v;
	}

	public OptionalInt find(String name) {
		Integer v = values.get(name);
		return v == null ? OptionalInt.empty() : OptionalInt.of(v);
	}

	public boolean has(String name) {
		return values.containsKey(name);
	}

	/** 1つの遺伝子を変えた新しい遺伝子。 */
	public Genome with(String name, int value) {
		TreeMap<String, Integer> copy = new TreeMap<>(values);
		copy.put(requireName(name), value);
		return new Genome(copy);
	}

	public Genome without(String name) {
		if (!values.containsKey(name)) return this;
		TreeMap<String, Integer> copy = new TreeMap<>(values);
		copy.remove(name);
		return new Genome(copy);
	}

	public Set<String> names() {
		return values.keySet();
	}

	/** 名前の順に並んだ、変えられない表。 */
	public SortedMap<String, Integer> values() {
		return values;
	}

	@Override
	public boolean equals(Object o) {
		return o instanceof Genome g && values.equals(g.values);
	}

	@Override
	public int hashCode() {
		return values.hashCode();
	}

	@Override
	public String toString() {
		return values.toString();
	}
}
