package com.akf.blueprints.client;

import com.akf.blueprints.AkBlueprints;
import com.akf.blueprints.export.LitematicWriter;
import com.akf.blueprints.item.BlueprintComponent;
import com.akf.blueprints.item.BlueprintItem;
import com.akf.blueprints.world.BlueprintStates;
import com.akf.blueprints.world.BlueprintStructure;
import com.akf.blueprints.world.BuiltBlueprint;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;

/**
 * 設計図を手元で組み立てて、Litematica の設計図ファイルにする（design.md 2.10、R33）。サーバーへの問い合わせは要らない。
 * 書く場所は {@code .minecraft/schematics/ak_blueprints/}。紙は使わない。
 * <p>同じ所に、バニラの構造物ファイル（{@code .nbt}。北向き＝正面が北）も書く（I22、2026-12-20）。シングルプレイなら、そのワールドの構造物
 * （{@code ak_blueprints:<種類>_<番号>}）にも入れ、ストラクチャーブロックですぐ読み込めるようにする。
 */
public final class LitematicExport {
	private LitematicExport() {
	}

	/** 書き出すフォルダ。 */
	public static Path folder(Minecraft mc) {
		return mc.gameDirectory.toPath().resolve("schematics").resolve(AkBlueprints.MOD_ID);
	}

	/** 書き出す。種類が無ければ空。 */
	public static Optional<Path> export(Minecraft mc, BlueprintComponent bp) throws IOException {
		Optional<BuiltBlueprint> built = BuiltBlueprint.build(bp, ClientDefinitions.current());
		if (built.isEmpty()) return Optional.empty();
		String name = BlueprintItem.displayName(bp).getString();
		String author = bp.author().map(BlueprintComponent.Author::name).orElse("");
		String description = Component.translatable("message.ak_blueprints.export.description", BlueprintItem.kindName(bp.kind()), bp.generation()).getString();
		LitematicWriter.Schematic s = new LitematicWriter.Schematic(name, author, description, BlueprintStates.of(built.get()), System.currentTimeMillis());
		return Optional.of(LitematicWriter.write(folder(mc), s));
	}

	/** 構造物ファイル（{@code .nbt}）を書く。書いたファイルの場所を返す。 */
	static Path writeStructure(Path dir, String name, CompoundTag nbt) throws IOException {
		Files.createDirectories(dir);
		String base = LitematicWriter.fileName(name);
		Path path = dir.resolve(base + ".nbt");
		for (int n = 2; Files.exists(path); n++) path = dir.resolve(base + "_" + n + ".nbt");
		NbtIo.writeCompressed(nbt, path);
		return path;
	}

	/** シングルプレイのワールドの構造物に入れる（サーバーの中で書く）。入れた名前を返す（シングルプレイでなければ空）。 */
	static Optional<Identifier> storeInWorld(Minecraft mc, BlueprintComponent bp, CompoundTag nbt) {
		MinecraftServer server = mc.getSingleplayerServer();
		if (server == null) return Optional.empty();
		StructureTemplateManager manager = server.getStructureTemplateManager();
		String kind = bp.kind().getPath().replaceAll("[^a-z0-9_]", "_");
		Identifier id = null;
		for (int n = 1; n < 10_000 && id == null; n++) {
			Identifier candidate = Identifier.fromNamespaceAndPath(AkBlueprints.MOD_ID, kind + "_" + n);
			if (!Files.exists(manager.worldTemplates().createAndValidatePathToStructure(candidate, StructureTemplateManager.WORLD_STRUCTURE_LISTER))) id = candidate;
		}
		if (id == null) return Optional.empty();
		Identifier stored = id;
		server.execute(() -> {
			StructureTemplate template = StructureTemplate.load(server.registryAccess().lookupOrThrow(Registries.BLOCK), nbt);
			manager.store(stored, template);
			if (!manager.save(stored)) AkBlueprints.LOGGER.warn("Could not save the structure {}", stored);
		});
		return Optional.of(stored);
	}

	/** 構造物ファイルも書き、チャットに出す（失敗しても .litematic の書き出しは成功のまま）。 */
	private static void reportStructure(Minecraft mc, BlueprintComponent bp, Path folder) {
		try {
			Optional<BuiltBlueprint> built = BuiltBlueprint.build(bp, ClientDefinitions.current());
			if (built.isEmpty()) return;
			CompoundTag nbt = BlueprintStructure.toNbt(built.get());
			Path path = writeStructure(folder, BlueprintItem.displayName(bp).getString(), nbt);
			Component file = Component.literal(path.getFileName().toString()).withStyle(style -> style.withUnderlined(true)
					.withClickEvent(new ClickEvent.OpenFile(folder.toAbsolutePath().toString()))
					.withHoverEvent(new HoverEvent.ShowText(Component.translatable("message.ak_blueprints.export.open_folder"))));
			Optional<Identifier> id = storeInWorld(mc, bp, nbt);
			mc.player.sendSystemMessage(id.isPresent()
					? Component.translatable("message.ak_blueprints.export.structure_world", file, Component.literal(id.get().toString()).withStyle(ChatFormatting.YELLOW))
					: Component.translatable("message.ak_blueprints.export.structure", file));
		} catch (IOException | RuntimeException e) {
			AkBlueprints.LOGGER.warn("Could not export a blueprint to .nbt", e);
			mc.player.sendSystemMessage(Component.translatable("message.ak_blueprints.export.failed", String.valueOf(e.getMessage())).withStyle(ChatFormatting.RED));
		}
	}

	/** 書き出して、結果をチャットに出す（ファイル名を押すとフォルダが開く）。 */
	public static Optional<Path> exportAndReport(BlueprintComponent bp) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return Optional.empty();
		try {
			Optional<Path> path = export(mc, bp);
			if (path.isEmpty()) {
				mc.player.sendSystemMessage(Component.translatable("message.ak_blueprints.export.unknown_kind").withStyle(ChatFormatting.RED));
				return Optional.empty();
			}
			Path folder = folder(mc);
			Component file = Component.literal(path.get().getFileName().toString()).withStyle(style -> style.withUnderlined(true)
					.withClickEvent(new ClickEvent.OpenFile(folder.toAbsolutePath().toString()))
					.withHoverEvent(new HoverEvent.ShowText(Component.translatable("message.ak_blueprints.export.open_folder"))));
			mc.player.sendSystemMessage(Component.translatable("message.ak_blueprints.export.done", file));
			reportStructure(mc, bp, folder);
			return path;
		} catch (IOException | RuntimeException e) {
			AkBlueprints.LOGGER.warn("Could not export a blueprint to .litematic", e);
			mc.player.sendSystemMessage(Component.translatable("message.ak_blueprints.export.failed", String.valueOf(e.getMessage())).withStyle(ChatFormatting.RED));
			return Optional.empty();
		}
	}
}
