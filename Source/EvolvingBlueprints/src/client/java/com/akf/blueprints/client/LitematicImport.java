package com.akf.blueprints.client;

import com.akf.blueprints.core.fit.GeneSearch;
import com.akf.blueprints.core.fit.Measure;
import com.akf.blueprints.core.fit.ShapeGrid;
import com.akf.blueprints.core.layout.HouseLayout;
import com.akf.blueprints.core.layout.Site;
import com.akf.blueprints.core.layout.VillageLayout;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.gene.KindSpec;
import com.akf.blueprints.core.shared.grid.Rotation;
import com.akf.blueprints.data.Definitions;
import com.akf.blueprints.data.KindDef;
import com.akf.blueprints.data.PaletteDef;
import com.akf.blueprints.desk.DeskRules;
import com.akf.blueprints.export.LitematicReader;
import com.akf.blueprints.export.LitematicWriter;
import com.akf.blueprints.fit.MaterialGuess;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SplittableRandom;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/**
 * Litematica の設計図から始める（R108〜R110、design.md 2.29）：{@code .minecraft/schematics/} のファイルを読み、近い遺伝子を裏の糸で探す。
 * 結果は {@code DeskImportC2S} で机に送る（送るのは画面 {@link ImportScreen}）。
 */
public final class LitematicImport {
	/** 取り込んだ案の似ている度（種類と材料の組に合わせた遺伝子 → 百分率）。案の説明に出す。ゲームを閉じるまで覚える。 */
	private static final Map<Genome, Integer> SIMILARITY = Collections.synchronizedMap(new HashMap<>());

	private LitematicImport() {
	}

	/** {@code .minecraft/schematics/}。 */
	public static Path folder() {
		return Minecraft.getInstance().gameDirectory.toPath().resolve("schematics");
	}

	/**
	 * 一覧の1行。
	 *
	 * @param name     フォルダからの名前（拡張子なし。下のフォルダは {@code /} でつなぐ）
	 * @param modified 変えた時（1970 年からのミリ秒）
	 */
	public record Entry(Path path, String name, long modified) {
	}

	/** フォルダの中の {@code .litematic}（下のフォルダも見る。名前の順）。フォルダが無ければ空。 */
	public static List<Entry> list() {
		Path dir = folder();
		if (!Files.isDirectory(dir)) return List.of();
		List<Entry> out = new ArrayList<>();
		try (Stream<Path> files = Files.walk(dir, 8)) {
			for (Path p : files.filter(f -> Files.isRegularFile(f) && f.getFileName().toString().endsWith(LitematicWriter.EXTENSION)).toList()) {
				String rel = dir.relativize(p).toString().replace('\\', '/');
				rel = rel.substring(0, rel.length() - LitematicWriter.EXTENSION.length());
				long modified;
				try {
					modified = Files.getLastModifiedTime(p).toMillis();
				} catch (IOException e) {
					modified = 0;
				}
				out.add(new Entry(p, rel, modified));
			}
		} catch (IOException | UncheckedIOException e) {
			return List.of();
		}
		out.sort((a, b) -> a.name().compareToIgnoreCase(b.name()));
		return out;
	}

	private static final Map<Path, int[]> SIZES = Collections.synchronizedMap(new HashMap<>());

	/** ファイルの大きさ（幅・高さ・奥行き。{@code Metadata} の {@code EnclosingSize}）。読めなければ null。読んだ物は覚える。 */
	public static int @Nullable [] size(Entry e) {
		int[] size = SIZES.computeIfAbsent(e.path(), p -> {
			try {
				CompoundTag meta = NbtIo.readCompressed(p, NbtAccounter.create(64L * 1024 * 1024)).getCompoundOrEmpty("Metadata").getCompoundOrEmpty("EnclosingSize");
				int x = Math.abs(meta.getIntOr("x", 0)), y = Math.abs(meta.getIntOr("y", 0)), z = Math.abs(meta.getIntOr("z", 0));
				return x == 0 ? new int[0] : new int[] {x, y, z};
			} catch (IOException | RuntimeException ex) {
				return new int[0];
			}
		});
		return size.length == 0 ? null : size;
	}

	/** 取り込んだ案の似ている度（百分率）。知らなければ空。 */
	public static Optional<Integer> similarity(Genome normalized) {
		return Optional.ofNullable(SIMILARITY.get(normalized));
	}

