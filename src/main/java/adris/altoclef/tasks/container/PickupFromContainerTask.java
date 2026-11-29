package adris.altoclef.tasks.container;

import adris.altoclef.AltoClef;
import adris.altoclef.tasks.slot.EnsureFreeInventorySlotTask;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.trackers.storage.ContainerCache;
import adris.altoclef.util.ItemTarget;
import adris.altoclef.util.helpers.ItemHelper;
import adris.altoclef.util.helpers.StorageHelper;
import adris.altoclef.util.slots.FurnaceSlot;
import adris.altoclef.util.slots.Slot;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.FurnaceMenu;
import net.minecraft.world.inventory.SmokerMenu;
import net.minecraft.world.item.ItemStack;

public class PickupFromContainerTask extends AbstractDoToStorageContainerTask {
   private final BlockPos _targetContainer;
   private final ItemTarget[] _targets;
   private final EnsureFreeInventorySlotTask _freeInventoryTask = new EnsureFreeInventorySlotTask();

   public PickupFromContainerTask(BlockPos targetContainer, ItemTarget... targets) {
      this._targets = targets;
      this._targetContainer = targetContainer;
   }

   public static Optional<Slot> getBestSlotToTransfer(
      AltoClef mod, ItemTarget itemToMove, int currentItemQuantity, List<Slot> grabPotentials, Function<ItemStack, Boolean> canStackFit
   ) {
      Slot bestPotential = null;
      int leftNeeded = itemToMove.getTargetCount() - currentItemQuantity;

      for (Slot slot : grabPotentials) {
         ItemStack stack = StorageHelper.getItemStackInSlot(slot);
         if (itemToMove.matches(stack.getItem())) {
            if (bestPotential == null) {
               bestPotential = slot;
            } else {
               ItemStack currBest = StorageHelper.getItemStackInSlot(bestPotential);
               int overshoot = stack.getCount() - leftNeeded;
               int currBestOverhoot = currBest.getCount() - leftNeeded;
               boolean canFit = canStackFit.apply(stack);
               boolean currBestCanFit = canStackFit.apply(currBest);
               if (canFit || !currBestCanFit) {
                  if (overshoot < 0) {
                     if (currBestOverhoot > 0 || overshoot > currBestOverhoot) {
                        bestPotential = slot;
                     }
                  } else if (overshoot > 0) {
                     if (overshoot < currBestOverhoot) {
                        bestPotential = slot;
                     }
                  } else if (currBestOverhoot != 0) {
                     bestPotential = slot;
                  }
               }
            }
         }
      }

      return Optional.ofNullable(bestPotential);
   }

   @Override
   protected boolean isEqual(Task other) {
      return !(other instanceof PickupFromContainerTask task)
         ? false
         : Objects.equals(this._targetContainer, task._targetContainer) && Arrays.equals(this._targets, task._targets);
   }

   @Override
   protected String toDebugString() {
      return "Picking up from container at (" + this._targetContainer.toShortString() + "): " + Arrays.toString(this._targets);
   }

   @Override
   protected Optional<BlockPos> getContainerTarget() {
      return Optional.of(this._targetContainer);
   }

   @Override
   protected Task onTick() {
      if (this._freeInventoryTask.isActive() && !this._freeInventoryTask.isFinished() && !AltoClef.getInstance().getItemStorage().hasEmptyInventorySlot()) {
         this.setDebugState("Freeing inventory.");
         return this._freeInventoryTask;
      } else {
         return super.onTick();
      }
   }

   @Override
   public boolean isFinished() {
      return Arrays.stream(this._targets)
         .allMatch(target -> AltoClef.getInstance().getItemStorage().getItemCountInventoryOnly(target.getMatches()) >= target.getTargetCount());
   }

   @Override
   protected Task onContainerOpenSubtask(AltoClef mod, ContainerCache containerCache) {
      for (ItemTarget target : this._targets) {
         int count = mod.getItemStorage().getItemCountInventoryOnly(target.getMatches());
         if (target.matches(StorageHelper.getItemStackInCursorSlot().getItem())) {
            count -= StorageHelper.getItemStackInCursorSlot().getCount();
         }

         if (count < target.getTargetCount()) {
            this.setDebugState("Collecting " + target);
            List<Slot> potentials = mod.getItemStorage().getSlotsWithItemContainer(target.getMatches());
            Optional<Slot> bestPotential = getBestSlotToTransfer(
               mod, target, count, potentials, stack -> mod.getItemStorage().getSlotThatCanFitInPlayerInventory(stack, false).isPresent()
            );
            ItemStack cursorStack = StorageHelper.getItemStackInCursorSlot();
            if (!cursorStack.isEmpty()) {
               Optional<Slot> toPlace = mod.getItemStorage().getSlotThatCanFitInPlayerInventory(cursorStack, false).or(() -> StorageHelper.getGarbageSlot(mod));
               if (toPlace.isPresent() && target.matches(cursorStack.getItem())) {
                  mod.getSlotHandler().clickSlot(toPlace.get(), 0, ContainerInput.PICKUP);
                  return null;
               }

               if (ItemHelper.canThrowAwayStack(mod, cursorStack)) {
                  mod.getSlotHandler().clickSlot(Slot.UNDEFINED, 0, ContainerInput.PICKUP);
                  return null;
               }

               if (toPlace.isPresent()) {
                  mod.getSlotHandler().clickSlot(toPlace.get(), 0, ContainerInput.PICKUP);
                  return null;
               }
            }

            if (bestPotential.isPresent()) {
               mod.getSlotHandler().clickSlot(bestPotential.get(), 0, ContainerInput.PICKUP);
               return null;
            }

            this.setDebugState("SHOULD NOT HAPPEN! No valid items detected.");
         }
      }

      this.setDebugState("Done");
      if (!(mod.getPlayer().containerMenu instanceof SmokerMenu) && !(mod.getPlayer().containerMenu instanceof FurnaceMenu)) {
         return null;
      }

      mod.getSlotHandler().clickSlot(FurnaceSlot.INPUT_SLOT_MATERIALS, 0, ContainerInput.PICKUP);
      return null;
   }
}
