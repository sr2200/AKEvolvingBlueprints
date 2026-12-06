package com.akf.blueprints.block;

import com.akf.blueprints.core.evolve.Change;
import com.akf.blueprints.core.layout.Site;
import com.akf.blueprints.data.Definitions;
import com.akf.blueprints.data.KindDef;
import com.akf.blueprints.data.PaletteDef;
import com.akf.blueprints.desk.DeskRules;
import com.akf.blueprints.desk.DeskState;
import com.akf.blueprints.desk.DeskState.Notice;
import com.akf.blueprints.desk.DeskView;
import com.akf.blueprints.item.BlueprintComponent;
import com.akf.blueprints.item.BlueprintItem;
import com.akf.blueprints.menu.DeskMenu;
import com.akf.blueprints.net.DeskStateS2C;
import com.akf.blueprints.registry.ModBlockEntities;
import com.akf.blueprints.world.BlueprintBookData;
import com.akf.blueprints.world.ModAdvancements;
import java.util.List;
import java.util.Optional;
import java.util.SplittableRandom;
import java.util.UUID;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * 設計図の机のブロックエンティティ（design.md 2.6・6.2）。机の記録（{@link DeskState}）と、枠に入れた設計図を持つ。
 * 画面からの操作を受けて記録を変え、開いている人に状態（{@link DeskStateS2C}）を送る。
 */
public class DraftingDeskBlockEntity extends BlockEntity implements ExtendedMenuProvider<BlockPos> {
	private final DeskState state = new DeskState();
	private ItemStack input = ItemStack.EMPTY;
	/** 使っている人（保存しない。Q14：1人ずつ）。 */
	private @Nullable UUID user;

	public DraftingDeskBlockEntity(BlockPos pos, BlockState blockState) {
		super(ModBlockEntities.DRAFTING_DESK, pos, blockState);
	}

	public DeskState state() {
		return state;
	}

	public ItemStack input() {
		return input;
	}

	// ---- 開く・閉じる ----

	/** ほかの人が使っていなければ true。使っていれば、その人の名前を知らせる。 */
	public boolean canUse(ServerPlayer player) {
		if (user == null || user.equals(player.getUUID()) || level == null || level.getServer() == null) return true;
		ServerPlayer other = level.getServer().getPlayerList().getPlayer(user);
		if (other != null && other.containerMenu instanceof DeskMenu menu && menu.pos().equals(worldPosition) && menu.stillValid(other)) {
			player.sendOverlayMessage(Component.translatable("screen.ak_blueprints.desk.busy", other.getDisplayName()));
			return false;
		}
		user = null;
		return true;
	}

	/** 画面を開く。初めてなら最初の世代を作る。案の数が設定と違えば、そろえる（R38）。 */
	public void open(ServerPlayer player) {
		ensureStarted();
		if (state.fitCount(Definitions.current(), random())) setChanged();
		player.openMenu(this);
		if (player.containerMenu instanceof DeskMenu menu && menu.pos().equals(worldPosition)) {
			user = player.getUUID();
			send(player, null);
		}
	}

	public void stopUsing(Player player) {
		if (player.getUUID().equals(user)) user = null;
	}

	/** まだ始めていなければ、最初の世代を作る（種類は ID のいちばん前、材料の組は机の場所のバイオーム）。 */
	public void ensureStarted() {
		if (state.started() || level == null) return;
		Definitions defs = Definitions.current();
		Optional<KindDef> kind = defs.kinds().stream().findFirst();
		Optional<PaletteDef> palette = defs.paletteFor(level.getBiome(worldPosition));
		if (kind.isEmpty() || palette.isEmpty()) return;
		state.start(kind.get(), palette.get(), random());
		setChanged();
	}

	// ---- 操作 ----

	/** 画面の操作（{@code DeskActionC2S}）。 */
	public void act(ServerPlayer player, String action, String text, int a, int b, int c) {
		ensureStarted();
		Definitions defs = Definitions.current();
		Optional<Notice> notice = switch (action) {
			case "select" -> state.select(a, !input.isEmpty());
			case "next" -> state.next(defs, BlueprintItem.blueprint(input), random());
			case "reject" -> state.reject(defs, random());
			case "back" -> state.back(defs);
			case "first" -> state.first(defs);
			case "lock" -> {
				state.toggleLock(defs, text);
				yield Optional.empty();
			}
			case "change" -> {
				Change.byId(text).ifPresent(state::setChange);
				yield Optional.empty();
			}
			case "kind" -> {
				Identifier id = Identifier.tryParse(text);
				yield id == null ? Optional.of(Notice.NO_KIND) : state.setKind(defs, id, random());
			}
			case "palette" -> {
				Identifier id = Identifier.tryParse(text);
				yield id == null ? Optional.of(Notice.NO_KIND) : state.setPalette(defs, id);
			}
			case "color" -> state.setColor(defs, text, a); // 色を選ぶ（R63）：text は色の遺伝子、a は番号（0 はおまかせ）
			case "site" -> {
				state.setSite(defs, a, b, c);
				yield Optional.empty();
			}
			case "take_input" -> takeInput(player);
			default -> Optional.empty();
		};
		setChanged();
		DeskState.Snapshot now = state.current();
		if (now != null && now.generation() >= ModAdvancements.GENERATION_GOAL) ModAdvancements.award(player, ModAdvancements.TENTH_GENERATION);
		send(player, notice.map(Notice::key).orElse(null));
	}

