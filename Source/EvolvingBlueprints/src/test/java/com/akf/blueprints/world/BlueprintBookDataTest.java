package com.akf.blueprints.world;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.item.BlueprintComponent;
import com.mojang.serialization.JsonOps;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

/** T27：設計図帳の記録（作った・建てた・お気に入り）の決まりと、保存の形。 */
class BlueprintBookDataTest {
	private static final Identifier COTTAGE = Identifier.fromNamespaceAndPath("ak_blueprints", "cottage");
	private static final Identifier PLAINS = Identifier.fromNamespaceAndPath("ak_blueprints", "plains");
	private static final UUID A = new UUID(1, 1);
	private static final UUID B = new UUID(2, 2);

	private static BlueprintComponent bp(String name, int width) {
		return new BlueprintComponent(1, COTTAGE, PLAINS, Genome.of(Map.of("width", width)), new BlueprintComponent.SiteSize(9, 9, 12), name,
				Optional.empty(), 3, List.of(), false);
	}

	@Test
	void favorites() {
		BlueprintBookData data = new BlueprintBookData();
		assertEquals(BlueprintBookData.AddResult.ADDED, data.addFavorite(A, bp("a", 7), 2));
		assertEquals(BlueprintBookData.AddResult.ALREADY, data.addFavorite(A, bp("a", 7), 2));
		assertEquals(BlueprintBookData.AddResult.ADDED, data.addFavorite(A, bp("b", 9), 2));
		assertEquals(BlueprintBookData.AddResult.FULL, data.addFavorite(A, bp("c", 11), 2));
		assertEquals(BlueprintBookData.AddResult.FULL, data.addFavorite(B, bp("c", 11), 0));
		assertEquals(List.of("a", "b"), data.book(A).favorites().stream().map(BlueprintComponent::name).toList());
		assertTrue(data.book(B).favorites().isEmpty());
		assertFalse(data.removeFavorite(A, 5));
		assertTrue(data.removeFavorite(A, 0));
		assertEquals(List.of("b"), data.book(A).favorites().stream().map(BlueprintComponent::name).toList());
		assertTrue(data.isDirty());
	}

	@Test
	void madeAndBuilt() {
		BlueprintBookData data = new BlueprintBookData();
		for (int i = 0; i < BlueprintBookData.MADE_LIMIT + 5; i++) data.recordMade(A, bp("m" + i, 7), i);
		List<BlueprintBookData.Made> made = data.book(A).made();
		assertEquals(BlueprintBookData.MADE_LIMIT, made.size());
		assertEquals("m" + (BlueprintBookData.MADE_LIMIT + 4), made.getFirst().name()); // 新しい順
		assertEquals(3, made.getFirst().generation());

		data.recordBuilt(A, bp("house", 7), 10);
		data.recordBuilt(A, bp("barn", 9), 20);
		data.recordBuilt(A, bp("house", 11), 30); // 同じ名前・種類は数を足す
		List<BlueprintBookData.Built> built = data.book(A).built();
		assertEquals(2, built.size());
		assertEquals("house", built.getFirst().name());
		assertEquals(2, built.getFirst().count());
		assertEquals(10, built.getFirst().time());

		// 外す（R74）。番号が外なら何もしない
		assertFalse(data.removeBuilt(A, 5));
		assertTrue(data.removeBuilt(A, 0));
		assertEquals(List.of("barn"), data.book(A).built().stream().map(BlueprintBookData.Built::name).toList());
	}

	@Test
	void bookRoundTrips() {
		BlueprintBookData data = new BlueprintBookData();
		data.addFavorite(A, bp("a", 7), 5);
		data.recordMade(A, bp("a", 7), 1);
		data.recordBuilt(A, bp("a", 7), 2);
		BlueprintBookData.Book book = data.book(A);
		var json = BlueprintBookData.Book.CODEC.encodeStart(JsonOps.INSTANCE, book).getOrThrow();
		assertTrue(json.getAsJsonObject().has("favorites"));
		assertEquals(book, BlueprintBookData.Book.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
		assertEquals(BlueprintBookData.Book.EMPTY, BlueprintBookData.Book.CODEC.parse(JsonOps.INSTANCE, new com.google.gson.JsonObject()).getOrThrow());
	}
}
