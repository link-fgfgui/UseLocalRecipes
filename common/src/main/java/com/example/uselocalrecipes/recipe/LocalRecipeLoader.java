package com.example.uselocalrecipes.recipe;

import com.example.uselocalrecipes.Constants;
import com.example.uselocalrecipes.config.UseLocalRecipesConfig;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.mojang.serialization.JsonOps;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SortedMap;
import java.util.TreeMap;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.server.packs.resources.CloseableResourceManager;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.tags.TagKey;
import net.minecraft.tags.TagLoader;
import net.minecraft.util.StrictJsonParser;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;

/**
 * Reads the recipe files that ship with the game, the mods and the local data packs.
 *
 * <p>It builds a real data pack stack and runs the vanilla loading path instead of parsing json by hand,
 * so ingredients referring to item tags resolve against the tags of those packs.
 */
public final class LocalRecipeLoader {

    private static final int MAX_REPORTED_FAILURES = 20;

    private LocalRecipeLoader() {
    }

    public static LocalRecipeData load(RegistryAccess registries, List<PackResources> modPacks) {
        // Later packs override earlier ones, so vanilla goes first.
        List<PackResources> packs = new ArrayList<>(modPacks.size() + 1);
        packs.add(ServerPacksSource.createVanillaPackSource().fullResources());
        packs.addAll(modPacks);

        FileToIdConverter lister = FileToIdConverter.registry(Registries.RECIPE);
        SortedMap<Identifier, Recipe<?>> parsed = new TreeMap<>();
        List<String> failures = new ArrayList<>();
        List<Registry.PendingTags<?>> pendingTags;
        int fileCount = 0;
        int failedCount = 0;

        try (CloseableResourceManager resources = new MultiPackResourceManager(PackType.SERVER_DATA, packs)) {
            // Prefer tags already synced from the server; only fill in missing/empty tags from local packs
            // so server tag customizations are never overwritten.
            RegistryAccess.Frozen frozen = registries.freeze();
            pendingTags = loadMissingPendingTags(resources, frozen);
            HolderLookup.Provider lookup = HolderLookup.Provider.create(
                    TagLoader.buildUpdatedLookups(frozen, pendingTags).stream());
            RegistryOps<JsonElement> ops = lookup.createSerializationContext(JsonOps.INSTANCE);

            for (Map.Entry<Identifier, Resource> entry : lister.listMatchingResources(resources).entrySet()) {
                fileCount++;
                Identifier id = lister.fileToId(entry.getKey());

                try (Reader reader = entry.getValue().openAsReader()) {
                    Recipe<?> recipe = Recipe.DIRECT_CODEC.parse(ops, StrictJsonParser.parse(reader))
                            .getOrThrow(message -> new JsonParseException(message));
                    parsed.put(id, recipe);
                } catch (Exception e) {
                    failedCount++;
                    if (failures.size() < MAX_REPORTED_FAILURES) {
                        failures.add(id + ": " + e.getMessage());
                    }
                }
            }
        } catch (Exception e) {
            Constants.LOG.error("Failed to read local recipes", e);
            return LocalRecipeData.EMPTY;
        }

        List<RecipeHolder<?>> holders = new ArrayList<>(parsed.size());
        parsed.forEach((id, recipe) -> holders.add(new RecipeHolder<>(ResourceKey.create(Registries.RECIPE, id), recipe)));

        if (failedCount > 0) {
            Constants.LOG.info("Skipped {} of {} local recipe files that could not be parsed, usually recipes of mods the server does not have",
                    failedCount, fileCount);
            if (UseLocalRecipesConfig.get().logFailedRecipes) {
                failures.forEach(failure -> Constants.LOG.info("  {}", failure));
            }
        }

        return new LocalRecipeData(RecipeMerger.toRecipeMap(holders), fileCount, failedCount, pendingTags);
    }

    private static List<Registry.PendingTags<?>> loadMissingPendingTags(ResourceManager resources, RegistryAccess.Frozen frozen) {
        List<Registry.PendingTags<?>> pending = new ArrayList<>();
        frozen.registries().forEach(entry -> loadMissingPendingTagsForRegistry(resources, entry.value()).ifPresent(pending::add));
        return List.copyOf(pending);
    }

    private static <T> Optional<Registry.PendingTags<T>> loadMissingPendingTagsForRegistry(
            ResourceManager resources, Registry<T> registry) {
        ResourceKey<? extends Registry<T>> key = registry.key();
        TagLoader.ElementLookup<Holder<T>> elementLookup = (id, required) -> registry.get(id).map(holder -> holder);
        Map<TagKey<T>, List<Holder<T>>> localTags = TagLoader.loadTagsForRegistry(resources, key, elementLookup);
        if (localTags.isEmpty()) {
            return Optional.empty();
        }

        Map<TagKey<T>, List<Holder<T>>> existingTags = new HashMap<>();
        try {
            registry.getTags().forEach(named -> {
                if (named.isBound()) {
                    existingTags.put(named.key(), named.stream().toList());
                }
            });
        } catch (IllegalStateException ignored) {
            // Tags are not bound yet on this registry, fall back to local tags below.
        }

        Map<TagKey<T>, List<Holder<T>>> merged = mergeMissingTags(existingTags, localTags);
        if (merged == null) {
            return Optional.empty();
        }
        return Optional.of(registry.prepareTagReload(new TagLoader.LoadResult<>(key, merged)));
    }

    /**
     * Keeps all existing server-synced tags intact and only appends local tags that are missing or empty.
     * Returns {@code null} when no missing local tags needed to be added.
     */
    static <K, V> Map<K, List<V>> mergeMissingTags(Map<K, List<V>> existingTags, Map<K, List<V>> localTags) {
        Map<K, List<V>> merged = null;
        for (Map.Entry<K, List<V>> entry : localTags.entrySet()) {
            List<V> localValues = entry.getValue();
            if (localValues == null || localValues.isEmpty()) {
                continue;
            }
            List<V> existingValues = existingTags.get(entry.getKey());
            if (existingValues == null || existingValues.isEmpty()) {
                if (merged == null) {
                    merged = new HashMap<>(existingTags);
                }
                merged.put(entry.getKey(), List.copyOf(localValues));
            }
        }
        return merged;
    }
}
