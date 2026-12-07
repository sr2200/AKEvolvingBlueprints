package com.akf.blueprints.test;

import com.akf.blueprints.block.BuildMarkerBlockEntity;
import com.akf.blueprints.client.BookScreen;
import com.akf.blueprints.client.BuildGhosts;
import com.akf.blueprints.client.MarkerScreen;
import com.akf.blueprints.client.render.GhostRenderer;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.data.Definitions;
import com.akf.blueprints.data.KindDef;
import com.akf.blueprints.data.PaletteDef;
import com.akf.blueprints.item.BlueprintComponent;
import com.akf.blueprints.item.BlueprintItem;
import com.akf.blueprints.menu.MarkerMenu;
import com.akf.blueprints.net.InstantBuildC2S;
import com.akf.blueprints.net.PlaceMarkerC2S;
import com.akf.blueprints.world.BlueprintPlacement;
import java.util.List;
import java.util.Optional;
import java.util.SplittableRandom;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;

/**
 * T17・T29・T33：設計図帳の画面も開く。T33：しゃがんでホイールで向きが変わる。T17：設計図を持った時の半透明の表示、印を置いた後のまわりの表示、印の画面が、落ちずに出る。
 * スクリーンショット {@code build_ghost}・{@code build_marker}・{@code marker_screen}・{@code build_done}。
 * {@code runClientGameTestMinimal} でも同じように動く。
 */
