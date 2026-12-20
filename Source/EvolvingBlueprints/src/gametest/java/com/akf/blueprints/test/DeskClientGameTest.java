package com.akf.blueprints.test;

import com.akf.blueprints.block.DraftingDeskBlockEntity;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.client.input.KeyEvent;
import com.akf.blueprints.client.ClientDefinitions;
import com.akf.blueprints.client.DeskMeshes;
import com.akf.blueprints.client.DraftingDeskScreen;
import com.akf.blueprints.config.ModConfig;
import com.akf.blueprints.desk.DeskRules;
import com.akf.blueprints.desk.DeskView;
import com.akf.blueprints.menu.DeskMenu;
import com.akf.blueprints.net.DeskActionC2S;
import com.akf.blueprints.registry.ModBlocks;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

/**
 * T16：机の画面が開き、案が描かれ（落ちない）、スクリーンショットを撮る（{@code desk_screen}・{@code desk_screen_next}・{@code desk_screen_nine} など）。
 * 案の上を左ボタンでドラッグすると回る（2026-12-05 に直した不具合）。種類を変える確かめは真ん中の小窓に出て、「やめる」で小窓だけ閉じ、Enter で変わる（段階12c-2）。案の数を 9 にすると 9案が3列に並ぶ（R38、T37）。
 * {@code runClientGameTestMinimal} でも同じように動く。
 */
