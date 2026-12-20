package com.akf.blueprints.desk;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/** 建てやすさの目安（I27）：材料の種類の数の区切り。 */
class BuildEaseTest {
	@Test
	void levelsByMaterialKinds() {
		assertEquals(0, BuildEase.level(1));
		assertEquals(0, BuildEase.level(4));
		assertEquals(1, BuildEase.level(5));
		assertEquals(1, BuildEase.level(8));
		assertEquals(2, BuildEase.level(9));
		assertEquals("screen.ak_blueprints.desk.card.ease.many", BuildEase.key(20));
	}
}
