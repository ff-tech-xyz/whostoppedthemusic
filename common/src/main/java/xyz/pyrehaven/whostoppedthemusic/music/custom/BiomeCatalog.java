package xyz.pyrehaven.whostoppedthemusic.music.custom;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists;
import net.minecraft.world.level.dimension.BuiltinDimensionTypes;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import xyz.pyrehaven.whostoppedthemusic.Settings;
import xyz.pyrehaven.whostoppedthemusic.compat.Compat;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Joined registry in-world; bootstrapped vanilla definitions at the title menu. */
public final class BiomeCatalog {
    public record Entry(ScenarioId id, String group, Biome biome, DimensionType dimension) {}
    private Map<ScenarioId, Entry> entries;

    public void rebuild(RegistryAccess registries, DimensionType currentDimension, Settings settings) {
        entries = null;
        if (currentDimension == null) return;
        entries = new TreeMap<>();
        var biomes = registries.lookupOrThrow(Registries.BIOME);
        var dimensions = registries.lookupOrThrow(Registries.DIMENSION_TYPE);
        var known = new TreeMap<String, String>();
        for (var holder : biomes.listElements().toList()) {
            Identifier id = holder.key().identifier();
            String group = holder.is(BiomeTags.IS_OVERWORLD) ? "overworld"
                    : holder.is(BiomeTags.IS_NETHER) ? "nether" : holder.is(BiomeTags.IS_END) ? "end" : id.getNamespace();
            var dimension = switch (group) {
                case "overworld" -> dimensions.getValueOrThrow(BuiltinDimensionTypes.OVERWORLD);
                case "nether" -> dimensions.getValueOrThrow(BuiltinDimensionTypes.NETHER);
                case "end" -> dimensions.getValueOrThrow(BuiltinDimensionTypes.END);
                default -> currentDimension;
            };
            var scenario = ScenarioId.biome(id.toString());
            entries.put(scenario, new Entry(scenario, group, holder.value(), dimension));
            known.put(id.toString(), group);
        }
        settings.discoverBiomes(known);
    }

    public List<Entry> entries() { return List.copyOf(currentEntries().values()); }
    public Entry get(ScenarioId id) { return currentEntries().get(id); }

    private Map<ScenarioId, Entry> currentEntries() {
        return entries == null ? Menu.ENTRIES : entries;
    }

    private static final class Menu {
        private static final Logger LOGGER = LoggerFactory.getLogger("whostoppedthemusic");
        private static final Map<ScenarioId, Entry> ENTRIES = create();

        private static Map<ScenarioId, Entry> create() {
            var registries = Compat.worldLookup();
            var types = registries.lookupOrThrow(Registries.DIMENSION_TYPE);
            var overworld = types.getOrThrow(BuiltinDimensionTypes.OVERWORLD).value();
            var result = new TreeMap<ScenarioId, Entry>();
            registries.lookupOrThrow(Registries.BIOME).listElements().forEach(holder -> {
                var id = ScenarioId.biome(holder.key().identifier().toString());
                result.put(id, new Entry(id, holder.key().identifier().getNamespace(), holder.value(), overworld));
            });
            // Bootstrap lookups have no bound tags. Use vanilla's actual dimension biome sources,
            // not a hardcoded biome list or previously saved IDs from an absent pack.
            try {
                var dimensions = WorldPresets.createNormalWorldDimensions(registries);
                dimensions.dimensions().forEach((key, stem) -> stem.generator().getBiomeSource().possibleBiomes().forEach(holder -> {
                    String group = key.equals(LevelStem.END) ? "end"
                            : key.equals(LevelStem.NETHER) ? "nether" : "overworld";
                    put(result, holder, group, stem.type().value());
                }));
            } catch (RuntimeException error) {
                // Fabric API on 26.1-26.2 resolves its End biome overrides on the bootstrap
                // lookup's unbound holders and throws. Fall back to the noise parameter lists
                // (no Fabric hook) for the Overworld and Nether, and vanilla's End biomes.
                LOGGER.warn("Couldn't read the dimensions' biome sources at the title screen; using the biome tables instead: {}", error.toString());
                var lists = registries.lookupOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST);
                var nether = types.getOrThrow(BuiltinDimensionTypes.NETHER).value();
                var end = types.getOrThrow(BuiltinDimensionTypes.END).value();
                lists.getOrThrow(MultiNoiseBiomeSourceParameterLists.OVERWORLD).value().parameters().values()
                        .forEach(pair -> put(result, pair.getSecond(), "overworld", overworld));
                lists.getOrThrow(MultiNoiseBiomeSourceParameterLists.NETHER).value().parameters().values()
                        .forEach(pair -> put(result, pair.getSecond(), "nether", nether));
                var biomes = registries.lookupOrThrow(Registries.BIOME);
                for (var key : List.of(Biomes.THE_END, Biomes.END_HIGHLANDS, Biomes.END_MIDLANDS, Biomes.SMALL_END_ISLANDS, Biomes.END_BARRENS)) {
                    biomes.get(key).ifPresent(holder -> put(result, holder, "end", end));
                }
            }
            return Collections.unmodifiableMap(result);
        }

        private static void put(Map<ScenarioId, Entry> result, Holder<Biome> holder, String group, DimensionType dimension) {
            var id = ScenarioId.biome(holder.unwrapKey().orElseThrow().identifier().toString());
            result.put(id, new Entry(id, group, holder.value(), dimension));
        }
    }
}
