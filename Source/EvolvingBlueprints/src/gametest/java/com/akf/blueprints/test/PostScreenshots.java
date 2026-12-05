package com.akf.blueprints.test;

import com.akf.blueprints.block.BuildMarkerBlockEntity;
import com.akf.blueprints.block.DraftingDeskBlockEntity;
import com.akf.blueprints.client.BookScreen;
import com.akf.blueprints.client.BuildGhosts;
import com.akf.blueprints.client.DraftingDeskScreen;
import com.akf.blueprints.config.ModConfig;
import com.akf.blueprints.data.Definitions;
import com.akf.blueprints.data.SampleData;
import com.akf.blueprints.data.SampleDef;
import com.akf.blueprints.item.BlueprintComponent;
import com.akf.blueprints.item.BlueprintItem;
import com.akf.blueprints.menu.DeskMenu;
import com.akf.blueprints.net.DeskActionC2S;
import com.akf.blueprints.registry.ModBlocks;
import com.akf.blueprints.world.BlueprintBookData;
import com.akf.blueprints.world.BlueprintPlacement;
import com.akf.blueprints.world.BlueprintPlacer;
import com.akf.blueprints.world.BuiltBlueprint;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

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
 * 新しい世界（平らな草地）を日本語・1920×1080 で撮って {@code ak.shots.dir}（Docs/release/Screenshot/auto）に置く。
 * <ul>
 * <li>desk.png：机の画面。1世代進めて、案を1つ選んだところ（6案）
 * <li>desk_nine.png：案の数を 9 にした机の画面
 * <li>ghost.png：見本の設計図（桜の屋敷）を持って地面を見た時の半透明の形
 * <li>building.png：建築の印を置き、下の数段だけ建てたところ（残りは半透明）
 * <li>samples.png：見本の設計図 6つを一度に建てて並べたところ
 * <li>book.png：設計図帳（お気に入りに見本を入れたところ）
 * </ul>
 * どの絵も GUI（手・ホットバー・チャット）を隠して撮る。進捗の知らせが出ないように、印は持ち主なしで置き、半分より少なく建てる。
 */
public class PostScreenshots implements FabricClientGameTest {
	/** shots.bat の時だけ true。 */
	public static final boolean ENABLED = Boolean.getBoolean("ak.autotest.shots");

