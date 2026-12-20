package com.akf.blueprints.client;

import com.akf.blueprints.book.BookView;
import com.akf.blueprints.item.BlueprintComponent;
import com.akf.blueprints.item.BlueprintItem;
import com.akf.blueprints.net.BookActionC2S;
import com.akf.blueprints.world.BlueprintBookData;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * 設計図帳の画面（design.md 4.3、R24）：お気に入り・作った設計図・建てた設計図の3つのページ。
 * 自分の設計図帳なら、手に持った設計図をお気に入りに入れる・外す・（机のそばなら）設計図にすることができる。
 * 建てた設計図も、持っている設計図を載せる・外すことができる（R74。完成しても自動では載らない）。
 * ほかの人の設計図帳（{@code /ak_blueprints book <名前>}）は見るだけ。中身はサーバーが送る（{@code BookS2C}）。
 */
public class BookScreen extends Screen {
	private static final int W = 300;
	private static final int H = 232;
	private static final int ROW_H = 16;
	private static final int LIST_TOP = 50;
	private static final int LIST_ROW = 20;
	private static final int ROWS = 7;
	private static final int TEXT = 0xFFE0E0E0;
	private static final int MUTED = 0xFFA0A0A0;
	private static final int PANEL = 0xE0182028;

	/** ページ。 */
	public enum Page {
		FAVORITES, MADE, BUILT
	}

	private final @Nullable Screen parent;
	private BookView view;
	private Page page = Page.FAVORITES;
	private int scroll;
	private final List<Button> tabs = new ArrayList<>();
	private final List<Button> makeButtons = new ArrayList<>();
	private final List<Button> removeButtons = new ArrayList<>();
	private final List<Button> exportButtons = new ArrayList<>();
	/** 世界に生やす（R121）の切りかえ。 */
	private final List<Button> growButtons = new ArrayList<>();
	private Button addButton;

	public BookScreen(BookView view, @Nullable Screen parent) {
		super(Component.translatable("screen.ak_blueprints.book.title", view.owner()));
		this.view = view;
		this.parent = parent;
	}

	public BookView view() {
		return view;
	}

	public Page page() {
		return page;
	}

	/** サーバーから新しい中身が来た。 */
	public void update(BookView next) {
		view = next;
		refresh();
	}

	private int left() {
		return (width - W) / 2;
	}

	private int top() {
		return (height - H) / 2;
	}

	@Override
	protected void init() {
		tabs.clear();
		makeButtons.clear();
		removeButtons.clear();
		exportButtons.clear();
		growButtons.clear();
		int x = left() + 8;
		int y = top() + 24;
		int tabW = (W - 16 - 4) / 3;
		for (Page p : Page.values()) {
			tabs.add(addRenderableWidget(Button.builder(Component.translatable("screen.ak_blueprints.book.page." + p.name().toLowerCase()), b -> {
				page = p;
				scroll = 0;
				refresh();
			}).bounds(x + p.ordinal() * (tabW + 2), y, tabW, ROW_H).build()));
		}
		for (int i = 0; i < ROWS; i++) {
			int row = i;
			int ry = top() + LIST_TOP + i * LIST_ROW;
			makeButtons.add(addRenderableWidget(Button.builder(Component.translatable("screen.ak_blueprints.book.make"),
					b -> ClientPlayNetworking.send(new BookActionC2S("favorite_make", scroll + row)))
					.bounds(left() + W - 8 - 30 - 2 - 64, ry, 64, ROW_H).build()));
			exportButtons.add(addRenderableWidget(Button.builder(Component.translatable("screen.ak_blueprints.book.export"),
					b -> exportFavorite(scroll + row))
					.bounds(left() + W - 8 - 30 - 2 - 64 - 2 - 40, ry, 40, ROW_H)
					.tooltip(Tooltip.create(Component.translatable("screen.ak_blueprints.book.export.tooltip"))).build()));
			growButtons.add(addRenderableWidget(Button.builder(Component.translatable("screen.ak_blueprints.book.grow"),
					b -> ClientPlayNetworking.send(new BookActionC2S("grow_toggle", scroll + row)))
					.bounds(left() + W - 8 - 30 - 2 - 64 - 2 - 40 - 2 - 18, ry, 18, ROW_H).build()));
			removeButtons.add(addRenderableWidget(Button.builder(Component.translatable("screen.ak_blueprints.book.remove"),
					b -> ClientPlayNetworking.send(new BookActionC2S(page == Page.BUILT ? "built_remove" : "favorite_remove", scroll + row)))
					.bounds(left() + W - 8 - 30, ry, 30, ROW_H).build()));
		}
		addButton = addRenderableWidget(Button.builder(Component.translatable("screen.ak_blueprints.book.add"),
				b -> ClientPlayNetworking.send(new BookActionC2S(page == Page.BUILT ? "built_add" : "favorite_add", 0)))
				.bounds(left() + 8, top() + H - 8 - ROW_H, 150, ROW_H).build());
		refresh();
	}

	/** お気に入りを Litematica の設計図ファイルに書き出す（ほかの人の設計図帳でもできる。design.md 2.10）。 */
	private void exportFavorite(int index) {
		if (index >= 0 && index < view.favorites().size()) LitematicExport.exportAndReport(view.favorites().get(index));
	}

	private int size() {
		return switch (page) {
			case FAVORITES -> view.favorites().size();
			case MADE -> view.book().made().size();
			case BUILT -> view.book().built().size();
		};
	}

