package com.akf.blueprints.command;

import com.akf.blueprints.book.BookService;
import com.akf.blueprints.core.layout.BuildingChecks;
import com.akf.blueprints.core.layout.Layout;
import com.akf.blueprints.core.shared.fix.Problem;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.data.Definitions;
import com.akf.blueprints.data.KindDef;
import com.akf.blueprints.data.PaletteDef;
import com.akf.blueprints.item.BlueprintComponent;
import com.akf.blueprints.item.BlueprintItem;
import com.akf.blueprints.world.BlueprintPlacer;
import com.akf.blueprints.world.BuiltBlueprint;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.arguments.LongArgument;
import net.minecraft.commands.arguments.StringArgument;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.List;
import java.util.Optional;
import java.util.SplittableRandom;
import java.util.stream.Collectors;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

/**
 * {@code /ak_blueprints}（design.md 3.4）。試す用・ゲーム内テスト用。
 *
 * <pre>
 *   /ak_blueprints give &lt;種類&gt; [乱数の種]    野生の案の設計図をもらう（材料の組は、いる所のバイオームで選ぶ）
 *   /ak_blueprints build &lt;座標&gt; [向き]      手に持った設計図を一度に建てる（座標は敷地の北西の角・地面の高さ、向きは正面の方角）
 *   /ak_blueprints check                     手に持った設計図を組み立てて、確かめの結果を出す
 * </pre>
 */
public final class BlueprintsCommand {
	private static final List<String> FACINGS = List.of("south", "west", "north", "east");

