package adris.altoclef.tasks.container;

import adris.altoclef.AltoClef;
import adris.altoclef.Debug;
import adris.altoclef.TaskCatalogue;
import adris.altoclef.tasks.DoToClosestBlockTask;
import adris.altoclef.tasks.construction.PlaceBlockNearbyTask;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.trackers.storage.ContainerCache;
import adris.altoclef.util.ItemTarget;
import adris.altoclef.util.helpers.ItemHelper;
import adris.altoclef.util.helpers.WorldHelper;
import adris.altoclef.util.progresscheck.MovementProgressChecker;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

public class StoreInAnyContainerTask extends Task {
   private static final Block[] TO_SCAN = Stream.concat(
         Arrays.stream(new Block[]{Blocks.CHEST, Blocks.TRAPPED_CHEST, Blocks.BARREL}), Arrays.stream(ItemHelper.itemsToBlocks(ItemHelper.SHULKER_BOXES))
      )
      .toArray(Block[]::new);
   private final ItemTarget[] _toStore;
   private final boolean _getIfNotPresent;
   private final HashSet<BlockPos> _dungeonChests = new HashSet<>();
   private final HashSet<BlockPos> _nonDungeonChests = new HashSet<>();
   private final MovementProgressChecker _progressChecker = new MovementProgressChecker();
   private final ContainerStoredTracker _storedItems = new ContainerStoredTracker(slot -> true);
   private BlockPos _currentChestTry = null;

   public StoreInAnyContainerTask(boolean getIfNotPresent, ItemTarget... toStore) {
      this._getIfNotPresent = getIfNotPresent;
      this._toStore = toStore;
   }

   @Override
   protected void onStart() {
      this._storedItems.startTracking();
      this._dungeonChests.clear();
      this._nonDungeonChests.clear();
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

      ItemTarget[] notStored = this._storedItems.getUnstoredItemTargetsYouCanStore(mod, this._toStore);
      Predicate<BlockPos> validContainer = containerPos -> {
         boolean isChest = WorldHelper.isChest(containerPos);
         if (isChest && WorldHelper.isSolidBlock(containerPos.above()) && !WorldHelper.canBreak(containerPos.above())) {
            return false;
         }

         Optional<ContainerCache> data = mod.getItemStorage().getContainerAtPosition(containerPos);
         if (data.isPresent() && data.get().isFull()) {
            return false;
         }

         if (isChest && mod.getModSettings().shouldAvoidSearchingForDungeonChests()) {
            boolean cachedDungeon = this._dungeonChests.contains(containerPos) && !this._nonDungeonChests.contains(containerPos);
            if (cachedDungeon) {
               return false;
            }

            int range = 6;

            for (int dx = -range; dx <= range; dx++) {
               for (int dz = -range; dz <= range; dz++) {
                  BlockPos offset = containerPos.offset(dx, 0, dz);
                  if (mod.getWorld().getBlockState(offset).getBlock() == Blocks.SPAWNER) {
                     this._dungeonChests.add(containerPos);
                     return false;
                  }
               }
            }

            this._nonDungeonChests.add(containerPos);
         }

         return true;
      };
      if (mod.getBlockScanner().anyFound(validContainer, TO_SCAN)) {
         this.setDebugState("Going to container and depositing items");
         if (!this._progressChecker.check(mod) && this._currentChestTry != null) {
            Debug.logMessage("Failed to open container. Suggesting it may be unreachable.");
            mod.getBlockScanner().requestBlockUnreachable(this._currentChestTry, 2);
            this._currentChestTry = null;
            this._progressChecker.reset();
         }

         return new DoToClosestBlockTask(blockPos -> {
            if (this._currentChestTry != blockPos) {
               this._progressChecker.reset();
            }

            this._currentChestTry = blockPos;
            return new StoreInContainerTask(blockPos, this._getIfNotPresent, notStored);
         }, validContainer, TO_SCAN);
      } else {
         this._progressChecker.reset();

         for (Block couldPlace : TO_SCAN) {
            if (mod.getItemStorage().hasItem(couldPlace.asItem())) {
               this.setDebugState("Placing container nearby");
               return new PlaceBlockNearbyTask(
                  canPlace -> !WorldHelper.isChest(couldPlace) ? true : WorldHelper.isAir(canPlace.above()) || WorldHelper.canBreak(canPlace.above()), couldPlace
               );
            }
         }

         this.setDebugState("Obtaining a chest item (by default)");
         return TaskCatalogue.getItemTask(Items.CHEST, 1);
      }
   }

   @Override
   public boolean isFinished() {
      return this._storedItems.getUnstoredItemTargetsYouCanStore(AltoClef.getInstance(), this._toStore).length == 0;
   }

   @Override
   protected void onStop(Task interruptTask) {
      this._storedItems.stopTracking();
   }

   @Override
   protected boolean isEqual(Task other) {
      return !(other instanceof StoreInAnyContainerTask task)
         ? false
         : task._getIfNotPresent == this._getIfNotPresent && Arrays.equals(task._toStore, this._toStore);
   }

   @Override
   protected String toDebugString() {
      return "Storing in any container: " + Arrays.toString(this._toStore);
   }
}
