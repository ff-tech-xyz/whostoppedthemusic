package xyz.pyrehaven.whostoppedthemusic;

import static xyz.pyrehaven.whostoppedthemusic.WhoStoppedTheMusic.LOGGER;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import xyz.pyrehaven.whostoppedthemusic.music.Deck;
import xyz.pyrehaven.whostoppedthemusic.music.custom.ScenarioConfig;
import xyz.pyrehaven.whostoppedthemusic.music.custom.ScenarioId;

public final class Settings {
    /** One of the player's named biome groups. {@code biomes} are namespaced biome ids, sorted. */
    public record Group(String id, String name, List<String> biomes) {
        public Group {
            ScenarioId.group(id);
            name = name.strip();
            biomes = List.copyOf(new TreeSet<>(biomes));
        }
        public ScenarioId scenario() { return ScenarioId.group(id); }
    }

    public static final int GROUP_NAME_LIMIT = 32;
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();
    private final Path file;
    private boolean firstRunDone;
    private JukeboxSetting jukebox = JukeboxSetting.PAUSE_MUSIC;
    private Mode mode = Mode.VANILLA;
    private boolean shuffle = true;
    private final Set<String> unticked = new HashSet<>();
    private ScenarioConfig.Frequency customFrequency = ScenarioConfig.Frequency.CONSTANT;
    private JukeboxSetting customJukebox = JukeboxSetting.PAUSE_MUSIC;
    private final Map<String, String> knownBiomes = new TreeMap<>();
    private final Map<ScenarioId, JsonObject> scenarios = new TreeMap<>();
    private final Map<String, Group> groups = new LinkedHashMap<>();
    private boolean fades = true;

    private Settings(Path file) {
        this.file = file;
    }

