package adris.altoclef.tasks.resources;

import adris.altoclef.AltoClef;
import adris.altoclef.TaskCatalogue;
import adris.altoclef.tasks.CraftInInventoryTask;
import adris.altoclef.tasks.ResourceTask;
import adris.altoclef.tasks.movement.DefaultGoToDimensionTask;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.util.CraftingRecipe;
import adris.altoclef.util.Dimension;
import adris.altoclef.util.ItemTarget;
import adris.altoclef.util.MiningRequirement;
import adris.altoclef.util.RecipeTarget;
import adris.altoclef.util.helpers.WorldHelper;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

public class CollectGoldNuggetsTask extends ResourceTask {
   private final int count;

   public CollectGoldNuggetsTask(int count) {
      super(Items.GOLD_NUGGET, count);
      this.count = count;
   }

   @Override
   protected boolean shouldAvoidPickingUp(AltoClef mod) {
      return false;
   }

   @Override
   protected void onResourceStart(AltoClef mod) {
   }

   @Override
   protected Task onResourceTick(AltoClef mod) {
      switch (WorldHelper.getCurrentDimension()) {
         case OVERWORLD:
            this.setDebugState("Getting gold ingots to convert to nuggets");
            int potentialNuggies = mod.getItemStorage().getItemCount(Items.GOLD_NUGGET) + mod.getItemStorage().getItemCount(Items.GOLD_INGOT) * 9;
            if (potentialNuggies >= this.count && mod.getItemStorage().hasItem(Items.GOLD_INGOT)) {
               return new CraftInInventoryTask(
                  new RecipeTarget(
                     Items.GOLD_NUGGET,
                     this.count,
                     CraftingRecipe.newShapedRecipe("golden_nuggets", new ItemTarget[]{new ItemTarget(Items.GOLD_INGOT, 1), null, null, null}, 9)
                  )
               );
            }

            int nuggiesStillNeeded = this.count - potentialNuggies;
            return TaskCatalogue.getItemTask(Items.GOLD_INGOT, (int)Math.ceil(nuggiesStillNeeded / 9.0));
         case NETHER:
            this.setDebugState("Mining nuggies");
            return new MineAndCollectTask(Items.GOLD_NUGGET, this.count, new Block[]{Blocks.NETHER_GOLD_ORE, Blocks.GILDED_BLACKSTONE}, MiningRequirement.WOOD);
         case END:
            this.setDebugState("Going to overworld");
            return new DefaultGoToDimensionTask(Dimension.OVERWORLD);
         default:
            this.setDebugState("INVALID DIMENSION??: " + WorldHelper.getCurrentDimension());
            return null;
      }
   }

   @Override
   protected void onResourceStop(AltoClef mod, Task interruptTask) {
   }

   @Override
   protected boolean isEqualResource(ResourceTask other) {
      return other instanceof CollectGoldNuggetsTask;
   }

   @Override
   protected String toDebugStringName() {
      return "Collecting " + this.count + " nuggets";
   }
}
