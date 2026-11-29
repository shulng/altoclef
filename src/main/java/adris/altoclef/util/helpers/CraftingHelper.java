package adris.altoclef.util.helpers;

import adris.altoclef.AltoClef;
import adris.altoclef.util.CraftingRecipe;
import adris.altoclef.util.ItemTarget;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public class CraftingHelper {
   private CraftingHelper() {
   }

   public static boolean canCraftItemNow(AltoClef mod, Item item) {
      List<ItemStack> inventoryItems = new ArrayList<>();

      for (ItemStack stack : mod.getItemStorage().getItemStacksPlayerInventory(true)) {
         inventoryItems.add(new ItemStack(stack.getItem(), stack.getCount()));
      }

      for (CraftingRecipe recipe : mod.getCraftingRecipeTracker().getRecipeForItem(item)) {
         if (canCraftItemNow(mod, new ArrayList<>(inventoryItems), recipe, new HashSet<>())) {
            return true;
         }
      }

      return false;
   }

   private static boolean canCraftItemNow(AltoClef mod, List<ItemStack> inventoryStacks, CraftingRecipe recipe, HashSet<Item> alreadyChecked) {
      Item recipeResult = mod.getCraftingRecipeTracker().getRecipeResult(recipe).getItem();
      if (alreadyChecked.contains(recipeResult)) {
         return false;
      }

      alreadyChecked.add(recipeResult);
      ItemTarget[] targets = recipe.getSlots();

      label65:
      for (ItemTarget itemTarget : targets) {
         if (itemTarget != ItemTarget.EMPTY) {
            for (Item item : itemTarget.getMatches()) {
               for (ItemStack inventoryStack : inventoryStacks) {
                  if (inventoryStack.getItem() == item && inventoryStack.getCount() >= itemTarget.getTargetCount()) {
                     inventoryStack.setCount(inventoryStack.getCount() - itemTarget.getTargetCount());
                     continue label65;
                  }
               }
            }

            for (Item item : itemTarget.getMatches()) {
               if (mod.getCraftingRecipeTracker().hasRecipeForItem(item)) {
                  for (CraftingRecipe newRecipe : mod.getCraftingRecipeTracker().getRecipeForItem(item)) {
                     List<ItemStack> inventoryStacksCopy = new ArrayList<>(inventoryStacks);
                     if (canCraftItemNow(mod, inventoryStacksCopy, newRecipe, new HashSet<>(alreadyChecked))) {
                        inventoryStacks = inventoryStacksCopy;
                        ItemStack result = mod.getCraftingRecipeTracker().getRecipeResult(newRecipe);
                        result.setCount(result.getCount() - 1);
                        inventoryStacks.add(result);
                        continue label65;
                     }
                  }
               }
            }

            return false;
         }
      }

      return true;
   }
}
