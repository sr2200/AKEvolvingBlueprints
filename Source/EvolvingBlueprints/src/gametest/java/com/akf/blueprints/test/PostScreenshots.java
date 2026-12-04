package com.akf.blueprints.test;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 投稿ページ（Docs/release/post-draft.md）のスクリーンショット。shots.bat（runClientGameTestShots、システムプロパティ
 * {@code ak.autotest.shots}）の時だけ動き、ほかのクライアントのテストはその時は何もしない（{@link #ENABLED}）。
 * 新しい世界を日本語・1920×1080 で撮って {@code ak.shots.dir}（Docs/release/Screenshot/auto）に置く。
 * <ul>
 * <li>world.png：見本。TODO：Mod の見どころを撮るように書きかえる
 * </ul>
 */
public class PostScreenshots implements FabricClientGameTest {
	/** shots.bat の時だけ true。 */
	public static final boolean ENABLED = Boolean.getBoolean("ak.autotest.shots");

	private static final int WIDTH = 1920;
	private static final int HEIGHT = 1080;

	@Override
	public void runTest(ClientGameTestContext context) {
		if (!ENABLED) return;
		Path dir = Path.of(System.getProperty("ak.shots.dir", "build/run/clientGameTestShots/post-screenshots"));
		List<String> failed = new ArrayList<>();
		String originalLanguage = context.computeOnClient(client -> client.options.languageCode);
		setLanguage(context, "ja_jp");
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			context.getInput().resizeWindow(WIDTH, HEIGHT);
			context.runOnClient(client -> {
				client.options.guiScale().set(0);
				client.options.bobView().set(false);
				client.resizeGui();
			});
			world.getServer().runCommand("time set 6000");
			world.getServer().runCommand("weather clear");
			waitForChunks(world);

			shot(failed, "world", () -> save(context, dir, "world"));
		} finally {
			context.getInput().resizeWindow(854, 480);
			context.runOnClient(client -> client.resizeGui());
			setLanguage(context, originalLanguage);
		}
		if (!failed.isEmpty()) {
			throw new AssertionError("screenshots not taken: " + failed + " (see the log)");
		}
	}

	private interface Shot {
		void take() throws Exception;
	}

	/** 1枚撮る。失敗しても残りは撮る。 */
	private static void shot(List<String> failed, String name, Shot shot) {
		try {
			shot.take();
		} catch (Throwable t) {
			System.err.println("[PostScreenshots] " + name + " failed");
			t.printStackTrace();
			failed.add(name);
		}
	}

	private static void waitForChunks(TestSingleplayerContext world) {
		try {
			world.getConnection().waitForChunksRender(600);
		} catch (AssertionError e) {
			System.err.println("[PostScreenshots] chunks not all drawn: " + e.getMessage());
		}
	}

	private static void save(ClientGameTestContext context, Path dir, String name) {
		context.waitTicks(1);
		Path taken = context.takeScreenshot("post_" + name);
		try {
			Files.createDirectories(dir);
			Files.copy(taken, dir.resolve(name + ".png"), StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			throw new RuntimeException("could not copy " + taken, e);
		}
		System.out.println("[PostScreenshots] saved " + dir.resolve(name + ".png"));
	}

	private static void setLanguage(ClientGameTestContext context, String code) {
		AtomicReference<CompletableFuture<Void>> reload = new AtomicReference<>();
		context.runOnClient(client -> {
			if (code.equals(client.getLanguageManager().getSelected())) {
				reload.set(CompletableFuture.completedFuture(null));
				return;
			}
			client.options.languageCode = code;
			client.getLanguageManager().setSelected(code);
			reload.set(client.reloadResourcePacks());
		});
		context.waitFor(client -> reload.get().isDone() && client.gui.overlay() == null, 60 * 20);
	}
}
