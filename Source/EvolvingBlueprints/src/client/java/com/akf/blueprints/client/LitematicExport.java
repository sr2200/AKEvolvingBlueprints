package com.akf.blueprints.client;

import com.akf.blueprints.AkBlueprints;
import com.akf.blueprints.export.LitematicWriter;
import com.akf.blueprints.item.BlueprintComponent;
import com.akf.blueprints.item.BlueprintItem;
import com.akf.blueprints.world.BlueprintStates;
import com.akf.blueprints.world.BuiltBlueprint;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;

/**
 * 設計図を手元で組み立てて、Litematica の設計図ファイルにする（design.md 2.10、R33）。サーバーへの問い合わせは要らない。
 * 書く場所は {@code .minecraft/schematics/ak_blueprints/}。紙は使わない。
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
			return path;
		} catch (IOException | RuntimeException e) {
			AkBlueprints.LOGGER.warn("Could not export a blueprint to .litematic", e);
			mc.player.sendSystemMessage(Component.translatable("message.ak_blueprints.export.failed", String.valueOf(e.getMessage())).withStyle(ChatFormatting.RED));
			return Optional.empty();
		}
	}
}
