package com.akf.blueprints.client;

import com.akf.blueprints.data.KindDef;
import com.akf.blueprints.item.BlueprintItem;
import com.akf.blueprints.net.DeskImportC2S;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/**
 * Litematica の設計図から始める画面（R108、design.md 2.29「机の画面」）。机の画面の「取り込む」で開き、閉じると机の画面に戻る。
 * 左に {@code .minecraft/schematics/} のファイルの一覧、右に当てる種類の一覧（Q75）。「探す」で裏の糸で探し（{@link LitematicImport}）、
 * 見つけた近い案を机に送る（{@link DeskImportC2S}）。種類が机の今の種類と違えば、今の案と記録が消えると知らせてから探す（Q77）。
 */
public class ImportScreen extends Screen {
	private static final int M = 6;
	private static final int ROW = 20;
	private static final int ROW_H = 16;
	private static final int TEXT = 0xFFE0E0E0;
	private static final int MUTED = 0xFFA0A0A0;
	private static final int ERROR = 0xFFFF6060;
	private static final int WARN = 0xFFFFD070;
	private static final int SELECTED = 0x604080C0;
	private static final int PANEL = 0xE0182028;

	private final Screen parent;
	private final int containerId;
	private final Identifier deskKind;
	private final Identifier deskPalette;
	private List<LitematicImport.Entry> files = List.of();
	private final List<KindDef> kinds = new ArrayList<>();
	private int fileScroll;
	private int kindScroll;
	private int fileIndex = -1;
	private Identifier kind;
	private boolean confirmed;
	private LitematicImport.@Nullable Job job;
	private @Nullable String error;
	private Button startButton;
	private Button cancelButton;
	private Button backButton;

	public ImportScreen(Screen parent, int containerId, Identifier deskKind, Identifier deskPalette) {
		super(Component.translatable("screen.ak_blueprints.desk.import.title"));
		this.parent = parent;
		this.containerId = containerId;
		this.deskKind = deskKind;
		this.deskPalette = deskPalette;
		this.kind = deskKind;
	}

	// ---- 位置 ----

	private int listTop() {
		return M + 12 + 12;
	}

	private int listBottom() {
		return height - M - ROW_H - 4 - 12 - 4;
	}

	private int rows() {
		return Math.max(1, (listBottom() - listTop()) / ROW);
	}

	private int kindRows() {
		return Math.max(1, (listBottom() - listTop()) / 12);
	}

	private int fileRight() {
		return kindLeft() - M;
	}

	private int kindLeft() {
		return width - M - kindWidth();
	}

	private int kindWidth() {
		return Math.max(90, width / 4);
	}

	@Override
	protected void init() {
		files = LitematicImport.list();
		kinds.clear();
		kinds.addAll(ClientDefinitions.current().kinds().stream().filter(k -> !k.hidden()).toList());
		int kindAt = indexOfKind(kind);
		if (kindAt >= 0 && kindAt >= kindScroll + kindRows()) kindScroll = kindAt - kindRows() + 1;
		int y = height - M - ROW_H;
		Component start = Component.translatable("screen.ak_blueprints.desk.import.start");
		startButton = addRenderableWidget(Button.builder(start, b -> start()).bounds(M, y, fit(Component.translatable("screen.ak_blueprints.desk.import.start_change"), 70), ROW_H)
				.tooltip(Tooltip.create(Component.translatable("screen.ak_blueprints.desk.import.start.tooltip"))).build());
		Component cancel = Component.translatable("screen.ak_blueprints.desk.import.cancel");
		cancelButton = addRenderableWidget(Button.builder(cancel, b -> {
			if (job != null) job.cancel();
		}).bounds(M + startButton.getWidth() + 4, y, fit(cancel, 50), ROW_H).build());
		Component back = Component.translatable("screen.ak_blueprints.desk.import.back");
		backButton = addRenderableWidget(Button.builder(back, b -> onClose()).bounds(width - M - fit(back, 50), y, fit(back, 50), ROW_H).build());
		refresh();
	}

