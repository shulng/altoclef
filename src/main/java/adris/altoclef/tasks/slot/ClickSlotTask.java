package adris.altoclef.tasks.slot;

import adris.altoclef.AltoClef;
import adris.altoclef.control.SlotHandler;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.util.slots.Slot;
import net.minecraft.world.inventory.ContainerInput;

public class ClickSlotTask extends Task {
   private final Slot slot;
   private final int mouseButton;
   private final ContainerInput type;
   private boolean clicked = false;

   public ClickSlotTask(Slot slot, int mouseButton, ContainerInput type) {
      this.slot = slot;
      this.mouseButton = mouseButton;
      this.type = type;
   }

   public ClickSlotTask(Slot slot, ContainerInput type) {
      this(slot, 0, type);
   }

   public ClickSlotTask(Slot slot, int mouseButton) {
      this(slot, mouseButton, ContainerInput.PICKUP);
   }

   public ClickSlotTask(Slot slot) {
      this(slot, ContainerInput.PICKUP);
   }

   @Override
   protected void onStart() {
      this.clicked = false;
   }

   @Override
   protected Task onTick() {
      SlotHandler slotHandler = AltoClef.getInstance().getSlotHandler();
      if (slotHandler.canDoSlotAction()) {
         slotHandler.clickSlot(this.slot, this.mouseButton, this.type);
         slotHandler.registerSlotAction();
         this.clicked = true;
      }

      return null;
   }

   @Override
   protected void onStop(Task interruptTask) {
   }

   @Override
   protected boolean isEqual(Task obj) {
      return !(obj instanceof ClickSlotTask task) ? false : task.mouseButton == this.mouseButton && task.type == this.type && task.slot.equals(this.slot);
   }

   @Override
   protected String toDebugString() {
      return "Clicking " + this.slot.toString();
   }

   @Override
   public boolean isFinished() {
      return this.clicked;
   }
}
