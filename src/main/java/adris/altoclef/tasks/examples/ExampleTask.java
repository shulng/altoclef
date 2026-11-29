package adris.altoclef.tasks.examples;

import adris.altoclef.AltoClef;
import adris.altoclef.TaskCatalogue;
import adris.altoclef.tasks.construction.PlaceBlockTask;
import adris.altoclef.tasks.movement.GetToBlockTask;
import adris.altoclef.tasksystem.Task;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

public class ExampleTask extends Task {
   private final int numberOfStonePickaxesToGrab;
   private final BlockPos whereToPlaceCobblestone;

   public ExampleTask(int numberOfStonePickaxesToGrab, BlockPos whereToPlaceCobblestone) {
      this.numberOfStonePickaxesToGrab = numberOfStonePickaxesToGrab;
      this.whereToPlaceCobblestone = whereToPlaceCobblestone;
   }

   @Override
   protected void onStart() {
      AltoClef mod = AltoClef.getInstance();
      mod.getBehaviour().push();
      mod.getBehaviour().addProtectedItems(Items.COBBLESTONE);
   }

   @Override
   protected Task onTick() {
      AltoClef mod = AltoClef.getInstance();
      if (mod.getItemStorage().getItemCount(Items.STONE_PICKAXE) < this.numberOfStonePickaxesToGrab) {
         return TaskCatalogue.getItemTask(Items.STONE_PICKAXE, this.numberOfStonePickaxesToGrab);
      } else if (!mod.getItemStorage().hasItem(Items.COBBLESTONE)) {
         return TaskCatalogue.getItemTask(Items.COBBLESTONE, 1);
      } else if (mod.getChunkTracker().isChunkLoaded(this.whereToPlaceCobblestone)) {
         return mod.getWorld().getBlockState(this.whereToPlaceCobblestone).getBlock() != Blocks.COBBLESTONE
            ? new PlaceBlockTask(this.whereToPlaceCobblestone, Blocks.COBBLESTONE)
            : null;
      } else {
         return new GetToBlockTask(this.whereToPlaceCobblestone);
      }
   }

   @Override
   protected void onStop(Task interruptTask) {
      AltoClef.getInstance().getBehaviour().pop();
   }

   @Override
   public boolean isFinished() {
      AltoClef mod = AltoClef.getInstance();
      return mod.getItemStorage().getItemCount(Items.STONE_PICKAXE) >= this.numberOfStonePickaxesToGrab
         && mod.getWorld().getBlockState(this.whereToPlaceCobblestone).getBlock() == Blocks.COBBLESTONE;
   }

   @Override
   protected boolean isEqual(Task other) {
      return !(other instanceof ExampleTask task)
         ? false
         : task.numberOfStonePickaxesToGrab == this.numberOfStonePickaxesToGrab && task.whereToPlaceCobblestone.equals(this.whereToPlaceCobblestone);
   }

   @Override
   protected String toDebugString() {
      return "Boofin";
   }
}