	private int fit(Component text, int min) {
		return Math.max(min, font.width(text) + 12);
	}

	private int indexOfKind(Identifier id) {
		for (int i = 0; i < kinds.size(); i++) if (kinds.get(i).id().equals(id)) return i;
		return -1;
	}

	private boolean searching() {
		return job != null && job.result() == null;
	}

	private void refresh() {
		boolean busy = searching();
		startButton.active = !busy && fileIndex >= 0 && indexOfKind(kind) >= 0;
		startButton.setMessage(Component.translatable(!kind.equals(deskKind) && !confirmed ? "screen.ak_blueprints.desk.import.start_change"
				: "screen.ak_blueprints.desk.import.start"));
		cancelButton.setVisible(busy);
		backButton.active = !busy;
	}

	// ---- 操作 ----

	private void start() {
		if (fileIndex < 0 || fileIndex >= files.size()) return;
		int at = indexOfKind(kind);
		if (at < 0) return;
		// 違う種類：1回目は知らせるだけ。もう一度押すと探す（今の案と記録が消える。Q77）
		if (!kind.equals(deskKind) && !confirmed) {
			confirmed = true;
			refresh();
			return;
		}
		error = null;
		job = LitematicImport.start(files.get(fileIndex), kinds.get(at), deskPalette, ClientDefinitions.current());
		refresh();
	}

