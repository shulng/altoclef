package adris.altoclef.tasks.slot;

import adris.altoclef.AltoClef;
import adris.altoclef.Debug;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.util.ItemTarget;
import adris.altoclef.util.helpers.StlHelper;
import adris.altoclef.util.helpers.StorageHelper;
import adris.altoclef.util.slots.Slot;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public class MoveItemToSlotTask extends Task {
   private final ItemTarget toMove;
   private final Slot destination;
   private final Function<AltoClef, List<Slot>> getMovableSlots;

   public MoveItemToSlotTask(ItemTarget toMove, Slot destination, Function<AltoClef, List<Slot>> getMovableSlots) {
      this.toMove = toMove;
      this.destination = destination;
      this.getMovableSlots = getMovableSlots;
   }

   @Override
   protected void onStart() {
   }

   @Override
   protected Task onTick() {
      AltoClef mod = AltoClef.getInstance();
      if (mod.getSlotHandler().canDoSlotAction()) {
         ItemStack currentHeld = StorageHelper.getItemStackInCursorSlot();
         ItemStack atTarget = StorageHelper.getItemStackInSlot(this.destination);
         Item[] validItems = this.toMove.getMatches();
         boolean wrongItemHeld = !Arrays.asList(validItems).contains(currentHeld.getItem());
         if (!currentHeld.isEmpty() && !wrongItemHeld) {
            int currentlyPlaced = Arrays.asList(validItems).contains(atTarget.getItem()) ? atTarget.getCount() : 0;
            if (currentHeld.getCount() + currentlyPlaced <= this.toMove.getTargetCount()) {
               mod.getSlotHandler().clickSlot(this.destination, 0, ContainerInput.PICKUP);
            } else {
               mod.getSlotHandler().clickSlot(this.destination, 1, ContainerInput.PICKUP);
            }

            return null;
         } else {
            Optional<Slot> toPlace;
            if (currentHeld.isEmpty()) {
               toPlace = this.getBestSlotToPickUp(mod, validItems);
            } else {
               toPlace = mod.getItemStorage().getSlotThatCanFitInPlayerInventory(currentHeld, true);
               if (toPlace.isEmpty()) {
                  toPlace = this.getBestSlotToPickUp(mod, validItems);
               }
            }

            if (toPlace.isEmpty()) {
               Debug.logWarning(
                  "Called MoveItemToSlotTask when item/not enough item is available! valid items: " + StlHelper.toString(validItems, Item::getDescriptionId)
               );
               this.stop();
               return null;
            } else {
               mod.getSlotHandler().clickSlot(toPlace.get(), 0, ContainerInput.PICKUP);
               return null;
            }
         }
      } else {
         return null;
      }
   }

   @Override
   protected void onStop(Task interruptTask) {
   }

   @Override
   public boolean isFinished() {
      ItemStack atDestination = StorageHelper.getItemStackInSlot(this.destination);
      return this.toMove.matches(atDestination.getItem()) && atDestination.getCount() >= this.toMove.getTargetCount();
   }

   @Override
   protected boolean isEqual(Task obj) {
      return !(obj instanceof MoveItemToSlotTask task) ? false : task.toMove.equals(this.toMove) && task.destination.equals(this.destination);
   }

   @Override
   protected String toDebugString() {
      return "Moving " + this.toMove + " to " + this.destination;
   }

   private Optional<Slot> getBestSlotToPickUp(AltoClef mod, Item[] validItems) {
      Slot bestMatch = null;
      if (!this.getMovableSlots.apply(mod).isEmpty()) {
         for (Slot slot : this.getMovableSlots.apply(mod)) {
            if (!Slot.isCursor(slot) && this.toMove.matches(StorageHelper.getItemStackInSlot(slot).getItem())) {
               if (bestMatch == null) {
                  bestMatch = slot;
               } else {
                  int countBest = StorageHelper.getItemStackInSlot(bestMatch).getCount();
                  int countCheck = StorageHelper.getItemStackInSlot(slot).getCount();
                  if (countBest < this.toMove.getTargetCount() && countCheck > countBest
                     || countBest >= this.toMove.getTargetCount() && countCheck >= this.toMove.getTargetCount() && countCheck > countBest) {
                     bestMatch = slot;
                  }
               }
            }
         }
      }

      return Optional.ofNullable(bestMatch);
   }
}
