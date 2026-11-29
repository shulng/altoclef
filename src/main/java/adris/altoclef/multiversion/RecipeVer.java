package adris.altoclef.multiversion;

import net.minecraft.util.context.ContextMap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.Level;

public class RecipeVer {
   public static ItemStack getOutput(Recipe<?> recipe, Level world) {
      return recipe.display().stream()
         .findFirst()
         .map(display -> display.result().resolveForFirstStack(ContextMap.EMPTY))
         .orElse(ItemStack.EMPTY);
   }
}
