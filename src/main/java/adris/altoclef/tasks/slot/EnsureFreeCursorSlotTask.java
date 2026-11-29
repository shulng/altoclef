package adris.altoclef.tasks.slot;

import adris.altoclef.AltoClef;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.util.helpers.ItemHelper;
import adris.altoclef.util.helpers.StorageHelper;
import adris.altoclef.util.slots.Slot;
import java.util.Optional;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;

public class EnsureFreeCursorSlotTask extends Task {
   @Override
   protected void onStart() {
   }

   @Override
   protected Task onTick() {
      AltoClef mod = AltoClef.getInstance();
      ItemStack cursor = StorageHelper.getItemStackInCursorSlot();
      if (!cursor.isEmpty()) {
         Optional<Slot> moveTo = mod.getItemStorage().getSlotThatCanFitInPlayerInventory(cursor, false);
         if (moveTo.isPresent()) {
            this.setDebugState("Moving cursor stack back");
            mod.getSlotHandler().clickSlot(moveTo.get(), 0, ContainerInput.PICKUP);
            return null;
         }

         if (ItemHelper.canThrowAwayStack(mod, cursor)) {
            this.setDebugState("Incompatible cursor stack, throwing");
            mod.getSlotHandler().clickSlot(Slot.UNDEFINED, 0, ContainerInput.PICKUP);
         } else {
            Optional<Slot> garbage = StorageHelper.getGarbageSlot(mod);
            if (garbage.isPresent()) {
               this.setDebugState("Picking up garbage");
               mod.getSlotHandler().clickSlot(garbage.get(), 0, ContainerInput.PICKUP);
            } else {
               mod.getSlotHandler().clickSlot(Slot.UNDEFINED, 0, ContainerInput.PICKUP);
            }
         }

         return null;
      } else {
         return null;
      }
   }

   @Override
   protected void onStop(Task interruptTask) {
   }

   @Override
   protected boolean isEqual(Task other) {
      return other instanceof EnsureFreeCursorSlotTask;
   }

   @Override
   protected String toDebugString() {
      return "Breaking the cursor slot";
   }
}
