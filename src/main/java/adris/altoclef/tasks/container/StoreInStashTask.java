package adris.altoclef.tasks.container;

import adris.altoclef.AltoClef;
import adris.altoclef.TaskCatalogue;
import adris.altoclef.tasks.DoToClosestBlockTask;
import adris.altoclef.tasks.movement.GetToXZTask;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.trackers.storage.ContainerCache;
import adris.altoclef.util.BlockRange;
import adris.altoclef.util.ItemTarget;
import adris.altoclef.util.helpers.ItemHelper;
import java.util.Arrays;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

public class StoreInStashTask extends Task {
   private static final Block[] TO_SCAN = Stream.concat(
         Arrays.stream(new Block[]{Blocks.CHEST, Blocks.TRAPPED_CHEST, Blocks.BARREL}), Arrays.stream(ItemHelper.itemsToBlocks(ItemHelper.SHULKER_BOXES))
      )
      .toArray(Block[]::new);
   private final ItemTarget[] _toStore;
   private final boolean _getIfNotPresent;
   private final BlockRange _stashRange;
   private ContainerStoredTracker _storedItems;

   public StoreInStashTask(boolean getIfNotPresent, BlockRange stashRange, ItemTarget... toStore) {
      this._getIfNotPresent = getIfNotPresent;
      this._stashRange = stashRange;
      this._toStore = toStore;
   }

   @Override
   protected void onStart() {
      if (this._storedItems == null) {
         this._storedItems = new ContainerStoredTracker(slot -> {
            Optional<BlockPos> currentContainer = AltoClef.getInstance().getItemStorage().getLastBlockPosInteraction();
            return currentContainer.isPresent() && this._stashRange.contains(currentContainer.get());
         });
      }

      this._storedItems.startTracking();
   }

   @Override
   protected Task onTick() {
      AltoClef mod = AltoClef.getInstance();
      if (this._getIfNotPresent) {
         for (ItemTarget target : this._toStore) {
            int inventoryNeed = target.getTargetCount() - this._storedItems.getStoredCount(target.getMatches());
            if (inventoryNeed > mod.getItemStorage().getItemCount(target)) {
               return TaskCatalogue.getItemTask(new ItemTarget(target, inventoryNeed));
            }
         }
      }

      Predicate<BlockPos> validContainer = blockPos -> {
         if (!this._stashRange.contains(blockPos)) {
            return false;
         }

         Optional<ContainerCache> container = mod.getItemStorage().getContainerAtPosition(blockPos);
         return container.isEmpty() || !container.get().isFull();
      };
      if (mod.getBlockScanner().anyFound(validContainer, TO_SCAN)) {
         this.setDebugState("Storing in closest stash container");
         return new DoToClosestBlockTask(
            bpos -> new StoreInContainerTask(bpos, false, this._storedItems.getUnstoredItemTargetsYouCanStore(mod, this._toStore)), validContainer, TO_SCAN
         );
      } else {
         this.setDebugState("Traveling to stash (no non-full containers in stash range found)");
         BlockPos centerStash = this._stashRange.getCenter();
         return new GetToXZTask(centerStash.getX(), centerStash.getZ());
      }
   }

   @Override
   protected void onStop(Task interruptTask) {
      this._storedItems.stopTracking();
   }

   @Override
   public boolean isFinished() {
      return this._storedItems != null && this._storedItems.getUnstoredItemTargetsYouCanStore(AltoClef.getInstance(), this._toStore).length == 0;
   }

   @Override
   protected boolean isEqual(Task other) {
      return !(other instanceof StoreInStashTask task)
         ? false
         : task._stashRange.equals(this._stashRange) && task._getIfNotPresent == this._getIfNotPresent && Arrays.equals(task._toStore, this._toStore);
   }

   @Override
   protected String toDebugString() {
      return "Storing in stash" + this._stashRange + ": " + Arrays.toString(this._toStore);
   }
}
