package adris.altoclef.tasks.examples;

import adris.altoclef.AltoClef;
import adris.altoclef.tasks.movement.GetToBlockTask;
import adris.altoclef.tasks.movement.TimeoutWanderTask;
import adris.altoclef.tasksystem.Task;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

public class ExampleTask2 extends Task {
   private BlockPos target = null;

   @Override
   protected void onStart() {
      AltoClef mod = AltoClef.getInstance();
      mod.getBehaviour().push();
      mod.getBehaviour().avoidBlockBreaking(blockPos -> {
         BlockState s = mod.getWorld().getBlockState(blockPos);
         return s.getBlock() == Blocks.OAK_LEAVES || s.getBlock() == Blocks.OAK_LOG;
      });
   }

   @Override
   protected Task onTick() {
      AltoClef mod = AltoClef.getInstance();
      if (this.target != null) {
         return new GetToBlockTask(this.target);
      }

      if (!mod.getBlockScanner().anyFound(Blocks.OAK_LOG)) {
         return new TimeoutWanderTask();
      }

      Optional<BlockPos> nearest = mod.getBlockScanner().getNearestBlock(Blocks.OAK_LOG);
      if (nearest.isPresent()) {
         BlockPos check = nearest.get();

         while (mod.getWorld().getBlockState(check).getBlock() == Blocks.OAK_LOG || mod.getWorld().getBlockState(check).getBlock() == Blocks.OAK_LEAVES) {
            check = check.above();
         }

         this.target = check;
      }

      return null;
   }

   @Override
   protected void onStop(Task interruptTask) {
      AltoClef.getInstance().getBehaviour().pop();
   }

   @Override
   protected boolean isEqual(Task other) {
      return other instanceof ExampleTask2;
   }

   @Override
   public boolean isFinished() {
      return this.target != null ? AltoClef.getInstance().getPlayer().blockPosition().equals(this.target) : super.isFinished();
   }

   @Override
   protected String toDebugString() {
      return "Standing on a tree";
   }
}
