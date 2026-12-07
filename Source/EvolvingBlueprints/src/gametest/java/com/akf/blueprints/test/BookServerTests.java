package com.akf.blueprints.test;

import com.akf.blueprints.block.DraftingDeskBlockEntity;
import com.akf.blueprints.book.BookService;
import com.akf.blueprints.config.ModConfig;
import com.akf.blueprints.data.SampleData;
import com.akf.blueprints.item.BlueprintComponent;
import com.akf.blueprints.item.BlueprintItem;
import com.akf.blueprints.loot.SampleBlueprintFunction;
import com.akf.blueprints.registry.ModBlocks;
import com.akf.blueprints.world.BlueprintBookData;
import com.akf.blueprints.world.ModAdvancements;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/** 段階7（見本・設計図帳・進捗）のサーバーのゲーム内テスト（T28）。 */
public class BookServerTests {
	private static final String SITE = "ak_blueprints_test:site";
	private static final BlockPos DESK = new BlockPos(2, 1, 2);

	private static ServerPlayer player(GameTestHelper helper, GameType mode) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(mode);
		BlockPos at = helper.absolutePos(new BlockPos(5, 1, 5));
		player.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
		return player;
	}

	private static boolean done(ServerPlayer player, String name) {
		Identifier id = com.akf.blueprints.AkBlueprints.id(name);
		AdvancementHolder holder = player.level().getServer().getAdvancements().get(id);
		if (holder == null) throw new AssertionError("advancement " + id + " is missing");
		return player.getAdvancements().getOrStartProgress(holder).isDone();
	}

	private static List<ItemStack> roll(GameTestHelper helper, ServerPlayer player) {
		LootTable table = helper.getLevel().getServer().reloadableRegistries().getLootTable(SampleBlueprintFunction.TABLES.getFirst());
		LootParams params = new LootParams.Builder(helper.getLevel()).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(helper.absolutePos(BlockPos.ZERO)))
				.withParameter(LootContextParams.THIS_ENTITY, player).create(LootContextParamSets.CHEST);
		return new ArrayList<>(table.getRandomItems(params));
	}

	/** T30：机のレシピは、製図台か本を持つと解禁される（レシピ本に出る）。 */
	@GameTest
	public void deskRecipeUnlock(GameTestHelper helper) {
		AdvancementHolder holder = helper.getLevel().getServer().getAdvancements().get(com.akf.blueprints.AkBlueprints.id("recipes/misc/drafting_desk"));
		helper.assertTrue(holder != null, "recipe advancement is missing");
		helper.assertTrue(holder.value().rewards().recipes().stream().anyMatch(k -> k.identifier().equals(com.akf.blueprints.AkBlueprints.id("drafting_desk"))),
				"recipe advancement does not unlock the desk");
		helper.assertTrue(helper.getLevel().getServer().getRecipeManager().byKey(holder.value().rewards().recipes().getFirst()).isPresent(), "desk recipe is missing");
		helper.succeed();
	}

	/** T28：見本が読み込まれ、村の家の宝箱に入る（確率 1）。0 なら入らない。見つけると進捗が付く。 */
	@GameTest
	public void samplesInChests(GameTestHelper helper) {
		helper.assertTrue(SampleData.current().size() >= 6, "samples were not loaded: " + SampleData.current().size());
		ServerPlayer player = player(helper, GameType.SURVIVAL);
		double old = ModConfig.get().sampleLootChance;
		try {
			ModConfig.get().sampleLootChance = 0;
			for (int i = 0; i < 10; i++) {
				helper.assertTrue(roll(helper, player).stream().noneMatch(s -> BlueprintItem.blueprint(s) != null), "sample with chance 0");
			}
			helper.assertTrue(!done(player, ModAdvancements.FOUND_SAMPLE), "found_sample without a sample");
			ModConfig.get().sampleLootChance = 1;
			BlueprintComponent bp = roll(helper, player).stream().map(BlueprintItem::blueprint).filter(b -> b != null).findFirst().orElse(null);
			helper.assertTrue(bp != null && bp.sample(), "no sample blueprint with chance 1");
			helper.assertTrue(done(player, ModAdvancements.FOUND_SAMPLE), "found_sample was not awarded");
		} finally {
			ModConfig.get().sampleLootChance = old;
		}
		helper.succeed();
	}

	/** T28：机で作ると設計図帳に残り、進捗が付く。お気に入りに入れる・外す・机のそばで設計図にする。 */
	@GameTest(structure = SITE, maxTicks = 100)
	public void bookFlow(GameTestHelper helper) {
		ServerPlayer player = player(helper, GameType.CREATIVE);
		BlueprintBookData data = BlueprintBookData.get(helper.getLevel().getServer());

		// 机で作る
		helper.setBlock(DESK, ModBlocks.DRAFTING_DESK);
		DraftingDeskBlockEntity desk = helper.getBlockEntity(DESK, DraftingDeskBlockEntity.class);
		desk.open(player);
		desk.act(player, "select", "", 0, 0, 0);
		desk.make(player, "Book test");
		player.closeContainer();
		helper.assertValueEqual(data.book(player.getUUID()).made().getFirst().name(), "Book test", "made record");
		helper.assertTrue(done(player, ModAdvancements.FIRST_BLUEPRINT), "first_blueprint was not awarded");

		// お気に入り：持っていなければ入らない
		player.getInventory().clearContent();
		BookService.act(player, "favorite_add", 0);
		helper.assertTrue(data.book(player.getUUID()).favorites().isEmpty(), "added without a blueprint");
		ItemStack made = BlueprintItem.create(new BlueprintComponent(1, Identifier.fromNamespaceAndPath("ak_blueprints", "cottage"),
				Identifier.fromNamespaceAndPath("ak_blueprints", "plains"), com.akf.blueprints.core.shared.gene.Genome.EMPTY.with("width", 7),
				new BlueprintComponent.SiteSize(9, 9, 12), "Fav", java.util.Optional.empty(), 2, List.of(), false));
		player.setItemInHand(InteractionHand.MAIN_HAND, made);
		BookService.act(player, "favorite_add", 0);
		BookService.act(player, "favorite_add", 0);
		helper.assertValueEqual(data.book(player.getUUID()).favorites().size(), 1, "favorites after adding twice");

		// 建てた設計図（R74）：持っている設計図を載せる。同じ物は数が増える。外せる
		BookService.act(player, "built_add", 0);
		BookService.act(player, "built_add", 0);
		helper.assertValueEqual(data.book(player.getUUID()).built().size(), 1, "built rows after adding twice");
		helper.assertValueEqual(data.book(player.getUUID()).built().getFirst().count(), 2, "built count after adding twice");
		BookService.act(player, "built_remove", 0);
		helper.assertTrue(data.book(player.getUUID()).built().isEmpty(), "built row was not removed");

		// 机のそばなら設計図にできる。机が無ければできない
		player.getInventory().clearContent();
		helper.assertTrue(BookService.nearDesk(player), "desk is not near");
		BookService.act(player, "favorite_make", 0);
		helper.assertTrue(BlueprintItem.blueprint(player.getInventory().getItem(0)) != null, "no blueprint from the favorite");
		player.getInventory().clearContent();
		helper.destroyBlock(DESK);
		BookService.act(player, "favorite_make", 0);
		helper.assertTrue(player.getInventory().isEmpty(), "made a blueprint away from a desk");

		BookService.act(player, "favorite_remove", 0);
		helper.assertTrue(data.book(player.getUUID()).favorites().isEmpty(), "favorite was not removed");
		helper.succeed();
	}
}
