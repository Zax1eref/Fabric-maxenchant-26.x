package net.anas.maxenchant;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.Strictness;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.HashSet;
import java.util.Set;

public final class WhitelistConfig {
    private static final Path PATH = FabricLoader.getInstance().getConfigDir().resolve("maxenchant.json");
    private static final Gson GSON = new GsonBuilder().setStrictness(Strictness.STRICT).create();
    private static final String DEFAULT_CONFIG = """
            {
              "_help": "Use * for all enchantments in #maxenchant:beneficial, or list IDs from that tag such as minecraft:fortune. Curses are always excluded. An empty list allows none.",
              "whitelist": ["*"]
            }
            """;
    private static volatile Set<String> whitelist = Set.of();

    private WhitelistConfig() {}

    public static synchronized boolean reload() {
        try {
            if (Files.notExists(PATH)) {
                Files.createDirectories(PATH.getParent());
                try {
                    Files.writeString(PATH, DEFAULT_CONFIG, StandardOpenOption.CREATE_NEW);
                } catch (FileAlreadyExistsException ignored) {
                    // Another server created the shared config. Read its copy below.
                }
            }

            Set<String> parsed;
            try (Reader reader = Files.newBufferedReader(PATH)) {
                parsed = readWhitelist(reader);
            }
            whitelist = parsed;
            return true;
        } catch (IOException | JsonParseException exception) {
            MaxEnchant.LOGGER.error("Could not load enchantment whitelist from {}", PATH, exception);
            return false;
        }
    }

    private static Set<String> readWhitelist(Reader reader) {
        JsonObject config = GSON.fromJson(reader, JsonObject.class);
        JsonElement entries = config == null ? null : config.get("whitelist");
        if (entries == null || !entries.isJsonArray()) {
            throw new JsonParseException("Expected a whitelist array.");
        }

        Set<String> parsed = new HashSet<>();
        for (JsonElement entry : entries.getAsJsonArray()) {
            if (!entry.isJsonPrimitive() || !entry.getAsJsonPrimitive().isString()) {
                throw new JsonParseException("Each whitelist entry must be a string.");
            }
            String value = entry.getAsString();
            if (!value.equals("*")) {
                Identifier id = Identifier.tryParse(value);
                if (id == null || id.getPath().isEmpty() || !value.equals(id.toString())) {
                    throw new JsonParseException("Expected a namespaced enchantment ID, got: " + value);
                }
            }
            parsed.add(value);
        }
        return Set.copyOf(parsed);
    }

    public static boolean allows(Identifier id) {
        Set<String> current = whitelist;
        return current.contains("*") || current.contains(id.toString());
    }
}