	private BlueprintsCommand() {
	}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("ak_blueprints")
				.then(Commands.literal("book")
						.executes(c -> book(c, c.getSource().getPlayerOrException()))
						.then(Commands.argument("player", EntityArgument.player())
								.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
								.executes(c -> book(c, EntityArgument.getPlayer(c, "player")))))
				.then(Commands.literal("give")
						.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
						.then(Commands.argument("kind", IdentifierArgument.id())
								.suggests(SuggestionProviders.serverOnly((server, c, b) -> SuggestionContext.suggestResource(Definitions.current().kinds().stream().map(KindDef::id), b)))
								.executes(c -> give(c, Optional.empty()))
								.then(Commands.argument("seed", LongArgument.longArg())
										.executes(c -> give(c, Optional.of(LongArgument.getLong(c, "seed")))))))
				.then(Commands.literal("build")
						.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
						.then(Commands.argument("pos", BlockPosArgument.blockPos())
								.executes(c -> build(c, "south"))
								.then(Commands.argument("facing", StringArgument.word())
										.suggests(SuggestionProviders.serverOnly((server, c, b) -> SuggestionContext.suggest(FACINGS, b)))
										.executes(c -> build(c, StringArgument.getString(c, "facing"))))))
				.then(Commands.literal("check")
						.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
						.executes(BlueprintsCommand::check)));
	}

	/** 設計図帳を開く（ほかの人の設計図帳は見るだけ）。 */
	private static int book(CommandContext<CommandSourceStack> c, ServerPlayer target) throws CommandSyntaxException {
		ServerPlayer viewer = c.getSource().getPlayerOrException();
		BookService.send(viewer, target.getUUID(), target.getPlainTextName(), true, null);
		return 1;
	}

	private static int give(CommandContext<CommandSourceStack> c, Optional<Long> seedArg) throws CommandSyntaxException {
		ServerPlayer player = c.getSource().getPlayerOrException();
		Identifier kindId = IdentifierArgument.getId(c, "kind");
		Definitions defs = Definitions.current();
		Optional<KindDef> kind = defs.kind(kindId);
		if (kind.isEmpty()) {
			c.getSource().sendFailure(Component.translatable("command.ak_blueprints.unknown_kind", kindId.toString()));
			return 0;
		}
		Optional<PaletteDef> palette = defs.paletteFor(player.level().getBiome(player.blockPosition()));
		if (palette.isEmpty()) {
			c.getSource().sendFailure(Component.translatable("command.ak_blueprints.no_palette"));
			return 0;
		}
		long seed = seedArg.orElseGet(() -> player.getRandom().nextLong());
		Genome genome = palette.get().specFor(kind.get().spec()).random(new SplittableRandom(seed));
		BlueprintComponent bp = BlueprintComponent.of(kind.get().id(), palette.get().id(), genome, kind.get().defaultSite(),
				new BlueprintComponent.Author(player.getUUID(), player.getPlainTextName()), 0);
		ItemStack stack = BlueprintItem.create(bp);
		Component name = stack.getHoverName();
		if (!player.getInventory().add(stack) && !stack.isEmpty()) Block.popResource(player.level(), player.blockPosition(), stack);
		c.getSource().sendSuccess(() -> Component.translatable("command.ak_blueprints.give.done", name, BlueprintItem.paletteName(bp.palette()), seed), true);
		return 1;
	}

	private static int build(CommandContext<CommandSourceStack> c, String facingName) throws CommandSyntaxException {
		Direction front = facing(facingName);
		if (front == null) {
			c.getSource().sendFailure(Component.translatable("command.ak_blueprints.bad_facing", facingName));
			return 0;
		}
		BlockPos origin = BlockPosArgument.getLoadedBlockPos(c, "pos");
		Optional<BuiltBlueprint> built = held(c);
		if (built.isEmpty()) return 0;
		BlueprintPlacer.Placed placed = BlueprintPlacer.place(c.getSource().getLevel(), origin, built.get(), BlueprintPlacer.rotationFor(front));
		c.getSource().sendSuccess(() -> Component.translatable("command.ak_blueprints.build.done", placed.blocks(), placed.width(), placed.depth(), placed.height()), true);
		return placed.blocks();
	}

	private static int check(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		Optional<BuiltBlueprint> built = held(c);
		if (built.isEmpty()) return 0;
		BuiltBlueprint b = built.get();
		Layout layout = b.layout();
		CommandSourceStack source = c.getSource();
		source.sendSuccess(() -> Component.translatable("command.ak_blueprints.check.size", b.site().width(), b.site().depth(), b.site().height(),
				BlueprintItem.kindName(b.kind().id()), BlueprintItem.paletteName(b.palette().id())), false);
		source.sendSuccess(() -> layout.fixes().isEmpty()
				? Component.translatable("command.ak_blueprints.check.no_fixes")
				: Component.translatable("command.ak_blueprints.check.fixes", String.join(", ", layout.fixes())), false);
		List<Problem> problems = BuildingChecks.of(layout).check(layout.grid());
		if (problems.isEmpty()) {
			source.sendSuccess(() -> Component.translatable("command.ak_blueprints.check.ok").withStyle(ChatFormatting.GREEN), false);
		} else {
			source.sendSuccess(() -> Component.translatable("command.ak_blueprints.check.problems", problems.size()).withStyle(ChatFormatting.RED), false);
			problems.stream().limit(10).forEach(p -> source.sendSuccess(() -> Component.literal(" - " + p), false));
		}
		String materials = b.requiredMaterials().entrySet().stream().limit(5)
				.map(e -> e.getKey() + " ×" + e.getValue()).collect(Collectors.joining(", "));
		source.sendSuccess(() -> Component.translatable("command.ak_blueprints.check.materials", materials), false);
		return problems.isEmpty() ? 1 : 0;
	}

	/** 利き手の設計図を組み立てる。無い・種類が無い時は、知らせて空を返す。 */
	private static Optional<BuiltBlueprint> held(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		ServerPlayer player = c.getSource().getPlayerOrException();
		BlueprintComponent bp = BlueprintItem.blueprint(player.getMainHandItem());
		if (bp == null) {
			c.getSource().sendFailure(Component.translatable("command.ak_blueprints.no_blueprint"));
			return Optional.empty();
		}
		Optional<BuiltBlueprint> built = BuiltBlueprint.build(bp, Definitions.current());
		if (built.isEmpty()) c.getSource().sendFailure(Component.translatable("command.ak_blueprints.unknown_kind", bp.kind().toString()));
		return built;
	}

	private static Direction facing(String name) {
		return switch (name) {
			case "south" -> Direction.SOUTH;
			case "west" -> Direction.WEST;
			case "north" -> Direction.NORTH;
			case "east" -> Direction.EAST;
			default -> null;
		};
	}
}
