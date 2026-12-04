package com.akf.blueprints.test;

import com.akf.blueprints.client.config.ConfigScreen;
import com.akf.blueprints.client.config.ModMenuIntegration;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.Screen;

/**
 * クライアントのゲーム内自動テストの見本（{@code gradlew runClientGameTest}：ゲームの窓が開く。操作しない）。
 * <ul>
 * <li>新しい世界に入れる（Mod が入っていても起動して遊べる）
 * <li>YACL が入っていれば設定画面が開く（スクリーンショット {@code config_screen}）
 * <li>{@code runClientGameTestMinimal}（Mod Menu・YACL なし）でも同じテストが通る
 * </ul>
 * スクリーンショットは {@code build/run/clientGameTest/screenshots}。shots.bat の時は何もしない（{@link PostScreenshots}）。
 */
public class ExampleClientGameTest implements FabricClientGameTest {
	/** {@code runClientGameTestMinimal} の時は "minimal"。 */
	static final String VARIANT = System.getProperty("ak.autotest.variant", "");

	@Override
	public void runTest(ClientGameTestContext context) {
		if (PostScreenshots.ENABLED) return;

		boolean yacl = FabricLoader.getInstance().isModLoaded(ModMenuIntegration.YACL_MOD_ID);
		if ("minimal".equals(VARIANT) && yacl) throw new AssertionError("YACL should be left out in the minimal run");

		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();
			context.takeScreenshot("world");

			if (yacl) {
				// YACL のクラスに触るのは、YACL が入っている時だけ。
				Screen screen = context.computeOnClient(client -> ConfigScreen.create(null));
				if (screen == null) throw new AssertionError("config screen was not made");
				context.setScreen(() -> screen);
				context.waitTicks(5);
				context.takeScreenshot("config_screen");
				context.setScreen(() -> null);
			}
		}
	}
}