    public static Settings load(Path file) {
        Settings settings = new Settings(file);
        if (!Files.exists(file)) {
            return settings;
        }
        try {
            JsonObject data = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            if (data.has("firstRunDone")) {
                settings.firstRunDone = data.get("firstRunDone").getAsBoolean();
            }
            if (data.has("jukebox")) {
                settings.jukebox = JukeboxSetting.valueOf(data.get("jukebox").getAsString());
            }
            if (data.has("mode")) {
                settings.mode = Mode.valueOf(data.get("mode").getAsString());
            }
            if (data.has("fades") && data.get("fades").isJsonPrimitive()) settings.fades = data.get("fades").getAsBoolean();
            if (data.has("basic")) {
                var basic = data.get("basic").getAsJsonObject();
                if (basic.has("shuffle")) settings.shuffle = basic.get("shuffle").getAsBoolean();
                if (basic.has("unticked")) {
                    for (var id : basic.get("unticked").getAsJsonArray()) settings.unticked.add(id.getAsString());
                }
            }
            if (data.has("custom")) settings.readCustom(data.getAsJsonObject("custom"));
            return settings;
        } catch (JsonParseException | IllegalStateException | IllegalArgumentException | UnsupportedOperationException | NullPointerException | ClassCastException e) {
            try {
                Files.move(file, file.resolveSibling(file.getFileName() + ".broken"), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException failure) {
                throw new UncheckedIOException(failure);
            }
            return new Settings(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public Mode mode() {
        return mode;
    }

    public boolean shuffle() { return shuffle; }

    public Map<String, String> knownBiomes() { return Map.copyOf(knownBiomes); }

    public void discoverBiomes(Map<String, String> biomes) {
        boolean changed = biomes.entrySet().stream().anyMatch(e -> !e.getValue().equals(knownBiomes.get(e.getKey())));
        if (changed) { knownBiomes.putAll(biomes); save(); }
    }

    /** Missing properties inherit loaded defaults; an explicit empty songs array means silence. */
    public ScenarioConfig scenario(ScenarioId id, ScenarioConfig defaults) {
        return applyScenario(scenarios.getOrDefault(id, new JsonObject()), customBase(defaults));
    }

    /** The day list differs from the defaults, or there is a night list. */
    public boolean songsEdited(ScenarioId id, ScenarioConfig defaults) {
        var config = scenario(id, defaults);
        return !config.songs().equals(defaults.songs()) || config.hasNightSongs();
    }

    /** Smooth fades between songs in Basic and Custom (on unless turned off). */
    public boolean fades() { return fades; }

    public void setFades(boolean value) {
        if (fades != value) { fades = value; save(); }
    }

    public List<Group> groups() { return List.copyOf(groups.values()); }

    public Optional<Group> group(String id) { return Optional.ofNullable(groups.get(id)); }

    /** The group {@code biome} belongs to, if any. A biome is in at most one group. */
    public Optional<Group> groupOf(ScenarioId biome) {
        return groups.values().stream().filter(g -> g.biomes().contains(biome.id())).findFirst();
    }

    /** Biome scenario to group scenario, for every grouped biome. */
    public Map<ScenarioId, ScenarioId> groupMap() {
        var result = new TreeMap<ScenarioId, ScenarioId>();
        groups.values().forEach(g -> g.biomes().forEach(b -> result.put(ScenarioId.biome(b), g.scenario())));
        return result;
    }

    /** Creates a group, moving {@code biomes} out of any group they were in. */
    public Group createGroup(String name, Collection<ScenarioId> biomes) {
        int n = 1;
        while (groups.containsKey("g" + n)) n++;
        var group = new Group("g" + n, cleanName(name, n), List.of());
        groups.put(group.id(), group);
        biomes.forEach(b -> moveBiome(b, group.id()));
        save();
        return groups.get(group.id());
    }

    public void renameGroup(String id, String name) {
        var group = groups.get(id);
        if (group == null) return;
        String clean = name.strip();
        if (clean.isEmpty() || clean.equals(group.name())) return;
        groups.put(id, new Group(id, clean.length() > GROUP_NAME_LIMIT ? clean.substring(0, GROUP_NAME_LIMIT) : clean, group.biomes()));
        save();
    }

    /** Deletes the group and its music; its biomes go back to their own settings. */
    public void deleteGroup(String id) {
        if (groups.remove(id) != null) {
            scenarios.remove(ScenarioId.group(id));
            save();
        }
    }

    /** Puts {@code biome} in group {@code groupId}, or in no group when it's null. */
    public void setGroup(ScenarioId biome, String groupId) {
        if (moveBiome(biome, groupId)) save();
    }

    private boolean moveBiome(ScenarioId biome, String groupId) {
        if (biome.kind() != ScenarioId.Kind.BIOME) throw new IllegalArgumentException("Only biomes join groups: " + biome);
        if (groupId != null && !groups.containsKey(groupId)) return false;
        boolean changed = false;
        for (var group : List.copyOf(groups.values())) {
            boolean member = group.biomes().contains(biome.id());
            boolean wanted = group.id().equals(groupId);
            if (member == wanted) continue;
            var biomes = new ArrayList<>(group.biomes());
            if (wanted) biomes.add(biome.id()); else biomes.remove(biome.id());
            groups.put(group.id(), new Group(group.id(), group.name(), biomes));
            changed = true;
        }
        return changed;
    }

    private static String cleanName(String name, int n) {
        String clean = name == null ? "" : name.strip();
        if (clean.isEmpty()) clean = "Group " + n;
        return clean.length() > GROUP_NAME_LIMIT ? clean.substring(0, GROUP_NAME_LIMIT) : clean;
    }

    public void setScenario(ScenarioId id, ScenarioConfig value, ScenarioConfig defaults) {
        JsonObject override = scenarioJson(value);
        JsonObject base = scenarioJson(customBase(defaults));
        base.entrySet().forEach(e -> { if (e.getValue().equals(override.get(e.getKey()))) override.remove(e.getKey()); });
        if (override.isEmpty()) scenarios.remove(id);
        else scenarios.put(id, override);
        save();
    }

    public void applyFrequencyToAll(ScenarioConfig.Frequency value) {
        customFrequency = value;
        scenarios.values().forEach(o -> o.remove("frequency"));
        save();
    }

    public void applyJukeboxToAll(JukeboxSetting value) {
        customJukebox = value;
        scenarios.values().forEach(o -> o.remove("jukebox"));
        save();
    }

    private ScenarioConfig customBase(ScenarioConfig value) {
        return new ScenarioConfig(value.priority(), value.active(), value.interrupt(), customFrequency, customJukebox,
                value.mustBeOutside(), value.yLevel(), value.songs(), value.nightSongs());
    }

    private void readCustom(JsonObject custom) {
        if (custom.has("defaults")) {
            var defaults = custom.getAsJsonObject("defaults");
            if (defaults.has("frequency")) customFrequency = ScenarioConfig.Frequency.valueOf(defaults.get("frequency").getAsString());
            if (defaults.has("jukebox")) customJukebox = JukeboxSetting.valueOf(defaults.get("jukebox").getAsString());
        }
        if (custom.has("knownBiomes")) custom.getAsJsonObject("knownBiomes").entrySet().forEach(e -> {
            try {
                ScenarioId.biome(e.getKey());
                knownBiomes.put(e.getKey(), e.getValue().getAsString());
            } catch (IllegalArgumentException | IllegalStateException | UnsupportedOperationException | NullPointerException error) {
                LOGGER.warn("Ignoring invalid known biome {} in {}", e.getKey(), file, error);
            }
        });
        if (custom.has("scenarios")) custom.getAsJsonObject("scenarios").entrySet().forEach(e -> {
            try {
                var id = ScenarioId.parse(e.getKey());
                var override = e.getValue().getAsJsonObject().deepCopy();
                var validated = applyScenario(override, validationBase());
                normalize(override, validated);
                scenarios.put(id, override);
            } catch (IllegalArgumentException | IllegalStateException | UnsupportedOperationException | NullPointerException | ClassCastException error) {
                LOGGER.warn("Ignoring invalid Custom scenario {} in {}", e.getKey(), file, error);
            }
        });
        if (custom.has("groups") && !custom.get("groups").isJsonObject()) {
            LOGGER.warn("Ignoring invalid biome groups in {}", file);
        } else if (custom.has("groups")) custom.getAsJsonObject("groups").entrySet().forEach(e -> {
            try {
                var o = e.getValue().getAsJsonObject();
                var biomes = new ArrayList<String>();
                if (o.has("biomes")) for (var biome : o.getAsJsonArray("biomes")) {
                    String id = ScenarioId.biome(biome.getAsString()).id();
                    // A biome is in one group only; the first group listing it keeps it.
                    if (groups.values().stream().noneMatch(g -> g.biomes().contains(id))) biomes.add(id);
                }
                var group = new Group(e.getKey(), o.has("name") ? o.get("name").getAsString() : "", biomes);
                if (group.name().isEmpty()) group = new Group(group.id(), "Group", group.biomes());
                if (o.has("music")) {
                    var override = o.getAsJsonObject("music").deepCopy();
                    normalize(override, applyScenario(override, validationBase()));
                    if (!override.isEmpty()) scenarios.put(group.scenario(), override);
                }
                groups.put(group.id(), group);
            } catch (IllegalArgumentException | IllegalStateException | UnsupportedOperationException | NullPointerException | ClassCastException error) {
                LOGGER.warn("Ignoring invalid biome group {} in {}", e.getKey(), file, error);
            }
        });
    }

    private ScenarioConfig validationBase() {
        return new ScenarioConfig(2, true, false, customFrequency, customJukebox, true, 64, List.of());
    }

    /** Rewrites clamped/validated values back into a loaded override. */
    private static void normalize(JsonObject override, ScenarioConfig validated) {
        var json = scenarioJson(validated);
        if (override.has("songs")) override.add("songs", json.get("songs"));
        if (override.has("nightSongs")) {
            if (validated.hasNightSongs()) override.add("nightSongs", json.get("nightSongs"));
            else override.remove("nightSongs");
        }
        if (override.has("priority")) override.addProperty("priority", validated.priority());
    }

    private static List<Deck.Entry> songList(JsonObject o, String key) {
        var entries = new ArrayList<Deck.Entry>();
        for (var element : o.getAsJsonArray(key)) {
            var song = element.getAsJsonObject();
            entries.add(new Deck.Entry(song.get("id").getAsString(), Math.clamp(song.get("weight").getAsInt(), 1, 100)));
        }
        return entries;
    }

    private static ScenarioConfig applyScenario(JsonObject o, ScenarioConfig d) {
        List<Deck.Entry> songs = o.has("songs") ? songList(o, "songs") : d.songs();
        // "nightSongs": a list, or null to say "no night list" over a default that has one.
        List<Deck.Entry> night = !o.has("nightSongs") ? d.nightSongs()
                : o.get("nightSongs").isJsonNull() ? null : songList(o, "nightSongs");
        return new ScenarioConfig(o.has("priority") ? Math.clamp(o.get("priority").getAsInt(), 1, 10) : d.priority(),
                o.has("active") ? o.get("active").getAsBoolean() : d.active(),
                o.has("interrupt") ? o.get("interrupt").getAsBoolean() : d.interrupt(),
                o.has("frequency") ? ScenarioConfig.Frequency.valueOf(o.get("frequency").getAsString()) : d.frequency(),
                o.has("jukebox") ? JukeboxSetting.valueOf(o.get("jukebox").getAsString()) : d.jukebox(),
                o.has("mustBeOutside") ? o.get("mustBeOutside").getAsBoolean() : d.mustBeOutside(),
                o.has("yLevel") ? o.get("yLevel").getAsInt() : d.yLevel(), songs, night);
    }

    private static JsonObject scenarioJson(ScenarioConfig c) {
        var o = new JsonObject();
        o.addProperty("priority", c.priority());
        o.addProperty("active", c.active());
        o.addProperty("interrupt", c.interrupt());
        o.addProperty("frequency", c.frequency().name());
        o.addProperty("jukebox", c.jukebox().name());
        o.addProperty("mustBeOutside", c.mustBeOutside());
        o.addProperty("yLevel", c.yLevel());
        o.add("songs", JSON.toJsonTree(c.songs()));
        if (c.hasNightSongs()) o.add("nightSongs", JSON.toJsonTree(c.nightSongs()));
        return o;
    }

    public boolean ticked(String id) { return !unticked.contains(id); }

    public void setMode(Mode value) {
        if (mode != value) { mode = value; save(); }
    }

    public void setShuffle(boolean value) {
        if (shuffle != value) { shuffle = value; save(); }
    }

    public void setTicked(String id, boolean value) {
        boolean changed = value ? unticked.remove(id) : unticked.add(id);
        if (changed) save();
    }

    public void setAllTicked(Collection<String> ids, boolean value) {
        boolean changed = value ? unticked.removeAll(ids) : unticked.addAll(ids);
        if (changed) save();
    }

    public JukeboxSetting jukebox() {
        return jukebox;
    }

    public boolean firstRunDone() {
        return firstRunDone;
    }

    public void completeFirstRun(Runnable applyVanillaDefault) {
        if (!firstRunDone) {
            applyVanillaDefault.run();
            firstRunDone = true;
            save();
        }
    }

    public void setJukebox(JukeboxSetting value) {
        if (jukebox != value) {
            jukebox = value;
            save();
        }
    }

    private void save() {
        JsonObject data = new JsonObject();
        data.addProperty("configVersion", 2);
        data.addProperty("firstRunDone", firstRunDone);
        data.addProperty("mode", mode().name());
        data.addProperty("jukebox", jukebox.name());
        data.addProperty("fades", fades);
        JsonObject basic = new JsonObject();
        basic.addProperty("shuffle", shuffle);
        basic.add("unticked", JSON.toJsonTree(unticked.stream().sorted().toList()));
        data.add("basic", basic);
        var custom = new JsonObject();
        var defaults = new JsonObject();
        defaults.addProperty("frequency", customFrequency.name());
        defaults.addProperty("jukebox", customJukebox.name());
        custom.add("defaults", defaults);
        custom.add("knownBiomes", JSON.toJsonTree(knownBiomes));
        var overrides = new JsonObject();
        scenarios.forEach((id, value) -> {
            if (!value.isEmpty() && id.kind() != ScenarioId.Kind.GROUP) overrides.add(id.toString(), value);
        });
        custom.add("scenarios", overrides);
        // Groups get their own key, so older versions of the mod skip them without warnings.
        var groupJson = new JsonObject();
        groups.values().forEach(group -> {
            var o = new JsonObject();
            o.addProperty("name", group.name());
            o.add("biomes", JSON.toJsonTree(group.biomes()));
            var music = scenarios.get(group.scenario());
            if (music != null && !music.isEmpty()) o.add("music", music);
            groupJson.add(group.id(), o);
        });
        custom.add("groups", groupJson);
        data.add("custom", custom);
        try {
            Path directory = file.toAbsolutePath().getParent();
            Files.createDirectories(directory);
            Path temporary = Files.createTempFile(directory, "whostoppedthemusic-", ".tmp");
            try {
                Files.writeString(temporary, JSON.toJson(data) + System.lineSeparator());
                Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(temporary);
            }
        } catch (IOException e) {
            LOGGER.warn("Can't save music settings to {}; changes remain active in memory", file, e);
        }
    }
}
