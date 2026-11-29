package adris.altoclef.tasks.slot;

import adris.altoclef.AltoClef;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.util.ItemTarget;
import adris.altoclef.util.helpers.ItemHelper;
import adris.altoclef.util.helpers.StorageHelper;
import adris.altoclef.util.slots.CursorSlot;
import adris.altoclef.util.slots.Slot;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;

public class MoveInaccessibleItemToInventoryTask extends Task {
   private final ItemTarget target;

   public MoveInaccessibleItemToInventoryTask(ItemTarget target) {
      this.target = target;
   }

   @Override
   protected void onStart() {
   }

   @Override
   protected Task onTick() {
      AltoClef mod = AltoClef.getInstance();
      if (!StorageHelper.isPlayerInventoryOpen()) {
         ItemStack cursorStack = StorageHelper.getItemStackInCursorSlot();
         if (!cursorStack.isEmpty()) {
            Optional<Slot> moveTo = mod.getItemStorage().getSlotThatCanFitInPlayerInventory(cursorStack, false);
            if (moveTo.isPresent()) {
               mod.getSlotHandler().clickSlot(moveTo.get(), 0, ContainerInput.PICKUP);
               return null;
            }

            if (ItemHelper.canThrowAwayStack(mod, cursorStack)) {
               mod.getSlotHandler().clickSlot(Slot.UNDEFINED, 0, ContainerInput.PICKUP);
               return null;
            }

            Optional<Slot> garbage = StorageHelper.getGarbageSlot(mod);
            if (garbage.isPresent()) {
               mod.getSlotHandler().clickSlot(garbage.get(), 0, ContainerInput.PICKUP);
               return null;
            }

            mod.getSlotHandler().clickSlot(Slot.UNDEFINED, 0, ContainerInput.PICKUP);
         } else {
            StorageHelper.closeScreen();
         }

         this.setDebugState("Closing screen first (hope this doesn't get spammed a million times)");
         return null;
      } else {
         Optional<Slot> slotToMove = StorageHelper.getFilledInventorySlotInaccessibleToContainer(mod, this.target);
         if (slotToMove.isPresent()) {
            if (this.target.matches(StorageHelper.getItemStackInCursorSlot().getItem())) {
               slotToMove = Optional.of(CursorSlot.SLOT);
            }

            if (!StorageHelper.getItemStackInCursorSlot().isEmpty()) {
               return new EnsureFreeCursorSlotTask();
            }

            Slot toMove = slotToMove.get();
            ItemStack stack = StorageHelper.getItemStackInSlot(toMove);
            Optional<Slot> toMoveTo = mod.getItemStorage().getSlotThatCanFitInPlayerInventory(stack, false);
            if (toMoveTo.isPresent()) {
               this.setDebugState("Moving slot " + toMove + " to inventory");
               if (Slot.isCursor(toMove)) {
                  mod.getSlotHandler().clickSlot(toMoveTo.get(), 0, ContainerInput.PICKUP);
               } else {
                  mod.getSlotHandler().clickSlot(toMove, 0, ContainerInput.PICKUP);
               }

               return null;
            } else {
               this.setDebugState("Free up inventory first.");
               return new EnsureFreeInventorySlotTask();
            }
         } else {
            this.setDebugState("NONE FOUND");
            return null;
         }
      }
   }

   @Override
   protected void onStop(Task interruptTask) {
   }

   @Override
   protected boolean isEqual(Task other) {
      return other instanceof MoveInaccessibleItemToInventoryTask task ? Objects.equals(task.target, this.target) : false;
   }

   @Override
   protected String toDebugString() {
      return "Making item accessible: " + this.target;
   }
}
