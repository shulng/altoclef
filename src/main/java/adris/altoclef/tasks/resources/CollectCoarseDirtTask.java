package adris.altoclef.tasks.resources;

import adris.altoclef.AltoClef;
import adris.altoclef.tasks.CraftInInventoryTask;
import adris.altoclef.tasks.ResourceTask;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.util.CraftingRecipe;
import adris.altoclef.util.Dimension;
import adris.altoclef.util.ItemTarget;
import adris.altoclef.util.MiningRequirement;
import adris.altoclef.util.RecipeTarget;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

public class CollectCoarseDirtTask extends ResourceTask {
   private static final float CLOSE_ENOUGH_COARSE_DIRT = 128.0F;
   private final int _count;

   public CollectCoarseDirtTask(int targetCount) {
      super(Items.COARSE_DIRT, targetCount);
      this._count = targetCount;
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
      double c = Math.ceil((this._count - mod.getItemStorage().getItemCount(Items.COARSE_DIRT)) / 4.0) * 2.0;
      Optional<BlockPos> closest = mod.getBlockScanner().getNearestBlock(Blocks.COARSE_DIRT);
      if ((!(mod.getItemStorage().getItemCount(Items.DIRT) >= c) || !(mod.getItemStorage().getItemCount(Items.GRAVEL) >= c))
         && closest.isPresent()
         && closest.get().closerToCenterThan(mod.getPlayer().position(), 128.0)) {
         return new MineAndCollectTask(new ItemTarget(Items.COARSE_DIRT), new Block[]{Blocks.COARSE_DIRT}, MiningRequirement.HAND)
            .forceDimension(Dimension.OVERWORLD);
      }

      int target = this._count;
      ItemTarget d = new ItemTarget(Items.DIRT, 1);
      ItemTarget g = new ItemTarget(Items.GRAVEL, 1);
      return new CraftInInventoryTask(
         new RecipeTarget(Items.COARSE_DIRT, target, CraftingRecipe.newShapedRecipe("coarse_dirt", new ItemTarget[]{d, g, g, d}, 4))
      );
   }

   @Override
   protected void onResourceStop(AltoClef mod, Task interruptTask) {
   }

   @Override
   protected boolean isEqualResource(ResourceTask other) {
      return other instanceof CollectCoarseDirtTask;
   }

   @Override
   protected String toDebugStringName() {
      return "Collecting " + this._count + " Coarse Dirt.";
   }
}
