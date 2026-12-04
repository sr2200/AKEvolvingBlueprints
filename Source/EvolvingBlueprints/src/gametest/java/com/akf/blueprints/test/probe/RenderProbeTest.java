package com.akf.blueprints.test.probe;

import com.akf.blueprints.client.render.BlockMesh;
import com.akf.blueprints.client.render.GhostRenderer;
import com.akf.blueprints.client.render.PreviewRenderer;
import com.akf.blueprints.test.PostScreenshots;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 段階1：表示の確かめ（Q11・Q12、tasks.md）。{@code gradlew runClientGameTest} で動く（窓が開く。操作しない）。
 * <ul>
 * <li>画面の中に、回る建物を 4つ・9つ描く（15×15×10、高さ 30 も）。スクリーンショット {@code probe_preview_*}
 * <li>世界に半透明の建物を描く（ふつう・赤）。スクリーンショット {@code probe_ghost_*}
 * <li>組み立ての時間、1フレームの時間、描き手の時間を {@code probe-results.txt}（実行フォルダ）とログに書く
 * </ul>
 * 時間は測るだけで、失敗にはしない（PC で変わるため）。落ちずに描けることだけを確かめる。
 */
public class RenderProbeTest implements FabricClientGameTest {
	private static final Logger LOG = LoggerFactory.getLogger("ak_blueprints_test/probe");
	private static final int FRAMES = 120;

	private final List<String> lines = new ArrayList<>();

	@Override
	public void runTest(ClientGameTestContext context) {
		if (PostScreenshots.ENABLED) return;
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getServer().runCommand("time set 6000");
			world.getServer().runCommand("weather clear");
			world.getConnection().waitForChunksRender();
			context.runOnClient(client -> {
				client.player.setYRot(0.0F); // 南（+Z）を見る
				client.player.setXRot(15.0F);
			});
			context.waitTicks(10);
			line("options: ao=%s gui_scale=%d window=%dx%d", context.computeOnClient(c -> c.options.ambientOcclusion().get()),
					context.computeOnClient(c -> c.getWindow().getGuiScale()),
					context.computeOnClient(c -> c.getWindow().getWidth()), context.computeOnClient(c -> c.getWindow().getHeight()));

			// 組み立ての時間（1つ目は暖まり前なので捨てる）
			context.runOnClient(c -> ProbeStructures.build(15, 10, 15, 0));
			List<BlockMesh> house4 = buildMeshes(context, "15x15x10", 15, 10, 15, 4);
			List<BlockMesh> house9 = buildMeshes(context, "15x15x10", 15, 10, 15, 9);
			List<BlockMesh> tower4 = buildMeshes(context, "15x15x30", 15, 30, 15, 4);

			double base = measure(context, "baseline (no screen)");

			context.setScreen(() -> new PreviewProbeScreen(house4, 4, 0.0F));
			context.waitTicks(5);
			context.takeScreenshot("probe_preview_4_still");
			double still4 = measure(context, "4 x 15x15x10 (still: textures redrawn every frame anyway)");

			context.setScreen(() -> new PreviewProbeScreen(house4, 4, 3.0F));
			context.waitTicks(5);
			double rot4 = measure(context, "4 x 15x15x10 rotating");
			context.takeScreenshot("probe_preview_4");

			context.setScreen(() -> new PreviewProbeScreen(house9, 3, 3.0F));
			context.waitTicks(5);
			double rot9 = measure(context, "9 x 15x15x10 rotating");
			context.takeScreenshot("probe_preview_9");

			context.setScreen(() -> new PreviewProbeScreen(tower4, 4, 3.0F));
			context.waitTicks(5);
			double tower = measure(context, "4 x 15x15x30 rotating");
			context.takeScreenshot("probe_preview_4_tower");
			context.setScreen(() -> null);

			// 世界の半透明
			BlockPos origin = context.computeOnClient(c -> c.player.blockPosition().offset(-7, 0, 12));
			context.runOnClient(c -> GhostRenderer.show(new GhostRenderer.Ghost(house4.getFirst(), origin, 0x80FFFFFF)));
			context.waitTicks(5);
			context.takeScreenshot("probe_ghost");
			double ghost = measure(context, "ghost 15x15x10 (alpha 0x80)");
			context.runOnClient(c -> GhostRenderer.show(new GhostRenderer.Ghost(house4.getFirst(), origin, 0x80FF4040)));
			context.waitTicks(5);
			context.takeScreenshot("probe_ghost_red");
			context.runOnClient(c -> GhostRenderer.show(new GhostRenderer.Ghost(tower4.getFirst(), origin, 0x80FFFFFF)));
			context.waitTicks(5);
			double ghostTower = measure(context, "ghost 15x15x30 (alpha 0x80)");
			context.takeScreenshot("probe_ghost_tower");
			context.runOnClient(c -> GhostRenderer.show(null));

			line("summary (ms per tick; ticks run in real time, so compare the per-call times above instead): base=%.2f still4=%.2f rot4=%.2f rot9=%.2f tower4=%.2f ghost=%.2f ghostTower=%.2f",
					base, still4, rot4, rot9, tower, ghost, ghostTower);
		} finally {
			context.runOnClient(c -> GhostRenderer.show(null));
			write(context);
		}
	}

	private List<BlockMesh> buildMeshes(ClientGameTestContext context, String label, int sx, int sy, int sz, int count) {
		return context.computeOnClient(c -> {
			List<BlockMesh> meshes = new ArrayList<>();
			long start = System.nanoTime();
			for (int i = 0; i < count; i++) meshes.add(ProbeStructures.build(sx, sy, sz, i));
			double ms = (System.nanoTime() - start) / 1e6;
			BlockMesh m = meshes.getFirst();
			if (m.quadCount() == 0) throw new AssertionError("empty mesh: " + label);
			line("build %s x%d: %.2f ms total (%.2f ms each), blocks=%d quads=%d", label, count, ms, ms / count, m.blockCount(), m.quadCount());
			return meshes;
		});
	}

	/** {@link #FRAMES} 回待って、1回あたりの時間と描き手の時間を書く。 */
	private double measure(ClientGameTestContext context, String label) {
		context.runOnClient(c -> {
			PreviewRenderer.prepareNanos = 0;
			PreviewRenderer.prepareCount = 0;
			GhostRenderer.submitNanos = 0;
			GhostRenderer.submitCount = 0;
		});
		long start = System.nanoTime();
		context.waitTicks(FRAMES);
		double msPerTick = (System.nanoTime() - start) / 1e6 / FRAMES;
		long[] stats = context.computeOnClient(c -> new long[] {
				PreviewRenderer.prepareNanos, PreviewRenderer.prepareCount, GhostRenderer.submitNanos, GhostRenderer.submitCount});
		line("%-60s %.2f ms/tick | preview prepare: %d calls, %.3f ms/call | ghost emit: %d calls, %.3f ms/call", label, msPerTick,
				stats[1], stats[1] == 0 ? 0.0 : stats[0] / 1e6 / stats[1], stats[3], stats[3] == 0 ? 0.0 : stats[2] / 1e6 / stats[3]);
		return msPerTick;
	}

	private void line(String format, Object... args) {
		String s = String.format(Locale.ROOT, format, args);
		lines.add(s);
		LOG.info(s);
	}

	private void write(ClientGameTestContext context) {
		Path file = context.computeOnClient(c -> c.gameDirectory.toPath().resolve("probe-results.txt"));
		try {
			Files.write(file, lines);
		} catch (IOException e) {
			LOG.warn("could not write {}", file, e);
		}
	}
}
