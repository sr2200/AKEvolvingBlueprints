package com.akf.blueprints.client;

import com.akf.blueprints.config.ModConfig;
import com.akf.blueprints.item.BlueprintItem;
import com.akf.blueprints.marker.MarkerView;
import com.akf.blueprints.menu.MarkerMenu;
import com.akf.blueprints.net.InstantBuildC2S;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * 建築の印の画面（design.md 4.3、R20・R22・R85）：設計図の名前、完成の割合、要る材料と残りの数、表示する高さ、
 * 「一度に建てる」（クリエイティブ）か「自動で建てる」と進み具合（サバイバル、design.md 2.24）。
 * 中身はサーバーが数えて送る（{@link MarkerMenu#view()}）。表示する高さはクライアントだけのもの（{@link BuildGhosts}）。
 */
public class MarkerScreen extends AbstractContainerScreen<MarkerMenu> {
	private static final int W = 240;
	private static final int H = 218;
	private static final int ROW_H = 16;
	private static final int LIST_TOP = 62;
	private static final int LIST_ROW = 18;
	private static final int COLUMNS = 2;
	private static final int TEXT = 0xFFE0E0E0;
	private static final int MUTED = 0xFFA0A0A0;
	private static final int DONE = 0xFF80E080;
	private static final int PANEL = 0xE0182028;
	private static final int WARN = 0xFFFFC060;
	/** 濃さの「−」「＋」と数の欄の幅。 */
	private static final int OPACITY_W = 84;
	/** 材料の一覧の右のスクロールバーの幅と、一覧との間。 */
	private static final int BAR_W = 6;
	private static final int BAR_GAP = 4;
	private static final int BAR_TRACK = 0xFF303840;
	private static final int BAR_THUMB = 0xFF8090A0;
	private static final int BAR_THUMB_HOVER = 0xFFB0C0D0;

	private Button allButton;
	private Button downButton;
	private Button upButton;
	private Button instantButton;
	/** 改築をやめる（R120）。改築の時だけ出る。 */
	private Button undoButton;
	private int scroll;
	/** スクロールバーのつまみをドラッグしている時、つまみの上はしから押した所までの距離（していなければ -1）。 */
	private int barGrab = -1;
	private @Nullable MarkerView shown;

	public MarkerScreen(MarkerMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, W, H);
	}

	private int left() {
		return (width - W) / 2;
	}

	private int top() {
		return (height - H) / 2;
	}

	private int listRows() {
		return (H - LIST_TOP - ROW_H - 38) / LIST_ROW;
	}

	/** 材料の一覧で、いちばん下まで送った時の {@link #scroll}（入りきる時は 0）。 */
	private int maxScroll() {
		MarkerView v = menu.view();
		if (v == null) return 0;
		return Math.max(0, (v.materials().size() + COLUMNS - 1) / COLUMNS - listRows());
	}

	private int barX() {
		return left() + W - 8 - BAR_W;
	}

	private int barTop() {
		return top() + LIST_TOP + 6;
	}

	private int barHeight() {
		return listRows() * LIST_ROW - 2;
	}

	private int thumbHeight() {
		int total = listRows() + maxScroll();
		return Math.max(10, barHeight() * listRows() / total);
	}

	private int thumbTop() {
		int max = maxScroll();
		return barTop() + (max == 0 ? 0 : (barHeight() - thumbHeight()) * scroll / max);
	}

	private boolean overBar(double mx, double my) {
		return maxScroll() > 0 && mx >= barX() && mx < barX() + BAR_W && my >= barTop() && my < barTop() + barHeight();
	}

	/** つまみの上はしを thumbY に置いた時の {@link #scroll}（いちばん近い行）にする。 */
	private void scrollToThumb(double thumbY) {
		int max = maxScroll();
		int range = barHeight() - thumbHeight();
		if (max == 0 || range <= 0) return;
		scroll = (int) Math.round(Math.max(0, Math.min(range, thumbY - barTop())) * max / range);
	}

	@Override
	protected void init() {
		super.init();
		int x = left() + 8;
		int y = top() + 38;
		allButton = addRenderableWidget(Button.builder(Component.empty(), b -> toggleAll()).bounds(x, y, 70, ROW_H).build());
		downButton = addRenderableWidget(Button.builder(Component.literal("▼"), b -> moveLayer(-1)).bounds(x + 74, y, 18, ROW_H).build());
		upButton = addRenderableWidget(Button.builder(Component.literal("▲"), b -> moveLayer(1)).bounds(x + 150, y, 18, ROW_H).build());
		// 半透明の濃さ（R70）：2段目の右。押すと設定 ghost_opacity を 0.1 ずつ変えて保存する（この PC だけ）
		int ox = left() + W - 8 - OPACITY_W;
		addRenderableWidget(Button.builder(Component.literal("-"), b -> changeOpacity(-1)).bounds(ox, top() + 18, 14, ROW_H)
				.tooltip(Tooltip.create(Component.translatable("screen.ak_blueprints.marker.opacity.tooltip"))).build());
		addRenderableWidget(Button.builder(Component.literal("+"), b -> changeOpacity(1)).bounds(ox + OPACITY_W - 14, top() + 18, 14, ROW_H)
				.tooltip(Tooltip.create(Component.translatable("screen.ak_blueprints.marker.opacity.tooltip"))).build());
		instantButton = addRenderableWidget(Button.builder(Component.translatable("screen.ak_blueprints.marker.instant"),
				b -> ClientPlayNetworking.send(new InstantBuildC2S(menu.containerId))).bounds(left() + W - 8 - 100, top() + H - 8 - ROW_H, 100, ROW_H).build());
		undoButton = addRenderableWidget(Button.builder(Component.translatable("screen.ak_blueprints.marker.undo"),
				b -> ClientPlayNetworking.send(new com.akf.blueprints.net.MarkerUndoC2S(menu.containerId))).bounds(left() + 8, top() + H - 8 - ROW_H, 90, ROW_H).build());
		refresh();
	}

	@Override
	protected void containerTick() {
		super.containerTick();
		if (menu.view() != shown) {
			shown = menu.view();
			refresh();
		}
	}

	private int height(MarkerView v) {
		return v.blueprint().site().height();
	}

	/** 敷地の高さ（回しても変わらない）。 */
	private int siteHeight() {
		MarkerView v = menu.view();
		if (v == null) return 1;
		return ClientDefinitions.current().kind(v.blueprint().kind()).map(k -> k.clampSite(v.blueprint().site().width(), v.blueprint().site().depth(),
				v.blueprint().site().height()).height()).orElse(height(v));
	}

	/** 半透明の濃さを 1 段（0.1）変えて保存する（R70、design.md 2.18）。 */
	private void changeOpacity(int sign) {
		ModConfig config = ModConfig.get();
		double next = Math.round((config.ghostOpacity + sign * 0.1) * 10) / 10.0;
		config.ghostOpacity = Math.max(ModConfig.MIN_GHOST_OPACITY, Math.min(ModConfig.MAX_GHOST_OPACITY, next));
		ModConfig.save(config);
	}

	private void toggleAll() {
		Integer layer = BuildGhosts.INSTANCE.layer(menu.pos());
		BuildGhosts.INSTANCE.setLayer(menu.pos(), layer == null ? 0 : null);
		refresh();
	}

	private void moveLayer(int step) {
		Integer layer = BuildGhosts.INSTANCE.layer(menu.pos());
		int next = Math.max(0, Math.min(siteHeight() - 1, (layer == null ? 0 : layer) + step));
		BuildGhosts.INSTANCE.setLayer(menu.pos(), next);
		refresh();
	}

	private void refresh() {
		if (allButton == null) return;
		Integer layer = BuildGhosts.INSTANCE.layer(menu.pos());
		allButton.setMessage(Component.translatable(layer == null ? "screen.ak_blueprints.marker.layer.all" : "screen.ak_blueprints.marker.layer.one"));
		allButton.setTooltip(Tooltip.create(Component.translatable("screen.ak_blueprints.marker.layer.tooltip")));
		downButton.setVisible(layer != null);
		upButton.setVisible(layer != null);
		downButton.active = layer != null && layer > 0;
		upButton.active = layer != null && layer < siteHeight() - 1;
		MarkerView v = menu.view();
		instantButton.setVisible(v != null && (v.instant() || v.auto().available()));
		undoButton.setVisible(v != null && v.previous().isPresent());
		if (v == null) return;
		v.previous().ifPresent(p -> undoButton.setTooltip(Tooltip.create(Component.translatable("screen.ak_blueprints.marker.undo.tooltip", BlueprintItem.displayName(p)))));
		if (v.instant()) {
			instantButton.setMessage(Component.translatable("screen.ak_blueprints.marker.instant"));
			instantButton.setTooltip(Tooltip.create(Component.translatable("screen.ak_blueprints.marker.instant.free")));
		} else if (v.auto().available()) {
			instantButton.setMessage(Component.translatable(v.auto().running() ? "screen.ak_blueprints.marker.auto.stop" : "screen.ak_blueprints.marker.auto"));
			instantButton.setTooltip(Tooltip.create(Component.translatable("screen.ak_blueprints.marker.auto.tooltip", speedText(v.auto().speed()))));
		}
	}

	/** 速さ（2・2.5 など）。 */
	private static String speedText(double speed) {
		return speed == Math.rint(speed) ? String.valueOf((long) speed) : String.valueOf(Math.round(speed * 100) / 100.0);
	}

	/** 自動で建てるの進み具合（止まっていれば null）。 */
	private static @Nullable Component autoStatus(MarkerView.Auto auto) {
		return switch (auto.state()) {
			case OFF -> null;
			case RUNNING -> Component.translatable("screen.ak_blueprints.marker.auto.running", Math.max(1, (auto.remainingSeconds() + 59) / 60));
			case WAITING -> {
				Item item = BuiltInRegistries.ITEM.getOptional(Identifier.tryParse(auto.waitingItem())).orElse(null);
				yield Component.translatable("screen.ak_blueprints.marker.auto.waiting",
						item == null ? Component.literal(auto.waitingItem()) : new ItemStack(item).getHoverName());
			}
			case NO_CHEST -> Component.translatable("screen.ak_blueprints.marker.auto.no_chest");
		};
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g) {
		super.extractBackground(g);
		int mouseX = g.mouseX(), mouseY = g.mouseY();
		int x0 = left(), y0 = top();
		g.fill(x0, y0, x0 + W, y0 + H, PANEL);
		g.outline(x0, y0, W, H, 0xFF4080C0);
		MarkerView v = menu.view();
		if (v == null) {
			g.centeredText(font, Component.translatable("screen.ak_blueprints.desk.loading"), width / 2, height / 2, TEXT);
			return;
		}
		// 改築の時（R120）は「改築：〇〇」
		Component title = v.previous().isPresent() ? Component.translatable("screen.ak_blueprints.marker.renovating", BlueprintItem.displayName(v.blueprint()))
				: BlueprintItem.displayName(v.blueprint());
		g.text(font, font.plainSubstrByWidth(title.getString(), W - 16), x0 + 8, y0 + 8, v.previous().isPresent() ? WARN : TEXT);
		int percent = (int) Math.floor(v.ratio() * 100);
		Component progress = v.total() == 0 ? Component.translatable("screen.ak_blueprints.marker.counting")
				: Component.translatable("screen.ak_blueprints.marker.progress", percent, v.matched(), v.total());
		g.text(font, progress, x0 + 8, y0 + 22, v.total() > 0 && v.matched() == v.total() ? DONE : TEXT);
		int opacity = (int) Math.round(ModConfig.get().ghostOpacity * 100);
		g.centeredText(font, Component.translatable("screen.ak_blueprints.marker.opacity", opacity), x0 + W - 8 - OPACITY_W / 2, y0 + 22, TEXT);

		Integer layer = BuildGhosts.INSTANCE.layer(menu.pos());
		if (layer != null) {
			g.centeredText(font, Component.translatable("screen.ak_blueprints.marker.layer", layer + 1, siteHeight()), x0 + 8 + 121, y0 + 42, TEXT);
		}

		// 材料（多い順）
		g.text(font, Component.translatable("screen.ak_blueprints.marker.materials"), x0 + 8, y0 + LIST_TOP - 4, MUTED);
		List<MarkerView.Material> list = v.materials();
		int rows = listRows();
		int per = rows * COLUMNS;
		scroll = Math.max(0, Math.min(scroll, maxScroll()));
		boolean bar = maxScroll() > 0;
		// スクロールバーが出る時は、一覧をその分せまくする
		int colW = (W - 16 - (bar ? BAR_W + BAR_GAP : 0)) / COLUMNS;
		for (int i = 0; i < per; i++) {
			int index = scroll * COLUMNS + i;
			if (index >= list.size()) break;
			MarkerView.Material m = list.get(index);
			int cx = x0 + 8 + (i % COLUMNS) * colW;
			int cy = y0 + LIST_TOP + 6 + (i / COLUMNS) * LIST_ROW;
			Item item = BuiltInRegistries.ITEM.getOptional(Identifier.tryParse(m.item())).orElse(null);
			if (item != null) g.item(new ItemStack(item), cx, cy);
			Component count = m.remaining() == 0 ? Component.translatable("screen.ak_blueprints.marker.material.done", m.required())
					: Component.translatable("screen.ak_blueprints.marker.material", m.remaining(), m.required());
			g.text(font, count, cx + 20, cy + 4, m.remaining() == 0 ? DONE : TEXT);
			if (item != null && mouseX >= cx && mouseX < cx + 16 && mouseY >= cy && mouseY < cy + 16) {
				g.setTooltipForNextFrame(font, new ItemStack(item).getHoverName(), mouseX, mouseY);
			}
		}
		if (bar) {
			g.fill(barX(), barTop(), barX() + BAR_W, barTop() + barHeight(), BAR_TRACK);
			int ty = thumbTop();
			boolean hover = barGrab >= 0 || (mouseX >= barX() && mouseX < barX() + BAR_W && mouseY >= ty && mouseY < ty + thumbHeight());
			g.fill(barX(), ty, barX() + BAR_W, ty + thumbHeight(), hover ? BAR_THUMB_HOVER : BAR_THUMB);
		}
		// 断った訳か、自動で建てるの進み具合（材料の一覧の下の1行。ボタンと重ならないように）
		Component status = autoStatus(v.auto());
		if (!v.notice().isEmpty()) {
			g.text(font, font.plainSubstrByWidth(Component.translatable(v.notice()).getString(), W - 16), x0 + 8, y0 + H - 8 - ROW_H - 22, 0xFFFF7070);
		} else if (status != null) {
			g.text(font, font.plainSubstrByWidth(status.getString(), W - 16), x0 + 8, y0 + H - 8 - ROW_H - 22,
					v.auto().state() == MarkerView.AutoState.RUNNING ? DONE : WARN);
		}
		if (list.size() > per) {
			g.text(font, Component.translatable("screen.ak_blueprints.marker.scroll"), x0 + 8, y0 + H - 8 - ROW_H - 10, MUTED);
		}
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (scrollY != 0) {
			scroll = Math.max(0, Math.min(maxScroll(), scroll - (int) Math.signum(scrollY)));
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT && overBar(event.x(), event.y())) {
			// つまみを押せばそのままドラッグ。棒の空いた所を押せば、つまみの真ん中をそこへ動かしてからドラッグ
			int ty = thumbTop();
			if (event.y() < ty || event.y() >= ty + thumbHeight()) {
				scrollToThumb(event.y() - thumbHeight() / 2.0);
				ty = thumbTop();
			}
			barGrab = (int) event.y() - ty;
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (barGrab >= 0) {
			scrollToThumb(event.y() - barGrab);
			return true;
		}
		return super.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (barGrab >= 0) {
			barGrab = -1;
			return true;
		}
		return super.mouseReleased(event);
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor g) {
		// 題と「持ち物」は出さない
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
