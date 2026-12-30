package com.example.uselocalrecipes.recipe;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class RecipeMergerTest {

    private static final RecipeType<StubRecipe> CRAFTING_TYPE = new StubRecipeType("test:crafting");
    private static final RecipeType<StubRecipe> SMELTING_TYPE = new StubRecipeType("test:smelting");
    private static final RecipeType<StubRecipe> STONECUTTING_TYPE = new StubRecipeType("test:stonecutting");

    @BeforeAll
    static void bootstrapRegistries() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static ResourceKey<Recipe<?>> key(String path) {
        return ResourceKey.create(Registries.RECIPE, Identifier.fromNamespaceAndPath("minecraft", path));
    }

    private static RecipeHolder<StubRecipe> holder(String path, RecipeType<StubRecipe> type, String tag) {
        return new RecipeHolder<>(key(path), new StubRecipe(type, tag));
    }

    @Test
    void returnsServerMapWhenLocalRecipesEmpty() {
        RecipeMap server = RecipeMerger.toRecipeMap(List.of(holder("oak_planks", CRAFTING_TYPE, "server")));
        RecipeMap merged = RecipeMerger.merge(server, Set.of(CRAFTING_TYPE), RecipeMap.EMPTY, true);
        assertSame(server, merged);
    }

    @Test
    void modeAFullLocalFallbackWhenServerSentNothing() {
        RecipeMap local = RecipeMerger.toRecipeMap(List.of(
                holder("oak_planks", CRAFTING_TYPE, "local"),
                holder("iron_ingot", SMELTING_TYPE, "local"),
                holder("stone_bricks", STONECUTTING_TYPE, "local")));

        RecipeMap merged = RecipeMerger.merge(RecipeMap.EMPTY, Set.of(), local, true);

        assertEquals(3, merged.values().size());
        assertEquals(Set.of(CRAFTING_TYPE, SMELTING_TYPE, STONECUTTING_TYPE), RecipeMerger.typesOf(merged));
    }

    @Test
    void modeCPreferServerTypesDropsLocalRecipesOfServerOwnedTypesAndFillsOmittedTypes() {
        RecipeHolder<StubRecipe> serverOak = holder("oak_planks", CRAFTING_TYPE, "server-8x");
        RecipeHolder<StubRecipe> serverStick = holder("stick", CRAFTING_TYPE, "server");
        RecipeMap server = RecipeMerger.toRecipeMap(List.of(serverOak, serverStick));

        RecipeHolder<StubRecipe> localOak = holder("oak_planks", CRAFTING_TYPE, "local-4x");
        RecipeHolder<StubRecipe> localChest = holder("chest", CRAFTING_TYPE, "local");
        RecipeHolder<StubRecipe> localIron = holder("iron_ingot", SMELTING_TYPE, "local");
        RecipeHolder<StubRecipe> localBrick = holder("stone_bricks", STONECUTTING_TYPE, "local");
        RecipeMap local = RecipeMerger.toRecipeMap(List.of(localOak, localChest, localIron, localBrick));

        RecipeMap merged = RecipeMerger.merge(server, Set.of(CRAFTING_TYPE), local, true);

        assertEquals(4, merged.values().size());
        assertEquals("server-8x", ((StubRecipe) merged.byKey(key("oak_planks")).value()).label);
        assertEquals("server", ((StubRecipe) merged.byKey(key("stick")).value()).label);
        assertTrue(merged.byKey(key("chest")) == null, "Local crafting recipe should be dropped when preferServerTypes=true");
        assertEquals("local", ((StubRecipe) merged.byKey(key("iron_ingot")).value()).label);
        assertEquals("local", ((StubRecipe) merged.byKey(key("stone_bricks")).value()).label);
    }

    @Test
    void modeCAllowLocalTypesServerWinsOnSameIdAndAppendsOtherLocalIdsWithoutDuplicates() {
        RecipeHolder<StubRecipe> serverOak = holder("oak_planks", CRAFTING_TYPE, "server-8x");
        RecipeMap server = RecipeMerger.toRecipeMap(List.of(serverOak));

        RecipeHolder<StubRecipe> localOak = holder("oak_planks", CRAFTING_TYPE, "local-4x");
        RecipeHolder<StubRecipe> localChest = holder("chest", CRAFTING_TYPE, "local");
        RecipeHolder<StubRecipe> localIron = holder("iron_ingot", SMELTING_TYPE, "local");
        RecipeMap local = RecipeMerger.toRecipeMap(List.of(localOak, localChest, localIron));

        RecipeMap merged = RecipeMerger.merge(server, Set.of(CRAFTING_TYPE), local, false);

        assertEquals(3, merged.values().size());
        assertEquals("server-8x", ((StubRecipe) merged.byKey(key("oak_planks")).value()).label);
        assertEquals("local", ((StubRecipe) merged.byKey(key("chest")).value()).label);
        assertEquals("local", ((StubRecipe) merged.byKey(key("iron_ingot")).value()).label);
    }

    @Test
    void typesOfReturnsUnmodifiableDistinctSet() {
        RecipeMap map = RecipeMerger.toRecipeMap(List.of(
                holder("oak_planks", CRAFTING_TYPE, "a"),
                holder("stick", CRAFTING_TYPE, "b"),
                holder("iron_ingot", SMELTING_TYPE, "c")));

        assertEquals(Set.of(CRAFTING_TYPE, SMELTING_TYPE), RecipeMerger.typesOf(map));
    }

    private record StubRecipeType(String name) implements RecipeType<StubRecipe> {
        @Override
        public String toString() {
            return name;
        }
    }

    private static final class StubRecipe implements Recipe<RecipeInput> {
        private final RecipeType<StubRecipe> type;
        private final String label;

        StubRecipe(RecipeType<StubRecipe> type, String label) {
            this.type = type;
            this.label = label;
        }

        @Override
        public boolean matches(RecipeInput input, Level level) {
            return false;
        }

        @Override
        public ItemStack assemble(RecipeInput input) {
            return ItemStack.EMPTY;
        }

        @Override
        public RecipeSerializer<? extends Recipe<RecipeInput>> getSerializer() {
            return null;
        }

        @Override
        public RecipeType<? extends Recipe<RecipeInput>> getType() {
            return type;
        }

        @Override
        public PlacementInfo placementInfo() {
            return PlacementInfo.NOT_PLACEABLE;
        }

        @Override
        public RecipeBookCategory recipeBookCategory() {
            return null;
        }

        @Override
        public boolean showNotification() {
            return false;
        }

        @Override
        public String group() {
            return "";
        }
    }
}
