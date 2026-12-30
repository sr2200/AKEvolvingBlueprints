package com.akf.blueprints.block;

import com.akf.blueprints.core.evolve.Change;
import com.akf.blueprints.core.layout.Site;
import com.akf.blueprints.core.layout.VillageLayout;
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
import java.util.ArrayList;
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
	/** 区画図（R55）の建物の枠：入れた順（空きを作らない）。4つまで。区画図でない時も残す。 */
	private final List<ItemStack> members = new ArrayList<>();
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
		Optional<KindDef> kind = defs.kinds().stream().filter(k -> !k.hidden()).findFirst();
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
			case "rate" -> state.rate(a, b); // 評価（R78）：a は枠、b は評価（−2〜+2）
			case "next" -> village(defs) && members.isEmpty() ? Optional.of(Notice.NO_MEMBERS) : state.next(defs, BlueprintItem.blueprint(input), random());
			case "reject" -> state.reject(defs, random());
			case "clear" -> state.clearRatings(); // 評価を全部外す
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
			case "shape" -> state.setShape(defs, text, a); // 「形」のタブ（R103・R106）：text は列、a は番号（-1 はおまかせ）
			case "pick" -> { // 使う材料（R84）：text は「所 材料の ID」、a は 1 で選ぶ・0 で外す
				String[] parts = text.split(" ", 2);
				Identifier id = parts.length == 2 ? Identifier.tryParse(parts[1]) : null;
				yield id == null ? Optional.<Notice>empty() : state.setPick(defs, parts[0], id, a != 0);
			}
			case "avoid" -> { // 使わない材料（R89）：text は「所 材料の ID」、a は 1 で足す・0 で外す
				String[] parts = text.split(" ", 2);
				Identifier id = parts.length == 2 ? Identifier.tryParse(parts[1]) : null;
				yield id == null ? Optional.<Notice>empty() : state.setAvoid(defs, parts[0], id, a != 0);
			}
			case "pick_clear" -> state.clearPicks(defs, text); // 1つの所をおまかせに戻す（R84。使わない材料も外す）
			case "site" -> {
				state.setSite(defs, a, b, c);
				yield Optional.empty();
			}
			case "take_input" -> takeInput(player);
			case "take_member" -> takeMember(player, a);
			default -> Optional.empty();
		};
		setChanged();
		DeskState.Snapshot now = state.current();
		if (now != null && now.generation() >= ModAdvancements.GENERATION_GOAL) ModAdvancements.award(player, ModAdvancements.TENTH_GENERATION);
		send(player, notice.map(Notice::key).orElse(null));
	}

	/** 取り込んだ建物の近い案を入れる（R108〜R110、design.md 2.29）。種類が無い・隠した種類なら断る。 */
	public void importCandidates(ServerPlayer player, com.akf.blueprints.net.DeskImportC2S p) {
		ensureStarted();
		Optional<Notice> notice = state.importCandidates(Definitions.current(), p.kind(), p.palette(), p.width(), p.depth(), p.height(), p.genomes(),
				p.file(), random());
		setChanged();
		send(player, notice.map(Notice::key).orElse(null));
	}

	/** 設計図にする（R16）。案 {@code slot} を使う（R81）。紙を {@link DeskRules.paperCost()} 枚使う（クリエイティブでは使わない）。 */
	public void make(ServerPlayer player, int slot, String name) {
		ensureStarted();
		int cost = paperCost(player);
		if (countPaper(player.getInventory()) < cost) {
			send(player, Notice.NO_PAPER.key());
			return;
		}
		DeskState.Result result = state.make(Definitions.current(), slot, name, new BlueprintComponent.Author(player.getUUID(), player.getPlainTextName()));
		if (result.notice() != null) {
			send(player, result.notice().key());
			return;
		}
		takePaper(player.getInventory(), cost);
		BlueprintComponent made = village(Definitions.current()) ? result.blueprint().withMembers(memberBlueprints()) : result.blueprint();
		give(player, BlueprintItem.create(made));
		BlueprintBookData.get(player.level().getServer()).recordMade(player.getUUID(), result.blueprint(), System.currentTimeMillis());
		ModAdvancements.award(player, ModAdvancements.FIRST_BLUEPRINT);
		send(player, "screen.ak_blueprints.desk.notice.made");
	}

	/** 今の種類が区画図か（R55）。 */
	private boolean village(Definitions defs) {
		DeskState.Snapshot s = state.current();
		return s != null && isVillage(defs, s.kind());
	}

	private static boolean isVillage(Definitions defs, @Nullable Identifier kind) {
		return kind != null && defs.kind(kind).map(k -> k.builder() instanceof VillageLayout).orElse(false);
	}

	/** 建物の枠の設計図（読めない物は除く）。 */
	public List<BlueprintComponent> memberBlueprints() {
		List<BlueprintComponent> out = new ArrayList<>();
		for (ItemStack s : members) {
			BlueprintComponent b = BlueprintItem.blueprint(s);
			if (b != null) out.add(b);
		}
		return out;
	}

	/**
	 * 設計図1枚を入れる。区画図の時、区画図でない設計図は建物の枠へ（R55。いっぱいなら最後の枠と入れかえる）。
	 * それ以外は枠に入れる（R18）。入っていた設計図を返す（無ければ空）。
	 */
	public ItemStack insert(ItemStack one) {
		Definitions defs = Definitions.current();
		BlueprintComponent bp = BlueprintItem.blueprint(one);
		if (village(defs) && bp != null && !isVillage(defs, bp.kind())) {
			ItemStack old = ItemStack.EMPTY;
			if (members.size() >= VillageLayout.MEMBER_SLOTS) old = members.removeLast();
			members.add(one);
			setChanged();
			return old;
		}
		return insertInput(one);
	}

	private ItemStack insertInput(ItemStack one) {
		ItemStack old = input;
		input = one;
		state.inputRemoved();
		setChanged();
		return old;
	}

	private Optional<Notice> takeMember(ServerPlayer player, int index) {
		if (index < 0 || index >= members.size()) return Optional.empty();
		give(player, members.remove(index));
		return Optional.empty();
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
				state.fixedColors(), state.secondParent().orElse(null), members.stream().map(ItemStack::copy).toList(), s.ratingList(), s.themes(),
				state.materialPicks(), state.fixedShape());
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
		if (!members.isEmpty()) output.store("members", ItemStack.CODEC.listOf(), List.copyOf(members));
	}

	@Override
	protected void loadAdditional(ValueInput in) {
		super.loadAdditional(in);
		// まだ開いていない机は記録を保存していない。そのまま読むと、ワールドに入るたびに「No key current」の警告がログに出る
		if (in.child("current").isPresent()) in.read(DeskState.Saved.MAP_CODEC).ifPresent(state::load);
		input = in.read("input", ItemStack.CODEC).orElse(ItemStack.EMPTY);
		members.clear();
		in.read("members", ItemStack.CODEC.listOf()).ifPresent(l -> l.stream().limit(VillageLayout.MEMBER_SLOTS).forEach(members::add));
	}

	/** 壊した時、枠の設計図を落とす（記録は消える）。 */
	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState blockState) {
		if (level != null && !input.isEmpty()) Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, input);
		input = ItemStack.EMPTY;
		if (level != null) for (ItemStack m : members) Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, m);
		members.clear();
	}
}
