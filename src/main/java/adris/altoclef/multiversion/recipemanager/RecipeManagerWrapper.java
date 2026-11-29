package adris.altoclef.multiversion.recipemanager;

import java.util.Collection;
import java.util.stream.Collectors;
import net.minecraft.world.item.crafting.RecipeAccess;

public class RecipeManagerWrapper {
   private final RecipeAccess recipeAccess;

   public static RecipeManagerWrapper of(RecipeAccess recipeAccess) {
      return recipeAccess == null ? null : new RecipeManagerWrapper(recipeAccess);
   }

   private RecipeManagerWrapper(RecipeAccess recipeAccess) {
      this.recipeAccess = recipeAccess;
   }

   public Collection<WrappedRecipeEntry> values() {
      return this.recipeAccess.getSynchronizedRecipes().recipes().stream()
         .map(recipe -> new WrappedRecipeEntry(recipe.id(), recipe.value()))
         .collect(Collectors.toSet());
   }
}
