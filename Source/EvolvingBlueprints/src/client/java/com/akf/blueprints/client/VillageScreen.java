package com.akf.blueprints.client;

import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.village.RoadNetwork;
import com.akf.blueprints.core.village.VillageGenes;
import com.akf.blueprints.core.village.VillagePlanner;
import com.akf.blueprints.item.BlueprintComponent;
import com.akf.blueprints.item.BlueprintItem;
import com.akf.blueprints.net.VillageActionC2S;
import com.akf.blueprints.village.VillageService;
import com.akf.blueprints.village.VillageView;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * 村づくりの画面（R122、design.md 2.34）：左に設計図の枠と道の幅・材料、右に並べ方の案9つ（上から見た図）。
 * 案を押して1〜2つ選び、「次の世代」で育てる。「これで決める」で、選んだ1つ目の案で道を敷き、建築の印を立てる。
 */
public class VillageScreen extends Screen {
	private static final int W = 380;
	private static final int H = 250;
	private static final int ROW_H = 16;
	private static final int LEFT_W = 128;
	private static final int MAP_GAP = 4;
	private static final int TEXT = 0xFFE0E0E0;
	private static final int MUTED = 0xFFA0A0A0;
	private static final int PANEL = 0xE0182028;
	private static final int NOTICE = 0xFFFFD070;
	private static final int ROAD = 0xFF9A8A6A;
	private static final int LAMP = 0xFFFFE070;
	private static final int NODE = 0xFFFFFFFF;
	private static final int PICK1 = 0xFF60E060;
	private static final int PICK2 = 0xFF60A0E0;
	/** 枠ごとの色。 */
	static final int[] SLOT_COLORS = {0xFFD08050, 0xFF50A0D0, 0xFFB070D0, 0xFF70C070};

	private VillageView view;
	private List<VillagePlanner.Arrangement> arrangements = List.of();
	private final List<Button> slotButtons = new ArrayList<>();
	private Button backButton;
	private Button nextButton;
	private Button decideButton;

	public VillageScreen(VillageView view) {
		super(Component.translatable("screen.ak_blueprints.village.title"));
		this.view = view;
		arrange();
	}

	public VillageView view() {
		return view;
	}

	/** サーバーから新しい中身が来た。 */
	public void update(VillageView next) {
		view = next;
		arrange();
		refresh();
	}

	/** 案ごとの並べ方（サーバーと同じ計算）。 */
	private void arrange() {
		List<BlueprintComponent> slots = new ArrayList<>();
		for (int i = 0; i < VillageGenes.SLOTS; i++) slots.add(view.slot(i));
		List<int[]> footprints = VillageService.footprints(slots, ClientDefinitions.current());
		RoadNetwork net = view.network();
		List<VillagePlanner.Arrangement> out = new ArrayList<>();
		for (Genome g : view.candidates()) out.add(VillagePlanner.arrange(net, view.width(), g, footprints));
		arrangements = out;
	}

	public List<VillagePlanner.Arrangement> arrangements() {
		return arrangements;
	}

	private int left() {
		return (width - W) / 2;
	}

	private int top() {
		return (height - H) / 2;
	}

	private void send(String action, int index) {
		ClientPlayNetworking.send(new VillageActionC2S(view.marker(), action, index));
	}

	@Override
	protected void init() {
		slotButtons.clear();
		int x = left() + 8, y = top() + 34;
		for (int i = 0; i < VillageGenes.SLOTS; i++) {
			int slot = i;
			slotButtons.add(addRenderableWidget(Button.builder(Component.empty(), b -> send(view.slot(slot) == null ? "slot_add" : "slot_remove", slot))
					.bounds(x + LEFT_W - 8 - 36, y + i * 24, 36, ROW_H).build()));
		}
		int ry = y + VillageGenes.SLOTS * 24 + 18;
		addRenderableWidget(Button.builder(Component.literal("−"), b -> send("width", -1)).bounds(x + LEFT_W - 8 - 36, ry, 17, ROW_H).build());
		addRenderableWidget(Button.builder(Component.literal("+"), b -> send("width", 1)).bounds(x + LEFT_W - 8 - 17, ry, 17, ROW_H).build());
		addRenderableWidget(Button.builder(Component.literal("<"), b -> send("material", -1)).bounds(x + LEFT_W - 8 - 36, ry + 22, 17, ROW_H).build());
		addRenderableWidget(Button.builder(Component.literal(">"), b -> send("material", 1)).bounds(x + LEFT_W - 8 - 17, ry + 22, 17, ROW_H).build());

		int by = top() + H - 8 - ROW_H;
		int mx = left() + 8 + LEFT_W, mw = W - 16 - LEFT_W;
		int bw = (mw - 8) / 3;
		backButton = addRenderableWidget(Button.builder(Component.translatable("screen.ak_blueprints.village.back"), b -> send("back", 0))
				.bounds(mx, by, bw, ROW_H).tooltip(Tooltip.create(Component.translatable("screen.ak_blueprints.village.back.tooltip"))).build());
		nextButton = addRenderableWidget(Button.builder(Component.translatable("screen.ak_blueprints.village.next"), b -> send("next", 0))
				.bounds(mx + bw + 4, by, bw, ROW_H).tooltip(Tooltip.create(Component.translatable("screen.ak_blueprints.village.next.tooltip"))).build());
		decideButton = addRenderableWidget(Button.builder(Component.translatable("screen.ak_blueprints.village.decide"), b -> {
			if (!view.picked().isEmpty()) send("decide", view.picked().getFirst());
		}).bounds(mx + 2 * (bw + 4), by, mw - 2 * (bw + 4), ROW_H).build());
		refresh();
	}