	/** 設計図にする（R16）。紙を {@link DeskRules.paperCost()} 枚使う（クリエイティブでは使わない）。 */
	public void make(ServerPlayer player, String name) {
		ensureStarted();
		int cost = paperCost(player);
		if (countPaper(player.getInventory()) < cost) {
			send(player, Notice.NO_PAPER.key());
			return;
		}
		DeskState.Result result = state.make(Definitions.current(), name, new BlueprintComponent.Author(player.getUUID(), player.getPlainTextName()));
		if (result.notice() != null) {
			send(player, result.notice().key());
			return;
		}
		takePaper(player.getInventory(), cost);
		give(player, BlueprintItem.create(result.blueprint()));
		BlueprintBookData.get(player.level().getServer()).recordMade(player.getUUID(), result.blueprint(), System.currentTimeMillis());
		ModAdvancements.award(player, ModAdvancements.FIRST_BLUEPRINT);
		send(player, "screen.ak_blueprints.desk.notice.made");
	}

	/** 設計図1枚を枠に入れる（R18）。入っていた設計図を返す（無ければ空）。 */
	public ItemStack insert(ItemStack one) {
		ItemStack old = input;
		input = one;
		state.inputRemoved();
		setChanged();
		return old;
	}

	private Optional<Notice> takeInput(ServerPlayer player) {
		if (input.isEmpty()) return Optional.of(Notice.NO_INPUT);
		give(player, input);
		input = ItemStack.EMPTY;
		state.inputRemoved();
		return Optional.empty();
	}

	private static void give(ServerPlayer player, ItemStack stack) {
		if (!player.getInventory().add(stack) && !stack.isEmpty()) Block.popResource(player.level(), player.blockPosition(), stack);
	}

	private static int paperCost(Player player) {
		return player.hasInfiniteMaterials() ? 0 : DeskRules.paperCost();
	}

	private static int countPaper(Inventory inventory) {
		int n = 0;
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack s = inventory.getItem(i);
			if (s.is(Items.PAPER)) n += s.getCount();
		}
		return n;
	}

	private static void takePaper(Inventory inventory, int count) {
		for (int i = 0; i < inventory.getContainerSize() && count > 0; i++) {
			ItemStack s = inventory.getItem(i);
			if (!s.is(Items.PAPER)) continue;
			int take = Math.min(count, s.getCount());
			s.shrink(take);
			count -= take;
		}
		inventory.setChanged();
	}

	private SplittableRandom random() {
		return new SplittableRandom(level == null ? System.nanoTime() : level.getRandom().nextLong());
	}

	// ---- 送る ----

	/** 画面に出すもの。始めていなければ null。 */
	public @Nullable DeskView view(Player player, @Nullable String notice) {
		DeskState.Snapshot s = state.current();
		if (s == null) return null;
		Site max = Definitions.current().kind(s.kind()).map(DeskRules::maxSite).orElse(state.site());
		return new DeskView(s.kind(), s.palette(), state.site().width(), state.site().depth(), state.site().height(), max.width(), max.depth(), max.height(), s.generation(), s.candidates(),
				s.wildSlot(), s.selected().stream().filter(i -> i != DeskRules.INPUT_SLOT || !input.isEmpty()).toList(), List.copyOf(state.locks()),
				state.change().id(), state.canGoBack(), input.copy(), paperCost(player), notice == null ? "" : notice, s.parent().orElse(null), s.origins(),
				state.fixedColors(), state.secondParent().orElse(null));
	}

	private void send(ServerPlayer player, @Nullable String notice) {
		if (!(player.containerMenu instanceof DeskMenu menu) || !menu.pos().equals(worldPosition)) return;
		DeskView view = view(player, notice == null && !state.started() ? Notice.NO_KIND.key() : notice);
		if (view != null && ServerPlayNetworking.canSend(player, DeskStateS2C.TYPE)) ServerPlayNetworking.send(player, new DeskStateS2C(menu.containerId, view));
	}

	// ---- メニュー ----

	@Override
	public BlockPos getScreenOpeningData(ServerPlayer player) {
		return worldPosition;
	}

	@Override
	public Component getDisplayName() {
		return Component.translatable("block.ak_blueprints.drafting_desk");
	}

	@Override
	public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
		return new DeskMenu(containerId, inventory, this);
	}

	// ---- 保存 ----

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		state.save().ifPresent(s -> output.store(DeskState.Saved.MAP_CODEC, s));
		if (!input.isEmpty()) output.store("input", ItemStack.CODEC, input);
	}

	@Override
	protected void loadAdditional(ValueInput in) {
		super.loadAdditional(in);
		in.read(DeskState.Saved.MAP_CODEC).ifPresent(state::load);
		input = in.read("input", ItemStack.CODEC).orElse(ItemStack.EMPTY);
	}

	/** 壊した時、枠の設計図を落とす（記録は消える）。 */
	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState blockState) {
		if (level != null && !input.isEmpty()) Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, input);
		input = ItemStack.EMPTY;
	}
}
