package com.akf.blueprints.core.shared;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * T20：core/shared/ はほかの Mod（案19）でも使い回すので、core/shared/ の外の com.akf のクラスと、
 * Minecraft・Fabric のクラスを使わない。この Mod の名前（ak_blueprints）も書かない。ソースを読んで確かめる。
 */
class SharedIndependenceTest {
	static final Path SHARED = Path.of("src/main/java/com/akf/blueprints/core/shared");
	static final Pattern IMPORT = Pattern.compile("^import\\s+(?:static\\s+)?([\\w.]+)", Pattern.MULTILINE);
	static final String OWN = "com.akf.blueprints.core.shared";

	@Test
	void sharedSourcesDependOnNothingOutside() throws IOException {
		assertTrue(Files.isDirectory(SHARED), "テストは Gradle プロジェクトのフォルダで動かす");
		List<String> bad = new ArrayList<>();
		int files = 0;
		try (Stream<Path> paths = Files.walk(SHARED)) {
			for (Path p : paths.filter(f -> f.toString().endsWith(".java")).toList()) {
				files++;
				String src = Files.readString(p);
				Matcher m = IMPORT.matcher(src);
				while (m.find()) {
					String name = m.group(1);
					boolean ok = name.startsWith("java.") || name.startsWith(OWN + ".");
					if (!ok) bad.add(p.getFileName() + ": " + name);
				}
				if (src.contains("ak_blueprints")) bad.add(p.getFileName() + ": ak_blueprints");
				if (src.contains("net.minecraft") || src.contains("com.akf.blueprints.core.layout")) bad.add(p.getFileName() + ": full name outside shared");
			}
		}
		assertTrue(files > 10, "core/shared のソースが見つからない");
		assertEquals(List.of(), bad);
	}
}