	private void refresh() {
		if (decideButton == null) return;
		for (int i = 0; i < slotButtons.size(); i++) {
			boolean empty = view.slot(i) == null;
			Button b = slotButtons.get(i);
			b.setMessage(Component.translatable(empty ? "screen.ak_blueprints.village.slot.add" : "screen.ak_blueprints.village.slot.remove"));
			b.setTooltip(Tooltip.create(Component.translatable(empty ? "screen.ak_blueprints.village.slot.add.tooltip" : "screen.ak_blueprints.village.slot.remove.tooltip")));
		}
		backButton.active = view.canBack();
		decideButton.active = !view.picked().isEmpty();
		decideButton.setTooltip(Tooltip.create(Component.translatable(view.picked().isEmpty() ? "screen.ak_blueprints.village.decide.none"
				: "screen.ak_blueprints.village.decide.tooltip")));
	}

	// ---- 案の図の場所 ----

	private int mapW() {
		return (W - 16 - LEFT_W - 2 * MAP_GAP) / 3;
	}

	private int mapH() {
		return (H - 24 - 8 - ROW_H - 6 - 12 - 2 * MAP_GAP) / 3;
	}

	private int mapX(int i) {
		return left() + 8 + LEFT_W + (i % 3) * (mapW() + MAP_GAP);
	}

	private int mapY(int i) {
		return top() + 24 + (i / 3) * (mapH() + MAP_GAP);
	}

