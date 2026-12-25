package com.example.bulkmine.client;

import com.example.bulkmine.AreaSize;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** 範囲の大きさを config/bulkmine.properties に保存する。 */
final class ClientConfig {
    private ClientConfig() {
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("bulkmine.properties");
    }

    static AreaSize load() {
        Properties p = new Properties();
        try (Reader reader = Files.newBufferedReader(file())) {
            p.load(reader);
            return new AreaSize(
                    Integer.parseInt(p.getProperty("width", "3")),
                    Integer.parseInt(p.getProperty("height", "3")),
                    Integer.parseInt(p.getProperty("depth", "1")));
        } catch (IOException | IllegalArgumentException e) {
            return AreaSize.DEFAULT; // 初回やファイルが壊れているとき
        }
    }

    static void save(AreaSize size) {
        Properties p = new Properties();
        p.setProperty("width", Integer.toString(size.width()));
        p.setProperty("height", Integer.toString(size.height()));
        p.setProperty("depth", Integer.toString(size.depth()));
        try (Writer writer = Files.newBufferedWriter(file())) {
            p.store(writer, "BulkMine");
        } catch (IOException e) {
            System.err.println("[BulkMine] 設定を保存できません: " + e);
        }
    }
}
