package adris.altoclef.util;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import net.minecraft.client.Minecraft;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.display.RecipeDisplayEntry;

public class JankCraftingRecipeMapping {
   private static final HashMap<Item, List<RecipeDisplayEntry>> recipeMapping = new HashMap<>();

   private static void reloadRecipeMapping() {
      recipeMapping.clear();
      Minecraft client = Minecraft.getInstance();
      if (client.player != null) {
         for (var collection : client.player.getRecipeBook().getCollections()) {
            for (RecipeDisplayEntry recipe : collection.getRecipes()) {
               for (ItemStack output : recipe.resultItems(ContextMap.EMPTY)) {
                  if (!output.isEmpty()) {
                     recipeMapping.computeIfAbsent(output.getItem(), key -> new ArrayList<>()).add(recipe);
                  }
               }
            }
         }
      }
   }

   public static Optional<RecipeDisplayEntry> getMinecraftMappedRecipe(CraftingRecipe recipe, Item output) {
      reloadRecipeMapping();
      for (RecipeDisplayEntry checkRecipe : recipeMapping.getOrDefault(output, List.of())) {
         List<ItemTarget> toSatisfy = Arrays.stream(recipe.getSlots())
            .filter(itemTarget -> itemTarget != null && !itemTarget.isEmpty())
            .collect(Collectors.toList());
         List<Ingredient> ingredients = checkRecipe.craftingRequirements().orElseGet(List::of);

         label:
         for (Ingredient ingredient : ingredients) {
            if (!ingredient.isEmpty()) {
               for (int i = 0; i < toSatisfy.size(); i++) {
                  ItemTarget target = toSatisfy.get(i);
                  if (ingredient.items().anyMatch(item -> target.matches(item.value()))) {
                     toSatisfy.remove(i);
                     continue label;
                  }
               }
            }
         }

         if (toSatisfy.isEmpty()) {
            return Optional.of(checkRecipe);
         }
      }

      return Optional.empty();
   }
}
