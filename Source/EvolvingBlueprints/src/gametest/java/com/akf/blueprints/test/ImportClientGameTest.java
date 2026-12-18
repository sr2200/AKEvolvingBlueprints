package com.akf.blueprints.test;

import com.akf.blueprints.block.DraftingDeskBlockEntity;
import com.akf.blueprints.client.ClientDefinitions;
import com.akf.blueprints.client.DraftingDeskScreen;
import com.akf.blueprints.client.ImportScreen;
import com.akf.blueprints.client.LitematicImport;
import com.akf.blueprints.core.evolve.Origin;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.data.Definitions;
import com.akf.blueprints.data.KindDef;
import com.akf.blueprints.data.PaletteDef;
import com.akf.blueprints.desk.DeskView;
import com.akf.blueprints.export.LitematicWriter;
import com.akf.blueprints.menu.DeskMenu;
import com.akf.blueprints.registry.ModBlocks;
import com.akf.blueprints.world.BlueprintStates;
import com.akf.blueprints.world.BuiltBlueprint;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.KeyEvent;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/**
 * T109：Litematica の設計図から始める（R108〜R110、design.md 2.29）。この Mod で組み立てた小屋を {@code schematics/} に書き、
 * 机の「取り込む」から探すと、机の案が「取り込み」の案になり、いちばん近い案がよく似ている。材料の組も当たる。
 */
public class ImportClientGameTest implements FabricClientGameTest {
	private static final String FILE = "ak_blueprints_import_test";

	@Override
	public void runTest(ClientGameTestContext context) {
		if (PostScreenshots.ENABLED) return;
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();
			Path folder = context.computeOnClient(c -> LitematicImport.folder());
			Path file = folder.resolve(FILE + LitematicWriter.EXTENSION);
			Identifier cottage = Identifier.fromNamespaceAndPath("ak_blueprints", "cottage");
			Identifier taiga = Identifier.fromNamespaceAndPath("ak_blueprints", "taiga");
			Genome[] wanted = {null};
			context.runOnClient(c -> {
				Definitions defs = ClientDefinitions.current();
				KindDef kind = defs.kind(cottage).orElseThrow();
				PaletteDef palette = defs.palette(taiga).orElseThrow();
				Genome g = palette.specFor(kind.spec()).defaults().with("width", 9).with("depth", 7).with("floors", 2).with("roof_shape", 1);
				wanted[0] = g;
				BuiltBlueprint built = BuiltBlueprint.build(kind, palette, g, 13, 11, 16, false);
				try {
					Files.createDirectories(folder);
					net.minecraft.nbt.NbtIo.writeCompressed(LitematicWriter.toNbt(new LitematicWriter.Schematic(FILE, "", "", BlueprintStates.of(built), 0)), file);
				} catch (IOException e) {
					throw new UncheckedIOException(e);
				}
			});

			world.getServer().runOnServer(server -> {
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				BlockPos pos = player.blockPosition().north(2);
				player.level().setBlockAndUpdate(pos, ModBlocks.DRAFTING_DESK.defaultBlockState());
				if (!(player.level().getBlockEntity(pos) instanceof DraftingDeskBlockEntity desk)) throw new AssertionError("no desk block entity");
				desk.open(player);
			});
			context.waitFor(c -> c.gui.screen() instanceof DraftingDeskScreen && c.player.containerMenu instanceof DeskMenu m && m.view() != null, 100);

			// 画面が届いた状態を反映して、ボタンが押せるようになるまで待つ
			String importText = net.minecraft.network.chat.Component.translatable("screen.ak_blueprints.desk.import").getString();
			context.waitFor(c -> find(c.gui.screen(), importText) != null, 100);
			// 「取り込む」で画面を開き、ファイルと小屋を選んで探す
			context.runOnClient(c -> press(c.gui.screen(), net.minecraft.network.chat.Component.translatable("screen.ak_blueprints.desk.import").getString()));
			context.waitFor(c -> c.gui.screen() instanceof ImportScreen, 20);
			context.runOnClient(c -> {
				ImportScreen screen = (ImportScreen) c.gui.screen();
				int index = -1;
				for (int i = 0; i < screen.files().size(); i++) if (screen.files().get(i).name().equals(FILE)) index = i;
				if (index < 0) throw new AssertionError("the file is not listed: " + screen.files());
				screen.choose(index, cottage);
				screen.pressStart();
				// 机が小屋でなければ、もう一度押す（種類を変える確かめ）
				if (!screen.busy()) screen.pressStart();
			});
			context.takeScreenshot("import_screen");
			context.waitFor(c -> c.gui.screen() instanceof DraftingDeskScreen, 2400);
			context.waitFor(c -> ((DeskMenu) c.player.containerMenu).view().origin(0) == Origin.IMPORTED, 100);
			context.runOnClient(c -> {
				DeskView v = ((DeskMenu) c.player.containerMenu).view();
				if (!v.kind().equals(cottage)) throw new AssertionError("kind: " + v.kind());
				if (v.generation() != 0 || v.parent() != null) throw new AssertionError("generation " + v.generation() + " parent " + v.parent());
				var spec = ClientDefinitions.current().paletteOrFallback(v.palette()).orElseThrow().specFor(ClientDefinitions.current().kind(cottage).orElseThrow().spec());
				Optional<Integer> similar = LitematicImport.similarity(spec.normalize(v.candidates().getFirst(), false));
				if (similar.isEmpty() || similar.get() < 90) throw new AssertionError("similarity: " + similar);
				// 雪原の組は、この家の材料がどれも並びの最初でタイガと同じなので、どちらでもよい（MaterialGuessTest）
				if (!v.palette().equals(taiga) && !v.palette().equals(Identifier.fromNamespaceAndPath("ak_blueprints", "snowy"))) throw new AssertionError("palette: " + v.palette());
			});
			// 画面のボタンの文字は次の tick で変わるので、1つ待ってから撮る
			context.waitTick();
			context.takeScreenshot("import_result");
		} finally {
			try {
				Files.deleteIfExists(context.computeOnClient(c -> LitematicImport.folder()).resolve(FILE + LitematicWriter.EXTENSION));
			} catch (IOException e) {
				// 消せなくてもテストは続ける
			}
		}
	}

	private static Button find(net.minecraft.client.gui.screens.Screen screen, String text) {
		if (screen == null) return null;
		return screen.children().stream()
				.filter(w -> w instanceof Button b && b.isVisible() && b.active && b.getMessage().getString().equals(text)).map(w -> (Button) w)
				.findFirst().orElse(null);
	}

	private static void press(net.minecraft.client.gui.screens.Screen screen, String text) {
		Button button = find(screen, text);
		if (button == null) throw new AssertionError("no button: " + text);
		button.onPress(new KeyEvent(InputConstants.KEY_RETURN, 0, 0, false));
	}
}