	private int mapAt(double mx, double my) {
		for (int i = 0; i < arrangements.size(); i++) {
			int x = mapX(i), y = mapY(i);
			if (mx >= x && mx < x + mapW() && my >= y && my < y + mapH()) return i;
		}
		return -1;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		int i = mapAt(event.x(), event.y());
		if (i >= 0) {
			send("pick", i);
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g) {
		super.extractBackground(g);
		int x0 = left(), y0 = top();
		g.fill(x0, y0, x0 + W, y0 + H, PANEL);
		g.outline(x0, y0, W, H, 0xFF4080C0);
		g.text(font, title, x0 + 8, y0 + 8, TEXT);
		Component gen = Component.translatable("screen.ak_blueprints.village.generation", view.generation() + 1);
		g.text(font, gen, x0 + W - 8 - font.width(gen), y0 + 8, MUTED);

		// 左：設計図の枠
		int x = x0 + 8, y = y0 + 34;
		g.text(font, Component.translatable("screen.ak_blueprints.village.slots"), x, y0 + 22, MUTED);
		int textW = LEFT_W - 8 - 36 - 14;
		for (int i = 0; i < VillageGenes.SLOTS; i++) {
			int ry = y + i * 24;
			g.fill(x, ry + 3, x + 10, ry + 13, SLOT_COLORS[i]);
			BlueprintComponent bp = view.slot(i);
			String name = bp == null ? Component.translatable("screen.ak_blueprints.village.slot.empty").getString() : BlueprintItem.displayName(bp).getString();
			g.text(font, font.plainSubstrByWidth(name, textW), x + 14, ry + 4, bp == null ? MUTED : TEXT);
		}
		int ry = y + VillageGenes.SLOTS * 24 + 18;
		g.text(font, Component.translatable("screen.ak_blueprints.village.road"), x, ry - 12, MUTED);
		g.text(font, Component.translatable("screen.ak_blueprints.village.width", view.width()), x, ry + 4, TEXT);
		Identifier id = Identifier.parse(VillageService.ROAD_MATERIALS.get(Math.floorMod(view.material(), VillageService.ROAD_MATERIALS.size())));
		String mat = BuiltInRegistries.BLOCK.getValue(id).getName().getString();
		g.text(font, font.plainSubstrByWidth(mat, LEFT_W - 8 - 36 - 2), x, ry + 26, TEXT);
		g.text(font, Component.translatable("screen.ak_blueprints.village.marker_count", view.nodes().size()), x, ry + 48, MUTED);

		// 右：案の図
		int mouseX = g.mouseX(), mouseY = g.mouseY();
		int hover = mapAt(mouseX, mouseY);
		for (int i = 0; i < arrangements.size(); i++) extractMap(g, i, i == hover);
		if (arrangements.isEmpty() || view.edges().isEmpty()) {
			g.centeredText(font, Component.translatable("screen.ak_blueprints.village.no_road"), x0 + 8 + LEFT_W + (W - 16 - LEFT_W) / 2, y0 + H / 2 - 10, MUTED);
		}
		if (hover >= 0) {
			VillagePlanner.Arrangement a = arrangements.get(hover);
			g.setTooltipForNextFrame(font, Tooltip.splitTooltip(minecraft, Component.translatable("screen.ak_blueprints.village.map.tooltip",
					a.plots().size(), a.lamps().size())), mouseX, mouseY);
		}
		Component notice = view.notice().isEmpty() ? Component.translatable("screen.ak_blueprints.village.hint")
				: noticeText();
		g.text(font, font.plainSubstrByWidth(notice.getString(), W - 16 - LEFT_W), x0 + 8 + LEFT_W, y0 + H - 8 - ROW_H - 12,
				view.notice().isEmpty() ? MUTED : NOTICE);
	}

	private Component noticeText() {
		Object[] args = view.noticeArgs().toArray();
		return Component.translatable(view.notice(), args);
	}

	/** 案 {@code i} を上から見た図。道は茶色、区画は枠の色（正面のふちを明るく）、街灯は黄色、道の印は白。 */
	private void extractMap(GuiGraphicsExtractor g, int i, boolean hover) {
		int x = mapX(i), y = mapY(i), w = mapW(), h = mapH();
		g.fill(x, y, x + w, y + h, 0xFF2A3A2A);
		VillagePlanner.Arrangement a = arrangements.get(i);
		int pick = view.picked().indexOf(i);
		int frame = pick == 0 ? PICK1 : pick == 1 ? PICK2 : hover ? 0xFFFFFFFF : 0xFF506050;
		g.outline(x - 1, y - 1, w + 2, h + 2, frame);
		if (pick == 0) g.outline(x - 2, y - 2, w + 4, h + 4, frame);
		// 範囲
		int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
		for (long k : a.road().keySet()) {
			minX = Math.min(minX, RoadNetwork.keyX(k));
			maxX = Math.max(maxX, RoadNetwork.keyX(k));
			minZ = Math.min(minZ, RoadNetwork.keyZ(k));
			maxZ = Math.max(maxZ, RoadNetwork.keyZ(k));
		}
		for (VillagePlanner.Plot p : a.plots()) {
			minX = Math.min(minX, p.x0());
			minZ = Math.min(minZ, p.z0());
			maxX = Math.max(maxX, p.x0() + p.width() - 1);
			maxZ = Math.max(maxZ, p.z0() + p.depth() - 1);
		}
		for (var n : view.nodes()) {
			minX = Math.min(minX, n.getX());
			maxX = Math.max(maxX, n.getX());
			minZ = Math.min(minZ, n.getZ());
			maxZ = Math.max(maxZ, n.getZ());
		}
		if (minX > maxX) return;
		int pad = 2;
		float s = Math.min((w - 2f * pad) / (maxX - minX + 1), (h - 2f * pad) / (maxZ - minZ + 1));
		float ox = x + pad + ((w - 2f * pad) - s * (maxX - minX + 1)) / 2, oz = y + pad + ((h - 2f * pad) - s * (maxZ - minZ + 1)) / 2;
		final int fx = minX, fz = minZ;
		for (Map.Entry<Long, Integer> e : a.road().entrySet()) {
			cell(g, ox, oz, s, RoadNetwork.keyX(e.getKey()) - fx, RoadNetwork.keyZ(e.getKey()) - fz, 1, 1, ROAD);
		}
		for (VillagePlanner.Plot p : a.plots()) {
			int color = SLOT_COLORS[Math.floorMod(p.slot(), SLOT_COLORS.length)];
			cell(g, ox, oz, s, p.x0() - fx, p.z0() - fz, p.width(), p.depth(), color);
			// 正面のふち
			int fx0 = p.x0() - fx, fz0 = p.z0() - fz;
			switch (p.front()) {
				case SOUTH -> cell(g, ox, oz, s, fx0, fz0 + p.depth() - 1, p.width(), 1, brighter(color));
				case NORTH -> cell(g, ox, oz, s, fx0, fz0, p.width(), 1, brighter(color));
				case EAST -> cell(g, ox, oz, s, fx0 + p.width() - 1, fz0, 1, p.depth(), brighter(color));
				default -> cell(g, ox, oz, s, fx0, fz0, 1, p.depth(), brighter(color));
			}
		}
		for (RoadNetwork.Point l : a.lamps()) cell(g, ox, oz, s, l.x() - fx, l.z() - fz, 1, 1, LAMP);
		for (var n : view.nodes()) cell(g, ox, oz, s, n.getX() - fx, n.getZ() - fz, 1, 1, NODE);
	}

	private static void cell(GuiGraphicsExtractor g, float ox, float oz, float s, int x, int z, int w, int d, int color) {
		int x0 = Math.round(ox + x * s), z0 = Math.round(oz + z * s);
		int x1 = Math.max(x0 + 1, Math.round(ox + (x + w) * s)), z1 = Math.max(z0 + 1, Math.round(oz + (z + d) * s));
		g.fill(x0, z0, x1, z1, color);
	}

	private static int brighter(int c) {
		int r = Math.min(255, ((c >> 16) & 0xFF) + 70), gr = Math.min(255, ((c >> 8) & 0xFF) + 70), b = Math.min(255, (c & 0xFF) + 70);
		return 0xFF000000 | r << 16 | gr << 8 | b;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