	private static final int WIDTH = 1920;
	private static final int HEIGHT = 1080;
	/** 建てる途中の絵で、下から何段まで建てるか（半分より少なく。進捗「棟上げ」を出さないため）。 */
	private static final int BUILT_LAYERS = 4;
	/** 半透明の絵で、手の届く距離（見る地面が遠くなるように）。 */
	private static final int GHOST_REACH = 40;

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
				hideHud(client, true); // 手・ホットバー・チャットを写さない（画面は出る）
			});
			world.getServer().runCommand("time set 6000");
			world.getServer().runCommand("weather clear");
			waitForChunks(world);
			// 立っている所（足元のブロックの1つ上）。地面はその1つ下
			BlockPos spawn = world.getServer().computeOnServer(server -> player(server).blockPosition());
			BlockPos ground = spawn.below();

			shot(failed, "desk", () -> desk(context, world, dir, spawn));
			shot(failed, "ghost", () -> ghost(context, world, dir));
			shot(failed, "building", () -> building(context, world, dir, ground.north(4)));
			shot(failed, "samples", () -> samples(context, world, dir, ground.offset(70, 0, -10)));
			shot(failed, "book", () -> book(context, world, dir));
		} finally {
			context.runOnClient(client -> hideHud(client, false));
			context.getInput().resizeWindow(854, 480);
			context.runOnClient(client -> client.resizeGui());
			setLanguage(context, originalLanguage);
		}
		if (!failed.isEmpty()) {
			throw new AssertionError("screenshots not taken: " + failed + " (see the log)");
		}
	}

	// ---- 1枚ずつ ----

	/** 机の画面：1世代進めて案を1つ選ぶ（desk）。案の数を 9 にして「どれもいや」（desk_nine）。最後に机を片付ける。 */
	private static void desk(ClientGameTestContext context, TestSingleplayerContext world, Path dir, BlockPos spawn) {
		BlockPos pos = spawn.north(2);
		world.getServer().runOnServer(server -> {
			ServerPlayer player = player(server);
			player.level().setBlockAndUpdate(pos, ModBlocks.DRAFTING_DESK.defaultBlockState());
			if (!(player.level().getBlockEntity(pos) instanceof DraftingDeskBlockEntity desk)) throw new AssertionError("no desk block entity");
			desk.open(player);
		});
		context.waitFor(c -> c.gui.screen() instanceof DraftingDeskScreen && c.player.containerMenu instanceof DeskMenu m && m.view() != null, 100);
		context.getInput().setCursorPos(WIDTH - 2, HEIGHT - 2); // 案の上に説明が出ないように、右下の隅（何も無い所）へ
		int id = context.computeOnClient(c -> c.player.containerMenu.containerId);
		context.runOnClient(c -> ClientPlayNetworking.send(new DeskActionC2S(id, "select", "", 0, 0, 0)));
		context.waitTicks(2);
		context.runOnClient(c -> ClientPlayNetworking.send(DeskActionC2S.of(id, "next")));
		context.waitFor(c -> c.player.containerMenu instanceof DeskMenu m && m.view() != null && m.view().generation() == 1, 100);
		context.runOnClient(c -> ClientPlayNetworking.send(new DeskActionC2S(id, "select", "", 2, 0, 0)));
		context.waitTicks(20); // 立体が少し回るのを待つ
		save(context, dir, "desk");

		context.runOnClient(c -> ModConfig.get().candidateCount = 9);
		try {
			context.runOnClient(c -> ClientPlayNetworking.send(DeskActionC2S.of(id, "reject")));
			context.waitFor(c -> c.player.containerMenu instanceof DeskMenu m && m.view() != null && m.view().candidates().size() == 9, 100);
			context.waitTicks(20);
			save(context, dir, "desk_nine");
		} finally {
			context.runOnClient(c -> ModConfig.get().candidateCount = ModConfig.DEFAULT_CANDIDATE_COUNT);
			context.setScreen(() -> null);
			world.getServer().runOnServer(server -> player(server).level().setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState()));
			context.waitTicks(5);
		}
	}

	/** 見本の設計図（桜の屋敷）を持って、前の地面を見る。 */
	private static void ghost(ClientGameTestContext context, TestSingleplayerContext world, Path dir) {
		world.getServer().runCommand("gamemode creative @a");
		// 家全体が入るように、手の届く距離を一時的に伸ばして、遠くの地面を見る
		world.getServer().runCommand("attribute @p minecraft:block_interaction_range base set " + GHOST_REACH);
		world.getServer().runOnServer(server -> player(server).setItemInHand(InteractionHand.MAIN_HAND, BlueprintItem.create(sample(server, "cherry_villa"))));
		context.runOnClient(c -> {
			c.player.setYRot(180.0F); // 北を向く。建物は向こうへ広がり、正面がこちらを向く
			c.player.setXRot(4.0F);
		});
		try {
			context.waitFor(c -> BuildGhosts.INSTANCE.showingHeld(), 100);
			context.waitTicks(10);
			save(context, dir, "ghost");
		} finally {
			world.getServer().runOnServer(server -> player(server).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
			world.getServer().runCommand("attribute @p minecraft:block_interaction_range base reset");
			context.waitTicks(5);
		}
	}

	/** 平原の農家の印を置き、下の数段だけ建てて、正面の少し上から見る。残りは印のまわりの半透明で出る。 */
	private static void building(ClientGameTestContext context, TestSingleplayerContext world, Path dir, BlockPos anchor) {
		BlockPos[] view = new BlockPos[1];
		world.getServer().runOnServer(server -> {
			ServerLevel level = (ServerLevel) player(server).level();
			BlueprintComponent bp = sample(server, "plains_farmhouse");
			BuiltBlueprint built = BuiltBlueprint.build(bp, Definitions.current()).orElseThrow();
			BlueprintPlacement placement = BlueprintPlacement.at(anchor, Direction.SOUTH, built);
			BlueprintPlacer.place(level, placement.origin(), built, placement.rotation());
			// 上の段を消す（まわりに知らせない。明かりなどが落ちないように上から）
			BlockPos o = placement.origin();
			for (int y = placement.height() - 1; y >= BUILT_LAYERS; y--) {
				for (int x = 0; x < placement.width(); x++) {
					for (int z = 0; z < placement.depth(); z++) {
						level.setBlock(o.offset(x, y, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
					}
				}
			}
			BlockPos markerPos = placement.markerPos();
			level.setBlockAndUpdate(markerPos, ModBlocks.BUILD_MARKER.defaultBlockState());
			if (!(level.getBlockEntity(markerPos) instanceof BuildMarkerBlockEntity marker)) throw new AssertionError("no marker block entity");
			marker.setup(bp, placement, null); // 持ち主なし：進捗を付けない
			view[0] = new BlockPos(o.getX() + placement.width() / 2, anchor.getY(), anchor.getZ());
		});
		world.getServer().runCommand("gamemode spectator @a");
		BlockPos v = view[0];
		world.getServer().runCommand(String.format("tp @a %.1f %d %.1f 180 18", v.getX() + 0.5, v.getY() + 7, v.getZ() + 12.5));
		waitForChunks(world);
		context.waitFor(c -> !BuildMarkerBlockEntity.clientMarkers().isEmpty()
				&& BuildMarkerBlockEntity.clientMarkers().iterator().next().blueprint() != null, 100);
		context.waitTicks(30); // 印が数え、まわりの表示ができるのを待つ
		save(context, dir, "building");
	}

	/** 見本の設計図を全部建てて並べる：小屋は前の列、塔は後ろの列。正面の少し上から見る。 */
	private static void samples(ClientGameTestContext context, TestSingleplayerContext world, Path dir, BlockPos frontCenter) {
		final int gap = 17;
		world.getServer().runOnServer(server -> {
			ServerLevel level = (ServerLevel) player(server).level();
			Definitions defs = Definitions.current();
			List<BuiltBlueprint> cottages = new ArrayList<>();
			List<BuiltBlueprint> towers = new ArrayList<>();
			for (SampleDef s : SampleData.current()) {
				s.toBlueprint(defs).flatMap(bp -> BuiltBlueprint.build(bp, defs))
						.ifPresent(b -> (b.kind().id().getPath().equals("tower") ? towers : cottages).add(b));
			}
			placeRow(level, cottages, frontCenter, gap);
			placeRow(level, towers, frontCenter.north(22), gap * 2); // 小屋のすき間から見える所
		});
		world.getServer().runCommand(String.format("tp @a %.1f %d %.1f 180 14", frontCenter.getX() + 0.5, frontCenter.getY() + 12, frontCenter.getZ() + 34.5));
		waitForChunks(world);
		context.waitTicks(20);
		save(context, dir, "samples");
	}

	/** 設計図帳：お気に入りに見本を入れて開く。 */
	private static void book(ClientGameTestContext context, TestSingleplayerContext world, Path dir) {
		world.getServer().runCommand("gamemode creative @a");
		world.getServer().runOnServer(server -> {
			ServerPlayer player = player(server);
			BlueprintBookData data = BlueprintBookData.get(server);
			Definitions defs = Definitions.current();
			SampleData.current().forEach(s -> s.toBlueprint(defs).ifPresent(bp -> data.addFavorite(player.getUUID(), bp, 30)));
		});
		context.runOnClient(c -> c.player.connection.sendCommand("ak_blueprints book"));
		context.waitFor(c -> c.gui.screen() instanceof BookScreen, 100);
		context.waitTicks(5);
		save(context, dir, "book");
		context.setScreen(() -> null);
	}

	// ---- 道具 ----

	/** GUI（手・ホットバー・チャット）を隠す・出す。26.3 では Options ではなく {@code Gui.hud} が持つ。 */
	private static void hideHud(net.minecraft.client.Minecraft client, boolean hidden) {
		if (client.gui.hud.isHidden() != hidden) client.gui.hud.toggle();
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	/** 同梱の見本の設計図（ID の名前の所）。 */
	private static BlueprintComponent sample(MinecraftServer server, String name) {
		return SampleData.current().stream().filter(s -> s.id().getPath().endsWith(name)).findFirst()
				.flatMap(s -> s.toBlueprint(Definitions.current()))
				.orElseThrow(() -> new AssertionError("no sample " + name));
	}

	/** 正面を南に向けて、正面のふちを {@code frontCenter} の z にそろえ、真ん中から左右に {@code gap} ずつ並べて建てる。 */
	private static void placeRow(ServerLevel level, List<BuiltBlueprint> row, BlockPos frontCenter, int gap) {
		for (int i = 0; i < row.size(); i++) {
			BuiltBlueprint b = row.get(i);
			int centerX = frontCenter.getX() + (int) Math.round((i - (row.size() - 1) / 2.0) * gap);
			BlueprintPlacement placement = BlueprintPlacement.at(new BlockPos(centerX, frontCenter.getY(), frontCenter.getZ()), Direction.SOUTH, b);
			BlueprintPlacer.place(level, placement.origin(), b, placement.rotation());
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
