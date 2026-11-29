package adris.altoclef.trackers;

import adris.altoclef.AltoClef;
import adris.altoclef.multiversion.RecipeVer;
import adris.altoclef.multiversion.recipemanager.RecipeManagerWrapper;
import adris.altoclef.multiversion.recipemanager.WrappedRecipeEntry;
import adris.altoclef.util.CraftingRecipe;
import adris.altoclef.util.RecipeTarget;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.Holder;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.ShapedRecipe;

public class CraftingRecipeTracker extends Tracker {
   private final HashMap<Item, List<CraftingRecipe>> itemRecipeMap = new HashMap<>();
   private final HashMap<CraftingRecipe, ItemStack> recipeResultMap = new HashMap<>();
   private boolean shouldRebuild = true;

   public CraftingRecipeTracker(TrackerManager manager) {
      super(manager);
   }

   public List<CraftingRecipe> getRecipeForItem(Item item) {
      this.ensureUpdated();
      if (!this.hasRecipeForItem(item)) {
         this.mod.logWarning("trying to access recipe for unknown item: " + item);
         return List.of();
      } else {
         return this.itemRecipeMap.get(item);
      }
   }

   public CraftingRecipe getFirstRecipeForItem(Item item) {
      this.ensureUpdated();
      if (!this.hasRecipeForItem(item)) {
         this.mod.logWarning("trying to access recipe for unknown item: " + item);
         return null;
      } else {
         return this.itemRecipeMap.get(item).get(0);
      }
   }

   public List<RecipeTarget> getRecipeTarget(Item item, int targetCount) {
      this.ensureUpdated();
      List<RecipeTarget> targets = new ArrayList<>();

      for (CraftingRecipe recipe : this.getRecipeForItem(item)) {
         targets.add(new RecipeTarget(item, targetCount, recipe));
      }

      return targets;
   }

   public RecipeTarget getFirstRecipeTarget(Item item, int targetCount) {
      this.ensureUpdated();
      return new RecipeTarget(item, targetCount, this.getFirstRecipeForItem(item));
   }

   public boolean hasRecipeForItem(Item item) {
      this.ensureUpdated();
      return this.itemRecipeMap.containsKey(item);
   }

   public ItemStack getRecipeResult(CraftingRecipe recipe) {
      this.ensureUpdated();
      if (!this.hasRecipe(recipe)) {
         this.mod.logWarning("Trying to get result for unknown recipe: " + recipe);
         return null;
      } else {
         ItemStack result = this.recipeResultMap.get(recipe);
         return new ItemStack(result.getItem(), result.getCount());
      }
   }

   public boolean hasRecipe(CraftingRecipe recipe) {
      this.ensureUpdated();
      return this.recipeResultMap.containsKey(recipe);
   }

   @Override
   protected void updateState() {
      if (this.shouldRebuild) {
         if (AltoClef.inGame()) {
            ClientPacketListener networkHandler = Minecraft.getInstance().getConnection();
            if (networkHandler != null) {
               RecipeManagerWrapper recipeManager = RecipeManagerWrapper.of(networkHandler.recipes());

               for (WrappedRecipeEntry recipe : recipeManager.values()) {
                  if (recipe.value() instanceof net.minecraft.world.item.crafting.CraftingRecipe craftingRecipe && !(craftingRecipe instanceof CustomRecipe)) {
                     ItemStack output = RecipeVer.getOutput(craftingRecipe, this.mod.getWorld());
                     if (output.isEmpty()) {
                        continue;
                     }

                     ItemStack result = new ItemStack(output.getItem(), output.getCount());
                     Item[][] altoclefRecipeItems = getShapedCraftingRecipe(craftingRecipe);
                     CraftingRecipe altoclefRecipe = CraftingRecipe.newShapedRecipe(altoclefRecipeItems, result.getCount());
                     if (this.itemRecipeMap.containsKey(result.getItem())) {
                        this.itemRecipeMap.get(result.getItem()).add(altoclefRecipe);
                     } else {
                        List<CraftingRecipe> recipes = new ArrayList<>();
                        recipes.add(altoclefRecipe);
                        this.itemRecipeMap.put(result.getItem(), recipes);
                     }

                     this.recipeResultMap.put(altoclefRecipe, result);
                  }
               }

               this.itemRecipeMap.replaceAll((k, v) -> Collections.unmodifiableList((List<? extends CraftingRecipe>)v));
               this.shouldRebuild = false;
            }
         }
      }
   }

   private static Item[][] getShapedCraftingRecipe(net.minecraft.world.item.crafting.CraftingRecipe recipe) {
      Item[][] result = new Item[9][];
      int index = 0;
      if (recipe instanceof ShapedRecipe shapedRecipe) {
         for (Optional<Ingredient> ingredient : shapedRecipe.getIngredients()) {
            if (ingredient.isPresent()) {
               result[index] = getFirstItem(ingredient.get());
            }

            index++;
         }
      } else {
         for (Ingredient ingredient : recipe.placementInfo().ingredients()) {
            result[index++] = getFirstItem(ingredient);
         }
      }

      return result;
   }

   private static Item[] getFirstItem(Ingredient ingredient) {
      return ingredient.items().findFirst().map(Holder::value).map(item -> new Item[]{item}).orElse(null);
   }

   @Override
   protected void reset() {
      this.shouldRebuild = true;
      this.itemRecipeMap.clear();
      this.recipeResultMap.clear();
   }

   @Override
   protected boolean isDirty() {
      return this.shouldRebuild;
   }
}
