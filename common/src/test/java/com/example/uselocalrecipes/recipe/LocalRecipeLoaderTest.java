package com.example.uselocalrecipes.recipe;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class LocalRecipeLoaderTest {

    @Test
    void mergeMissingTagsReturnsNullWhenServerAlreadyHasAllLocalTags() {
        Map<String, List<String>> serverTags = Map.of(
                "minecraft:planks", List.of("minecraft:oak_planks"),
                "server:custom_tag", List.of("minecraft:diamond"));
        Map<String, List<String>> localTags = Map.of(
                "minecraft:planks", List.of("minecraft:oak_planks", "minecraft:spruce_planks"));

        assertNull(LocalRecipeLoader.mergeMissingTags(serverTags, localTags));
    }

    @Test
    void mergeMissingTagsPreservesServerTagsAndAddsOnlyMissingOrEmptyLocalTags() {
        Map<String, List<String>> serverTags = Map.of(
                "minecraft:planks", List.of("minecraft:oak_planks"),
                "server:custom_tag", List.of("minecraft:diamond"),
                "mod:empty_on_server", List.of());
        Map<String, List<String>> localTags = Map.of(
                "minecraft:planks", List.of("minecraft:oak_planks", "minecraft:spruce_planks"),
                "mod:empty_on_server", List.of("minecraft:emerald"),
                "ulr_test_fixture:test_gems", List.of("minecraft:amethyst_shard", "minecraft:emerald"),
                "mod:empty_local", List.of());

        Map<String, List<String>> merged = LocalRecipeLoader.mergeMissingTags(serverTags, localTags);

        assertNotNull(merged);
        // Existing non-empty server tag is NOT overwritten by local values.
        assertEquals(List.of("minecraft:oak_planks"), merged.get("minecraft:planks"));
        // Server-only tag is preserved.
        assertEquals(List.of("minecraft:diamond"), merged.get("server:custom_tag"));
        // Empty server tag and missing client-only tag are backfilled from local packs.
        assertEquals(List.of("minecraft:emerald"), merged.get("mod:empty_on_server"));
        assertEquals(List.of("minecraft:amethyst_shard", "minecraft:emerald"), merged.get("ulr_test_fixture:test_gems"));
        // Empty local tag is ignored.
        assertNull(merged.get("mod:empty_local"));
    }
}