public class BuildClientGameTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		if (PostScreenshots.ENABLED) return;
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getServer().runCommand("time set 6000");
			world.getServer().runCommand("weather clear");
			world.getConnection().waitForChunksRender();

			// 設計図を持たせ、下の地面を見る
			world.getServer().runOnServer(server -> {
				Definitions defs = Definitions.current();
				KindDef kind = defs.kind(Identifier.fromNamespaceAndPath("ak_blueprints", "cottage")).orElseThrow();
				PaletteDef palette = defs.palette(Identifier.fromNamespaceAndPath("ak_blueprints", "plains")).orElseThrow();
				Genome genome = palette.specFor(kind.spec()).random(new SplittableRandom(17));
				BlueprintComponent bp = new BlueprintComponent(1, kind.id(), palette.id(), genome, new BlueprintComponent.SiteSize(9, 9, 12),
						"Ghost test", Optional.empty(), 0, List.of(), false);
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				player.setItemInHand(InteractionHand.MAIN_HAND, BlueprintItem.create(bp));
			});
			context.runOnClient(c -> {
				c.player.setXRot(55.0F);
				c.player.setYRot(180.0F);
			});
			context.waitFor(c -> BuildGhosts.INSTANCE.showingHeld(), 100);
			context.waitTicks(5);
			context.runOnClient(c -> {
				if (GhostRenderer.build().isEmpty()) throw new AssertionError("no ghost while holding a blueprint");
			});
			context.takeScreenshot("build_ghost");

			// T33：しゃがんでホイールで向きが変わり、ホットバーは変わらない。しゃがまなければホットバーが変わる
			int slot = context.computeOnClient(c -> c.player.getInventory().getSelectedSlot());
			int turns = context.computeOnClient(c -> BuildGhosts.INSTANCE.turns());
			context.getInput().holdKey(o -> o.keyShift);
			context.waitTicks(2);
			context.getInput().scroll(1);
			context.waitTicks(1);
			assertScroll(context, Math.floorMod(turns + 1, 4), slot, "sneak + scroll up");
			context.getInput().scroll(-1);
			context.waitTicks(1);
			assertScroll(context, turns, slot, "sneak + scroll down");
			context.getInput().releaseKey(o -> o.keyShift);
			context.waitTicks(2);
			context.getInput().scroll(-1);
			context.waitTicks(1);
			assertScroll(context, turns, Math.floorMod(slot + 1, 9), "scroll without sneaking");
			context.getInput().scroll(1);
			context.waitTicks(1);
			assertScroll(context, turns, slot, "scroll back without sneaking");

			// 印を置く
			context.runOnClient(c -> {
				if (!(c.hitResult instanceof BlockHitResult hit)) throw new AssertionError("not looking at a block");
				ClientPlayNetworking.send(new PlaceMarkerC2S(BlueprintPlacement.anchorOf(hit), c.player.getDirection().getOpposite()));
			});
			context.waitFor(c -> !BuildMarkerBlockEntity.clientMarkers().isEmpty()
					&& BuildMarkerBlockEntity.clientMarkers().iterator().next().blueprint() != null, 100);
			// 持ち物から設計図を外して、印のまわりの表示だけにする
			world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst()
					.setItemInHand(InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY));
			context.waitTicks(15);
			context.runOnClient(c -> {
				if (BuildGhosts.INSTANCE.showingHeld()) throw new AssertionError("ghost still shown without a blueprint");
				if (GhostRenderer.build().isEmpty()) throw new AssertionError("no ghost around the marker");
			});
			context.takeScreenshot("build_marker");

			// T33：設計図を持っていなければ、しゃがんでもホットバーが変わる
			int emptySlot = context.computeOnClient(c -> c.player.getInventory().getSelectedSlot());
			int emptyTurns = context.computeOnClient(c -> BuildGhosts.INSTANCE.turns());
			context.getInput().holdKey(o -> o.keyShift);
			context.waitTicks(2);
			context.getInput().scroll(-1);
			context.waitTicks(1);
			assertScroll(context, emptyTurns, Math.floorMod(emptySlot + 1, 9), "sneak + scroll without a blueprint");
			context.getInput().scroll(1);
			context.waitTicks(1);
			context.getInput().releaseKey(o -> o.keyShift);
			context.waitTicks(2);

			// 印の画面
			BlockPos markerPos = context.computeOnClient(c -> BuildMarkerBlockEntity.clientMarkers().iterator().next().getBlockPos());
			world.getServer().runOnServer(server -> {
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				if (player.level().getBlockEntity(markerPos) instanceof BuildMarkerBlockEntity marker) marker.open(player);
				else throw new AssertionError("no marker on the server at " + markerPos);
			});
			context.waitFor(c -> c.gui.screen() instanceof MarkerScreen && c.player.containerMenu instanceof MarkerMenu m && m.view() != null, 100);
			context.waitTicks(5);
			context.runOnClient(c -> {
				var v = ((MarkerMenu) c.player.containerMenu).view();
				if (v.materials().isEmpty()) throw new AssertionError("no materials in the marker screen");
				BuildGhosts.INSTANCE.setLayer(markerPos, 1);
			});
			context.takeScreenshot("marker_screen");

			// クリエイティブで一度に建てる：完成して印が消える
			world.getServer().runCommand("gamemode creative @a");
			context.waitTicks(5);
			int id = context.computeOnClient(c -> c.player.containerMenu.containerId);
			context.runOnClient(c -> ClientPlayNetworking.send(new InstantBuildC2S(id)));
			context.waitFor(c -> BuildMarkerBlockEntity.clientMarkers().isEmpty(), 100);
			context.waitTicks(10);
			context.setScreen(() -> null);
			context.runOnClient(c -> c.player.setXRot(30.0F));
			context.waitTicks(10);
			context.takeScreenshot("build_done");

			// 設計図帳（T29）：お気に入りを1つ入れてから、コマンドで開く
			world.getServer().runOnServer(server -> {
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				com.akf.blueprints.world.BlueprintBookData data = com.akf.blueprints.world.BlueprintBookData.get(server);
				Definitions defs = Definitions.current();
				com.akf.blueprints.data.SampleData.current().forEach(s -> s.toBlueprint(defs).ifPresent(bp -> data.addFavorite(player.getUUID(), bp, 30)));
				// 建てた設計図は自分で載せる（R74）。完成では載らないので、ここで1つ載せる
				com.akf.blueprints.data.SampleData.current().stream().findFirst().flatMap(s -> s.toBlueprint(defs))
						.ifPresent(bp -> data.recordBuilt(player.getUUID(), bp, System.currentTimeMillis()));
			});
			context.runOnClient(c -> c.player.connection.sendCommand("ak_blueprints book"));
			context.waitFor(c -> c.gui.screen() instanceof BookScreen, 100);
			context.waitTicks(5);
			context.runOnClient(c -> {
				BookScreen book = (BookScreen) c.gui.screen();
				if (book.view().favorites().isEmpty()) throw new AssertionError("no favorites in the book");
				if (book.view().book().built().isEmpty()) throw new AssertionError("the finished building is not in the book");
			});
			context.takeScreenshot("book_screen");
			context.setScreen(() -> null);
		}
	}

	/** T33：向きとホットバーの選択が、思ったとおりか。 */
	private static void assertScroll(ClientGameTestContext context, int turns, int slot, String what) {
		context.runOnClient(c -> {
			int t = BuildGhosts.INSTANCE.turns();
			int s = c.player.getInventory().getSelectedSlot();
			if (t != turns || s != slot) {
				throw new AssertionError(what + ": turns " + t + " (expected " + turns + "), slot " + s + " (expected " + slot + ")");
			}
		});
	}
}
