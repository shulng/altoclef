package adris.altoclef.tasks.construction;

import adris.altoclef.AltoClef;
import adris.altoclef.tasksystem.ITaskRequiresGrounded;
import adris.altoclef.tasksystem.Task;
import baritone.Baritone;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

public class ClearRegionTask extends Task implements ITaskRequiresGrounded {
   private final BlockPos _from;
   private final BlockPos _to;

   public ClearRegionTask(BlockPos from, BlockPos to) {
      this._from = from;
      this._to = to;
   }

   @Override
   protected void onStart() {
   }

   @Override
   protected Task onTick() {
      Baritone baritone = AltoClef.getInstance().getClientBaritone();
      if (!baritone.getBuilderProcess().isActive()) {
         baritone.getBuilderProcess().clearArea(this._from, this._to);
      }

      return null;
   }

   @Override
   protected void onStop(Task interruptTask) {
      AltoClef.getInstance().getClientBaritone().getBuilderProcess().onLostControl();
   }

   @Override
   public boolean isFinished() {
      int x = this._from.getX() - this._to.getX();
      int y = this._from.getY() - this._to.getY();
      int z = this._from.getZ() - this._to.getZ();

      for (int xx = 0; xx < Math.abs(x); xx++) {
         for (int yy = 0; yy < Math.abs(y); yy++) {
            for (int zz = 0; zz < Math.abs(z); zz++) {
               BlockPos toCheck = this._from.offset(xx * -Integer.signum(x), yy * -Integer.signum(y), zz * -Integer.signum(z));
               assert Minecraft.getInstance().level != null;
               if (!Minecraft.getInstance().level.getBlockState(toCheck).isAir()) {
                  return false;
               }
            }
         }
      }

      return true;
   }

   @Override
   protected boolean isEqual(Task other) {
      return !(other instanceof ClearRegionTask task) ? false : task._from.equals(this._from) && task._to.equals(this._to);
   }

   @Override
   protected String toDebugString() {
      return "Clear region from " + this._from.toShortString() + " to " + this._to.toShortString();
   }
}
