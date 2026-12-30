package com.example.uselocalrecipes.recipe;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.crafting.RecipeMap;
import org.junit.jupiter.api.Test;

class LocalRecipeDataTest {

    @Test
    void emptyConstantHasZeroCounts() {
        assertTrue(LocalRecipeData.EMPTY.recipes().values().isEmpty());
        assertEquals(0, LocalRecipeData.EMPTY.fileCount());
        assertEquals(0, LocalRecipeData.EMPTY.failedCount());
        assertTrue(LocalRecipeData.EMPTY.pendingTags().isEmpty());
    }

    @Test
    void applyPendingTagsContinuesWhenOnePendingTagThrows() {
        AtomicInteger applied = new AtomicInteger();
        Registry.PendingTags<?> failing = new StubPendingTags(true, applied);
        Registry.PendingTags<?> succeeding = new StubPendingTags(false, applied);

        LocalRecipeData data = new LocalRecipeData(RecipeMap.EMPTY, 2, 0, List.of(failing, succeeding));
        data.applyPendingTags();

        assertEquals(1, applied.get());
    }

    private record StubPendingTags(boolean shouldThrow, AtomicInteger applied) implements Registry.PendingTags<Object> {
        @Override
        @SuppressWarnings("unchecked")
        public ResourceKey<? extends Registry<? extends Object>> key() {
            return (ResourceKey<? extends Registry<? extends Object>>) (ResourceKey<?>) Registries.ITEM;
        }

        @Override
        public net.minecraft.core.HolderLookup.RegistryLookup<Object> lookup() {
            return null;
        }

        @Override
        public void apply() {
            if (shouldThrow) {
                throw new IllegalStateException("simulated pending tag failure");
            }
            applied.incrementAndGet();
        }

        @Override
        public int size() {
            return 1;
        }
    }
}
