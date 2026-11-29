package adris.altoclef.multiversion;

import net.minecraft.util.context.ContextMap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;

public class CraftingRecipeVer {
   private static ItemStack getOutput(CraftingRecipe craftingRecipe) {
      return craftingRecipe.display().stream()
         .findFirst()
         .map(display -> display.result().resolveForFirstStack(ContextMap.EMPTY))
         .orElse(ItemStack.EMPTY);
   }
}
