package com.akf.blueprints.test;

import com.akf.blueprints.client.ClientDefinitions;
import com.akf.blueprints.client.LitematicExport;
import com.akf.blueprints.core.export.PackedIndexArray;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.data.Definitions;
import com.akf.blueprints.data.KindDef;
import com.akf.blueprints.data.PaletteDef;
import com.akf.blueprints.item.BlueprintComponent;
import com.akf.blueprints.item.BlueprintItem;
import com.akf.blueprints.world.BlueprintStates;
import com.akf.blueprints.world.BuiltBlueprint;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.SplittableRandom;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.state.BlockState;

/**
 * T19：手に持った設計図を {@code /ak_blueprints_client export} で書き出すと、{@code schematics/ak_blueprints/} にファイルができ、
 * 読み直した NBT の大きさ・ブロックの並びが組み立ての結果と合う。同じ名前で2回書くと上書きしない。
 * Litematica が入っていれば（{@code -Plitematica}）、Litematica 自身で読み、同じブロックが並ぶことも確かめる。
 */
public class ExportClientGameTest implements FabricClientGameTest {
	private static final String NAME = "Export test";

	@Override
	public void runTest(ClientGameTestContext context) {
		if (PostScreenshots.ENABLED) return;
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			Path folder = context.computeOnClient(LitematicExport::folder);
			deleteAll(folder);
			world.getServer().runOnServer(server -> {
				Definitions defs = Definitions.current();
				KindDef kind = defs.kind(Identifier.fromNamespaceAndPath("ak_blueprints", "cottage")).orElseThrow();
				PaletteDef palette = defs.palette(Identifier.fromNamespaceAndPath("ak_blueprints", "taiga")).orElseThrow();
				Genome genome = palette.specFor(kind.spec()).random(new SplittableRandom(19));
				BlueprintComponent bp = new BlueprintComponent(1, kind.id(), palette.id(), genome, new BlueprintComponent.SiteSize(11, 9, 14), NAME,
						Optional.empty(), 4, List.of(), false);
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				player.setItemInHand(InteractionHand.MAIN_HAND, BlueprintItem.create(bp));
			});
			context.waitTicks(5);

			// コマンドで2回書き出す
			Path first = folder.resolve(NAME + ".litematic");
			Path second = folder.resolve(NAME + "_2.litematic");
			context.runOnClient(c -> c.player.connection.sendCommand("ak_blueprints_client export"));
			context.waitFor(c -> Files.exists(first), 100);
			context.runOnClient(c -> c.player.connection.sendCommand("ak_blueprints_client export"));
			context.waitFor(c -> Files.exists(second), 100);

			context.runOnClient(c -> {
				BlueprintComponent bp = BlueprintItem.blueprint(c.player.getMainHandItem());
				if (bp == null) throw new AssertionError("no blueprint in hand on the client");
				BlueprintStates expected = BlueprintStates.of(BuiltBlueprint.build(bp, ClientDefinitions.current()).orElseThrow());
				checkNbt(first, expected);
				if (FabricLoader.getInstance().isModLoaded("litematica")) checkWithLitematica(first, expected);
			});
		}
	}

	private static void checkNbt(Path file, BlueprintStates expected) {
		CompoundTag root;
		try {
			root = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		CompoundTag region = root.getCompoundOrEmpty("Regions").getCompoundOrEmpty(NAME);
		CompoundTag size = region.getCompoundOrEmpty("Size");
		if (size.getIntOr("x", 0) != expected.width() || size.getIntOr("y", 0) != expected.height() || size.getIntOr("z", 0) != expected.depth()) {
			throw new AssertionError("size " + size + " is not " + expected.width() + "x" + expected.height() + "x" + expected.depth());
		}
		ListTag paletteTag = region.getListOrEmpty("BlockStatePalette");
		BlockState[] palette = new BlockState[paletteTag.size()];
		for (int i = 0; i < palette.length; i++) palette[i] = NbtUtils.readBlockState(BuiltInRegistries.BLOCK, paletteTag.getCompoundOrEmpty(i));
		int bits = PackedIndexArray.bitsFor(palette.length);
		long[] packed = region.getLongArray("BlockStates").orElseThrow();
		forEach(expected, (x, y, z, state) -> {
			BlockState actual = palette[PackedIndexArray.get(packed, bits, expected.index(x, y, z))];
			if (!same(state, actual)) throw new AssertionError("NBT block at " + x + "," + y + "," + z + ": " + actual + " is not " + state);
		});
	}

	/** Litematica の {@code LitematicaSchematic.createFromFile} で読み、領域のブロックを比べる（Litematica のクラスは名前で呼ぶ）。 */
	private static void checkWithLitematica(Path file, BlueprintStates expected) {
		try {
			Class<?> schematicClass = Class.forName("fi.dy.masa.litematica.schematic.LitematicaSchematic");
			Method create = schematicClass.getMethod("createFromFile", Path.class, String.class);
			Object schematic = create.invoke(null, file.getParent(), file.getFileName().toString());
			if (schematic == null) throw new AssertionError("Litematica could not read " + file);
			Object container = schematicClass.getMethod("getSubRegionContainer", String.class).invoke(schematic, NAME);
			if (container == null) throw new AssertionError("Litematica found no region " + NAME);
			Method get = container.getClass().getMethod("get", int.class, int.class, int.class);
			forEach(expected, (x, y, z, state) -> {
				try {
					BlockState actual = (BlockState) get.invoke(container, x, y, z);
					if (!same(state, actual)) throw new AssertionError("Litematica block at " + x + "," + y + "," + z + ": " + actual + " is not " + state);
				} catch (ReflectiveOperationException e) {
					throw new AssertionError(e);
				}
			});
			System.out.println("[ak_blueprints] T19: Litematica read the exported file and every block matched");
		} catch (ReflectiveOperationException e) {
			throw new AssertionError("Litematica API changed", e);
		}
	}

	private static boolean same(BlockState expected, BlockState actual) {
		return expected.isAir() ? actual.isAir() : expected.equals(actual);
	}

	private interface CellCheck {
		void accept(int x, int y, int z, BlockState state);
	}

	private static void forEach(BlueprintStates st, CellCheck check) {
		for (int y = 0; y < st.height(); y++) {
			for (int z = 0; z < st.depth(); z++) {
				for (int x = 0; x < st.width(); x++) check.accept(x, y, z, st.get(x, y, z));
			}
		}
	}

	private static void deleteAll(Path folder) {
		if (!Files.isDirectory(folder)) return;
		try (Stream<Path> files = Files.walk(folder)) {
			for (Path p : files.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
