package adris.altoclef.tasks.container;

import adris.altoclef.AltoClef;
import adris.altoclef.TaskCatalogue;
import adris.altoclef.tasks.slot.MoveItemToSlotFromInventoryTask;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.trackers.storage.ContainerCache;
import adris.altoclef.util.ItemTarget;
import adris.altoclef.util.helpers.StorageHelper;
import adris.altoclef.util.slots.Slot;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;

public class StoreInContainerTask extends AbstractDoToStorageContainerTask {
   private final BlockPos targetContainer;
   private final boolean getIfNotPresent;
   private final ItemTarget[] toStore;
   private ContainerStoredTracker storedItems;

   public StoreInContainerTask(BlockPos targetContainer, boolean getIfNotPresent, ItemTarget... toStore) {
      this.targetContainer = targetContainer;
      this.getIfNotPresent = getIfNotPresent;
      this.toStore = toStore;
   }

   @Override
   protected Optional<BlockPos> getContainerTarget() {
      return Optional.of(this.targetContainer);
   }

   @Override
   protected void onStart() {
      super.onStart();
      if (this.storedItems == null) {
         this.storedItems = new ContainerStoredTracker(slot -> {
            Optional<BlockPos> openContainer = AltoClef.getInstance().getItemStorage().getLastBlockPosInteraction();
            return openContainer.isPresent() && openContainer.get().equals(this.targetContainer);
         });
      }

      this.storedItems.startTracking();
   }

   @Override
   protected Task onTick() {
      if (this.getIfNotPresent) {
         for (ItemTarget target : this.toStore) {
            int inventoryNeed = target.getTargetCount() - this.storedItems.getStoredCount(target.getMatches());
            if (inventoryNeed > AltoClef.getInstance().getItemStorage().getItemCount(target)) {
               return TaskCatalogue.getItemTask(new ItemTarget(target, inventoryNeed));
            }
         }
      }

      return super.onTick();
   }

   @Override
   protected void onStop(Task interruptTask) {
      super.onStop(interruptTask);
      this.storedItems.stopTracking();
   }

   @Override
   protected Task onContainerOpenSubtask(AltoClef mod, ContainerCache containerCache) {
      for (ItemTarget target : this.storedItems.getUnstoredItemTargetsYouCanStore(mod, this.toStore)) {
         this.setDebugState("Dumping " + target);
         List<Slot> potentials = mod.getItemStorage().getSlotsWithItemPlayerInventory(false, target.getMatches());
         Optional<Slot> bestPotential = PickupFromContainerTask.getBestSlotToTransfer(
            mod,
            target,
            mod.getItemStorage().getItemCountContainer(target.getMatches()),
            potentials,
            stack -> mod.getItemStorage().getSlotThatCanFitInOpenContainer(stack, false).isPresent()
         );
         if (bestPotential.isPresent()) {
            ItemStack stackIn = StorageHelper.getItemStackInSlot(bestPotential.get());
            Optional<Slot> toMoveTo = mod.getItemStorage().getSlotThatCanFitInOpenContainer(stackIn, false);
            if (toMoveTo.isEmpty()) {
               this.setDebugState("CONTAINER FULL!");
               return null;
            }

            this.setDebugState("Moving to slot...");
            return new MoveItemToSlotFromInventoryTask(target, toMoveTo.get());
         }

         this.setDebugState("SHOULD NOT HAPPEN! No valid items detected.");
      }

      this.setDebugState("SHOULD NOT HAPPEN! All items stored but we're still trying.");
      return null;
   }

   @Override
   public boolean isFinished() {
      return this.storedItems != null && this.storedItems.getUnstoredItemTargetsYouCanStore(AltoClef.getInstance(), this.toStore).length == 0;
   }

   @Override
   protected boolean isEqual(Task other) {
      return !(other instanceof StoreInContainerTask task)
         ? false
         : task.targetContainer.equals(this.targetContainer) && task.getIfNotPresent == this.getIfNotPresent && Arrays.equals(task.toStore, this.toStore);
   }

   @Override
   protected String toDebugString() {
      return "Storing in container[" + this.targetContainer.toShortString() + "] " + Arrays.toString(this.toStore);
   }
}
