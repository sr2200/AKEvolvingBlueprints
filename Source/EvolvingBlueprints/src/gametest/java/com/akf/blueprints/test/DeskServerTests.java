package com.akf.blueprints.test;

import com.akf.blueprints.block.DraftingDeskBlockEntity;
import com.akf.blueprints.desk.DeskRules;
import com.akf.blueprints.desk.DeskState;
import com.akf.blueprints.item.BlueprintComponent;
import com.akf.blueprints.item.BlueprintItem;
import com.akf.blueprints.menu.DeskMenu;
import com.akf.blueprints.net.DeskImportC2S;
import com.akf.blueprints.recipe.BlueprintCopyRecipe;
import com.akf.blueprints.registry.ModBlocks;
import com.akf.blueprints.registry.ModItems;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;

/**
 * 段階5（設計図の机）のサーバーのゲーム内テスト。
 * 場所は {@code ak_blueprints_test:site}。机は場所の角の1つ上（相対座標 1, 1, 1）に置く。
 */
public class DeskServerTests {
	private static final String SITE = "ak_blueprints_test:site";
	private static final BlockPos DESK = new BlockPos(1, 1, 1);

	private static ServerPlayer player(GameTestHelper helper, GameType mode) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(mode);
		BlockPos at = helper.absolutePos(DESK.east(2));
		player.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
		return player;
	}

	private static int paper(ServerPlayer player) {
		int n = 0;
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			ItemStack s = player.getInventory().getItem(i);
			if (s.is(Items.PAPER)) n += s.getCount();
		}
		return n;
	}

	private static BlueprintComponent firstBlueprint(ServerPlayer player) {
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			BlueprintComponent bp = BlueprintItem.blueprint(player.getInventory().getItem(i));
			if (bp != null) return bp;
		}
		return null;
	}

	/** T13：置く → 開く → 次の世代へ → 戻る → 設計図にする。紙が減り、設計図が手に入る。 */
	@GameTest(structure = SITE, maxTicks = 100)
	public void deskFlow(GameTestHelper helper) {
		helper.setBlock(DESK, ModBlocks.DRAFTING_DESK);
		DraftingDeskBlockEntity desk = helper.getBlockEntity(DESK, DraftingDeskBlockEntity.class);
		ServerPlayer player = player(helper, GameType.SURVIVAL);
		player.getInventory().add(new ItemStack(Items.PAPER, 3));

		desk.open(player);
		helper.assertTrue(player.containerMenu instanceof DeskMenu, "desk menu is not open");
		int id = player.containerMenu.containerId;
		helper.assertTrue(DeskMenu.openDesk(player, id) == desk, "openDesk does not find the desk");
		helper.assertTrue(DeskMenu.openDesk(player, id + 1) == null, "a wrong menu number is accepted");
		DeskState state = desk.state();
		helper.assertTrue(state.started(), "first generation was not made");
		helper.assertValueEqual(state.current().candidates().size(), DeskRules.settings().count(), "candidates");

		// 次の世代へ・戻る
		var first = state.current().candidates();
		desk.act(player, "select", "", 2, 0, 0);
		desk.act(player, "next", "", 0, 0, 0);
		helper.assertValueEqual(state.current().generation(), 1, "generation after next");
		helper.assertValueEqual(state.current().candidates().getFirst(), first.get(2), "the picked design stays first");
		desk.act(player, "back", "", 0, 0, 0);
		helper.assertValueEqual(state.current().candidates(), first, "back returns to the previous designs");

		// 設計図にする（紙 1）
		desk.make(player, 2, "Test house"); // 戻った後の世代の3枠目（評価は見ない。R81）
		helper.assertValueEqual(paper(player), 3 - DeskRules.paperCost(), "paper after making");
		BlueprintComponent bp = firstBlueprint(player);
		helper.assertTrue(bp != null, "no blueprint was given");
		helper.assertValueEqual(bp.genes(), first.get(2), "blueprint genes");
		helper.assertValueEqual(bp.name(), "Test house", "blueprint name");

		// 紙が無ければ作れない
		player.getInventory().clearContent();
		desk.make(player, 0, "");
		helper.assertTrue(firstBlueprint(player) == null, "made a blueprint without paper");

		// 保存して読み直しても同じ
		var saved = state.save().orElseThrow();
		DeskState copy = new DeskState();
		copy.load(saved);
		helper.assertValueEqual(copy.current(), state.current(), "saved desk");

		player.closeContainer();
		helper.succeed();
	}

	/**
	 * T109：取り込んだ案を入れる（{@code DeskImportC2S}、design.md 2.29）。開いていない机・違うメニューの番号は効かない。
	 * 範囲の外の遺伝子・敷地は収め、生まれは「取り込み」、世代は 0、紙は要らない。
	 */
	@GameTest(structure = SITE, maxTicks = 100)
	public void deskImportClamps(GameTestHelper helper) {
		helper.setBlock(DESK, ModBlocks.DRAFTING_DESK);
		DraftingDeskBlockEntity desk = helper.getBlockEntity(DESK, DraftingDeskBlockEntity.class);
		ServerPlayer player = player(helper, GameType.SURVIVAL);
		desk.open(player);
		int id = player.containerMenu.containerId;
		DeskState state = desk.state();
		var kind = state.current().kind();
		var palette = state.current().palette();
		var wild = com.akf.blueprints.core.shared.gene.Genome.of(java.util.Map.of("width", 9999, "floors", -9));
		// 違うメニューの番号は効かない
		new DeskImportC2S(id + 1, kind, palette, 9, 9, 12, java.util.List.of(wild), java.util.List.of(50), "x").handle(player);
		helper.assertTrue(state.current().origin(0) != com.akf.blueprints.core.evolve.Origin.IMPORTED, "imported through a wrong menu");
		new DeskImportC2S(id, kind, palette, 9999, 1, 9999, java.util.List.of(wild), java.util.List.of(50), "my house").handle(player);
		helper.assertValueEqual(state.current().origin(0), com.akf.blueprints.core.evolve.Origin.IMPORTED, "origin");
		helper.assertValueEqual(state.current().generation(), 0, "generation");
		var spec = com.akf.blueprints.data.Definitions.current().palette(palette).orElseThrow()
				.specFor(com.akf.blueprints.data.Definitions.current().kind(kind).orElseThrow().spec());
		helper.assertValueEqual(state.current().candidates().getFirst().get("width", 0), spec.gene("width").orElseThrow().max(), "width is clamped");
		var max = DeskRules.maxSite(com.akf.blueprints.data.Definitions.current().kind(kind).orElseThrow());
		helper.assertTrue(state.site().width() <= max.width() && state.site().height() <= max.height(), "site is clamped");
		helper.assertValueEqual(paper(player), 0, "paper");
		player.closeContainer();
		// 閉じた後は効かない
		var before = state.current();
		new DeskImportC2S(id, kind, palette, 9, 9, 12, java.util.List.of(spec.defaults()), java.util.List.of(90), "late").handle(player);
		helper.assertValueEqual(state.current(), before, "imported after closing");
		helper.succeed();
	}

	/** T13：枠に設計図を入れて親にする。机を壊すと枠の設計図が落ちる。 */
	@GameTest(structure = SITE, maxTicks = 100)
	public void deskInput(GameTestHelper helper) {
		helper.setBlock(DESK, ModBlocks.DRAFTING_DESK);
		DraftingDeskBlockEntity desk = helper.getBlockEntity(DESK, DraftingDeskBlockEntity.class);
		ServerPlayer player = player(helper, GameType.CREATIVE);
		desk.open(player);
		desk.make(player, 0, "Parent");
		BlueprintComponent parent = firstBlueprint(player);
		helper.assertTrue(parent != null, "creative player could not make a blueprint");

		ItemStack old = desk.insert(BlueprintItem.create(parent));
		helper.assertTrue(old.isEmpty(), "slot was not empty");
		desk.act(player, "select", "", DeskRules.INPUT_SLOT, 0, 0);
		desk.act(player, "next", "", 0, 0, 0);
		helper.assertValueEqual(desk.state().current().candidates().getFirst(), parent.genes(), "the blueprint in the slot stays first");
		helper.assertValueEqual(desk.state().lineage().getFirst().name(), "Parent", "lineage");

		player.closeContainer();
		helper.destroyBlock(DESK);
		helper.assertItemEntityPresent(ModItems.BLUEPRINT);
		helper.succeed();
	}

	/** T13：まだ開いていない机も、使った机も、読み直した時に警告が出ない。使った机の記録は残り、記録が壊れていれば警告が出る。 */
	@GameTest(structure = SITE, maxTicks = 100)
	public void deskReload(GameTestHelper helper) {
		helper.setBlock(DESK, ModBlocks.DRAFTING_DESK);
		DraftingDeskBlockEntity desk = helper.getBlockEntity(DESK, DraftingDeskBlockEntity.class);
		var registries = helper.getLevel().registryAccess();
		helper.assertValueEqual(reload(helper, desk, desk.saveWithFullMetadata(registries)), "", "problems of an unused desk");
		helper.assertFalse(desk.state().started(), "an unused desk was started by loading");

		desk.ensureStarted();
		CompoundTag used = desk.saveWithFullMetadata(registries);
		helper.setBlock(DESK, Blocks.AIR);
		helper.setBlock(DESK, ModBlocks.DRAFTING_DESK);
		DraftingDeskBlockEntity again = helper.getBlockEntity(DESK, DraftingDeskBlockEntity.class);
		helper.assertValueEqual(reload(helper, again, used), "", "problems of a used desk");
		helper.assertValueEqual(again.state().current(), desk.state().current(), "generation after loading");

		CompoundTag broken = used.copy();
		broken.remove("site_limit");
		helper.assertFalse(reload(helper, again, broken).isEmpty(), "a broken record is not reported");
		helper.succeed();
	}

	/** 机に保存データを読ませ、その時の警告の文を返す（無ければ空）。 */
	private static String reload(GameTestHelper helper, DraftingDeskBlockEntity desk, CompoundTag tag) {
		ProblemReporter.Collector problems = new ProblemReporter.Collector();
		desk.loadWithComponents(TagValueInput.create(problems, helper.getLevel().registryAccess(), tag));
		return problems.getReport();
	}

	/** T24：設計図の写し（R17）。設計図 1 ＋ 紙 1 → 同じ設計図。元は作業台に残る。 */
	@GameTest
	public void blueprintCopyRecipe(GameTestHelper helper) {
		BlueprintComponent bp = BlueprintComponent.of(com.akf.blueprints.AkBlueprints.id("cottage"), com.akf.blueprints.AkBlueprints.id("plains"),
				com.akf.blueprints.core.shared.gene.Genome.EMPTY.with("width", 7), new com.akf.blueprints.core.layout.Site(9, 9, 12), null, 3).withName("Home");
		ItemStack blueprint = BlueprintItem.create(bp);
		BlueprintCopyRecipe r = BlueprintCopyRecipe.INSTANCE;
		CraftingInput in = input(blueprint.copy(), new ItemStack(Items.PAPER), ItemStack.EMPTY);
		helper.assertTrue(r.matches(in, helper.getLevel()), "blueprint + paper does not match");
		ItemStack out = r.assemble(in);
		helper.assertValueEqual(BlueprintItem.blueprint(out), bp, "copy");
		int kept = 0;
		for (ItemStack s : r.getRemainingItems(in)) {
			if (s.isEmpty()) continue;
			kept++;
			helper.assertValueEqual(BlueprintItem.blueprint(s), bp, "original");
		}
		helper.assertValueEqual(kept, 1, "originals left");
		helper.assertFalse(r.matches(input(blueprint.copy(), ItemStack.EMPTY, ItemStack.EMPTY), helper.getLevel()), "no paper");
		helper.assertFalse(r.matches(input(blueprint.copy(), new ItemStack(Items.PAPER), new ItemStack(Items.PAPER)), helper.getLevel()), "two papers");
		helper.assertFalse(r.matches(input(blueprint.copy(), blueprint.copy(), new ItemStack(Items.PAPER)), helper.getLevel()), "two blueprints");
		helper.assertFalse(r.matches(input(new ItemStack(ModItems.BLUEPRINT), new ItemStack(Items.PAPER), ItemStack.EMPTY), helper.getLevel()), "blank");
		helper.assertFalse(r.matches(input(blueprint.copy(), new ItemStack(Items.PAPER), new ItemStack(Items.STICK)), helper.getLevel()), "stick");
		helper.succeed();
	}

	private static CraftingInput input(ItemStack a, ItemStack b, ItemStack c) {
		NonNullList<ItemStack> list = NonNullList.withSize(9, ItemStack.EMPTY);
		list.set(0, a);
		list.set(4, b);
		list.set(8, c);
		return CraftingInput.of(3, 3, list);
	}
}
