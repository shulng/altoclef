package adris.altoclef.tasks.resources;

import adris.altoclef.AltoClef;
import adris.altoclef.tasks.ResourceTask;
import adris.altoclef.tasks.movement.DefaultGoToDimensionTask;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.util.Dimension;
import adris.altoclef.util.ItemTarget;
import adris.altoclef.util.MiningRequirement;
import adris.altoclef.util.helpers.WorldHelper;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

public class CollectQuartzTask extends ResourceTask {
   private final int _count;

   public CollectQuartzTask(int count) {
      super(Items.QUARTZ, count);
      this._count = count;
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
      if (WorldHelper.getCurrentDimension() != Dimension.NETHER) {
         this.setDebugState("Going to nether");
         return new DefaultGoToDimensionTask(Dimension.NETHER);
      } else {
         this.setDebugState("Mining");
         return new MineAndCollectTask(new ItemTarget(Items.QUARTZ, this._count), new Block[]{Blocks.NETHER_QUARTZ_ORE}, MiningRequirement.WOOD);
      }
   }

   @Override
   protected void onResourceStop(AltoClef mod, Task interruptTask) {
   }

   @Override
   protected boolean isEqualResource(ResourceTask other) {
      return other instanceof CollectQuartzTask;
   }

   @Override
   protected String toDebugStringName() {
      return "Collecting " + this._count + " quartz";
   }
}
