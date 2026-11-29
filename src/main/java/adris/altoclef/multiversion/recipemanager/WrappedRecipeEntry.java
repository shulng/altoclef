package adris.altoclef.multiversion.recipemanager;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;

public record WrappedRecipeEntry(ResourceKey<Recipe<?>> id, Recipe<?> value) {
   public RecipeHolder<?> asRecipe() {
      return new RecipeHolder(this.id, this.value);
   }
}
