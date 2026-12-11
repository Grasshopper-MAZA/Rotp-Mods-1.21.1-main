package com.grasshopper.rotp_rb.mobstand;

import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;

import com.github.standobyte.jojo.powersystem.standpower.type.StandType;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.grasshopper.rotp_rb.RipplesAddon;

import net.neoforged.fml.loading.FMLPaths;

/**
 * Abilities that a mob's Stand is not allowed to use.
 * <p>
 * Kept in its own small file instead of RotP's config because RotP's config types have no list
 * option (only bool / int / double / enum). The list is edited from the "disable abilities"
 * screen in the gameplay config tab, so it does not need a config widget type of its own.
 * <p>
 * Entries are plain ability names ("gravity_freeze", "sound_give", ...) and match every Stand.
 */
public final class MobAbilityBlacklist {

    private static final String FILE_NAME = "rotp_echoes-mob-abilities.json";
    private static final Set<String> DISABLED = ConcurrentHashMap.newKeySet();
    private static volatile boolean loaded;

    private MobAbilityBlacklist() {}

    public static void load() {
        Path file = file();
        DISABLED.clear();
        if (Files.exists(file)) {
            try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                JsonElement root = JsonParser.parseReader(reader);
                if (root != null && root.isJsonObject()) {
                    JsonArray array = root.getAsJsonObject().getAsJsonArray("disabled");
                    if (array != null) {
                        for (JsonElement element : array) {
                            if (element.isJsonPrimitive()) {
                                String name = element.getAsString().trim().toLowerCase(Locale.ROOT);
                                if (!name.isEmpty()) {
                                    DISABLED.add(name);
                                }
                            }
                        }
                    }
                }
            } catch (Exception e) {
                RipplesAddon.LOGGER.warn("[mob_stand] could not read {}", file, e);
            }
        }
        loaded = true;
    }

    private static void ensureLoaded() {
        if (!loaded) {
            load();
        }
    }

    public static boolean isDisabled(String ability) {
        if (ability == null || ability.isEmpty()) {
            return false;
        }
        ensureLoaded();
        String name = ability.trim().toLowerCase(Locale.ROOT);
        if (DISABLED.contains(name)) {
            return true;
        }
        // "punch" also covers the combo variants "punch2", "punch3", ... which are separate
        // moveset keys but the same move in practice.
        for (String disabled : DISABLED) {
            if (name.length() > disabled.length()
                    && name.startsWith(disabled)
                    && Character.isDigit(name.charAt(disabled.length()))) {
                return true;
            }
        }
        return false;
    }

    public static void toggle(String ability) {
        if (ability == null || ability.isEmpty()) {
            return;
        }
        ensureLoaded();
        String name = ability.trim().toLowerCase(Locale.ROOT);
        if (!DISABLED.remove(name)) {
            DISABLED.add(name);
        }
        save();
    }

    /** Every ability name a mob could be told to stop using, plus anything already disabled. */
    public static List<String> knownAbilities() {
        ensureLoaded();
        Set<String> names = new TreeSet<>();
        for (StandType stand : StandType.getAllEnabledStands().toList()) {
            names.addAll(stand.getUnlockableSkills().keySet());
        }
        // Keep stale entries visible so they can be switched back off.
        for (String disabled : DISABLED) {
            names.add(disabled);
        }
        return new ArrayList<>(names);
    }

    public static void save() {
        JsonObject root = new JsonObject();
        JsonArray array = new JsonArray();
        for (String name : new TreeSet<>(DISABLED)) {
            array.add(name);
        }
        root.add("disabled", array);
        Path file = file();
        try {
            Files.createDirectories(file.getParent());
            try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
                new GsonBuilder().setPrettyPrinting().create().toJson(root, writer);
            }
        } catch (Exception e) {
            RipplesAddon.LOGGER.warn("[mob_stand] could not write {}", file, e);
        }
    }

    private static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve(FILE_NAME);
    }
}
