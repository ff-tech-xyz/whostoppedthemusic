package xyz.pyrehaven.whostoppedthemusic.music.custom;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.Music;
import net.minecraft.sounds.Musics;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.level.dimension.DimensionType;
import xyz.pyrehaven.whostoppedthemusic.Settings;
import xyz.pyrehaven.whostoppedthemusic.music.Deck;
import xyz.pyrehaven.whostoppedthemusic.music.TrackLibrary;

/**
 * Custom selection inside MusicDirector: resolves the scenario every tick and keeps one deck per
 * scenario key. Vanilla still owns the gap between songs and the channels; MusicDirector owns
 * every switch between scenarios (see {@link ScenarioTransition}), so the {@link Music} handed to
 * vanilla never asks it to replace the playing song.
 */
public final class CustomPlayback {
    private final Settings settings;
    private final TrackLibrary library;
    private final CustomDefaults defaults;
    private final BiomeCatalog catalog = new BiomeCatalog();
    private final Map<ScenarioId, CustomDefaults.Default> loadedDefaults = new TreeMap<>();
    private final Map<ScenarioId, GroupDefaults> groupDefaults = new TreeMap<>();
    private record GroupDefaults(List<String> biomes, CustomDefaults.Default value) {}
    private final LinkedHashMap<String, Deck> decks = new LinkedHashMap<>(32, 0.75f, true);
    private Resolution resolution;
    private Resolution followed;
    private Music music;
    private boolean edited;
    private ScenarioId currentBiome;

    public CustomPlayback(Settings settings, TrackLibrary library) {
        this.settings = settings;
        this.library = library;
        defaults = new CustomDefaults(library);
    }

    public BiomeCatalog catalog() { return catalog; }
    public Resolution resolution() { return resolution; }
    /** The scenario the music last followed; interrupts are worked out against it. */
    public Resolution followed() { return followed; }
    /** The music now follows the current scenario. */
    public void follow() { followed = resolution; }
    public Music music() { return music; }
    public boolean edited() { return edited; }
    public Deck deck() { return decks.get(resolution.key()); }

    public void reload() { loadedDefaults.clear(); groupDefaults.clear(); currentBiome = null; }
    public void resetWinners() { resolution = null; followed = null; }

    public CustomDefaults.Default defaults(ScenarioId id) {
        if (id.kind() == ScenarioId.Kind.GROUP) return groupDefaults(id);
        return loadedDefaults.computeIfAbsent(id, key -> {
            if (key.kind() == ScenarioId.Kind.SPECIAL) return defaults.special(Special.valueOf(key.id().toUpperCase(Locale.ROOT)));
            var entry = catalog.get(key);
            return defaults.biome(Identifier.parse(key.id()), entry.biome(), entry.dimension());
        });
    }

    /** Recomputed whenever the group's biomes change; members missing from this world are skipped. */
    private CustomDefaults.Default groupDefaults(ScenarioId id) {
        var biomes = settings.group(id.id()).map(Settings.Group::biomes).orElse(List.of());
        var cached = groupDefaults.get(id);
        if (cached != null && cached.biomes().equals(biomes)) return cached.value();
        var members = biomes.stream().map(ScenarioId::biome).filter(b -> catalog.get(b) != null).map(this::defaults).toList();
        var value = defaults.group(members);
        groupDefaults.put(id, new GroupDefaults(biomes, value));
        return value;
    }

    public void tick(Situation situation, DimensionType dimension) {
        var configs = new TreeMap<ScenarioId, ScenarioConfig>();
        for (var special : Special.values()) {
            var id = ScenarioId.special(special);
            configs.put(id, settings.scenario(id, defaults(id).config()));
        }
        if (situation.biome() != null) {
            var id = situation.biome();
            // Current biome inherits the actual dimension, including a datapack's reused biome.
            var entry = catalog.get(id);
            if (!id.equals(currentBiome)) {
                loadedDefaults.put(id, defaults.biome(Identifier.parse(id.id()), entry.biome(), dimension));
                currentBiome = id;
            }
            configs.put(id, settings.scenario(id, defaults(id).config()));
        }
        var groups = settings.groupMap();
        if (situation.biome() != null) {
            var place = ContextResolver.place(situation.biome(), groups);
            if (place.kind() == ScenarioId.Kind.GROUP) configs.put(place, settings.scenario(place, defaults(place).config()));
        }
        // Against the scenario the music follows, so an interrupt waits out a pause or a jukebox.
        var previous = followed == null ? List.<ScenarioId>of() : followed.winners();
        var resolved = ContextResolver.resolve(situation, configs, previous, groups, followed != null && followed.night());
        var available = library.tracks().stream().filter(t -> t.playable()).map(t -> t.id()).collect(Collectors.toSet());
        resolution = new Resolution(resolved.winners(), resolved.entries().stream().filter(e -> available.contains(e.id())).toList(),
                resolved.interrupt(), resolved.frequency(), resolved.jukebox(), resolved.night());
        edited = resolution.winners().stream().anyMatch(id -> settings.songsEdited(id, defaults(id).config()));
        String key = resolution.key();
        var deck = decks.computeIfAbsent(key, ignored -> new Deck(new Random()));
        if (decks.size() > 32) decks.remove(decks.keySet().iterator().next());
        deck.configure(resolution.entries(), true);
        var source = defaults(resolution.winners().getFirst()).music().orElse(Musics.GAME);
        String path = resolution.winners().size() == 1 && !resolution.night() ? "custom/" + key
                : "custom/mix/" + UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8));
        music = new Music(Holder.direct(SoundEvent.createVariableRangeEvent(
                Identifier.fromNamespaceAndPath("whostoppedthemusic", path))),
                source.minDelay(), source.maxDelay(), false);
    }
}