	@Override
	public void tick() {
		super.tick();
		if (job == null) return;
		LitematicImport.Result r = job.result();
		if (r == null) return;
		job = null;
		if (r.error() != null) {
			error = r.error();
			refresh();
			return;
		}
		if (!r.genomes().isEmpty()) {
			r.remember(ClientDefinitions.current());
			ClientPlayNetworking.send(new DeskImportC2S(containerId, r.kind(), r.palette(), r.site().width(), r.site().depth(), r.site().height(),
					r.genomes(), r.similarities(), r.name()));
			minecraft.gui.setScreen(parent);
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (!searching() && event.button() == 0) {
			double mx = event.x(), my = event.y();
			if (my >= listTop() && my < listTop() + rows() * ROW && mx >= M && mx < fileRight()) {
				int i = fileScroll + (int) ((my - listTop()) / ROW);
				if (i < files.size()) {
					fileIndex = i;
					error = null;
					refresh();
					return true;
				}
			}
			if (my >= listTop() && my < listTop() + kindRows() * 12 && mx >= kindLeft() && mx < width - M) {
				int i = kindScroll + (int) ((my - listTop()) / 12);
				if (i < kinds.size()) {
					kind = kinds.get(i).id();
					confirmed = false;
					error = null;
					refresh();
					return true;
				}
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (scrollY == 0) return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
		int step = (int) -Math.signum(scrollY);
		if (mouseX >= kindLeft()) kindScroll = Math.max(0, Math.min(Math.max(0, kinds.size() - kindRows()), kindScroll + step));
		else fileScroll = Math.max(0, Math.min(Math.max(0, files.size() - rows()), fileScroll + step));
		return true;
	}

	// ---- 描く ----

	@Override
	public void extractBackground(GuiGraphicsExtractor g) {
		super.extractBackground(g);
		g.fill(0, 0, width, height, PANEL);
		g.text(font, font.plainSubstrByWidth(title.getString(), width - 2 * M), M, M, TEXT);
		Component folder = Component.translatable("screen.ak_blueprints.desk.import.files");
		g.text(font, folder, M, M + 12, MUTED);
		g.text(font, Component.translatable("screen.ak_blueprints.desk.import.kind"), kindLeft(), M + 12, MUTED);

		// ファイルの一覧
		int textW = fileRight() - M - 4;
		if (files.isEmpty()) {
			for (int i = 0; i < 2; i++) {
				String line = font.plainSubstrByWidth(Component.translatable("screen.ak_blueprints.desk.import.empty." + (i + 1)).getString(), textW);
				g.text(font, line, M, listTop() + 4 + i * 12, MUTED);
			}
		}
		for (int i = 0; i < rows() && fileScroll + i < files.size(); i++) {
			int index = fileScroll + i;
			LitematicImport.Entry e = files.get(index);
			int ry = listTop() + i * ROW;
			if (index == fileIndex) g.fill(M - 2, ry - 2, fileRight(), ry + ROW - 2, SELECTED);
			g.text(font, font.plainSubstrByWidth(e.name(), textW), M, ry, TEXT);
			int[] size = LitematicImport.size(e);
			Component sub = size == null ? Component.translatable("screen.ak_blueprints.desk.import.row.unknown", date(e.modified()))
					: Component.translatable("screen.ak_blueprints.desk.import.row", size[0], size[2], size[1], date(e.modified()));
			g.text(font, font.plainSubstrByWidth(sub.getString(), textW), M, ry + 9, MUTED);
		}
		if (files.size() > rows()) {
			Component page = Component.translatable("screen.ak_blueprints.desk.import.page", fileScroll + 1, Math.min(files.size(), fileScroll + rows()), files.size());
			g.text(font, page, fileRight() - font.width(page), M + 12, MUTED);
		}

		// 種類の一覧（Q75）
		int kw = kindWidth();
		for (int i = 0; i < kindRows() && kindScroll + i < kinds.size(); i++) {
			KindDef k = kinds.get(kindScroll + i);
			int ry = listTop() + i * 12;
			if (k.id().equals(kind)) g.fill(kindLeft() - 2, ry - 2, width - M, ry + 10, SELECTED);
			g.text(font, font.plainSubstrByWidth(BlueprintItem.kindName(k.id()).getString(), kw - 4), kindLeft(), ry, k.id().equals(deskKind) ? TEXT : MUTED);
		}

		// 知らせ：探している間の進み具合・断った訳・種類を変える確かめ
		int sy = height - M - ROW_H - 4 - 12;
		Component status = null;
		int color = MUTED;
		if (searching() && job != null) {
			status = Component.translatable("screen.ak_blueprints.desk.import.progress", job.builds(), Math.round(job.best() * 100));
		} else if (error != null) {
			status = Component.translatable("screen.ak_blueprints.desk.import.error." + error);
			color = ERROR;
		} else if (confirmed && !kind.equals(deskKind)) {
			status = Component.translatable("screen.ak_blueprints.desk.import.change", BlueprintItem.kindName(kind));
			color = WARN;
		} else if (fileIndex < 0) {
			status = Component.translatable("screen.ak_blueprints.desk.import.hint");
		}
		if (status != null) g.text(font, font.plainSubstrByWidth(status.getString(), width - 2 * M), M, sy, color);
		refresh();
	}

	private static String date(long time) {
		return time <= 0 ? "-" : new SimpleDateFormat("yyyy-MM-dd").format(new Date(time));
	}

	@Override
	public void onClose() {
		if (job != null) job.cancel();
		minecraft.gui.setScreen(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	/** ゲーム内テスト用：今のファイルの一覧。 */
	public List<LitematicImport.Entry> files() {
		return files;
	}

	/** ゲーム内テスト用：ファイルと種類を選ぶ。 */
	public void choose(int file, Identifier kindId) {
		fileIndex = file;
		kind = kindId;
		confirmed = false;
		refresh();
	}

	/** ゲーム内テスト用：探している途中か。 */
	public boolean busy() {
		return searching();
	}

	/** ゲーム内テスト用：断った訳（無ければ null）。 */
	public @Nullable String error() {
		return error;
	}

	/** ゲーム内テスト用：「探す」を押す。 */
	public void pressStart() {
		start();
	}
}
