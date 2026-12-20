package com.akf.blueprints.client;

import com.akf.blueprints.client.render.PreviewRenderState;
import com.akf.blueprints.core.evolve.Change;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.data.Definitions;
import com.akf.blueprints.data.KindDef;
import com.akf.blueprints.data.PaletteDef;
import com.akf.blueprints.config.ModConfig;
import com.akf.blueprints.desk.DeskRules;
import com.akf.blueprints.desk.DeskView;
import com.akf.blueprints.item.BlueprintComponent;
import com.akf.blueprints.item.BlueprintItem;
import com.akf.blueprints.menu.DeskMenu;
import com.akf.blueprints.net.BookActionC2S;
import com.akf.blueprints.net.DeskActionC2S;
import com.akf.blueprints.net.MakeBlueprintC2S;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * 設計図の机の画面（design.md 4.1、R1〜R10・R16・R18）。中身はサーバーが送る（{@link DeskMenu#view()}）。
 * 操作はすべて {@link DeskActionC2S}・{@link MakeBlueprintC2S} で送り、結果を待って表示を変える。
 */
public class DraftingDeskScreen extends AbstractContainerScreen<DeskMenu> {
	/**
	 * 左ボタンの番号。26.x の Minecraft は GLFW の番号に 1 を足して渡す（左 = 1。{@code InputConstants.MOUSE_BUTTON_LEFT}）。
	 * 0 にすると、ドラッグで回す・ダブルクリックで大きくするが効かない。
	 */
	private static final int MOUSE_LEFT = com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT;
	private static final int MOUSE_RIGHT = com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT;
	/** {@link #dragging} の、比べる表示を回している時の値。 */
	private static final int DRAG_COMPARE = -2;
	/** 確かめの小窓の幅の上限。 */
	private static final int ASK_W = 240;
	private static final int M = 4;
	private static final int ROW_H = 16;
	private static final int TOP1 = 4;
	private static final int TOP2 = TOP1 + ROW_H + 3;
	private static final int CARDS_TOP = TOP2 + ROW_H + 5;
	private static final int BOTTOM_ROWS = 2 * (ROW_H + 3) + 12;
	private static final int SELECT_H = 14;
	/** 閉じるボタン（2段目の右端）の幅。 */
	private static final int CLOSE_W = 16;
	/** 案を見下ろす角度（度）。 */
	private static final float PITCH = 25.0F;
	private static final List<String> SITE_AXES = List.of("width", "depth", "height");

	private static final int TEXT = 0xFFE0E0E0;
	private static final int MUTED = 0xFFA0A0A0;
	/** 案の説明の1行（R35）。 */
	private static final int DESCRIBE = 0xFFE8D890;
	private static final int CARD_BG = 0xC0182028;
	private static final int FIRST = 0xFFFFD040;
	private static final int SECOND = 0xFF60C0FF;

	private @Nullable DeskView shown;
	/** 案の説明（R35）を作った状態と、枠ごとの行。届いた状態が変わったら作り直す。 */
	private @Nullable DeskView describedView;
	private List<List<Component>> descriptions = List.of();
	private @Nullable Identifier pendingKind;
	/** 「最初へ」を押して、確かめを待っているか（種類を変える確かめと同じ小窓に出す）。 */
	private boolean pendingFirst;
	private int zoomed = -1;
	/** 種類の一覧（R52）を開いているか。 */
	private boolean kindListOpen;
	/** 開いている一覧が材料の組（様式）の一覧か（false なら種類の一覧。R62）。 */
	private boolean paletteListOpen;
	/** 一覧の小窓が色の一覧か（R63）。 */
	private boolean colorListOpen;
	/** 色・屋根の小窓で選んでいる値（遺伝子 → 値。「決める」まで送らない。R67・R72）。 */
	private final java.util.Map<String, Integer> pendingFixed = new java.util.HashMap<>();
	/** 見た目の小窓で「使う材料」のタブを開いているか（R84）。 */
	private boolean materialTab;
	/** 「形」のタブ（R106）を見ているか。 */
	private boolean shapeTab;
	private Button importButton;
	/** 「形」のタブで選んだ物（列 → 番号。-1 はおまかせ）。「決める」で変えた列だけ送る。 */
	private final java.util.Map<String, Integer> pendingShape = new java.util.HashMap<>();
	/** 使う材料の小窓で選んでいる材料（「決める」まで送らない。R84）。 */
	private com.akf.blueprints.data.MaterialPicks pendingPicks = com.akf.blueprints.data.MaterialPicks.EMPTY;
	/** 使う材料の小窓で開いている所（{@link com.akf.blueprints.data.MaterialPicks#PARTS}）と、材料の一覧のページ。 */
	private String pickPart = "roof";
	private int pickPage;
	/** 使う材料の一覧の絵（{x, y, ItemStack, 選んだか}）。ボタンの上に描く。 */
	private final List<Object[]> pickIcons = new ArrayList<>();
	/** 材料の一覧の1マスの大きさ。 */
	private static final int PICK_CELL = 20;
	/** 選べる材料の並び（全部のページ）と、今のページの一覧の左上・列の数・1マス目の番号・マスの数。ドラッグ・Shift で範囲を選ぶため（R113）。 */
	private List<Identifier> pickIds = List.of();
	private int pickGridX, pickGridY, pickCols, pickFirst, pickCount;
	/** 材料の一覧をドラッグしている間の、押したマス・今のマス（{@link #pickIds} の番号。-1 はしていない）と、範囲に当てる状態。 */
	private int pickDragStart = -1, pickDragEnd = -1, pickDragState;
	/** Shift＋クリックの起点：最後に押した（ドラッグした）マス（{@link #pickIds} の番号）。 */
	private int pickAnchor = -1;
	/** 比べる表示の「戻る」（R68）。 */
	private @Nullable Button compareBack;
	/** 敷地の数の欄の幅。 */
	private static final int SITE_VALUE_W = 40;
	/** 色の一覧の色見本（{x, y, 色}）。ボタンの上に描く。 */
	private final List<int[]> colorSwatches = new ArrayList<>();
	private Button colorButton;
	private final List<Button> kindListButtons = new ArrayList<>();
	/** 一覧の列の見出し（分け方の翻訳キーと、左の x）。 */
	private final List<Object[]> kindListHeaders = new ArrayList<>();
	/** 種類の一覧で開いているタブ（段階12）。 */
	private KindDef.@Nullable Tab kindTab;
	/** 止めるのボタンの数の上（小屋は付ける物で6つになる。段階11）。 */
	private static final int MAX_GROUPS = 8;
	private final float[] yawOffset = new float[DeskRules.MAX_COUNT];
	private int dragging = -1;
	/** 大きくした案の要る材料の欄（R88）：送った行の数と、その時の案（案が変わったら先頭に戻す）。 */
	private int materialScroll;
	private @Nullable Object materialShown;
	/** 要る材料の欄の1行の高さ（R88）。 */
	private static final int MATERIAL_ROW = 18;
	/** 比べる表示（R56）の案の枠（閉じていれば -1）。開いている間は {@link #kindListOpen} も立てる（案を描かない）。 */
	private int compareSlot = -1;
	/** 比べる親が2つ目の親か（掛け合わせた案）。 */
	private boolean compareSecond;
	/** 比べる表示の、ドラッグで回した角度（親と案をいっしょに回す）。 */
	private float compareYaw;
	private @Nullable Button compareSwitch;
	/** 比べた結果（届いた状態・枠・親が変わったら作り直す）。 */
	private List<DeskDescriptions.GroupLine> compareLines = List.of();
	private @Nullable Object compareKey;

	private Button kindButton;
	private Button paletteButton;
	private final List<Button> siteMinus = new ArrayList<>();
	private final List<Button> sitePlus = new ArrayList<>();
	private final List<Button> changeButtons = new ArrayList<>();
	private final List<Button> lockButtons = new ArrayList<>();
	private final List<String> lockGroups = new ArrayList<>();
	/** 評価の「−」「＋」（R78、design.md 2.20）。 */
	private final List<Button> minusButtons = new ArrayList<>();
	private final List<Button> plusButtons = new ArrayList<>();
	/** 評価の「−」「＋」の幅。 */
	private static final int RATE_W = 14;
	/** −の評価の色。 */
	private static final int MINUS = 0xFFFF6060;
	private Button nextButton;
	private Button rejectButton;
	private Button clearButton;
	private Button backButton;
	private Button firstButton;
	private Button bookButton;
	private Button inputSelectButton;
	private Button inputTakeButton;
	/** 確かめの小窓（種類を変える・最初へ）の「変える」（「戻す」）と「やめる」。小窓の上に自分で描く。 */
	private Button askConfirm;
	private Button askCancel;
	private EditBox nameBox;
	private Button makeButton;
	private Button exportButton;

	public DraftingDeskScreen(DeskMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, 0, 0);
	}

	// ---- 配置 ----

	/** 並べる案の数：受け取った世代の案の数（R38。サーバーの設定で決まる）。まだ届いていなければ、この PC の設定。 */
	private int shownCount() {
		DeskView v = shown != null ? shown : menu.view();
		int n = v == null ? 0 : Math.min(DeskRules.MAX_COUNT, v.candidates().size());
		return n > 0 ? n : ModConfig.nearestCandidateCount(ModConfig.get().candidateCount);
	}

	/** 列の数：4つ以下は横1列、6・9は3列（design.md 4.1・2.14）。 */
	private int columns() {
		int n = shownCount();
		return n <= 4 ? Math.max(1, n) : 3;
	}

	private int rows() {
		return (shownCount() + columns() - 1) / columns();
	}

	private int cardWidth() {
		return (width - M * (columns() + 1)) / columns();
	}

	/** 案の欄の高さ（立体と「選ぶ」）。 */
	private int cardHeight() {
		return (cardsBottom() - CARDS_TOP - M * (rows() - 1)) / rows();
	}

	private int cardX(int i) {
		return M + (i % columns()) * (cardWidth() + M);
	}

	private int cardY(int i) {
		return CARDS_TOP + (i / columns()) * (cardHeight() + M);
	}

	/** 案の立体の下の端（「選ぶ」の上）。 */
	private int pictureBottom(int i) {
		return zoomed == i ? zoomActionY() - 1 : cardY(i) + cardHeight() - SELECT_H - 1;
	}

	/** 大きくした案の、要る材料の欄の幅（R88）。画面が狭くて入らない時は 0（欄を出さない）。 */
	private int materialPanelWidth() {
		int w = Math.min(170, (width - 2 * M) / 3);
		return w >= 90 ? w : 0;
	}

	/** 案 {@code i} の立体の右の端（大きくした案は、要る材料の欄の左。R88）。 */
	private int pictureRight(int i) {
		if (zoomed != i) return cardX(i) + cardWidth();
		int panel = materialPanelWidth();
		return width - M - (panel > 0 ? panel + M : 0);
	}

	/** 大きくした案の「設計図にする」「書き出す」の段の上の端（評価の段の1つ上。R81）。 */
	private int zoomActionY() {
		return cardsBottom() - 2 * SELECT_H - 1;
	}

	/** 大きくした案の番号。大きくしていない・一覧を開いている・案が無い時は -1（R81）。 */
	private int zoomedCandidate(DeskView v) {
		return v != null && !kindListOpen && zoomed >= 0 && zoomed < Math.min(DeskRules.MAX_COUNT, v.candidates().size()) ? zoomed : -1;
	}

	private int cardsBottom() {
		return height - BOTTOM_ROWS - 4;
	}

	private int bottom1() {
		return height - BOTTOM_ROWS;
	}

	/** 下の2段目の、名前の欄の右の端（区画図の見出しをその右に描く）。 */
	private int zoomHintRight() {
		return importButton != null ? importButton.getX() + importButton.getWidth() : nameBox.getX() + nameBox.getWidth();
	}

	/** 区画図の建物の枠1つの幅。 */
	private static final int MEMBER_W = 17;

	/** 区画図の建物の枠の左のはし（下の2段目の右に寄せる）。 */
	private int memberX0() {
		return width - M - com.akf.blueprints.core.layout.VillageLayout.MEMBER_SLOTS * MEMBER_W;
	}

	/** 今の種類が区画図か（R55）。 */
	private static boolean village(DeskView v) {
		return ClientDefinitions.current().kind(v.kind()).map(k -> k.builder() instanceof com.akf.blueprints.core.layout.VillageLayout).orElse(false);
	}

	private int bottom2() {
		return bottom1() + ROW_H + 3;
	}

	@Override
	protected void init() {
		super.init();
		siteMinus.clear();
		sitePlus.clear();
		changeButtons.clear();
		lockButtons.clear();
		lockGroups.clear();
		minusButtons.clear();
		plusButtons.clear();
		int avail = width - 2 * M;

		// 1段目：種類・材料の組・敷地
		int x = M;
		int kindW = Math.min(90, avail / 6);
		kindButton = addRenderableWidget(Button.builder(Component.empty(), b -> {
			if (shift()) cycleKind();
			else toggleKindList();
		}).bounds(x, TOP1, kindW, ROW_H).tooltip(Tooltip.create(Component.translatable("screen.ak_blueprints.desk.kind.tooltip"))).build());
		x += kindW + 2;
		int palW = Math.min(100, avail / 5);
		paletteButton = addRenderableWidget(Button.builder(Component.empty(), b -> {
			if (shift()) cyclePalette();
			else togglePaletteList();
		}).bounds(x, TOP1, palW, ROW_H).tooltip(Tooltip.create(Component.translatable("screen.ak_blueprints.desk.palette.tooltip"))).build());
		x += palW + 2;
		// 色・屋根（R67・R72）：材料の組の横
		Component colorText = Component.translatable("screen.ak_blueprints.desk.color");
		colorButton = addRenderableWidget(Button.builder(colorText, b -> toggleColorList())
				.bounds(x, TOP1, fit(colorText, 30), ROW_H).tooltip(Tooltip.create(Component.translatable("screen.ak_blueprints.desk.color.tooltip"))).build());
		x += colorButton.getWidth() + 8;
		int valueW = SITE_VALUE_W;
		for (int i = 0; i < SITE_AXES.size(); i++) {
			int axis = i;
			siteMinus.add(addRenderableWidget(Button.builder(Component.literal("-"), b -> changeSite(axis, -1)).bounds(x, TOP1, 12, ROW_H)
					.tooltip(Tooltip.create(Component.translatable("screen.ak_blueprints.desk.site.tooltip"))).build()));
			sitePlus.add(addRenderableWidget(Button.builder(Component.literal("+"), b -> changeSite(axis, 1)).bounds(x + 12 + valueW, TOP1, 12, ROW_H)
					.tooltip(Tooltip.create(Component.translatable("screen.ak_blueprints.desk.site.tooltip"))).build()));
			x += 24 + valueW + 4;
		}

		// 2段目：変化の大きさ・止める・閉じる（右端）
		addRenderableWidget(Button.builder(Component.literal("×"), b -> onClose()).bounds(width - M - CLOSE_W, TOP2, CLOSE_W, ROW_H)
				.tooltip(Tooltip.create(Component.translatable("screen.ak_blueprints.desk.close.tooltip"))).build());
		int groups = MAX_GROUPS;
		int bw = (avail - CLOSE_W - 4 - 8 -(Change.values().length + groups - 2) * 2) / (Change.values().length + groups);
		x = M;
		for (Change c : Change.values()) {
			changeButtons.add(addRenderableWidget(Button.builder(Component.empty(), b -> send("change", c.id(), 0, 0, 0))
					.bounds(x, TOP2, bw, ROW_H).tooltip(Tooltip.create(Component.translatable("screen.ak_blueprints.desk.change.tooltip"))).build()));
			x += bw + 2;
		}
		x += 6;
		for (int i = 0; i < groups; i++) {
			int index = i;
			lockButtons.add(addRenderableWidget(Button.builder(Component.empty(), b -> {
				if (index < lockGroups.size()) send("lock", lockGroups.get(index), 0, 0, 0);
			}).bounds(x, TOP2, bw, ROW_H).tooltip(Tooltip.create(Component.translatable("screen.ak_blueprints.desk.lock.tooltip"))).build()));
			x += bw + 2;
		}

		// 案の「−」「＋」（R78。場所は refresh で、案の数に合わせて決める）。間に評価の数を描く（押せない。extractBackground）
		for (int i = 0; i < DeskRules.MAX_COUNT; i++) {
			int slot = i;
			minusButtons.add(addRenderableWidget(Button.builder(Component.literal("−"), b -> rate(slot, -1))
					.bounds(cardX(i), cardY(i) + cardHeight() - SELECT_H, RATE_W, SELECT_H)
					.tooltip(Tooltip.create(Component.translatable("screen.ak_blueprints.desk.rate.minus.tooltip"))).build()));
			plusButtons.add(addRenderableWidget(Button.builder(Component.literal("＋"), b -> rate(slot, 1))
					.bounds(cardX(i) + cardWidth() - RATE_W, cardY(i) + cardHeight() - SELECT_H, RATE_W, SELECT_H)
					.tooltip(Tooltip.create(Component.translatable("screen.ak_blueprints.desk.rate.plus.tooltip"))).build()));
		}

		// 下の1段目：次の世代へ・どれもいや・戻る・枠
		int y1 = bottom1();
		x = M;
		Component nextText = Component.translatable("screen.ak_blueprints.desk.next");
		nextButton = addRenderableWidget(Button.builder(nextText, b -> send("next", "", 0, 0, 0)).bounds(x, y1, fit(nextText, 60), ROW_H).build());
		x += nextButton.getWidth() + 2;
		Component rejectText = Component.translatable("screen.ak_blueprints.desk.reject");
		rejectButton = addRenderableWidget(Button.builder(rejectText, b -> send("reject", "", 0, 0, 0))
				.bounds(x, y1, fit(rejectText, 50), ROW_H).tooltip(Tooltip.create(Component.translatable("screen.ak_blueprints.desk.reject.tooltip"))).build());
		x += rejectButton.getWidth() + 2;
		Component clearText = Component.translatable("screen.ak_blueprints.desk.clear");
		clearButton = addRenderableWidget(Button.builder(clearText, b -> send("clear", "", 0, 0, 0))
				.bounds(x, y1, fit(clearText, 36), ROW_H).tooltip(Tooltip.create(Component.translatable("screen.ak_blueprints.desk.clear.tooltip"))).build());
		x += clearButton.getWidth() + 2;
		Component backText = Component.translatable("screen.ak_blueprints.desk.back");
		backButton = addRenderableWidget(Button.builder(backText, b -> send("back", "", 0, 0, 0))
				.bounds(x, y1, fit(backText, 36), ROW_H).tooltip(Tooltip.create(Component.translatable("screen.ak_blueprints.desk.back.tooltip"))).build());
		x += backButton.getWidth() + 2;
		Component firstText = Component.translatable("screen.ak_blueprints.desk.first");
		firstButton = addRenderableWidget(Button.builder(firstText, b -> {
			pendingKind = null;
			pendingFirst = true;
			closeKindList();
			setFocused(null);
		}).bounds(x, y1, fit(firstText, 36), ROW_H).tooltip(Tooltip.create(Component.translatable("screen.ak_blueprints.desk.first.tooltip"))).build());
		x += firstButton.getWidth() + 6;
		Component bookText = Component.translatable("screen.ak_blueprints.desk.book");
		bookButton = addRenderableWidget(Button.builder(bookText, b -> ClientPlayNetworking.send(new BookActionC2S("open", 0)))
				.bounds(x, y1, fit(bookText, 50), ROW_H).tooltip(Tooltip.create(Component.translatable("screen.ak_blueprints.desk.book.tooltip"))).build());
		x += bookButton.getWidth() + 2;
		int inputRight = width - M;
		inputTakeButton = addRenderableWidget(Button.builder(Component.translatable("screen.ak_blueprints.desk.input.take"), b -> send("take_input", "", 0, 0, 0))
				.bounds(inputRight - 50, y1, 50, ROW_H).build());
		inputSelectButton = addRenderableWidget(Button.builder(Component.empty(), b -> send("select", "", DeskRules.INPUT_SLOT, 0, 0))
				.bounds(inputRight - 50 - 2 - 50, y1, 50, ROW_H)
				.tooltip(Tooltip.create(Component.translatable("screen.ak_blueprints.desk.input.select.tooltip"))).build());

		// 下の2段目：名前（右に、大きくすると設計図にできるという案内を描く。R81）
		int y2 = bottom2();
		nameBox = new EditBox(font, M + 1, y2 + 1, Math.min(140, avail / 3), ROW_H - 2, Component.translatable("screen.ak_blueprints.desk.name"));
		nameBox.setMaxLength(DeskRules.NAME_LIMIT);
		nameBox.setHint(Component.translatable("screen.ak_blueprints.desk.name.hint").withStyle(ChatFormatting.DARK_GRAY));
		addRenderableWidget(nameBox);
		// 取り込む（R108、design.md 2.29）：Litematica の設計図から始める
		Component importText = Component.translatable("screen.ak_blueprints.desk.import");
		importButton = addRenderableWidget(Button.builder(importText, b -> openImport())
				.bounds(nameBox.getX() + nameBox.getWidth() + 4, y2, fit(importText, 50), ROW_H)
				.tooltip(Tooltip.create(Component.translatable("screen.ak_blueprints.desk.import.tooltip"))).build());
		// 大きくした案の「設計図にする」「書き出す」（R81。場所は refresh で、欄の右下に置く）
		makeButton = addRenderableWidget(Button.builder(Component.empty(), b -> make())
				.bounds(0, 0, fit(Component.translatable("screen.ak_blueprints.desk.make", DeskRules.paperCost()), 100), SELECT_H)
				.tooltip(Tooltip.create(Component.translatable("screen.ak_blueprints.desk.make.tooltip"))).build());
		Component exportText = Component.translatable("screen.ak_blueprints.desk.export");
		exportButton = addRenderableWidget(Button.builder(exportText, b -> export())
				.bounds(0, 0, fit(exportText, 60), SELECT_H)
				.tooltip(Tooltip.create(Component.translatable("screen.ak_blueprints.desk.export.tooltip"))).build());
		// 確かめの小窓のボタン（12c-2）。ほかのボタンより上に描くため、ここでは描く物に入れない（extractRenderState で描く）
		int confirmW = Math.max(fit(Component.translatable("screen.ak_blueprints.desk.kind.confirm"), 60), fit(Component.translatable("screen.ak_blueprints.desk.first.confirm"), 60));
		askConfirm = addWidget(Button.builder(Component.empty(), b -> confirmPending()).bounds(0, 0, confirmW, ROW_H + 4).build());
		Component cancelText = Component.translatable("screen.ak_blueprints.desk.ask.cancel");
		askCancel = addWidget(Button.builder(cancelText, b -> cancelPending()).bounds(0, 0, fit(cancelText, 60), ROW_H + 4).build());

		kindListButtons.clear();
		kindListHeaders.clear();
		kindListOpen = false;
		shown = null;
		refresh();
	}

	/** 文字が入るボタンの幅。 */
	private int fit(Component text, int min) {
		return Math.max(min, font.width(text) + 12);
	}

	// ---- 操作 ----

	private void send(String action, String text, int a, int b, int c) {
		ClientPlayNetworking.send(new DeskActionC2S(menu.containerId, action, text, a, b, c));
	}

	/** 取り込む画面を開く（R108）。閉じると、この画面に戻る。 */
	private void openImport() {
		DeskView v = menu.view();
		if (v == null) return;
		minecraft.gui.setScreen(new ImportScreen(this, menu.containerId, v.kind(), v.palette()));
	}

	/** 大きくした案を設計図にする（R81）。 */
	private void make() {
		int slot = zoomedCandidate(menu.view());
		if (slot < 0) return;
		ClientPlayNetworking.send(new MakeBlueprintC2S(menu.containerId, slot, nameBox.getValue()));
		nameBox.setValue("");
	}

	/** 大きくした案を、Litematica の設計図ファイルに書き出す（紙は使わない。design.md 2.10・R81）。 */
	private void export() {
		DeskView v = menu.view();
		int slot = zoomedCandidate(v);
		if (slot < 0 || minecraft == null || minecraft.player == null) return;
		var player = minecraft.player;
		BlueprintComponent bp = new BlueprintComponent(BlueprintComponent.DATA_VERSION, v.kind(), v.palette(), v.candidates().get(slot),
				new BlueprintComponent.SiteSize(v.width(), v.depth(), v.height()), nameBox.getValue().strip(),
				Optional.of(new BlueprintComponent.Author(player.getUUID(), player.getPlainTextName())), v.generation(), List.of(), false, List.of(),
				v.materialPicks());
		LitematicExport.exportAndReport(bp);
	}

	private boolean shift() {
		return minecraft != null && minecraft.hasShiftDown();
	}

	/** 前の種類へ（Shift を押しながら種類のボタン）。 */
	private void cycleKind() {
		DeskView v = menu.view();
		List<Identifier> kinds = ClientDefinitions.current().kinds().stream().filter(k -> !k.hidden()).map(KindDef::id).toList();
		if (v == null || kinds.isEmpty()) return;
		choose(step(kinds, v.kind(), -1));
	}

	/** 種類を選ぶ：今と違えば「変える」「やめる」の確かめに進む（design.md 2.6）。 */
	private void choose(Identifier kind) {
		DeskView v = menu.view();
		if (v == null) return;
		pendingKind = kind.equals(v.kind()) ? null : kind;
		pendingFirst = false;
		closeKindList();
		if (asking()) setFocused(null);
	}

	/**
	 * 種類の一覧（R52、design.md 2.16）を開く・閉じる。列は分け方（建物・小さな建物・大きな建物）、列の中は {@code order} の順。
	 * 一覧のボタンは、開くたびに今の定義から作り直す（/reload で種類が変わっても合うように）。
	 */
	private void toggleKindList() {
		if (kindListOpen && !paletteListOpen && !colorListOpen) {
			closeKindList();
			return;
		}
		DeskView v = menu.view();
		kindTab = v == null ? null : ClientDefinitions.current().kind(v.kind()).map(KindDef::tab).orElse(null);
		openKindList();
	}

	/**
	 * 種類の一覧を、タブ {@link #kindTab} で作る。種類のあるタブが2つ以上なら、上にタブのボタンを並べる（段階12、Q41）。
	 */
	private void openKindList() {
		closeKindList();
		DeskView v = menu.view();
		if (v == null) return;
		// 隠した種類（hidden。2026-12-06：村の区画図）は出さない
		List<KindDef> all = ClientDefinitions.current().kinds().stream().filter(k -> !k.hidden()).toList();
		List<KindDef.Tab> tabs = java.util.Arrays.stream(KindDef.Tab.values()).filter(t -> all.stream().anyMatch(k -> k.tab() == t)).toList();
		if (kindTab == null || !tabs.contains(kindTab)) kindTab = tabs.isEmpty() ? KindDef.Tab.BASIC : tabs.getFirst();
		int headerY = CARDS_TOP + 4;
		if (tabs.size() > 1) {
			int tabW = Math.min(90, (width - 2 * M) / tabs.size());
			for (int i = 0; i < tabs.size(); i++) {
				KindDef.Tab t = tabs.get(i);
				Component name = Component.translatable("screen.ak_blueprints.desk.kind_tab." + t.key());
				Component label = t == kindTab ? Component.literal("● ").append(name).withStyle(ChatFormatting.YELLOW) : name;
				kindListButtons.add(addRenderableWidget(Button.builder(label, b -> {
					kindTab = t;
					openKindList();
				}).bounds(M + 4 + i * tabW, CARDS_TOP + 3, tabW - 4, ROW_H).build()));
			}
			headerY = CARDS_TOP + 3 + ROW_H + 4;
		}
		KindDef.Tab tab = kindTab;
		List<KindDef> kinds = all.stream().filter(k -> k.tab() == tab).toList();
		KindDef.Category[] cats = KindDef.Category.values();
		int cols = cats.length;
		int colW = (width - 2 * M - (cols - 1) * M) / cols;
		int top = headerY + font.lineHeight + 4;
		for (int c = 0; c < cols; c++) {
			int x = M + c * (colW + M);
			kindListHeaders.add(new Object[] {"screen.ak_blueprints.desk.kind_list." + cats[c].key(), x, headerY});
			int y = top;
			for (KindDef k : kinds) {
				if (k.category() != cats[c]) continue;
				if (y + ROW_H > cardsBottom()) break;
				Identifier id = k.id();
				Component name = BlueprintItem.kindName(id);
				Component label = id.equals(v.kind()) ? Component.literal("● ").append(name).withStyle(ChatFormatting.YELLOW) : name;
				kindListButtons.add(addRenderableWidget(Button.builder(label, b -> choose(id)).bounds(x + 4, y, colW - 8, ROW_H).build()));
				y += ROW_H + 2;
			}
		}
		kindListOpen = true;
		zoomed = -1;
		refresh();
	}

	/**
	 * 材料の組（様式）の一覧（R62、design.md 2.17）を開く・閉じる。列は {@code group}（バイオーム・アジア・ヨーロッパ・そのほか）、
	 * 列の中は {@code order} の順。列に入りきらない時は、列を2つに分けて並べる。
	 */
	private void togglePaletteList() {
		if (kindListOpen && paletteListOpen) {
			closeKindList();
			return;
		}
		closeKindList();
		DeskView v = menu.view();
		if (v == null) return;
		List<PaletteDef> palettes = ClientDefinitions.current().palettes().stream()
				.sorted(java.util.Comparator.comparingInt(PaletteDef::order).thenComparing(PaletteDef::id)).toList();
		PaletteDef.Group[] groups = PaletteDef.Group.values();
		int cols = groups.length;
		int top = CARDS_TOP + 4 + font.lineHeight + 4;
		int perColumn = Math.max(1, (cardsBottom() - top) / (ROW_H + 2));
		// 列の幅は、列の中のボタンの列数（1 か 2）に合わせて分ける（名前が切れないように）
		int[] subs = new int[cols];
		int units = 0;
		for (int c = 0; c < cols; c++) {
			PaletteDef.Group group = groups[c];
			subs[c] = palettes.stream().filter(p -> p.group() == group).count() > perColumn ? 2 : 1;
			units += subs[c];
		}
		int unitW = (width - 2 * M - (cols - 1) * M) / units;
		int x = M;
		for (int c = 0; c < cols; c++) {
			kindListHeaders.add(new Object[] {"screen.ak_blueprints.desk.palette_list." + groups[c].key(), x});
			PaletteDef.Group group = groups[c];
			List<PaletteDef> inGroup = palettes.stream().filter(p -> p.group() == group).toList();
			int sub = subs[c];
			int subW = unitW;
			int colX = x;
			x += sub * unitW + M;
			for (int i = 0; i < inGroup.size() && i < perColumn * sub; i++) {
				Identifier id = inGroup.get(i).id();
				int bx = colX + (i / perColumn) * subW, by = top + (i % perColumn) * (ROW_H + 2);
				Component name = BlueprintItem.paletteName(id);
				Component label = id.equals(v.palette()) ? Component.literal("● ").append(name).withStyle(ChatFormatting.YELLOW) : name;
				kindListButtons.add(addRenderableWidget(Button.builder(label, b -> choosePalette(id)).bounds(bx + 4, by, subW - 8, ROW_H).build()));
			}
		}
		kindListOpen = true;
		paletteListOpen = true;
		zoomed = -1;
		refresh();
	}

	/**
	 * 色・屋根の小窓（R63・R67・R72、design.md 2.17・2.18）を開く・閉じる。列はメインの色・差し色・屋根の形（種類にその遺伝子がある列だけ）。
	 * 押すと {@link #pendingFixed} が変わるだけで、「決める」で変えた列だけ送る。「戻る」・Esc は何もせずに閉じる。
	 */
	private void toggleColorList() {
		if (kindListOpen && colorListOpen) {
			closeKindList();
			return;
		}
		DeskView v = menu.view();
		if (v == null) return;
		pendingFixed.clear();
		for (String gene : com.akf.blueprints.desk.DeskState.FIXABLE_GENES) pendingFixed.put(gene, v.fixed(gene, autoValue(gene)));
		pendingPicks = v.materialPicks();
		pendingShape.clear();
		for (String column : com.akf.blueprints.desk.ShapeColumns.COLUMNS) pendingShape.put(column, v.shape(column));
		materialTab = false;
		shapeTab = false;
		pickPage = 0;
		openColorList();
	}

	/** 「おまかせ」の値：色は 0、屋根の形は -1。 */
	private static int autoValue(String gene) {
		return gene.equals(com.akf.blueprints.desk.DeskState.ROOF_SHAPE) ? -1 : 0;
	}

	/** 色・屋根の小窓を、{@link #pendingFixed} で作り直す。 */
	private void openColorList() {
		closeKindList();
		DeskView v = menu.view();
		if (v == null) return;
		Definitions defs = ClientDefinitions.current();
		Optional<KindDef> kind = defs.kind(v.kind());
		if (kind.isEmpty()) return;
		if (materialTab) {
			openMaterialTab(v, defs);
			addOkBack();
			return;
		}
		if (shapeTab) {
			openShapeTab(v, kind.get().spec());
			addOkBack();
			return;
		}
		// 種類に無い遺伝子の列も出し、「この種類では選べない」とだけ書く（列を消すと、どこで選ぶのか分からないため）
		List<String> genes = com.akf.blueprints.desk.DeskState.FIXABLE_GENES;
		int headerY = CARDS_TOP + 4;
		int top = headerY + font.lineHeight + 4;
		int bottom = cardsBottom() - ROW_H - 8; // 下に「決める」「戻る」
		int fitRows = Math.max(1, (bottom - top) / (ROW_H + 2));
		// 列ごとの値と、列の中のボタンの列数。幅はボタンの列数の割合で分ける（GUI が小さい時に名前が切れにくいように）
		List<List<Integer>> valuesOf = new ArrayList<>();
		int[] subs = new int[genes.size()];
		int units = 0;
		for (int c = 0; c < genes.size(); c++) {
			String gene = genes.get(c);
			List<Integer> values = new ArrayList<>();
			if (kind.get().spec().gene(gene).isEmpty()) {
				values.add(Integer.MIN_VALUE); // 押せないボタン「この種類では選べない」
			} else if (gene.equals(com.akf.blueprints.desk.DeskState.ROOF_SHAPE)) {
				var spec = kind.get().spec().gene(gene).orElseThrow();
				values.add(-1);
				for (int r = spec.min(); r <= spec.max(); r++) values.add(r);
			} else {
				for (int i = 0; i <= defs.colors().size(); i++) values.add(i);
			}
			valuesOf.add(values);
			int perColumn = Math.max(1, Math.min((values.size() + 1) / 2, fitRows));
			subs[c] = (values.size() + perColumn - 1) / perColumn;
			units += subs[c];
		}
		int unitW = (width - 2 * M - (genes.size() - 1) * M) / Math.max(1, units);
		int nextX = M;
		for (int c = 0; c < genes.size(); c++) {
			String gene = genes.get(c);
			int x = nextX;
			nextX += subs[c] * unitW + M;
			boolean roof = gene.equals(com.akf.blueprints.desk.DeskState.ROOF_SHAPE);
			kindListHeaders.add(new Object[] {"screen.ak_blueprints.desk.color." + (roof ? "roof" : gene.equals("main_color") ? "main" : "accent"), x, headerY});
			List<Integer> values = valuesOf.get(c);
			int sub = subs[c];
			int perColumn = (values.size() + sub - 1) / sub;
			int subW = unitW;
			int chosen = pendingFixed.getOrDefault(gene, autoValue(gene));
			int swatch = roof ? 0 : 12;
			if (values.size() == 1 && values.getFirst() == Integer.MIN_VALUE) {
				Component none = Component.translatable("screen.ak_blueprints.desk.color.none");
				Button b = addRenderableWidget(Button.builder(none, x2 -> {}).bounds(x + 4, top, subW - 8, ROW_H).tooltip(Tooltip.create(none)).build());
				b.active = false;
				kindListButtons.add(b);
				continue;
			}
			for (int i = 0; i < values.size(); i++) {
				int value = values.get(i);
				int bx = x + (i / perColumn) * subW, by = top + (i % perColumn) * (ROW_H + 2);
				Component name = roof ? (value < 0 ? Component.translatable("color.ak_blueprints.auto")
						: Component.translatable("gene.ak_blueprints." + v.kind().getPath() + "." + gene + "." + value))
						: DeskDescriptions.colorName(value);
				Component label = value == chosen ? Component.literal("● ").append(name).withStyle(ChatFormatting.YELLOW) : name;
				kindListButtons.add(addRenderableWidget(Button.builder(label, b -> {
					pendingFixed.put(gene, value);
					openColorList();
				}).bounds(bx + 4 + swatch, by, subW - 8 - swatch, ROW_H).tooltip(Tooltip.create(name)).build()));
				// 色見本は差し色のいちばん前の材料（色の付く材料）の地図の色。壁の材料は色がにぶいものがある（苔むした石など）
				if (!roof) defs.color(value).ifPresent(color -> {
					int rgb = color.accent().getFirst().getOrBlock(com.akf.blueprints.data.MaterialDef.Shape.BLOCK).defaultMapColor().col;
					colorSwatches.add(new int[] {bx + 4, by + 2, 0xFF000000 | rgb});
				});
			}
		}
		addOkBack();
	}

	/**
	 * 「形」のタブ（R103・R106・R107、design.md 2.28）：列は平面の形・階の数・大きさ・張り出しの数・煙突・ポーチ。
	 * 種類にその遺伝子が無い・値が1つしか無い列は「この種類では選べない」。平面の形を選んでいる時は、張り出しの数は押せない。
	 * 押すと {@link #pendingShape} が変わるだけで、「決める」で変えた列だけ送る。
	 */
	private void openShapeTab(DeskView v, com.akf.blueprints.core.shared.gene.KindSpec spec) {
		List<String> columns = com.akf.blueprints.desk.ShapeColumns.COLUMNS;
		int headerY = CARDS_TOP + 4;
		int top = headerY + font.lineHeight + 4;
		int bottom = cardsBottom() - ROW_H - 8;
		int fitRows = Math.max(1, (bottom - top) / (ROW_H + 2));
		List<List<Integer>> valuesOf = new ArrayList<>();
		int[] subs = new int[columns.size()];
		int units = 0;
		for (int c = 0; c < columns.size(); c++) {
			List<Integer> values = new ArrayList<>(com.akf.blueprints.desk.ShapeColumns.values(spec, columns.get(c)));
			if (values.isEmpty()) values.add(Integer.MIN_VALUE); // 押せないボタン「この種類では選べない」
			else values.addFirst(-1);
			valuesOf.add(values);
			int perColumn = Math.max(1, Math.min(values.size(), fitRows));
			subs[c] = (values.size() + perColumn - 1) / perColumn;
			units += subs[c];
		}
		int unitW = (width - 2 * M - (columns.size() - 1) * M) / Math.max(1, units);
		int nextX = M;
		boolean planChosen = pendingShape.getOrDefault(com.akf.blueprints.desk.ShapeColumns.PLAN_SHAPE, -1) >= 0;
		for (int c = 0; c < columns.size(); c++) {
			String column = columns.get(c);
			int x = nextX;
			nextX += subs[c] * unitW + M;
			kindListHeaders.add(new Object[] {"screen.ak_blueprints.desk.shape." + column, x, headerY});
			List<Integer> values = valuesOf.get(c);
			int perColumn = (values.size() + subs[c] - 1) / subs[c];
			if (values.size() == 1 && values.getFirst() == Integer.MIN_VALUE) {
				Component none = Component.translatable("screen.ak_blueprints.desk.color.none");
				Button b = addRenderableWidget(Button.builder(none, x2 -> {}).bounds(x + 4, top, unitW - 8, ROW_H).tooltip(Tooltip.create(none)).build());
				b.active = false;
				kindListButtons.add(b);
				continue;
			}
			boolean locked = planChosen && column.equals(com.akf.blueprints.desk.ShapeColumns.WING_COUNT);
			int chosen = pendingShape.getOrDefault(column, -1);
			for (int i = 0; i < values.size(); i++) {
				int value = values.get(i);
				int bx = x + (i / perColumn) * unitW, by = top + (i % perColumn) * (ROW_H + 2);
				Component name = shapeName(column, value);
				Component label = value == chosen && !locked ? Component.literal("● ").append(name).withStyle(ChatFormatting.YELLOW) : name;
				Button b = addRenderableWidget(Button.builder(label, btn -> {
					pendingShape.put(column, value);
					if (column.equals(com.akf.blueprints.desk.ShapeColumns.PLAN_SHAPE) && value >= 0) pendingShape.put(com.akf.blueprints.desk.ShapeColumns.WING_COUNT, -1);
					openColorList();
				}).bounds(bx + 4, by, unitW - 8, ROW_H)
						.tooltip(Tooltip.create(locked ? Component.translatable("screen.ak_blueprints.desk.shape.wing_count.locked") : name)).build());
				b.active = !locked;
				kindListButtons.add(b);
			}
		}
	}

	/** 「形」のタブの値の名前。 */
	static Component shapeName(String column, int value) {
		if (value < 0) return Component.translatable("color.ak_blueprints.auto");
		if (column.equals(com.akf.blueprints.desk.ShapeColumns.PLAN_SHAPE)) return Component.translatable("gui.ak_blueprints.plan_shape." + value);
		if (column.equals(com.akf.blueprints.desk.ShapeColumns.FLOORS)) return Component.translatable("screen.ak_blueprints.desk.shape.floors.value", value);
		return Component.translatable("screen.ak_blueprints.desk.shape." + column + "." + value);
	}

	/**
	 * 見た目の小窓の下の段：左にタブ（色・屋根／形／使う材料。R84・R106）、真ん中に「決める」「戻る」（R67。タブと重なる時はタブの右）。小窓を開いた印も立てる。
	 */
	private void addOkBack() {
		int by = cardsBottom() - ROW_H - 4;
		int tabX = M + 4;
		for (int tab = 0; tab < 3; tab++) {
			int t = tab;
			Component name = Component.translatable(switch (tab) {
				case 1 -> "screen.ak_blueprints.desk.look.shape";
				case 2 -> "screen.ak_blueprints.desk.look.materials";
				default -> "screen.ak_blueprints.desk.look.colors";
			});
			boolean on = tab == 2 ? materialTab : tab == 1 ? shapeTab : !materialTab && !shapeTab;
			Component label = on ? Component.literal("● ").append(name).withStyle(ChatFormatting.YELLOW) : name;
			int w = fit(label, 60);
			kindListButtons.add(addRenderableWidget(Button.builder(label, b -> {
				materialTab = t == 2;
				shapeTab = t == 1;
				openColorList();
			}).bounds(tabX, by, w, ROW_H).build()));
			tabX += w + 4;
		}
		Component okText = Component.translatable("screen.ak_blueprints.desk.color.ok");
		Component backText = Component.translatable("screen.ak_blueprints.desk.color.back");
		int okW = fit(okText, 60), backW = fit(backText, 60);
		int bx = Math.max(tabX + 8, (width - okW - 6 - backW) / 2);
		kindListButtons.add(addRenderableWidget(Button.builder(okText, b -> applyFixed()).bounds(bx, by, okW, ROW_H).build()));
		kindListButtons.add(addRenderableWidget(Button.builder(backText, b -> closeKindList()).bounds(bx + okW + 6, by, backW, ROW_H).build()));
		kindListOpen = true;
		colorListOpen = true;
		zoomed = -1;
		refresh();
	}

	/** 選べる材料（ガラスでない材料の一式）の並び：木・石など・テラコッタ・コンクリート・羊毛、その中は ID の順（R84、design.md 2.23）。 */
	private static List<com.akf.blueprints.data.MaterialDef> pickableMaterials(Definitions defs) {
		return defs.materials().values().stream().filter(com.akf.blueprints.data.MaterialPicks::pickable)
				.sorted(java.util.Comparator.comparingInt(DraftingDeskScreen::materialFamily).thenComparing(m -> m.id().toString())).toList();
	}

	private static int materialFamily(com.akf.blueprints.data.MaterialDef m) {
		String path = m.id().getPath();
		if (path.contains("wool")) return 4;
		if (path.contains("concrete")) return 3;
		if (path.contains("terracotta")) return 2;
		return m.get(com.akf.blueprints.data.MaterialDef.Shape.FENCE_GATE).isPresent() ? 0 : 1;
	}

	/**
	 * 使う材料のタブ（R84、design.md 2.23）：所のタブ（壁・屋根・柱・床。選んだ数も）・おまかせ・ページ送りと、材料のブロックの絵の一覧。
	 * 押すと {@link #pendingPicks} が変わるだけで、「決める」で変えた所だけ送る。
	 */
	private void openMaterialTab(DeskView v, Definitions defs) {
		int y = CARDS_TOP + 4;
		int x = M + 4;
		for (String part : com.akf.blueprints.data.MaterialPicks.PARTS) {
			int n = pendingPicks.get(part).size(), na = pendingPicks.avoided(part).size();
			Component name = Component.translatable("screen.ak_blueprints.desk.pick." + part);
			// 選んだ数（使わない材料は「×」を付けて。R89）
			if (n > 0 || na > 0) name = name.copy().append(" (" + (n > 0 ? String.valueOf(n) : "") + (n > 0 && na > 0 ? " " : "") + (na > 0 ? "×" + na : "") + ")");
			Component label = part.equals(pickPart) ? Component.literal("● ").append(name).withStyle(ChatFormatting.YELLOW) : name;
			int w = fit(label, 40);
			kindListButtons.add(addRenderableWidget(Button.builder(label, b -> {
				pickPart = part;
				openColorList();
			}).bounds(x, y, w, ROW_H).tooltip(Tooltip.create(Component.translatable("screen.ak_blueprints.desk.pick.tooltip", com.akf.blueprints.data.MaterialPicks.LIMIT))).build()));
			x += w + 2;
		}
		x += 6;
		Component autoText = Component.translatable("color.ak_blueprints.auto");
		Button auto = addRenderableWidget(Button.builder(autoText, b -> {
			pendingPicks = pendingPicks.cleared(pickPart);
			openColorList();
		}).bounds(x, y, fit(autoText, 40), ROW_H).tooltip(Tooltip.create(Component.translatable("screen.ak_blueprints.desk.pick.auto.tooltip"))).build());
		auto.active = !pendingPicks.get(pickPart).isEmpty() || !pendingPicks.avoided(pickPart).isEmpty();
		kindListButtons.add(auto);
		// 全部外す（R113）：壁・屋根・柱・床の選びをまとめて外す
		x += auto.getWidth() + 2;
		Component clearText = Component.translatable("screen.ak_blueprints.desk.pick.clear_all");
		Button clearAll = addRenderableWidget(Button.builder(clearText, b -> {
			pendingPicks = com.akf.blueprints.data.MaterialPicks.EMPTY;
			pickAnchor = -1;
			openColorList();
		}).bounds(x, y, fit(clearText, 40), ROW_H).tooltip(Tooltip.create(Component.translatable("screen.ak_blueprints.desk.pick.clear_all.tooltip"))).build());
		clearAll.active = !pendingPicks.isEmpty();
		kindListButtons.add(clearAll);

		// 材料の一覧（入りきらなければページに分ける）
		List<com.akf.blueprints.data.MaterialDef> all = pickableMaterials(defs);
		int gridTop = y + ROW_H + 4;
		int cols = Math.max(1, (width - 2 * M - 8) / PICK_CELL);
		int rows = Math.max(1, (cardsBottom() - ROW_H - 8 - gridTop) / PICK_CELL);
		int perPage = cols * rows;
		int pages = Math.max(1, (all.size() + perPage - 1) / perPage);
		pickPage = Math.max(0, Math.min(pages - 1, pickPage));
		if (pages > 1) {
			Component pageText = Component.translatable("screen.ak_blueprints.desk.pick.page", pickPage + 1, pages);
			int px = width - M - 4 - 14;
			Button nextPage = addRenderableWidget(Button.builder(Component.literal(">"), b -> {
				pickPage++;
				openColorList();
			}).bounds(px, y, 14, ROW_H).build());
			nextPage.active = pickPage < pages - 1;
			kindListButtons.add(nextPage);
			int tw = font.width(pageText) + 8;
			kindListHeaders.add(new Object[] {"screen.ak_blueprints.desk.pick.page", px - tw, y + 4, pickPage + 1, pages});
			Button prevPage = addRenderableWidget(Button.builder(Component.literal("<"), b -> {
				pickPage--;
				openColorList();
			}).bounds(px - tw - 14, y, 14, ROW_H).build());
			prevPage.active = pickPage > 0;
			kindListButtons.add(prevPage);
		}
		List<Identifier> chosen = pendingPicks.get(pickPart);
		List<Identifier> avoided = pendingPicks.avoided(pickPart);
		boolean full = chosen.size() >= com.akf.blueprints.data.MaterialPicks.LIMIT;
		boolean avoidFull = avoided.size() >= com.akf.blueprints.data.MaterialPicks.AVOID_LIMIT;
		int x0 = M + 4 + (width - 2 * M - 8 - cols * PICK_CELL) / 2;
		pickIds = all.stream().map(com.akf.blueprints.data.MaterialDef::id).toList();
		pickGridX = x0;
		pickGridY = gridTop;
		pickCols = cols;
		pickFirst = pickPage * perPage;
		pickCount = Math.max(0, Math.min(perPage, all.size() - pickFirst));
		for (int i = pickPage * perPage, k = 0; i < all.size() && k < perPage; i++, k++) {
			com.akf.blueprints.data.MaterialDef m = all.get(i);
			Identifier id = m.id();
			boolean on = chosen.contains(id);
			boolean off = avoided.contains(id);
			int bx = x0 + (k % cols) * PICK_CELL, by = gridTop + (k / cols) * PICK_CELL;
			Component name = m.getOrBlock(com.akf.blueprints.data.MaterialDef.Shape.BLOCK).getName();
			// 押すたびに：なし → 使う → 使わない → なし（R89）。使うが 16 なら、なし → 使わない。使わないが上まであれば、使う → なし
			String next = on ? (avoidFull ? "none" : "avoid") : off ? "none" : !full ? "use" : "avoid";
			Component tip = on ? Component.literal("● ").append(name).withStyle(ChatFormatting.YELLOW)
					: off ? Component.literal("× ").append(name).withStyle(ChatFormatting.RED) : name.copy();
			tip = tip.copy().append("\n").append(Component.translatable(on ? "screen.ak_blueprints.desk.pick.state.use" : off ? "screen.ak_blueprints.desk.pick.state.avoid"
					: "screen.ak_blueprints.desk.pick.state.none").withStyle(ChatFormatting.GRAY));
			tip = tip.copy().append("\n").append(Component.translatable("screen.ak_blueprints.desk.pick.next." + next).withStyle(ChatFormatting.DARK_GRAY));
			if (!on && !off && full) tip = tip.copy().append("\n").append(Component.translatable("screen.ak_blueprints.desk.pick.full", com.akf.blueprints.data.MaterialPicks.LIMIT).withStyle(ChatFormatting.GRAY));
			tip = tip.copy().append("\n").append(Component.translatable("screen.ak_blueprints.desk.pick.range.hint").withStyle(ChatFormatting.DARK_GRAY));
			Button b = addRenderableWidget(Button.builder(Component.empty(), btn -> {
				pendingPicks = on ? (avoidFull ? pendingPicks.with(pickPart, id, false) : pendingPicks.withAvoid(pickPart, id, true))
						: off ? pendingPicks.withAvoid(pickPart, id, false)
						: !full ? pendingPicks.with(pickPart, id, true) : pendingPicks.withAvoid(pickPart, id, true);
				openColorList();
			}).bounds(bx, by, PICK_CELL - 2, PICK_CELL - 2).tooltip(Tooltip.create(tip)).build());
			b.active = on || off || !full || !avoidFull;
			kindListButtons.add(b);
			pickIcons.add(new Object[] {bx + 1, by + 1, new net.minecraft.world.item.ItemStack(m.getOrBlock(com.akf.blueprints.data.MaterialDef.Shape.BLOCK).asItem()), on ? 1 : off ? 2 : 0, i});
		}
	}

	/** 材料の一覧のマス（{@link #pickIds} の番号）。マスの外・材料の一覧を開いていない時は -1（R113）。 */
	private int pickCellAt(double mx, double my) {
		if (pickCount <= 0 || mx < pickGridX || my < pickGridY) return -1;
		int dx = (int) mx - pickGridX, dy = (int) my - pickGridY;
		int col = dx / PICK_CELL, row = dy / PICK_CELL;
		if (col >= pickCols || dx % PICK_CELL >= PICK_CELL - 2 || dy % PICK_CELL >= PICK_CELL - 2) return -1;
		int k = row * pickCols + col;
		return k < pickCount ? pickFirst + k : -1;
	}

	/** 左ボタンで押した時に変わる先：選ばない → 使う（上まであれば使わない）→ 使わない → 選ばない（R89。1つずつ押す時と同じ）。 */
	private int pickNextState(Identifier id) {
		boolean full = pendingPicks.get(pickPart).size() >= com.akf.blueprints.data.MaterialPicks.LIMIT;
		return switch (pendingPicks.stateOf(pickPart, id)) {
			case com.akf.blueprints.data.MaterialPicks.USE -> com.akf.blueprints.data.MaterialPicks.AVOID;
			case com.akf.blueprints.data.MaterialPicks.AVOID -> com.akf.blueprints.data.MaterialPicks.NONE;
			default -> full ? com.akf.blueprints.data.MaterialPicks.AVOID : com.akf.blueprints.data.MaterialPicks.USE;
		};
	}

	/** ドラッグで選んでいる範囲：押したマスと今のマスを角にした四角の中のマス（{@link #pickIds} の番号。今のページの中だけ）。 */
	private List<Identifier> pickDragRange() {
		List<Identifier> out = new ArrayList<>();
		if (pickDragStart < 0) return out;
		int a = pickDragStart - pickFirst, b = pickDragEnd - pickFirst;
		int c0 = Math.min(a % pickCols, b % pickCols), c1 = Math.max(a % pickCols, b % pickCols);
		int r0 = Math.min(a / pickCols, b / pickCols), r1 = Math.max(a / pickCols, b / pickCols);
		for (int k = 0; k < pickCount; k++) {
			int c = k % pickCols, r = k / pickCols;
			if (c >= c0 && c <= c1 && r >= r0 && r <= r1) out.add(pickIds.get(pickFirst + k));
		}
		return out;
	}

	/**
	 * 材料の一覧を押した時（R113）：Shift＋左クリックなら、前に押したマスからこのマスまで（並びの順。ページをまたいでよい）を、前に押したマスの今の状態にする。
	 * そうでなければドラッグを始める（左は押したマスの変わる先、右は使わない。押したマスが使わないなら選ばない）。
	 */
	private boolean pickPressed(int cell, int button, boolean shiftDown) {
		Identifier id = pickIds.get(cell);
		if (button == MOUSE_LEFT && shiftDown && pickAnchor >= 0 && pickAnchor < pickIds.size()) {
			int state = pendingPicks.stateOf(pickPart, pickIds.get(pickAnchor));
			pendingPicks = pendingPicks.withState(pickPart, pickIds.subList(Math.min(pickAnchor, cell), Math.max(pickAnchor, cell) + 1), state);
			playPickSound();
			openColorList();
			return true;
		}
		pickDragStart = pickDragEnd = cell;
		pickDragState = button == MOUSE_RIGHT
				? (pendingPicks.stateOf(pickPart, id) == com.akf.blueprints.data.MaterialPicks.AVOID ? com.akf.blueprints.data.MaterialPicks.NONE : com.akf.blueprints.data.MaterialPicks.AVOID)
				: pickNextState(id);
		return true;
	}

	/** ドラッグを離した時：四角の中を同じ状態にする（1マスだけなら1つずつ押す時と同じ）。 */
	private void pickReleased() {
		pendingPicks = pendingPicks.withState(pickPart, pickDragRange(), pickDragState);
		pickAnchor = pickDragStart;
		pickDragStart = pickDragEnd = -1;
		playPickSound();
		openColorList();
	}

	private void playPickSound() {
		if (minecraft != null) net.minecraft.client.gui.components.AbstractWidget.playButtonClickSound(minecraft.getSoundManager());
	}

	/** 色・屋根の小窓の「決める」：変えた列だけ送って閉じる。 */
	private void applyFixed() {
		DeskView v = menu.view();
		if (v != null) {
			pendingFixed.forEach((gene, value) -> {
				if (v.fixed(gene, autoValue(gene)) != value) send("color", gene, value, 0, 0);
			});
			// 「形」のタブ（R106）：左の列から。平面の形を外す時は先に外す（張り出しの数を選べるように）
			for (String column : com.akf.blueprints.desk.ShapeColumns.COLUMNS) {
				int want = pendingShape.getOrDefault(column, -1);
				if (v.shape(column) != want) send("shape", column, want, 0, 0);
			}
			// 使う材料（R84）と使わない材料（R89）：外す物を先に送る（16・256 までの数え方のため）
			for (String part : com.akf.blueprints.data.MaterialPicks.PARTS) {
				List<Identifier> now = v.materialPicks().get(part), want = pendingPicks.get(part);
				List<Identifier> nowOff = v.materialPicks().avoided(part), wantOff = pendingPicks.avoided(part);
				if (now.equals(want) && nowOff.equals(wantOff)) continue;
				if (want.isEmpty() && wantOff.isEmpty()) {
					send("pick_clear", part, 0, 0, 0);
					continue;
				}
				for (Identifier id : now) if (!want.contains(id)) send("pick", part + " " + id, 0, 0, 0);
				for (Identifier id : nowOff) if (!wantOff.contains(id)) send("avoid", part + " " + id, 0, 0, 0);
				for (Identifier id : wantOff) if (!nowOff.contains(id)) send("avoid", part + " " + id, 1, 0, 0);
				for (Identifier id : want) if (!now.contains(id)) send("pick", part + " " + id, 1, 0, 0);
			}
		}
		closeKindList();
	}

	/**
	 * 案の比較（R56、design.md 2.17）を開く：案の欄の所に、左に親・右に案を同じ向き・同じ大きさで並べ、右にまとまりごとの違いと数の違いを出す。
	 * 親の無い案（最初の世代）・野生の案では開かない。掛け合わせた案で2つ目の親が分かれば「親を切りかえる」を出す。
	 */
	private void openCompare(int slot) {
		DeskView v = menu.view();
		if (v == null || v.parent() == null || slot >= v.candidates().size() || v.origin(slot) == com.akf.blueprints.core.evolve.Origin.WILD) return;
		closeKindList();
		compareSlot = slot;
		compareSecond = false;
		compareYaw = yawOffset[slot];
		compareKey = null;
		// 2つ目の親を変えた案（R65）は、2つ目の親と比べる
		if (v.origin(slot) == com.akf.blueprints.core.evolve.Origin.MUTATED_SECOND && v.secondParent() != null) compareSecond = true;
		// 戻る（R68）：文の欄のいちばん下の左。掛け合わせた案なら、右に「親を切りかえる」
		Rect r = compareText();
		Component backText = Component.translatable("screen.ak_blueprints.desk.compare.back");
		compareBack = addRenderableWidget(Button.builder(backText, b -> closeKindList()).bounds(r.x0(), r.y1() - ROW_H, fit(backText, 40), ROW_H).build());
		if (v.origin(slot) == com.akf.blueprints.core.evolve.Origin.CROSSED && v.secondParent() != null) {
			int sx = compareBack.getX() + compareBack.getWidth() + 2;
			compareSwitch = addRenderableWidget(Button.builder(Component.translatable("screen.ak_blueprints.desk.compare.switch"), b -> {
				compareSecond = !compareSecond;
				compareKey = null;
			}).bounds(sx, r.y1() - ROW_H, r.x1() - sx, ROW_H).build());
		}
		kindListOpen = true;
		zoomed = -1;
		refresh();
	}

	/** 画面の中の四角。 */
	private record Rect(int x0, int y0, int x1, int y1) {
	}

	/** 比べる表示の、文の欄（右）。 */
	private Rect compareText() {
		int x0 = M, x1 = width - M;
		int textW = Math.max(150, (x1 - x0) * 2 / 5);
		return new Rect(x1 - textW, CARDS_TOP + 3, x1 - 3, cardsBottom() - 3);
	}

	/** 比べる親（2つ目の親を選んでいて、分かればそれ）。 */
	private @Nullable Genome compareParent(DeskView v) {
		return compareSecond && v.secondParent() != null ? v.secondParent() : v.parent();
	}

	/** 比べる表示を描く（案の欄の所に重ねる）。 */
	private void extractCompare(GuiGraphicsExtractor g, DeskView v, float spin) {
		Genome parent = compareParent(v);
		if (compareSlot >= v.candidates().size() || parent == null) return;
		Genome candidate = v.candidates().get(compareSlot);
		Rect text = compareText();
		int x0 = M, x1 = text.x0() - M, mid = (x0 + x1) / 2, y0 = CARDS_TOP + 3 + font.lineHeight + 2, y1 = cardsBottom();
		g.text(font, Component.translatable(compareSecond ? "screen.ak_blueprints.desk.compare.second_parent" : "screen.ak_blueprints.desk.compare.parent"),
				x0 + 3, CARDS_TOP + 3, MUTED);
		g.text(font, Component.translatable("screen.ak_blueprints.desk.compare.candidate", compareSlot + 1), mid + 3, CARDS_TOP + 3, FIRST);
		g.fill(mid, CARDS_TOP + 2, mid + 1, y1 - 2, 0xFF404048);
		Optional<DeskMeshes.Built> pb = DeskMeshes.get(v, parent);
		Optional<DeskMeshes.Built> cb = DeskMeshes.get(v, candidate);
		if (pb.isPresent() && cb.isPresent()) {
			// 同じ大きさで並べる（小さい方の倍率にそろえる）
			float scale = Math.min(PreviewRenderState.fitScale(pb.get().mesh(), mid - x0, y1 - y0, PITCH), PreviewRenderState.fitScale(cb.get().mesh(), x1 - mid, y1 - y0, PITCH));
			float yaw = spin + compareYaw;
			g.guiRenderState.addPicturesInPictureState(new PreviewRenderState(pb.get().mesh(), yaw, PITCH, x0, y0, mid, y1, scale, null));
			g.guiRenderState.addPicturesInPictureState(new PreviewRenderState(cb.get().mesh(), yaw, PITCH, mid + 1, y0, x1, y1, scale, null));
		}
		// 文の欄：数の違い → まとまりごとの行
		Object key = java.util.List.of(v, compareSlot, compareSecond);
		if (!key.equals(compareKey)) {
			compareKey = key;
			// 掛け合わせた案は、まとまりごとにどちらの親から来たかも出す（R68）
			boolean crossed = v.origin(compareSlot) == com.akf.blueprints.core.evolve.Origin.CROSSED && v.secondParent() != null;
			compareLines = DeskDescriptions.compare(v, parent, candidate, crossed ? v.parent() : null, crossed ? v.secondParent() : null);
		}
		int tx = text.x0(), tw = text.x1() - text.x0(), ty = text.y0();
		int bottom = compareBack != null ? compareBack.getY() - 2 : text.y1();
		if (pb.isPresent() && cb.isPresent()) {
			DeskMeshes.Built p = pb.get(), c = cb.get();
			String size = p.width() + "×" + p.depth() + "×" + p.height();
			String size2 = c.width() + "×" + c.depth() + "×" + c.height();
			ty = line(g, Component.translatable("screen.ak_blueprints.desk.compare.size", size, size2), tx, ty, tw, TEXT);
			int d = c.blocks() - p.blocks();
			String diff = d > 0 ? "+" + d : d < 0 ? String.valueOf(d) : "±0";
			ty = line(g, Component.translatable("screen.ak_blueprints.desk.compare.blocks", p.blocks(), c.blocks(), diff), tx, ty, tw, TEXT);
			ty += 3;
		}
		// 変わったまとまりは文を添えて上に、同じまとまりは1行にまとめて下に。入らなければ文を減らし、それでも入らなければ「…」
		int fit = Math.max(0, (bottom - ty) / (font.lineHeight + 1));
		List<net.minecraft.util.FormattedCharSequence> rows = new ArrayList<>();
		List<int[]> style = new ArrayList<>(); // {字下げ, 色}
		for (int keep = DeskDescriptions.COMPARE_SENTENCES; keep >= 0; keep--) {
			rows.clear();
			style.clear();
			compareRows(rows, style, keep, tw);
			if (rows.size() <= fit) break;
		}
		for (int i = 0; i < rows.size() && i < fit; i++) {
			if (i == fit - 1 && rows.size() > fit) {
				g.text(font, "…", tx, ty, 0xFF808080);
				break;
			}
			g.text(font, rows.get(i), tx + style.get(i)[0], ty, style.get(i)[1]);
			ty += font.lineHeight + 1;
		}
	}

	/** 比べる表示のまとまりの行を作る。変わったまとまりの文は {@code keep} 個まで。 */
	private void compareRows(List<net.minecraft.util.FormattedCharSequence> rows, List<int[]> style, int keep, int tw) {
		List<Component> same = new ArrayList<>();
		for (DeskDescriptions.GroupLine l : compareLines) {
			Component group = Component.translatable("group.ak_blueprints." + l.group());
			if (!l.changed()) {
				same.add(group);
				continue;
			}
			Component head = Component.translatable("screen.ak_blueprints.desk.compare.changed", group);
			if (l.source() != null) head = Component.translatable(l.source()).append(" ").append(head);
			addRows(rows, style, head, 0, FIRST, tw);
			for (Component sentence : l.sentences().subList(0, Math.min(keep, l.sentences().size()))) addRows(rows, style, sentence, 8, DESCRIBE, tw);
		}
		if (!same.isEmpty()) {
			net.minecraft.network.chat.MutableComponent names = Component.empty();
			for (int i = 0; i < same.size(); i++) {
				if (i > 0) names.append(Component.translatable("screen.ak_blueprints.desk.compare.separator"));
				names.append(same.get(i));
			}
			addRows(rows, style, Component.translatable("screen.ak_blueprints.desk.compare.same", names), 0, 0xFF808080, tw);
		}
	}

	/** {@code text} を幅 {@code w} で折り返して行に足す（字下げ {@code indent}）。 */
	private void addRows(List<net.minecraft.util.FormattedCharSequence> rows, List<int[]> style, Component text, int indent, int color, int w) {
		for (net.minecraft.util.FormattedCharSequence row : font.split(text, w - indent)) {
			rows.add(row);
			style.add(new int[] { indent, color });
		}
	}

	/** 1行（入らなければ切る）を描き、次の行の y を返す。 */
	private int line(GuiGraphicsExtractor g, Component text, int x, int y, int w, int color) {
		g.text(font, font.plainSubstrByWidth(text.getString(), w), x, y, color);
		return y + font.lineHeight + 1;
	}

	private void choosePalette(Identifier id) {
		DeskView v = menu.view();
		if (v != null && !id.equals(v.palette())) send("palette", id.toString(), 0, 0, 0);
		closeKindList();
	}

	private void closeKindList() {
		for (Button b : kindListButtons) removeWidget(b);
		kindListButtons.clear();
		kindListHeaders.clear();
		paletteListOpen = false;
		colorListOpen = false;
		colorSwatches.clear();
		pickIcons.clear();
		pickCount = 0;
		pickDragStart = pickDragEnd = -1;
		if (compareSwitch != null) removeWidget(compareSwitch);
		compareSwitch = null;
		if (compareBack != null) removeWidget(compareBack);
		compareBack = null;
		compareSlot = -1;
		if (kindListOpen) {
			kindListOpen = false;
			refresh();
		}
	}

	/** 確かめの「変える」「戻す」。 */
	private void confirmPending() {
		if (pendingKind != null) send("kind", pendingKind.toString(), 0, 0, 0);
		else if (pendingFirst) send("first", "", 0, 0, 0);
		cancelPending();
	}

	private void cancelPending() {
		pendingKind = null;
		pendingFirst = false;
	}

	/** 確かめの小窓が出ているか。 */
	private boolean asking() {
		return pendingKind != null || pendingFirst;
	}

	/** 確かめの文。 */
	private Component askText() {
		return pendingKind != null ? Component.translatable("screen.ak_blueprints.desk.kind.ask", BlueprintItem.kindName(pendingKind))
				: Component.translatable("screen.ak_blueprints.desk.first.ask");
	}

	/**
	 * 確かめの小窓の場所 {x0, y0, x1, y1, 文の行の数}。GUI の大きさが最小でも入るよう、幅は画面に合わせ、文は折り返す。
	 * ボタンもここで並べる（真ん中にそろえる）。
	 */
	private int[] askBox() {
		int pad = 8;
		int buttonsW = askConfirm.getWidth() + 6 + askCancel.getWidth();
		int w = Math.max(buttonsW + 2 * pad, Math.min(ASK_W, width - 2 * M));
		int lines = Math.max(1, font.split(askText(), w - 2 * pad).size());
		int h = pad + lines * font.lineHeight + pad + askConfirm.getHeight() + pad;
		int x0 = (width - w) / 2, y0 = Math.max(M, (height - h) / 2);
		int by = y0 + h - pad - askConfirm.getHeight();
		int bx = (width - buttonsW) / 2;
		askConfirm.setPosition(bx, by);
		askCancel.setPosition(bx + askConfirm.getWidth() + 6, by);
		return new int[] {x0, y0, x0 + w, y0 + h, lines};
	}

	private void cyclePalette() {
		DeskView v = menu.view();
		List<Identifier> palettes = ClientDefinitions.current().palettes().stream().map(PaletteDef::id).toList();
		if (v == null || palettes.isEmpty()) return;
		send("palette", step(palettes, v.palette(), shift() ? -1 : 1).toString(), 0, 0, 0);
	}

	private static Identifier step(List<Identifier> list, Identifier now, int by) {
		int i = list.indexOf(now);
		return list.get(Math.floorMod((i < 0 ? 0 : i) + by, list.size()));
	}

	private void changeSite(int axis, int sign) {
		DeskView v = menu.view();
		if (v == null) return;
		int by = sign * (shift() ? 3 : 1);
		int w = v.width() + (axis == 0 ? by : 0);
		int d = v.depth() + (axis == 1 ? by : 0);
		int h = v.height() + (axis == 2 ? by : 0);
		send("site", "", w, d, h);
	}

	// ---- 表示の更新 ----

	@Override
	protected void containerTick() {
		super.containerTick();
		if (menu.view() != shown) {
			shown = menu.view();
			// 比べていた案・親が無くなったら、比べる表示を閉じる（種類を変えた時など）
			if (compareSlot >= 0 && (shown == null || compareParent(shown) == null || compareSlot >= shown.candidates().size())) closeKindList();
			refresh();
		}
		// 確かめの小窓（12c-2）。種類のボタンの文字は、「変える」を押すまで今の種類のまま（refresh で付ける）
		askConfirm.setVisible(asking());
		askCancel.setVisible(asking());
		askConfirm.setMessage(Component.translatable(pendingKind != null ? "screen.ak_blueprints.desk.kind.confirm" : "screen.ak_blueprints.desk.first.confirm"));
	}

	/** 届いた状態に合わせて、ボタンの文字と使えるかを変える。 */
	private void refresh() {
		DeskView v = shown;
		boolean ready = v != null;
		for (Button b : allButtons()) b.active = ready;
		nameBox.setEditable(ready);
		if (!ready) {
			kindButton.setMessage(Component.translatable("screen.ak_blueprints.desk.loading"));
			paletteButton.setMessage(Component.empty());
			makeButton.setMessage(Component.translatable("screen.ak_blueprints.desk.make", DeskRules.paperCost()));
			makeButton.setVisible(false);
			exportButton.setVisible(false);
			inputSelectButton.setVisible(false);
			inputTakeButton.setVisible(false);
			return;
		}
		Definitions defs = ClientDefinitions.current();
		kindButton.setMessage(Component.translatable("screen.ak_blueprints.desk.kind", BlueprintItem.kindName(v.kind())));
		paletteButton.setMessage(Component.translatable("screen.ak_blueprints.desk.palette", BlueprintItem.paletteName(v.palette())));

		Optional<KindDef> kind = defs.kind(v.kind());
		int[] value = {v.width(), v.depth(), v.height()};
		for (int i = 0; i < SITE_AXES.size(); i++) {
			int max = new int[] {v.maxWidth(), v.maxDepth(), v.maxHeight()}[i];
			// 種類の最小（min_site。段階11）まで
			com.akf.blueprints.core.layout.Site minSite = kind.map(KindDef::minSite).orElse(com.akf.blueprints.core.layout.Site.DEFAULT_MIN);
			int min = new int[] {minSite.width(), minSite.depth(), minSite.height()}[i];
			siteMinus.get(i).active = value[i] > min;
			sitePlus.get(i).active = value[i] < max;
		}

		Change[] changes = Change.values();
		for (int i = 0; i < changes.length; i++) {
			boolean on = changes[i].id().equals(v.change());
			Component name = Component.translatable("change.ak_blueprints." + changes[i].id());
			changeButtons.get(i).setMessage(on ? Component.literal("● ").append(name).withStyle(ChatFormatting.YELLOW) : name);
		}

		lockGroups.clear();
		kind.ifPresent(k -> lockGroups.addAll(k.spec().groups()));
		for (int i = 0; i < lockButtons.size(); i++) {
			Button b = lockButtons.get(i);
			b.setVisible(i < lockGroups.size());
			if (!b.isVisible()) continue;
			String g = lockGroups.get(i);
			boolean locked = v.locks().contains(g);
			Component name = Component.translatable("group.ak_blueprints." + g);
			b.setMessage(locked ? Component.literal("■").append(name).withStyle(ChatFormatting.YELLOW) : Component.literal("□").append(name));
		}
		layoutRow2();

		for (int i = 0; i < minusButtons.size(); i++) {
			Button minus = minusButtons.get(i);
			Button plus = plusButtons.get(i);
			boolean shown = !kindListOpen && i < v.candidates().size() && (zoomed < 0 || zoomed == i);
			minus.setVisible(shown);
			plus.setVisible(shown);
			int rating = v.rating(i);
			minus.active = rating > -2;
			plus.active = rating < 2;
			int[] row = rateRow(i);
			minus.setX(row[0]);
			minus.setY(row[1]);
			plus.setX(row[0] + row[2] - RATE_W);
			plus.setY(row[1]);
		}

		int count = v.selected().size();
		boolean anyRating = count > 0 || java.util.stream.IntStream.range(0, v.candidates().size()).anyMatch(k -> v.rating(k) != 0);
		nextButton.active = anyRating;
		clearButton.active = anyRating;
		nextButton.setTooltip(Tooltip.create(Component.translatable(count == 0 ? (anyRating ? "screen.ak_blueprints.desk.next.dislike" : "screen.ak_blueprints.desk.next.none")
				: count == 1 ? "screen.ak_blueprints.desk.next.one" : "screen.ak_blueprints.desk.next.two")));
		backButton.active = v.canBack();
		firstButton.active = v.canBack();
		if (!v.canBack()) pendingFirst = false;
		// 一覧・小窓・比べる表示を開いている間は、世代を動かすボタンを押せない（小窓の「戻る」と、世代の「戻る」を取りちがえないため。R67・R68）
		if (kindListOpen) {
			nextButton.active = false;
			rejectButton.active = false;
			clearButton.active = false;
			backButton.active = false;
			firstButton.active = false;
		}

		boolean hasInput = !v.input().isEmpty();
		inputSelectButton.setVisible(hasInput);
		inputTakeButton.setVisible(hasInput);
		int order = v.selected().indexOf(DeskRules.INPUT_SLOT);
		inputSelectButton.setMessage(order < 0 ? Component.translatable("screen.ak_blueprints.desk.select")
				: Component.translatable("screen.ak_blueprints.desk.selected", order + 1).withStyle(order == 0 ? ChatFormatting.YELLOW : ChatFormatting.AQUA));

		// 「設計図にする」「書き出す」は、大きくした案の欄の右下だけに出す（評価は見ない。R81）
		boolean zoomedShown = zoomedCandidate(v) >= 0;
		makeButton.setVisible(zoomedShown);
		exportButton.setVisible(zoomedShown);
		makeButton.setMessage(v.paperCost() > 0 ? Component.translatable("screen.ak_blueprints.desk.make", v.paperCost())
				: Component.translatable("screen.ak_blueprints.desk.make.free"));
		makeButton.setWidth(fit(makeButton.getMessage(), 100));
		exportButton.setX(width - M - exportButton.getWidth());
		exportButton.setY(zoomActionY());
		makeButton.setX(exportButton.getX() - 2 - makeButton.getWidth());
		makeButton.setY(zoomActionY());
	}

	/**
	 * 2段目（変化の大きさ・止める）の幅を、文字の長さに合わせて決め直す。どのボタンにも文字が入る幅をとり、残りは同じだけ足す。
	 * 選んだ・止めた時の印（●・■）が付いても幅が変わらないように、印を付けた長さで測る。入りきらない時は、長さの割合で縮める。
	 */
	private void layoutRow2() {
		List<Button> row = new ArrayList<>();
		List<Integer> need = new ArrayList<>();
		Change[] changes = Change.values();
		for (int i = 0; i < changes.length; i++) {
			row.add(changeButtons.get(i));
			need.add(font.width(Component.literal("● ").append(Component.translatable("change.ak_blueprints." + changes[i].id()))) + 8);
		}
		int changeCount = row.size();
		for (int i = 0; i < lockButtons.size() && i < lockGroups.size(); i++) {
			Component name = Component.translatable("group.ak_blueprints." + lockGroups.get(i));
			row.add(lockButtons.get(i));
			need.add(Math.max(font.width(Component.literal("■").append(name)), font.width(Component.literal("□").append(name))) + 8);
		}
		int space = width - 2 * M - CLOSE_W - 4 - 2 * (row.size() - 1) - 6;
		int sum = need.stream().mapToInt(Integer::intValue).sum();
		int extra = Math.max(0, space - sum) / row.size();
		int x = M;
		for (int i = 0; i < row.size(); i++) {
			if (i == changeCount) x += 6;
			int w = sum <= space ? need.get(i) + extra : need.get(i) * space / sum;
			row.get(i).setX(x);
			row.get(i).setWidth(w);
			x += w + 2;
		}
	}

	private List<Button> allButtons() {
		List<Button> out = new ArrayList<>();
		out.add(kindButton);
		out.add(paletteButton);
		out.addAll(siteMinus);
		out.addAll(sitePlus);
		out.addAll(changeButtons);
		out.addAll(lockButtons);
		out.addAll(minusButtons);
		out.addAll(plusButtons);
		out.add(nextButton);
		out.add(importButton);
		out.add(rejectButton);
		out.add(clearButton);
		out.add(backButton);
		out.add(firstButton);
		out.add(colorButton);
		out.add(inputSelectButton);
		out.add(inputTakeButton);
		out.add(makeButton);
		out.add(exportButton);
		return out;
	}

	// ---- 描く ----

	@Override
	public void extractBackground(GuiGraphicsExtractor g) {
		super.extractBackground(g);
		int mouseX = g.mouseX(), mouseY = g.mouseY();
		DeskView v = menu.view();
		if (v == null) {
			g.centeredText(font, Component.translatable("screen.ak_blueprints.desk.loading"), width / 2, height / 2, TEXT);
			return;
		}
		// 敷地の数
		String[] keys = {"screen.ak_blueprints.desk.site.width", "screen.ak_blueprints.desk.site.depth", "screen.ak_blueprints.desk.site.height"};
		int[] value = {v.width(), v.depth(), v.height()};
		for (int i = 0; i < 3; i++) {
			Button minus = siteMinus.get(i);
			g.centeredText(font, Component.translatable(keys[i], value[i]), minus.getX() + 12 + SITE_VALUE_W / 2, TOP1 + 4, TEXT);
		}
		// 種類の一覧（R52）：開いている間は案を描かない（絵が一覧の上に重ならないように）
		if (kindListOpen) {
			g.fill(M, CARDS_TOP, width - M, cardsBottom(), CARD_BG);
			for (Object[] h : kindListHeaders) {
				// 4つ目からは翻訳の引数（使う材料のページ。R84）
				Component text = h.length > 3 ? Component.translatable((String) h[0], java.util.Arrays.copyOfRange(h, 3, h.length)) : Component.translatable((String) h[0]);
				g.text(font, text, (int) h[1] + 4, h.length > 2 ? (int) h[2] : CARDS_TOP + 4, FIRST);
			}
		}
		// 案の比較（R56）
		if (compareSlot >= 0) extractCompare(g, v, (Util.getMillis() % 72000L) / 72000.0F * 360.0F);
		// 案
		float spin = (Util.getMillis() % 72000L) / 72000.0F * 360.0F;
		for (int i = 0; i < v.candidates().size() && i < DeskRules.MAX_COUNT && !kindListOpen; i++) {
			if (zoomed >= 0 && zoomed != i) continue;
			int x0 = zoomed == i ? M : cardX(i);
			int x1 = pictureRight(i);
			int y0 = zoomed == i ? CARDS_TOP : cardY(i);
			int y1 = pictureBottom(i);
			g.fill(x0, y0, x1, y1, CARD_BG);
			int order = v.selected().indexOf(i);
			int rating = v.rating(i);
			if (order >= 0) g.outline(x0 - 1, y0 - 1, x1 - x0 + 2, y1 - y0 + 2, order == 0 ? FIRST : SECOND);
			else if (rating < 0) g.outline(x0 - 1, y0 - 1, x1 - x0 + 2, y1 - y0 + 2, MINUS);
			Genome genome = v.candidates().get(i);
			Optional<DeskMeshes.Built> built = DeskMeshes.get(v, genome);
			if (built.isPresent()) {
				DeskMeshes.Built b = built.get();
				float scale = PreviewRenderState.fitScale(b.mesh(), x1 - x0, y1 - y0, PITCH);
				g.guiRenderState.addPicturesInPictureState(new PreviewRenderState(b.mesh(), spin + i * 25.0F + yawOffset[i], PITCH, x0, y0, x1, y1, scale, null));
			} else {
				g.centeredText(font, Component.translatable("screen.ak_blueprints.desk.unknown_kind"), (x0 + x1) / 2, (y0 + y1) / 2, MUTED);
			}
			g.text(font, Component.literal(String.valueOf(i + 1)), x0 + 3, y0 + 3, order == 0 ? FIRST : order == 1 ? SECOND : MUTED);
			// 評価（R78）：番号の右に
			if (rating != 0) g.text(font, Component.literal(signed(rating)), x0 + 5 + font.width(String.valueOf(i + 1)), y0 + 3, rating > 0 ? (order == 0 ? FIRST : SECOND) : MINUS);
			// 「−」と「＋」の間：評価の数（押せない。0 の時は案内）。マウスを乗せると付け方の説明
			int[] row = rateRow(i);
			int lx0 = row[0] + RATE_W, lx1 = row[0] + row[2] - RATE_W;
			if (lx1 - lx0 > 4) {
				g.fill(lx0, row[1], lx1, row[1] + SELECT_H, CARD_BG);
				Component label = ratingText(v, i);
				String shown = font.plainSubstrByWidth(label.getString(), lx1 - lx0 - 4);
				g.centeredText(font, Component.literal(shown).withStyle(label.getStyle()), (lx0 + lx1) / 2, row[1] + (SELECT_H - font.lineHeight) / 2 + 1, TEXT);
				if (mouseX >= lx0 && mouseX < lx1 && mouseY >= row[1] && mouseY < row[1] + SELECT_H) {
					g.setTooltipForNextFrame(font, Tooltip.splitTooltip(minecraft, Component.translatable("screen.ak_blueprints.desk.rate.tooltip")), mouseX, mouseY);
				}
			}
			// 案の説明（R35）：いちばん目立つ1つを、絵の下のはしに1行
			List<Component> lines = descriptions(v, i);
			if (!lines.isEmpty() && x1 - x0 > 20) {
				// 掛け合わせた案は、どれも同じ「掛け合わせた」にならないよう、その次の行（いちばん目立つ違い）を出す
				Component first = v.origin(i) == com.akf.blueprints.core.evolve.Origin.CROSSED && lines.size() > 1 ? lines.get(1) : lines.getFirst();
				String line = font.plainSubstrByWidth(first.getString(), x1 - x0 - 6);
				g.text(font, line, x0 + 3, y1 - font.lineHeight - 1, DESCRIBE);
			}
			// 大きくした案：「設計図にする」「書き出す」の段（R81）
			if (zoomed == i) {
				g.fill(x0, zoomActionY(), width - M, zoomActionY() + SELECT_H, CARD_BG);
				extractMaterials(g, v, i, mouseX, mouseY);
			}
			if (v.wildSlot() == i || v.origin(i) == com.akf.blueprints.core.evolve.Origin.WILD) {
				Component wild = Component.translatable("screen.ak_blueprints.desk.wild");
				g.text(font, wild, x1 - 3 - font.width(wild), y0 + 3, 0xFF90E090);
			}
		}
		// 下の段の文字：枠
		int inputLeft = bookButton.getX() + bookButton.getWidth() + 10;
		BlueprintComponent input = v.inputBlueprint();
		if (input != null) {
			int right = inputSelectButton.getX() - 4;
			int textLeft = inputLeft + 18;
			if (right - inputLeft >= 16) g.item(v.input(), inputLeft, bottom1());
			if (right - textLeft > 10) {
				g.text(font, font.plainSubstrByWidth(v.input().getHoverName().getString(), right - textLeft), textLeft, bottom1() + 4, TEXT);
			}
		} else {
			String hint = font.plainSubstrByWidth(Component.translatable("screen.ak_blueprints.desk.input.empty").getString(), width - M - inputLeft);
			int hintX = width - M - font.width(hint);
			g.text(font, hint, hintX, bottom1() + 4, MUTED);
			if (mouseX >= hintX && mouseX < width - M && mouseY >= bottom1() && mouseY < bottom1() + ROW_H) {
				g.setTooltipForNextFrame(font, Tooltip.splitTooltip(minecraft, Component.translatable("screen.ak_blueprints.desk.input.empty.tooltip")), mouseX, mouseY);
			}
		}
		// 名前の欄の右：大きくすると設計図にできるという案内（R81）。大きくしている時は出さない
		if (zoomedCandidate(v) < 0 && !kindListOpen) {
			int hx = importButton.getX() + importButton.getWidth() + 6;
			int right = village(v) ? memberX0() - 4 - font.width(Component.translatable("screen.ak_blueprints.desk.members")) - 6 : width - M;
			if (right - hx > 20) {
				String hint = font.plainSubstrByWidth(Component.translatable("screen.ak_blueprints.desk.zoom_hint").getString(), right - hx);
				g.text(font, hint, hx, bottom2() + 4, MUTED);
			}
		}
		// 区画図の建物の枠（R55）：下の2段目の右
		if (village(v)) {
			int mx0 = memberX0(), my = bottom2();
			Component label = Component.translatable("screen.ak_blueprints.desk.members");
			int lx = mx0 - 4 - font.width(label);
			if (lx > zoomHintRight() + 2) g.text(font, label, lx, my + 4, TEXT);
			for (int i = 0; i < com.akf.blueprints.core.layout.VillageLayout.MEMBER_SLOTS; i++) {
				int sx = mx0 + i * MEMBER_W;
				g.fill(sx, my, sx + MEMBER_W - 1, my + ROW_H, 0xFF303030);
				g.fill(sx + 1, my + 1, sx + MEMBER_W - 2, my + ROW_H - 1, 0xFF181818);
				boolean filled = i < v.members().size();
				if (filled) g.item(v.members().get(i), sx, my);
				if (mouseX >= sx && mouseX < sx + MEMBER_W - 1 && mouseY >= my && mouseY < my + ROW_H) {
					Component tip = filled ? Component.translatable("screen.ak_blueprints.desk.members.take", v.members().get(i).getHoverName())
							: Component.translatable("screen.ak_blueprints.desk.members.empty");
					g.setTooltipForNextFrame(font, Tooltip.splitTooltip(minecraft, tip), mouseX, mouseY);
				}
			}
		}
		// 知らせ・世代（いちばん下の右）
		int noticeY = bottom2() + ROW_H + 3;
		Component gen = Component.translatable("screen.ak_blueprints.desk.generation", v.generation());
		g.text(font, gen, width - M - font.width(gen), noticeY, TEXT);
		if (!v.notice().isEmpty()) {
			boolean good = v.notice().endsWith(".made");
			g.text(font, Component.translatable(v.notice()), M, noticeY, good ? 0xFF80E080 : 0xFFFF7070);
		} else {
			g.text(font, Component.translatable("screen.ak_blueprints.desk.break_warning"), M, noticeY, 0xFF707070);
		}
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor g) {
		// 題と「持ち物」は出さない
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		if (asking()) {
			// うしろはマウスが無いものとして描く（光る・説明が出るを止める）。その上を暗くして、小窓を重ねる
			g.extractWithoutMouse(() -> super.extractRenderState(g));
			extractAsk(g);
			return;
		}
		super.extractRenderState(g);
		int mouseX = g.mouseX(), mouseY = g.mouseY();
		// 色の一覧の色見本（R63）：ボタンの左に
		for (int[] sw : colorSwatches) {
			g.fill(sw[0], sw[1], sw[0] + 10, sw[1] + 12, 0xFF000000);
			g.fill(sw[0] + 1, sw[1] + 1, sw[0] + 9, sw[1] + 11, sw[2]);
		}
		// 使う材料の一覧の絵（R84）：使う物は黄色の枠、使わない物（R89）は暗くして赤の枠と「×」
		for (Object[] icon : pickIcons) {
			int ix = (int) icon[0], iy = (int) icon[1], state = (int) icon[3];
			g.item((net.minecraft.world.item.ItemStack) icon[2], ix, iy);
			if (state == 1) g.outline(ix - 1, iy - 1, PICK_CELL - 2, PICK_CELL - 2, FIRST);
			else if (state == 2) {
				g.fill(ix, iy, ix + 16, iy + 16, 0x90000000);
				g.outline(ix - 1, iy - 1, PICK_CELL - 2, PICK_CELL - 2, MINUS);
				g.centeredText(font, Component.literal("×"), ix + 8, iy + 4, MINUS);
			}
		}
		// ドラッグで選んでいる範囲（R113）：当てる状態の色で塗る（使う：黄色・使わない：赤・選ばない：白）
		if (pickDragStart >= 0) {
			List<Identifier> range = pickDragRange();
			int tint = pickDragState == com.akf.blueprints.data.MaterialPicks.USE ? 0x70FFD040
					: pickDragState == com.akf.blueprints.data.MaterialPicks.AVOID ? 0x70FF6060 : 0x70FFFFFF;
			for (Object[] icon : pickIcons) {
				if (!range.contains(pickIds.get((int) icon[4]))) continue;
				int ix = (int) icon[0], iy = (int) icon[1];
				g.fill(ix - 1, iy - 1, ix + PICK_CELL - 3, iy + PICK_CELL - 3, tint);
			}
		}
		DeskView v = menu.view();
		if (v == null) return;
		int i = cardAt(mouseX, mouseY);
		if (i >= 0 && dragging < 0) {
			List<Component> lines = descriptions(v, i);
			DeskMeshes.get(v, v.candidates().get(i)).ifPresent(b -> {
				List<Component> tip = new ArrayList<>();
				tip.add(Component.translatable("screen.ak_blueprints.desk.card.size", b.width(), b.depth(), b.height()));
				tip.add(Component.translatable("screen.ak_blueprints.desk.card.blocks", b.blocks()).withStyle(ChatFormatting.GRAY));
				// 建てやすさの目安（I27）：材料の種類の数（少ない・ふつう・多い）と、階のある種類は階の数
				int kinds = b.materials().size(), floors = v.candidates().get(i).get("floors", -1);
				Component ease = Component.translatable(com.akf.blueprints.desk.BuildEase.key(kinds));
				tip.add((floors > 0 ? Component.translatable("screen.ak_blueprints.desk.card.ease.floors", kinds, ease, floors)
						: Component.translatable("screen.ak_blueprints.desk.card.ease", kinds, ease)).withStyle(ChatFormatting.GRAY));
				// 中で敵がわく暗い床（R119）：中の明かりの無い家など
				if (b.darkFloors() > 0) tip.add(Component.translatable("screen.ak_blueprints.desk.card.dark", b.darkFloors()).withStyle(ChatFormatting.GOLD));
				// 要る材料（R88）：多い順に5つまで。大きくして右に一覧が出ている時は出さない
				if (zoomed != i || materialPanelWidth() == 0) {
					int n = 0;
					for (Map.Entry<String, Integer> e : b.materials().entrySet()) {
						if (n++ == TOOLTIP_MATERIALS) break;
						tip.add(Component.translatable("screen.ak_blueprints.desk.card.material", materialStack(e.getKey()).getHoverName(), e.getValue())
								.withStyle(ChatFormatting.GRAY));
					}
					if (b.materials().size() > TOOLTIP_MATERIALS) {
						tip.add(Component.translatable("screen.ak_blueprints.desk.card.material.more", b.materials().size() - TOOLTIP_MATERIALS)
								.withStyle(ChatFormatting.GRAY));
					}
				}
				for (Component line : lines) tip.add(line.copy().withStyle(ChatFormatting.YELLOW)); // 案の説明（R35）
				tip.add(Component.translatable("screen.ak_blueprints.desk.card.hint").withStyle(ChatFormatting.DARK_GRAY));
				g.setTooltipForNextFrame(font, tip, Optional.empty(), mouseX, mouseY);
			});
		}
	}

	/** 案にマウスを乗せた時の説明に出す材料の数（R88）。 */
	private static final int TOOLTIP_MATERIALS = 5;

	/** アイテムの ID の絵（読めなければ空）。 */
	private static ItemStack materialStack(String id) {
		Identifier key = Identifier.tryParse(id);
		return key == null ? ItemStack.EMPTY : net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(key).map(ItemStack::new).orElse(ItemStack.EMPTY);
	}

	/** 大きくした案の右の、要る材料の一覧（R88）。多い順に、絵・名前・数。入りきらなければホイールで送る。 */
	private void extractMaterials(GuiGraphicsExtractor g, DeskView v, int i, int mouseX, int mouseY) {
		int pw = materialPanelWidth();
		if (pw == 0) return;
		Optional<DeskMeshes.Built> built = DeskMeshes.get(v, v.candidates().get(i));
		if (built.isEmpty()) return;
		DeskMeshes.Built b = built.get();
		if (materialShown != b) {
			materialShown = b;
			materialScroll = 0;
		}
		int x0 = width - M - pw, x1 = width - M, y0 = CARDS_TOP, y1 = pictureBottom(i);
		g.fill(x0, y0, x1, y1, CARD_BG);
		Component head = Component.translatable("screen.ak_blueprints.desk.materials", b.blocks());
		g.text(font, font.plainSubstrByWidth(head.getString(), pw - 6), x0 + 3, y0 + 3, TEXT);
		List<Map.Entry<String, Integer>> list = new ArrayList<>(b.materials().entrySet());
		int listTop = y0 + font.lineHeight + 6;
		int rows = materialRows(i);
		materialScroll = Math.max(0, Math.min(materialScroll, list.size() - rows));
		for (int r = 0; r < rows && materialScroll + r < list.size(); r++) {
			Map.Entry<String, Integer> e = list.get(materialScroll + r);
			ItemStack stack = materialStack(e.getKey());
			int ry = listTop + r * MATERIAL_ROW;
			g.item(stack, x0 + 3, ry);
			String count = String.valueOf(e.getValue());
			int countX = x1 - 4 - font.width(count);
			g.text(font, count, countX, ry + 4, TEXT);
			Component name = stack.isEmpty() ? Component.literal(e.getKey()) : stack.getHoverName();
			g.text(font, font.plainSubstrByWidth(name.getString(), countX - (x0 + 22) - 4), x0 + 22, ry + 4, MUTED);
			if (mouseX >= x0 && mouseX < x1 && mouseY >= ry && mouseY < ry + MATERIAL_ROW) {
				int max = Math.max(1, stack.getMaxStackSize());
				int n = e.getValue();
				List<Component> tip = new ArrayList<>();
				tip.add(name);
				Component amount = max <= 1 || n < max ? Component.translatable("screen.ak_blueprints.desk.materials.count", n)
						: n % max == 0 ? Component.translatable("screen.ak_blueprints.desk.materials.stacks.exact", n, n / max)
						: Component.translatable("screen.ak_blueprints.desk.materials.stacks", n, n / max, n % max);
				tip.add(amount.copy().withStyle(ChatFormatting.GRAY));
				g.setTooltipForNextFrame(font, tip, Optional.empty(), mouseX, mouseY);
			}
		}
		// 入りきらない時：下のはしに、今出している所と全部の数
		if (list.size() > rows) {
			Component more = Component.translatable("screen.ak_blueprints.desk.materials.scroll", materialScroll + 1, Math.min(list.size(), materialScroll + rows), list.size());
			String text = font.plainSubstrByWidth(more.getString(), pw - 6);
			g.text(font, text, x1 - 3 - font.width(text), y1 - font.lineHeight - 1, MUTED);
		}
	}

	/** 要る材料の欄に入る行の数（R88。下のはしの「送る」の1行を空ける）。 */
	private int materialRows(int i) {
		int listTop = CARDS_TOP + font.lineHeight + 6;
		return Math.max(1, (pictureBottom(i) - font.lineHeight - 2 - listTop) / MATERIAL_ROW);
	}

	/** マウスが大きくした案の要る材料の欄の上にあるか（R88）。 */
	private boolean overMaterials(double mx, double my) {
		int pw = materialPanelWidth();
		return pw > 0 && zoomedCandidate(menu.view()) >= 0 && mx >= width - M - pw && mx < width - M && my >= CARDS_TOP && my < pictureBottom(zoomed);
	}

	/** 確かめの小窓を、ほかの物より上に描く（12c-2、design.md 4.4）。 */
	private void extractAsk(GuiGraphicsExtractor g) {
		g.nextStratum();
		g.fill(0, 0, width, height, 0xB0000000);
		int[] b = askBox();
		g.fill(b[0], b[1], b[2], b[3], 0xF0202028);
		g.outline(b[0], b[1], b[2] - b[0], b[3] - b[1], 0xFFFFC060);
		int y = b[1] + 8;
		for (var line : font.split(askText(), b[2] - b[0] - 16)) {
			g.centeredText(font, line, width / 2, y, TEXT);
			y += font.lineHeight;
		}
		askConfirm.extractRenderState(g);
		askCancel.extractRenderState(g);
	}

	/** 枠 {@code slot} の案の説明の行（R35、design.md 2.12）。分からなければ空。 */
	private List<Component> descriptions(DeskView v, int slot) {
		if (describedView != v) {
			describedView = v;
			descriptions = DeskDescriptions.of(v);
		}
		return slot < descriptions.size() ? descriptions.get(slot) : List.of();
	}

	// ---- 評価（R78） ----

	/** 枠 {@code slot} の評価を {@code delta} だけ変えて送る（−2〜+2）。 */
	private void rate(int slot, int delta) {
		DeskView v = menu.view();
		if (v == null || slot >= v.candidates().size()) return;
		int next = Math.max(-2, Math.min(2, v.rating(slot) + delta));
		if (next != v.rating(slot)) send("rate", "", slot, next, 0);
	}

	/** 評価の数（+2・−1。0 は「0」）。 */
	private static String signed(int rating) {
		return rating > 0 ? "+" + rating : rating < 0 ? "−" + (-rating) : "0";
	}

	/** 案 {@code i} の欄の下の段（「−」・評価の数・「＋」）の左の端・上の端・幅。 */
	private int[] rateRow(int i) {
		int x = zoomed == i ? M : cardX(i);
		int y = zoomed == i ? cardsBottom() - SELECT_H : cardY(i) + cardHeight() - SELECT_H;
		int w = zoomed == i ? width - 2 * M : cardWidth();
		return new int[] {x, y, w};
	}

	/** 「−」と「＋」の間に出す文字：0 は「＋好き／−いや」の案内（うすい色）、ほかは「評価 +2」（一番前の＋は黄色、ほかの＋は水色、−は赤）。 */
	private static Component ratingText(DeskView v, int slot) {
		int rating = v.rating(slot);
		if (rating == 0) return Component.translatable("screen.ak_blueprints.desk.rate.hint").withColor(MUTED);
		int order = v.selected().indexOf(slot);
		ChatFormatting color = rating < 0 ? ChatFormatting.RED : order == 0 ? ChatFormatting.YELLOW : ChatFormatting.AQUA;
		return Component.translatable("screen.ak_blueprints.desk.rating", signed(rating)).withStyle(color);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		// 案の上でホイールを回すと、評価を ±1（R78、Q56）
		// 大きくした案の要る材料の欄：一覧を送る（R88）
		if (!asking() && compareSlot < 0 && scrollY != 0 && overMaterials(mouseX, mouseY)) {
			materialScroll = Math.max(0, materialScroll - (int) Math.signum(scrollY));
			return true;
		}
		if (!asking() && compareSlot < 0 && scrollY != 0) {
			int i = cardAt(mouseX, mouseY);
			if (i >= 0) {
				rate(i, scrollY > 0 ? 1 : -1);
				return true;
			}
		}
		return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
	}

	// ---- マウス・キー ----

	/** マウスの下の案の番号（立体の所だけ）。無ければ -1。 */
	private int cardAt(double mx, double my) {
		DeskView v = menu.view();
		if (v == null || kindListOpen) return -1;
		if (zoomed >= 0) return mx >= M && mx < pictureRight(zoomed) && my >= CARDS_TOP && my < pictureBottom(zoomed) ? zoomed : -1;
		for (int i = 0; i < Math.min(DeskRules.MAX_COUNT, v.candidates().size()); i++) {
			if (mx >= cardX(i) && mx < cardX(i) + cardWidth() && my >= cardY(i) && my < pictureBottom(i)) return i;
		}
		return -1;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (asking()) {
			// 小窓が出ている間は、小窓のボタンだけ押せる
			askBox();
			if (askConfirm.isMouseOver(event.x(), event.y())) askConfirm.mouseClicked(event, doubleClick);
			else if (askCancel.isMouseOver(event.x(), event.y())) askCancel.mouseClicked(event, doubleClick);
			return true;
		}
		// 使う材料の一覧：ドラッグ・Shift＋クリックで範囲を選ぶ（R113）。ボタンより先に受け取る
		int cell = pickCellAt(event.x(), event.y());
		if (cell >= 0 && (event.button() == MOUSE_LEFT || event.button() == MOUSE_RIGHT)) return pickPressed(cell, event.button(), event.hasShiftDown() || shift());
		// 区画図の建物の枠：押すと取り出す（R55）
		DeskView mv = menu.view();
		if (mv != null && village(mv) && event.y() >= bottom2() && event.y() < bottom2() + ROW_H && event.x() >= memberX0()) {
			int i = (int) ((event.x() - memberX0()) / MEMBER_W);
			if (i >= 0 && i < mv.members().size()) send("take_member", "", i, 0, 0);
			return true;
		}
		if (compareSlot >= 0 && event.y() >= CARDS_TOP && event.y() < cardsBottom()) {
			// 比べる表示：右クリックで閉じる。絵の所を左ボタンでドラッグすると、親と案がいっしょに回る
			if (event.button() == MOUSE_RIGHT) {
				closeKindList();
				return true;
			}
			if (event.button() == MOUSE_LEFT && event.x() < compareText().x0()) {
				dragging = DRAG_COMPARE;
				return true;
			}
		}
		int i = cardAt(event.x(), event.y());
		if (i >= 0 && event.button() == MOUSE_RIGHT) {
			openCompare(i);
			return true;
		}
		if (i >= 0 && event.button() == MOUSE_LEFT) {
			if (doubleClick) {
				zoomed = zoomed == i ? -1 : i;
				refresh();
			}
			dragging = i;
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (asking()) return true;
		if (pickDragStart >= 0) {
			int cell = pickCellAt(event.x(), event.y());
			if (cell >= 0) pickDragEnd = cell;
			return true;
		}
		if (dragging >= 0) {
			yawOffset[dragging] += (float) dx * 2.0F;
			return true;
		}
		if (dragging == DRAG_COMPARE) {
			compareYaw += (float) dx * 2.0F;
			return true;
		}
		return super.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (asking()) return true;
		if (pickDragStart >= 0) {
			pickReleased();
			return true;
		}
		if (dragging != -1) {
			dragging = -1;
			return true;
		}
		return super.mouseReleased(event);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (asking()) {
			// Enter で「変える」（「戻す」）、Esc で「やめる」。画面は閉じない。ほかのキーは効かない
			if (event.isConfirmation()) confirmPending();
			else if (event.isEscape()) cancelPending();
			return true;
		}
		if (event.isEscape() && kindListOpen) {
			closeKindList();
			return true;
		}
		if (event.isEscape() && zoomed >= 0) {
			zoomed = -1;
			refresh();
			return true;
		}
		// 名前を入力中は、E などで閉じない
		if (nameBox.isFocused() && !event.isEscape()) {
			return nameBox.keyPressed(event) || nameBox.canConsumeInput() || super.keyPressed(event);
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