	private void refresh() {
		if (addButton == null) return;
		scroll = Math.max(0, Math.min(scroll, Math.max(0, size() - ROWS)));
		for (Page p : Page.values()) tabs.get(p.ordinal()).active = p != page;
		boolean fav = page == Page.FAVORITES;
		boolean built = page == Page.BUILT;
		for (int i = 0; i < ROWS; i++) {
			boolean row = scroll + i < size();
			boolean has = fav && row;
			Button make = makeButtons.get(i);
			make.setVisible(has && view.editable());
			make.active = view.nearDesk();
			make.setTooltip(Tooltip.create(Component.translatable(view.nearDesk() ? "screen.ak_blueprints.book.make.tooltip"
					: "screen.ak_blueprints.book.notice.no_desk")));
			removeButtons.get(i).setVisible((fav || built) && row && view.editable());
			exportButtons.get(i).setVisible(has);
			Button grow = growButtons.get(i);
			grow.setVisible(has && view.editable());
			if (has) {
				boolean on = view.book().grow().contains(view.favorites().get(scroll + i));
				grow.setMessage(Component.translatable("screen.ak_blueprints.book.grow").withStyle(on ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY));
				grow.setTooltip(Tooltip.create(Component.translatable(on ? "screen.ak_blueprints.book.grow.on" : "screen.ak_blueprints.book.grow.off")));
			}
		}
		// 下の段のボタン：お気に入りに入れる・建てた設計図に載せる（R74）
		addButton.setVisible((fav || built) && view.editable());
		addButton.active = built || view.favorites().size() < view.favoriteLimit();
		addButton.setMessage(Component.translatable(built ? "screen.ak_blueprints.book.add_built" : "screen.ak_blueprints.book.add"));
		addButton.setTooltip(Tooltip.create(Component.translatable(built ? "screen.ak_blueprints.book.add_built.tooltip" : "screen.ak_blueprints.book.add.tooltip")));
	}

	private static Component name(String name, boolean sample) {
		if (name.isEmpty()) return Component.translatable("item.ak_blueprints.blueprint");
		return sample ? Component.translatableWithFallback(name, name) : Component.literal(name);
	}

	private static String date(long time) {
		return new SimpleDateFormat("yyyy-MM-dd").format(new Date(time));
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g) {
		super.extractBackground(g);
		int x0 = left(), y0 = top();
		g.fill(x0, y0, x0 + W, y0 + H, PANEL);
		g.outline(x0, y0, W, H, 0xFF4080C0);
		g.text(font, font.plainSubstrByWidth(title.getString(), W - 16), x0 + 8, y0 + 8, TEXT);
		if (!view.editable()) {
			Component ro = Component.translatable("screen.ak_blueprints.book.read_only");
			g.text(font, ro, x0 + W - 8 - font.width(ro), y0 + 8, MUTED);
		}

		int n = size();
		if (n == 0) {
			g.centeredText(font, Component.translatable("screen.ak_blueprints.book.empty." + page.name().toLowerCase()), x0 + W / 2,
					y0 + LIST_TOP + 20, MUTED);
		}
		int textW = page == Page.FAVORITES ? W - 16 - (view.editable() ? 162 : 142) : page == Page.BUILT && view.editable() ? W - 16 - 34 : W - 16;
		for (int i = 0; i < ROWS && scroll + i < n; i++) {
			int index = scroll + i;
			int ry = y0 + LIST_TOP + i * LIST_ROW;
			Component line;
			Component sub;
			switch (page) {
				case FAVORITES -> {
					BlueprintComponent bp = view.favorites().get(index);
					line = BlueprintItem.displayName(bp);
					sub = Component.translatable("screen.ak_blueprints.book.row.favorite", BlueprintItem.kindName(bp.kind()), bp.generation());
				}
				case MADE -> {
					BlueprintBookData.Made m = view.book().made().get(index);
					line = name(m.name(), m.sample());
					sub = Component.translatable("screen.ak_blueprints.book.row.made", BlueprintItem.kindName(m.kind()), m.generation(), date(m.time()));
				}
				default -> {
					BlueprintBookData.Built b = view.book().built().get(index);
					line = name(b.name(), b.sample());
					sub = Component.translatable("screen.ak_blueprints.book.row.built", BlueprintItem.kindName(b.kind()), b.count(), date(b.time()));
				}
			}
			g.text(font, font.plainSubstrByWidth(line.getString(), textW), x0 + 8, ry, TEXT);
			g.text(font, font.plainSubstrByWidth(sub.getString(), textW), x0 + 8, ry + 9, MUTED);
		}

		if (page == Page.FAVORITES) {
			Component count = Component.translatable("screen.ak_blueprints.book.count", view.favorites().size(), view.favoriteLimit());
			g.text(font, count, x0 + W - 8 - font.width(count), y0 + H - 8 - 12, MUTED);
		}
		// 続きの案内は、一覧のいちばん下の行と下の段のボタンの間（行の2段目の文字と重ならない）
		if (n > ROWS) g.text(font, Component.translatable("screen.ak_blueprints.book.scroll"), x0 + 8, y0 + LIST_TOP + ROWS * LIST_ROW + 2, MUTED);
		if (!view.notice().isEmpty()) {
			g.text(font, Component.translatable(view.notice()), x0 + 8, y0 + LIST_TOP - 10, 0xFFFFD070);
		}
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (scrollY != 0) {
			scroll = Math.max(0, scroll - (int) Math.signum(scrollY));
			refresh();
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
