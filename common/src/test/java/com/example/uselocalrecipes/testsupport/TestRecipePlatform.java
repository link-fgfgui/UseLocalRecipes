package com.example.uselocalrecipes.testsupport;

import com.example.uselocalrecipes.platform.services.IRecipePlatform;
import java.util.List;
import java.util.Set;
import net.minecraft.server.packs.PackResources;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.item.crafting.RecipeType;

public final class TestRecipePlatform implements IRecipePlatform {

    @Override
    public List<PackResources> createModDataPacks() {
        return List.of();
    }

    @Override
    public void injectRecipes(Set<RecipeType<?>> recipeTypes, RecipeMap recipes) {
        // No-op in pure JVM tests.
    }

    @Override
    public void registerClientLifecycle() {
        // No-op in pure JVM tests.
    }
}
