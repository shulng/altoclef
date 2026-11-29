package adris.altoclef.tasks.container;

import adris.altoclef.AltoClef;
import adris.altoclef.tasks.InteractWithBlockTask;
import adris.altoclef.tasks.construction.DestroyBlockTask;
import adris.altoclef.tasks.movement.TimeoutWanderTask;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.trackers.storage.ContainerCache;
import adris.altoclef.trackers.storage.ContainerType;
import adris.altoclef.util.helpers.WorldHelper;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;

public abstract class AbstractDoToStorageContainerTask extends Task {
   private ContainerType currentContainerType = null;

   @Override
   protected void onStart() {
   }

   @Override
   protected Task onTick() {
      Optional<BlockPos> containerTarget = this.getContainerTarget();
      AltoClef mod = AltoClef.getInstance();
      if (containerTarget.isEmpty()) {
         this.setDebugState("Wandering");
         this.currentContainerType = null;
         return this.onSearchWander();
      }

      BlockPos targetPos = containerTarget.get();
      if (this.currentContainerType != null && ContainerType.screenHandlerMatches(this.currentContainerType)) {
         Optional<ContainerCache> cache = mod.getItemStorage().getContainerAtPosition(targetPos);
         if (cache.isPresent()) {
            return this.onContainerOpenSubtask(mod, cache.get());
         }
      }

      if (mod.getChunkTracker().isChunkLoaded(targetPos)) {
         Block type = mod.getWorld().getBlockState(targetPos).getBlock();
         this.currentContainerType = ContainerType.getFromBlock(type);
      }

      if (WorldHelper.isChest(targetPos) && WorldHelper.isSolidBlock(targetPos.above()) && WorldHelper.canBreak(targetPos.above())) {
         this.setDebugState("Clearing block above chest");
         return new DestroyBlockTask(targetPos.above());
      } else {
         this.setDebugState("Opening container: " + targetPos.toShortString());
         return new InteractWithBlockTask(targetPos);
      }
   }

   @Override
   protected void onStop(Task interruptTask) {
   }

   protected abstract Optional<BlockPos> getContainerTarget();

   protected abstract Task onContainerOpenSubtask(AltoClef var1, ContainerCache var2);

   protected Task onSearchWander() {
      return new TimeoutWanderTask();
   }
}