public class DeskClientGameTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		if (PostScreenshots.ENABLED) return;
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getServer().runCommand("time set 6000");
			world.getServer().runCommand("weather clear");
			world.getConnection().waitForChunksRender();
			if (ClientDefinitions.current().kinds().isEmpty()) throw new AssertionError("definitions were not sent to the client");

			BlockPos[] deskPos = {null};
			world.getServer().runOnServer(server -> {
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				BlockPos pos = player.blockPosition().north(2);
				deskPos[0] = pos;
				player.level().setBlockAndUpdate(pos, ModBlocks.DRAFTING_DESK.defaultBlockState());
				if (!(player.level().getBlockEntity(pos) instanceof DraftingDeskBlockEntity desk)) throw new AssertionError("no desk block entity");
				desk.open(player);
			});
			context.waitFor(c -> c.gui.screen() instanceof DraftingDeskScreen && c.player.containerMenu instanceof DeskMenu m && m.view() != null, 100);
			context.waitTicks(10);
			context.runOnClient(c -> {
				DeskView v = ((DeskMenu) c.player.containerMenu).view();
				if (v.candidates().size() != DeskRules.settings().count()) throw new AssertionError("candidates: " + v.candidates().size());
				for (var g : v.candidates()) {
					if (DeskMeshes.get(v.kind(), v.palette(), v.width(), v.depth(), v.height(), g).isEmpty()) throw new AssertionError("no mesh for " + g);
				}
			});
			context.takeScreenshot("desk_screen");

			// 1つ目の案の上を左ボタンでドラッグすると回る
			double[] at = context.computeOnClient(c -> {
				Screen screen = c.gui.screen();
				double scale = c.getWindow().getGuiScale();
				int x = (int) call(screen, "cardX", 0) + (int) call(screen, "cardWidth") / 2;
				int y = ((int) call(screen, "cardY", 0) + (int) call(screen, "pictureBottom", 0)) / 2;
				return new double[] {x * scale, y * scale, scale};
			});
			context.getInput().setCursorPos(at[0], at[1]);
			context.waitTicks(1);
			context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
			context.waitTicks(1);
			context.getInput().moveCursor(30 * at[2], 0);
			context.waitTicks(2);
			context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
			context.waitTicks(1);
			context.runOnClient(c -> {
				float yaw = yawOffset(c.gui.screen())[0];
				if (yaw == 0) throw new AssertionError("dragging did not turn the design");
			});

			// 2つ選んで次の世代へ
			int id = context.computeOnClient(c -> c.player.containerMenu.containerId);
			context.runOnClient(c -> {
				ClientPlayNetworking.send(new DeskActionC2S(id, "select", "", 0, 0, 0));
				ClientPlayNetworking.send(new DeskActionC2S(id, "select", "", 1, 0, 0));
			});
			context.waitTicks(5);
			context.takeScreenshot("desk_screen_selected");
			context.runOnClient(c -> ClientPlayNetworking.send(DeskActionC2S.of(id, "next")));
			context.waitFor(c -> c.player.containerMenu instanceof DeskMenu m && m.view() != null && m.view().generation() == 1, 100);
			context.waitTicks(5);
			context.takeScreenshot("desk_screen_next");

			// 案の比較（R56、段階12e）：掛け合わせの案を親と並べる。親を切りかえ、Esc で閉じる
			// 比べる表示は親が無いと開かない。親と2つ目の親の届いた中身を待つ（たまに開かなかった。2026-12-06）
			context.waitFor(c -> c.player.containerMenu instanceof DeskMenu m && m.view() != null && m.view().parent() != null
					&& m.view().secondParent() != null, 100);
			context.runOnClient(c -> {
				if (c.player.containerMenu instanceof DeskMenu m && m.view().secondParent() == null) throw new AssertionError("no second parent after crossing");
				// 段階15 から、1枠目は一番高い評価の案を残す。掛け合わせの案は 2枠目から（R78）
				if (m(c).view().origin(1) != com.akf.blueprints.core.evolve.Origin.CROSSED) throw new AssertionError("slot 2 is not crossed");
				call(c.gui.screen(), "openCompare", 1);
				if ((int) field(c.gui.screen(), "compareSlot", Integer.class) != 1) {
					var v = m(c).view();
					throw new AssertionError("compare view did not open: parent=" + (v.parent() != null) + " origin=" + v.origin(1) + " candidates="
							+ v.candidates().size() + " screen=" + c.gui.screen().getClass().getSimpleName());
				}
			});
			context.waitTicks(3);
			context.takeScreenshot("desk_compare");
			context.runOnClient(c -> press(c.gui.screen(), Component.translatable("screen.ak_blueprints.desk.compare.switch").getString()));
			context.waitTicks(3);
			context.runOnClient(c -> {
				if (!field(c.gui.screen(), "compareSecond", Boolean.class)) throw new AssertionError("parent was not switched");
			});
			context.takeScreenshot("desk_compare_second");
			context.runOnClient(c -> c.gui.screen().keyPressed(new KeyEvent(InputConstants.KEY_ESCAPE, 0, 0, false)));
			context.waitTicks(2);
			context.runOnClient(c -> {
				if (!(c.gui.screen() instanceof DraftingDeskScreen)) throw new AssertionError("Esc closed the desk screen");
				if ((int) field(c.gui.screen(), "compareSlot", Integer.class) != -1) throw new AssertionError("Esc did not close the compare view");
			});
			// 比べる表示の「戻る」（R68）。開いている間は、世代の「戻る」は押せない
			context.runOnClient(c -> {
				call(c.gui.screen(), "openCompare", 0);
				press(c.gui.screen(), Component.translatable("screen.ak_blueprints.desk.compare.back").getString());
				if ((int) field(c.gui.screen(), "compareSlot", Integer.class) != -1) throw new AssertionError("Back did not close the compare view");
				if (c.player.containerMenu instanceof DeskMenu m && m.view().generation() != 1) throw new AssertionError("the generation moved");
			});

			// 最初へ：確かめが出て、「戻す」で最初の世代に戻る
			context.runOnClient(c -> press(c.gui.screen(), Component.translatable("screen.ak_blueprints.desk.first").getString()));
			context.waitTicks(2);
			context.takeScreenshot("desk_screen_first_ask");
			context.runOnClient(c -> press(c.gui.screen(), Component.translatable("screen.ak_blueprints.desk.first.confirm").getString()));
			context.waitFor(c -> c.player.containerMenu instanceof DeskMenu m && m.view() != null && m.view().generation() == 0 && !m.view().canBack(), 100);

			// 評価（R78、T74）：「＋」「−」とホイールで評価を付け、一番高い案が1枠目に残る。テーマの枠ができる
			context.runOnClient(c -> {
				call(c.gui.screen(), "rate", 2, 1);
				call(c.gui.screen(), "rate", 3, -1);
			});
			context.waitFor(c -> c.player.containerMenu instanceof DeskMenu m && m.view().rating(2) == 1 && m.view().rating(3) == -1, 100);
			context.runOnClient(c -> {
				int x = (int) call(c.gui.screen(), "cardX", 2) + 10;
				int y = (int) call(c.gui.screen(), "cardY", 2) + 10;
				c.gui.screen().mouseScrolled(x, y, 0, 1);
			});
			context.waitFor(c -> c.player.containerMenu instanceof DeskMenu m && m.view().rating(2) == 2, 100);
			context.waitTicks(3);
			context.takeScreenshot("desk_rated");
			var top = context.computeOnClient(c -> ((DeskMenu) c.player.containerMenu).view().candidates().get(2));
			context.runOnClient(c -> ClientPlayNetworking.send(DeskActionC2S.of(id, "next")));
			context.waitFor(c -> c.player.containerMenu instanceof DeskMenu m && m.view() != null && m.view().generation() == 1, 100);
			context.runOnClient(c -> {
				var v = ((DeskMenu) c.player.containerMenu).view();
				if (!v.candidates().get(0).equals(top)) throw new AssertionError("the top-rated design did not stay first");
				if (v.themes().stream().allMatch(String::isEmpty)) throw new AssertionError("no theme slots");
			});
			context.waitTicks(5);
			context.takeScreenshot("desk_themes");

			// 案の数を 9 にして「どれもいや」：9案が3列に並ぶ（R38）
			context.runOnClient(c -> ModConfig.get().candidateCount = 9);
			context.runOnClient(c -> ClientPlayNetworking.send(DeskActionC2S.of(id, "reject")));
			context.waitFor(c -> c.player.containerMenu instanceof DeskMenu m && m.view() != null && m.view().candidates().size() == 9, 100);
			context.waitTicks(5);
			context.takeScreenshot("desk_screen_nine");
			context.runOnClient(c -> ModConfig.get().candidateCount = ModConfig.DEFAULT_CANDIDATE_COUNT);

			// 種類を選ぶと、真ん中に確かめの小窓が出る。種類のボタンの文字は変わらない。「やめる」で小窓だけ閉じる（段階12c-2）
			String kindBefore = context.computeOnClient(c -> field(c.gui.screen(), "kindButton", Button.class).getMessage().getString());
			context.runOnClient(c -> choose(c.gui.screen(), "ak_blueprints:tower"));
			context.waitTicks(2);
			context.runOnClient(c -> {
				if (field(c.gui.screen(), "pendingKind", Object.class) == null) throw new AssertionError("no confirmation");
				if (!field(c.gui.screen(), "kindButton", Button.class).getMessage().getString().equals(kindBefore)) throw new AssertionError("kind button changed before confirming");
			});
			context.takeScreenshot("desk_screen_kind_ask");
			context.runOnClient(c -> press(c.gui.screen(), Component.translatable("screen.ak_blueprints.desk.ask.cancel").getString()));
			context.waitTicks(2);
			context.runOnClient(c -> {
				if (!(c.gui.screen() instanceof DraftingDeskScreen)) throw new AssertionError("cancel closed the desk screen");
				if (field(c.gui.screen(), "pendingKind", Object.class) != null) throw new AssertionError("confirmation still open");
				if (!(c.player.containerMenu instanceof DeskMenu m) || m.view().kind().getPath().equals("tower")) throw new AssertionError("kind changed on cancel");
			});
			// Esc でも小窓だけ閉じる（机の画面は開いたまま）
			context.runOnClient(c -> choose(c.gui.screen(), "ak_blueprints:tower"));
			context.waitTicks(2);
			context.runOnClient(c -> c.gui.screen().keyPressed(new KeyEvent(InputConstants.KEY_ESCAPE, 0, 0, false)));
			context.waitTicks(2);
			context.runOnClient(c -> {
				if (!(c.gui.screen() instanceof DraftingDeskScreen)) throw new AssertionError("Esc closed the desk screen");
				if (field(c.gui.screen(), "pendingKind", Object.class) != null) throw new AssertionError("Esc did not close the confirmation");
			});
			// 塔に変える：もう一度選んで Enter
			context.runOnClient(c -> choose(c.gui.screen(), "ak_blueprints:tower"));
			context.waitTicks(2);
			context.runOnClient(c -> c.gui.screen().keyPressed(new KeyEvent(InputConstants.KEY_RETURN, 0, 0, false)));
			context.waitFor(c -> c.player.containerMenu instanceof DeskMenu m && m.view() != null && m.view().kind().getPath().equals("tower"), 100);
			context.waitTicks(5);
			context.takeScreenshot("desk_screen_tower");

			// 種類の一覧（3列）を開いて閉じる。井戸に変える（T52。段階11）
			context.runOnClient(c -> call(c.gui.screen(), "toggleKindList"));
			context.waitTicks(2);
			context.takeScreenshot("desk_kind_list");
			context.runOnClient(c -> call(c.gui.screen(), "toggleKindList"));
			context.runOnClient(c -> ClientPlayNetworking.send(new DeskActionC2S(id, "kind", "ak_blueprints:well", 0, 0, 0)));
			context.waitFor(c -> c.player.containerMenu instanceof DeskMenu m && m.view() != null && m.view().kind().getPath().equals("well"), 100);
			context.waitTicks(5);
			context.takeScreenshot("desk_screen_well");
			// 大きな建物（段階11c）：風車に変える
			context.runOnClient(c -> ClientPlayNetworking.send(new DeskActionC2S(id, "kind", "ak_blueprints:windmill", 0, 0, 0)));
			context.waitFor(c -> c.player.containerMenu instanceof DeskMenu m && m.view() != null && m.view().kind().getPath().equals("windmill"), 100);
			context.waitTicks(5);
			context.takeScreenshot("desk_screen_windmill");

			// 様式の一覧を開いて閉じる（R62、T63）
			context.runOnClient(c -> call(c.gui.screen(), "togglePaletteList"));
			context.waitTicks(2);
			context.takeScreenshot("desk_palette_list");
			context.runOnClient(c -> call(c.gui.screen(), "togglePaletteList"));
			context.waitTicks(2);

			// 色の一覧を開いて閉じる。小屋に戻してメインの色を紫・差し色を青にする（R63、段階12d）
			context.runOnClient(c -> call(c.gui.screen(), "toggleColorList"));
			context.waitTicks(2);
			context.takeScreenshot("desk_color_list");
			context.runOnClient(c -> call(c.gui.screen(), "toggleColorList"));
			context.runOnClient(c -> ClientPlayNetworking.send(new DeskActionC2S(id, "kind", "ak_blueprints:cottage", 0, 0, 0)));
			context.waitFor(c -> c.player.containerMenu instanceof DeskMenu m && m.view() != null && m.view().kind().getPath().equals("cottage"), 100);
			// 色・屋根の小窓（R67・R72）：「戻る」は何も変えず、「決める」で選んだ物を送る
			context.runOnClient(c -> {
				call(c.gui.screen(), "toggleColorList");
				@SuppressWarnings("unchecked")
				java.util.Map<String, Integer> pending = (java.util.Map<String, Integer>) field(c.gui.screen(), "pendingFixed", java.util.Map.class);
				pending.put("main_color", 3);
				press(c.gui.screen(), Component.translatable("screen.ak_blueprints.desk.color.back").getString());
				call(c.gui.screen(), "toggleColorList");
				pending.put("main_color", 9);
				pending.put("accent_color", 8);
				pending.put("roof_shape", 2);
				press(c.gui.screen(), Component.translatable("screen.ak_blueprints.desk.color.ok").getString());
			});
			context.waitFor(c -> c.player.containerMenu instanceof DeskMenu m && m.view() != null && m.view().fixedColor("accent_color") == 8
					&& m.view().fixed("roof_shape", -1) == 2, 100);
			context.runOnClient(c -> {
				DeskView v = ((DeskMenu) c.player.containerMenu).view();
				if (v.fixedColor("main_color") != 9) throw new AssertionError("main color is " + v.fixedColor("main_color"));
				for (var g : v.candidates()) if (g.get("roof_shape", -1) != 2) throw new AssertionError("roof shape was not applied");
			});
			context.waitTicks(5);
			context.takeScreenshot("desk_screen_colored");

			// 使う材料のタブ（R84、T80）：壁をオークと丸石、屋根をトウヒにして「決める」
			context.runOnClient(c -> {
				call(c.gui.screen(), "toggleColorList");
				setField(c.gui.screen(), "materialTab", true);
				call(c.gui.screen(), "openColorList");
			});
			context.waitTicks(3);
			context.takeScreenshot("desk_material_picks");
			context.runOnClient(c -> {
				net.minecraft.resources.Identifier oak = net.minecraft.resources.Identifier.fromNamespaceAndPath("ak_blueprints", "oak");
				net.minecraft.resources.Identifier cobble = net.minecraft.resources.Identifier.fromNamespaceAndPath("ak_blueprints", "cobblestone");
				net.minecraft.resources.Identifier spruce = net.minecraft.resources.Identifier.fromNamespaceAndPath("ak_blueprints", "spruce");
				setField(c.gui.screen(), "pendingPicks", com.akf.blueprints.data.MaterialPicks.EMPTY.with("wall", oak, true).with("wall", cobble, true)
						.with("roof", spruce, true).withAvoid("floor", oak, true));
				press(c.gui.screen(), Component.translatable("screen.ak_blueprints.desk.color.ok").getString());
			});
			context.waitFor(c -> c.player.containerMenu instanceof DeskMenu m && m.view() != null && m.view().materialPicks().get("roof").size() == 1
					&& m.view().materialPicks().get("wall").size() == 2 && m.view().materialPicks().avoided("floor").size() == 1, 100);
			context.waitTicks(5);
			context.takeScreenshot("desk_screen_picked");
			// 使わない材料（R89、T86）：床のタブで、オークに赤の「×」が出る。今の案の床にオークが出ない
			context.runOnClient(c -> {
				DeskView v = ((DeskMenu) c.player.containerMenu).view();
				var palette = com.akf.blueprints.client.ClientDefinitions.current().paletteOrFallback(v.palette(), v.materialPicks()).orElseThrow();
				boolean other = false;
				var plain = com.akf.blueprints.client.ClientDefinitions.current().paletteOrFallback(v.palette()).orElseThrow();
				for (int i = 0; i < plain.count("floor"); i++) other |= !plain.material("floor", i).id().getPath().equals("oak");
				if (other) for (int i = 0; i < palette.count("floor"); i++) {
					if (palette.material("floor", i).id().getPath().equals("oak")) throw new AssertionError("the avoided oak is still a floor choice");
				}
				call(c.gui.screen(), "toggleColorList");
				setField(c.gui.screen(), "materialTab", true);
				setField(c.gui.screen(), "pickPart", "floor");
				call(c.gui.screen(), "openColorList");
			});
			context.waitTicks(3);
			context.takeScreenshot("desk_material_avoid");
			// 範囲で選ぶ（R113、T110）：「全部外す」→ 右ドラッグで 3×2 マスが使わない → Shift＋左クリックで起点からの並びが使わない → 「全部外す」で空
			context.runOnClient(c -> {
				Screen s = c.gui.screen();
				press(s, Component.translatable("screen.ak_blueprints.desk.pick.clear_all").getString());
				int gx = (int) getField(s, "pickGridX"), gy = (int) getField(s, "pickGridY"), cols = (int) getField(s, "pickCols"), count = (int) getField(s, "pickCount");
				if (cols < 3 || count < cols * 3) throw new AssertionError("material grid too small: " + cols + " cols, " + count + " cells");
				int cell = 20; // PICK_CELL
				java.util.function.BiFunction<Integer, Integer, double[]> cellPos = (col, row) -> new double[] {gx + col * cell + 8, gy + row * cell + 8};
				double[] p0 = cellPos.apply(0, 0), p1 = cellPos.apply(2, 1), p2 = cellPos.apply(1, 2);
				int right = com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT, left = com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT;
				s.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(p0[0], p0[1], new net.minecraft.client.input.MouseButtonInfo(right, 0)), false);
				s.mouseDragged(new net.minecraft.client.input.MouseButtonEvent(p1[0], p1[1], new net.minecraft.client.input.MouseButtonInfo(right, 0)), 40, 20);
				s.mouseReleased(new net.minecraft.client.input.MouseButtonEvent(p1[0], p1[1], new net.minecraft.client.input.MouseButtonInfo(right, 0)));
				var picks = (com.akf.blueprints.data.MaterialPicks) getField(s, "pendingPicks");
				if (picks.avoided("floor").size() != 6 || !picks.get("floor").isEmpty()) throw new AssertionError("right drag should avoid 3x2 cells: " + picks);
				s.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(p2[0], p2[1], new net.minecraft.client.input.MouseButtonInfo(left, 1 /* 左の Shift */)), false);
				picks = (com.akf.blueprints.data.MaterialPicks) getField(s, "pendingPicks");
				// 起点（0 番）から 2 段目の 1 列目まで：0 〜 2×cols+1 番と、前の 3×2 のうち範囲の外の物はない
				if (picks.avoided("floor").size() != 2 * cols + 2) throw new AssertionError("shift click should avoid the run from the anchor: " + picks.avoided("floor").size() + " / " + (2 * cols + 2));
				if (picks.avoided("wall").size() != 0 || picks.get("wall").size() != 0) throw new AssertionError("other parts must not change: " + picks);
			});
			context.waitTicks(3);
			context.takeScreenshot("desk_material_range");
			context.runOnClient(c -> {
				press(c.gui.screen(), Component.translatable("screen.ak_blueprints.desk.pick.clear_all").getString());
				if (!((com.akf.blueprints.data.MaterialPicks) getField(c.gui.screen(), "pendingPicks")).isEmpty()) throw new AssertionError("clear all should empty every part");
			});
			context.runOnClient(c -> call(c.gui.screen(), "closeKindList"));
			context.waitTicks(2);

			// 「形」のタブ（R103・R106、T101・T105）：平面の形を L字、階の数を 2階にして「決める」。平面の形を選ぶと張り出しの数は押せない
			context.runOnClient(c -> {
				call(c.gui.screen(), "toggleColorList");
				setField(c.gui.screen(), "shapeTab", true);
				call(c.gui.screen(), "openColorList");
				press(c.gui.screen(), Component.translatable("gui.ak_blueprints.plan_shape.1").getString());
				press(c.gui.screen(), Component.translatable("screen.ak_blueprints.desk.shape.floors.value", 2).getString());
				boolean lockedWings = c.gui.screen().children().stream().anyMatch(w -> w instanceof Button b && !b.active
						&& b.getMessage().getString().equals(Component.translatable("screen.ak_blueprints.desk.shape.wing_count.1").getString()));
				if (!lockedWings) throw new AssertionError("the wing count column should be locked by the plan shape");
			});
			context.waitTicks(3);
			context.takeScreenshot("desk_shape_tab");
			context.runOnClient(c -> press(c.gui.screen(), Component.translatable("screen.ak_blueprints.desk.color.ok").getString()));
			context.waitFor(c -> c.player.containerMenu instanceof DeskMenu m && m.view() != null && m.view().shape("floors") == 2
					&& m.view().shape("plan_shape") == 1, 100);
			context.runOnClient(c -> {
				DeskView v = ((DeskMenu) c.player.containerMenu).view();
				for (var g : v.candidates()) {
					if (g.get("floors", 0) != 2) throw new AssertionError("floors were not applied: " + g);
					if (g.get("wing_count", 0) != 1 || g.get("wing1_side", 0) > 1) throw new AssertionError("the L shape was not applied: " + g);
				}
			});
			context.runOnClient(c -> {
				ClientPlayNetworking.send(new DeskActionC2S(id, "shape", "plan_shape", -1, 0, 0));
				ClientPlayNetworking.send(new DeskActionC2S(id, "shape", "floors", -1, 0, 0));
			});
			context.waitFor(c -> c.player.containerMenu instanceof DeskMenu m && m.view() != null && m.view().shape("floors") < 0, 100);

			// 要る材料（R88、T84）：案に乗せると説明に多い順に5つまで、大きくすると右に全部の一覧。一覧はホイールで送る
			double[] over = context.computeOnClient(c -> {
				Screen screen = c.gui.screen();
				double scale = c.getWindow().getGuiScale();
				int x = (int) call(screen, "cardX", 0) + (int) call(screen, "cardWidth") / 2;
				int y = ((int) call(screen, "cardY", 0) + (int) call(screen, "pictureBottom", 0)) / 2;
				return new double[] {x * scale, y * scale};
			});
			context.getInput().setCursorPos(over[0], over[1]);
			context.waitTicks(3);
			context.takeScreenshot("desk_card_materials");
			context.getInput().setCursorPos(0, 0);
			context.runOnClient(c -> {
				setField(c.gui.screen(), "zoomed", 0);
				call(c.gui.screen(), "refresh");
			});
			context.waitTicks(3);
			context.takeScreenshot("desk_zoom_materials");
			double[] panel = context.computeOnClient(c -> {
				Screen screen = c.gui.screen();
				DeskView v = ((DeskMenu) c.player.containerMenu).view();
				int pw = (int) call(screen, "materialPanelWidth");
				if (pw == 0) throw new AssertionError("no room for the material list");
				if ((int) call(screen, "pictureRight", 0) > screen.width - pw) throw new AssertionError("the picture overlaps the material list");
				var built = DeskMeshes.get(v, v.candidates().get(0)).orElseThrow();
				if (built.materials().isEmpty()) throw new AssertionError("no materials");
				int sum = built.materials().values().stream().mapToInt(Integer::intValue).sum();
				if (sum != built.blocks()) throw new AssertionError("materials " + sum + " != blocks " + built.blocks());
				double scale = c.getWindow().getGuiScale();
				int rows = (int) call(screen, "materialRows", 0);
				return new double[] {(screen.width - 10) * scale, 60 * scale, built.materials().size() - rows};
			});
			if (panel[2] > 0) {
				// 入りきらない時だけ：一覧の上でホイールを下へ回すと送る（評価は変わらない）
				int ratingBefore = context.computeOnClient(c -> ((DeskMenu) c.player.containerMenu).view().rating(0));
				context.getInput().setCursorPos(panel[0], panel[1]);
				context.waitTicks(2);
				context.getInput().scroll(-1);
				context.waitTicks(3);
				context.runOnClient(c -> {
					if ((int) getField(c.gui.screen(), "materialScroll") != 1) throw new AssertionError("the material list did not scroll");
				});
				context.takeScreenshot("desk_zoom_materials_scrolled");
				context.waitTicks(5);
				int ratingAfter = context.computeOnClient(c -> ((DeskMenu) c.player.containerMenu).view().rating(0));
				if (ratingAfter != ratingBefore) throw new AssertionError("scrolling the material list changed the rating");
				context.getInput().setCursorPos(0, 0);
			}
			context.runOnClient(c -> {
				setField(c.gui.screen(), "zoomed", -1);
				call(c.gui.screen(), "refresh");
			});
			context.waitTicks(2);

			// 種類の一覧のタブ（段階12f）と、段階12g の種類を1つずつ見る
			context.runOnClient(c -> call(c.gui.screen(), "toggleKindList"));
			context.waitTicks(2);
			context.takeScreenshot("desk_kind_list_tabs");
			context.runOnClient(c -> call(c.gui.screen(), "toggleKindList"));
			for (String kind : NEW_KINDS) {
				context.runOnClient(c -> ClientPlayNetworking.send(new DeskActionC2S(id, "kind", "ak_blueprints:" + kind, 0, 0, 0)));
				context.waitFor(c -> c.player.containerMenu instanceof DeskMenu m && m.view() != null && m.view().kind().getPath().equals(kind), 100);
				context.waitTicks(5);
				context.getInput().setCursorPos(0, 0); // 案の説明が重ならないように
				context.runOnClient(c -> {
					setField(c.gui.screen(), "zoomed", 0);
					call(c.gui.screen(), "refresh");
				});
				context.waitTicks(3);
				context.takeScreenshot("desk_kind_" + kind);
				context.runOnClient(c -> {
					setField(c.gui.screen(), "zoomed", -1);
					call(c.gui.screen(), "refresh");
				});
			}

			// 閉じるボタンで閉じる
			context.runOnClient(c -> press(c.gui.screen(), "×"));
			context.waitFor(c -> c.gui.screen() == null && !(c.player.containerMenu instanceof DeskMenu), 100);
			context.waitTicks(2);

			// 区画図（T63、R55）：種類が区画図の机に、小屋と井戸の設計図を入れると建物の枠に入り、案に建物が並ぶ
			world.getServer().runOnServer(server -> {
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				if (!(player.level().getBlockEntity(deskPos[0]) instanceof DraftingDeskBlockEntity desk)) throw new AssertionError("no desk block entity");
				for (String kind : java.util.List.of("cottage", "well")) {
					if (!desk.insert(blueprint(kind)).isEmpty()) throw new AssertionError("a blueprint came back from the member slots");
				}
				desk.open(player);
			});
			context.waitFor(c -> c.gui.screen() instanceof DraftingDeskScreen && c.player.containerMenu instanceof DeskMenu m && m.view() != null
					&& m.view().members().size() == 2, 100);
			context.waitTicks(10);
			context.runOnClient(c -> {
				DeskView v = ((DeskMenu) c.player.containerMenu).view();
				if (!v.kind().getPath().equals("village")) throw new AssertionError("kind is not village: " + v.kind());
				for (var g : v.candidates()) {
					if (DeskMeshes.get(v, g).isEmpty()) throw new AssertionError("no village mesh for " + g);
				}
			});
			context.getInput().setCursorPos(0, 0);
			context.takeScreenshot("desk_screen_village");
			context.runOnClient(c -> press(c.gui.screen(), "×"));
			context.waitFor(c -> c.gui.screen() == null && !(c.player.containerMenu instanceof DeskMenu), 100);
			context.waitTicks(2);
		}
	}

	/** 種類 {@code kind} の既定の設計図（平原の材料の組）。サーバーで呼ぶ。 */
	private static net.minecraft.world.item.ItemStack blueprint(String kind) {
		var defs = com.akf.blueprints.data.Definitions.current();
		var k = defs.kind(net.minecraft.resources.Identifier.fromNamespaceAndPath("ak_blueprints", kind)).orElseThrow();
		var palette = defs.paletteOrFallback(com.akf.blueprints.data.Definitions.FALLBACK_PALETTE).orElseThrow();
		var bp = new com.akf.blueprints.item.BlueprintComponent(1, k.id(), palette.id(), palette.specFor(k.spec()).defaults(),
				com.akf.blueprints.item.BlueprintComponent.SiteSize.of(k.defaultSite()), "", java.util.Optional.empty(), 0, java.util.List.of(), false);
		return com.akf.blueprints.item.BlueprintItem.create(bp);
	}

	/** 段階12g の種類（机で見て写真を撮る）。 */
	private static final java.util.List<String> NEW_KINDS = java.util.List.of("storehouse", "machiya", "farmhouse_thatched", "inn", "temple", "shrine",
			"pagoda", "japanese_castle", "tea_house", "torii", "stone_lantern", "bell_tower_jp",
			"tavern", "smithy", "bakery", "church", "clock_tower", "market_hall", "castle", "garden_gazebo",
			"modern_house", "apartment", "mansion", "office", "shop", "station", "school", "garage", "greenhouse",
			"wizard_tower", "treehouse", "harbor", "village");

	/** 画面の private なメソッドを呼ぶ（案の欄の場所を知るため）。 */
	private static DeskMenu m(net.minecraft.client.Minecraft c) {
		return (DeskMenu) c.player.containerMenu;
	}

	private static Object call(Screen screen, String name, int... args) {
		try {
			Class<?>[] types = new Class<?>[args.length];
			java.util.Arrays.fill(types, int.class);
			var m = DraftingDeskScreen.class.getDeclaredMethod(name, types);
			m.setAccessible(true);
			Object[] values = java.util.Arrays.stream(args).boxed().toArray();
			return m.invoke(screen, values);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	/** 種類を選ぶ（一覧で押したのと同じ）。 */
	private static void choose(Screen screen, String kind) {
		try {
			var m = DraftingDeskScreen.class.getDeclaredMethod("choose", net.minecraft.resources.Identifier.class);
			m.setAccessible(true);
			m.invoke(screen, net.minecraft.resources.Identifier.parse(kind));
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	/** 画面の private な欄。 */
	private static <T> T field(Screen screen, String name, Class<T> type) {
		try {
			var f = DraftingDeskScreen.class.getDeclaredField(name);
			f.setAccessible(true);
			return type.cast(f.get(screen));
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	/** 画面の private な欄に入れる。 */
	private static Object getField(Screen screen, String name) {
		try {
			var f = DraftingDeskScreen.class.getDeclaredField(name);
			f.setAccessible(true);
			return f.get(screen);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	private static void setField(Screen screen, String name, Object value) {
		try {
			var f = DraftingDeskScreen.class.getDeclaredField(name);
			f.setAccessible(true);
			f.set(screen, value);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	private static float[] yawOffset(Screen screen) {
		try {
			var f = DraftingDeskScreen.class.getDeclaredField("yawOffset");
			f.setAccessible(true);
			return (float[]) f.get(screen);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	/** 画面の中の、文字が {@code text} の見えていて押せるボタンを押す。 */
	private static void press(Screen screen, String text) {
		Button button = screen.children().stream()
				.filter(w -> w instanceof Button b && b.isVisible() && b.active && b.getMessage().getString().equals(text)).map(w -> (Button) w)
				.findFirst().orElseThrow(() -> new AssertionError("no button: " + text));
		button.onPress(new KeyEvent(InputConstants.KEY_RETURN, 0, 0, false));
	}
}