	/**
	 * 探した結果。断った時は {@code error}（翻訳キーの最後）だけ。
	 *
	 * @param similarities 似ている度（百分率。遺伝子と同じ順）
	 */
	public record Result(@Nullable String error, Identifier kind, Identifier palette, Site site, List<Genome> genomes, List<Integer> similarities,
			String name, boolean groundRemoved, boolean cancelled) {
		static Result failed(String error, Identifier kind) {
			return new Result(error, kind, kind, new Site(1, 1, 3), List.of(), List.of(), "", false, false);
		}

		/** 案の説明に出すため、似ている度を覚える（種類と材料の組に合わせた遺伝子で）。 */
		public void remember(Definitions defs) {
			Optional<KindDef> k = defs.kind(kind);
			Optional<PaletteDef> p = defs.paletteOrFallback(palette);
			if (k.isEmpty() || p.isEmpty()) return;
			KindSpec spec = p.get().specFor(k.get().spec());
			for (int i = 0; i < genomes.size(); i++) SIMILARITY.put(spec.normalize(genomes.get(i), false), similarities.get(i));
		}
	}

	/** 探している仕事。進み具合を読み、やめられる。 */
	public static final class Job {
		private volatile int builds;
		private volatile double best;
		private volatile boolean cancel;
		private CompletableFuture<Result> future;

		public int builds() {
			return builds;
		}

		public double best() {
			return best;
		}

		public void cancel() {
			cancel = true;
		}

		/** 終わったら結果。まだなら null。 */
		public @Nullable Result result() {
			return future.isDone() ? future.getNow(null) : null;
		}
	}

	/**
	 * 裏の糸で探し始める。
	 *
	 * @param palette 机の今の材料の組（材料が合う数が同じなら、これにする）
	 */
	public static Job start(Entry entry, KindDef kind, Identifier palette, Definitions defs) {
		Job job = new Job();
		job.future = CompletableFuture.supplyAsync(() -> {
			try {
				return run(entry, kind, palette, defs, job);
			} catch (RuntimeException e) {
				return Result.failed("unreadable", kind.id());
			}
		});
		return job;
	}

	static Result run(Entry entry, KindDef kind, Identifier paletteId, Definitions defs, Job job) {
		if (kind.builder() instanceof VillageLayout) return Result.failed("kind", kind.id());
		LitematicReader.Imported in;
		try {
			in = LitematicReader.read(entry.path());
		} catch (LitematicReader.ImportException e) {
			return Result.failed(e.reason(), kind.id());
		}
		String tooMuch = LitematicReader.checkSize(in, kind.minSite(), DeskRules.maxSite(kind));
		if (tooMuch != null) return Result.failed(tooMuch, kind.id());
		Optional<PaletteDef> palette = defs.paletteOrFallback(paletteId);
		if (palette.isEmpty()) return Result.failed("kind", kind.id());
		KindSpec spec = palette.get().specFor(kind.spec());

		ShapeGrid target = in.shape();
		Rotation front = Measure.frontRotation(target);
		Measure m = Measure.of(target.rotated(front));
		// 建物は回して当てるので、敷地は幅と奥行きの大きい方にそろえる
		int side = Math.max(m.site().width(), m.site().depth());
		Site site = DeskRules.clampSite(kind, side, side, m.site().height());
		var lookup = palette.get().lookup();
		GeneSearch search = new GeneSearch(spec, g -> ShapeGrid.of(kind.builder().build(g, site, lookup).grid()), target, front, Measure.hasDoor(target),
				GeneSearch.Settings.DEFAULT.withMinDifference(DeskRules.settings().minDifference()));
		Genome start = m.apply(spec, spec.defaults(), kind.builder() instanceof HouseLayout);
		// 乱数の種はファイルの中身（形）から作る：同じファイル・同じ種類なら同じ結果
		SplittableRandom random = new SplittableRandom(target.hashCode() * 31L + kind.id().hashCode());
		GeneSearch.Outcome out = search.run(start, m.genes().keySet(), random, () -> job.cancel, (builds, best) -> {
			job.builds = builds;
			job.best = best;
		});
		if (out.results().isEmpty()) return Result.failed("empty", kind.id());

		// 材料（R110）：いちばん近い案で組み立てた格子と重ねて数える
		GeneSearch.Result first = out.results().getFirst();
		var grid = kind.builder().build(spec.normalize(first.genome(), false), site, lookup).grid();
		MaterialGuess.Guess guess = MaterialGuess.guess(MaterialGuess.commonBlocks(grid, in, first.rotation()), defs.palettes(), paletteId, defs.colors());
		List<Genome> genomes = new ArrayList<>();
		List<Integer> similarities = new ArrayList<>();
		for (GeneSearch.Result r : out.results()) {
			genomes.add(guess.apply(r.genome()));
			similarities.add((int) Math.round(r.score() * 100));
		}
		String name = entry.name();
		int slash = name.lastIndexOf('/');
		if (slash >= 0) name = name.substring(slash + 1);
		if (name.length() > DeskRules.NAME_LIMIT) name = name.substring(0, DeskRules.NAME_LIMIT);
		return new Result(null, kind.id(), guess.palette(), site, genomes, similarities, name, in.groundRemoved(), out.cancelled());
	}
}
