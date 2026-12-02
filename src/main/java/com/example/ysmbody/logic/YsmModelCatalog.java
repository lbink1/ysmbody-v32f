package com.example.ysmbody.logic;

import com.example.ysmbody.data.ShopSavedData;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.fml.loading.FMLPaths;

import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class YsmModelCatalog {
    private static List<String> cachedModels = null;
    private static long lastScanMs = 0L;

    public static String pickRandomModel(ServerLevel level) {
        List<String> pool = getAvailableModels(level);
        if (pool.isEmpty()) {
            return "default";
        }
        return pool.get(level.random.nextInt(pool.size()));
    }

    public static synchronized List<String> getAvailableModels(ServerLevel level) {
        long now = System.currentTimeMillis();
        if (cachedModels != null && !cachedModels.isEmpty() && (now - lastScanMs) < 60_000L) {
            return cachedModels;
        }
        lastScanMs = now;
        Set<String> found = new LinkedHashSet<>();

        // 1. Scan YSM config directories (custom & auth)
        try {
            Path ysmRoot = FMLPaths.CONFIGDIR.get().resolve("yes_steve_model");
            scanDir(ysmRoot.resolve("custom"), found);
            scanDir(ysmRoot.resolve("auth"), found);
        } catch (Throwable ignored) {
        }

        // 2. Include any models already registered in ShopSavedData
        try {
            if (level != null) {
                ShopSavedData shop = ShopSavedData.get(level);
                for (String m : shop.getPurchasedOwners().keySet()) {
                    if (m != null && !m.isBlank()) {
                        found.add(m);
                    }
                }
            }
        } catch (Throwable ignored) {
        }

        // 3. Fallback built-in YSM models if none found on disk
        if (found.isEmpty()) {
            found.add("default");
            found.add("default_boy");
            found.add("alex");
            found.add("steve");
            found.add("wine_fox");
        }

        cachedModels = new ArrayList<>(found);
        return cachedModels;
    }

    private static void scanDir(Path dir, Set<String> out) {
        if (!Files.isDirectory(dir)) return;
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir)) {
            for (Path entry : stream) {
                String name = entry.getFileName().toString();
                if (name.startsWith(".")) continue;
                if (Files.isDirectory(entry)) {
                    out.add(name);
                } else if (name.toLowerCase().endsWith(".ysm")) {
                    String id = name.substring(0, name.length() - 4);
                    if (!id.isBlank()) {
                        out.add(id);
                    }
                }
            }
        } catch (Throwable ignored) {
        }
    }
}
