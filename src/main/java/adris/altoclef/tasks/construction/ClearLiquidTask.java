package adris.altoclef.tasks.construction;

import adris.altoclef.AltoClef;
import adris.altoclef.tasks.InteractWithBlockTask;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.util.ItemTarget;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext.Fluid;

public class ClearLiquidTask extends Task {
   private final BlockPos _liquidPos;

   public ClearLiquidTask(BlockPos liquidPos) {
      this._liquidPos = liquidPos;
   }

   @Override
   protected void onStart() {
   }

   @Override
   protected Task onTick() {
      if (AltoClef.getInstance().getItemStorage().hasItem(Items.BUCKET)) {
         AltoClef.getInstance().getBehaviour().setRayTracingFluidHandling(Fluid.SOURCE_ONLY);
         return new InteractWithBlockTask(new ItemTarget(Items.BUCKET, 1), this._liquidPos, false);
      } else {
         return new PlaceStructureBlockTask(this._liquidPos);
      }
   }

   @Override
   protected void onStop(Task interruptTask) {
   }

   @Override
   public boolean isFinished() {
      return AltoClef.getInstance().getChunkTracker().isChunkLoaded(this._liquidPos)
         ? AltoClef.getInstance().getWorld().getBlockState(this._liquidPos).getFluidState().isEmpty()
         : false;
   }

   @Override
   protected boolean isEqual(Task other) {
      return other instanceof ClearLiquidTask task ? task._liquidPos.equals(this._liquidPos) : false;
   }

   @Override
   protected String toDebugString() {
      return "Clear liquid at " + this._liquidPos;
   }
}
