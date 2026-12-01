package adris.altoclef.tasks.container;

import adris.altoclef.AltoClef;
import adris.altoclef.tasks.InteractWithBlockTask;
import adris.altoclef.tasks.slot.EnsureFreeInventorySlotTask;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.trackers.storage.ContainerType;
import adris.altoclef.util.helpers.ItemHelper;
import adris.altoclef.util.helpers.StorageHelper;
import adris.altoclef.util.helpers.WorldHelper;
import adris.altoclef.util.slots.Slot;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public class LootContainerTask extends Task {
   public final BlockPos chest;
   public final List<Item> targets = new ArrayList<>();
   private final Predicate<ItemStack> check;
   private boolean lootComplete = false;
   private int emptyContainerTicks = 0;

   public LootContainerTask(BlockPos chestPos, List<Item> items) {
      this.chest = chestPos;
      this.targets.addAll(items);
      this.check = x -> true;
   }

   public LootContainerTask(BlockPos chestPos, List<Item> items, Predicate<ItemStack> pred) {
      this.chest = chestPos;
      this.targets.addAll(items);
      this.check = pred;
   }

   @Override
   protected void onStart() {
      AltoClef mod = AltoClef.getInstance();
      mod.getBehaviour().push();
      this.lootComplete = false;
      this.emptyContainerTicks = 0;

      for (Item item : this.targets) {
         if (!mod.getBehaviour().isProtected(item)) {
            mod.getBehaviour().addProtectedItems(item);
         }
      }
   }

   @Override
   protected Task onTick() {
      if (!isChestScreenOpen()) {
         this.emptyContainerTicks = 0;
         if (this.lootComplete) {
            return null;
         }

         this.setDebugState("Interact with container");
         return new InteractWithBlockTask(this.chest);
      }

      AltoClef mod = AltoClef.getInstance();
      this.markContainerOpened(mod);
      ItemStack cursor = StorageHelper.getItemStackInCursorSlot();
      if (!cursor.isEmpty()) {
         this.emptyContainerTicks = 0;
         Optional<Slot> toFit = mod.getItemStorage().getSlotThatCanFitInPlayerInventory(cursor, false);
         if (toFit.isPresent()) {
            this.setDebugState("Putting cursor in inventory");
            mod.getSlotHandler().clickSlot(toFit.get(), 0, ContainerInput.PICKUP);
            return null;
         } else {
            this.setDebugState("Ensuring space");
            return new EnsureFreeInventorySlotTask();
         }
      } else {
         Optional<Slot> optimal = this.getAMatchingSlot(mod);
         if (optimal.isEmpty()) {
            this.emptyContainerTicks++;
            if (this.emptyContainerTicks < 10) {
               this.setDebugState("Confirming container is empty");
               return null;
            }

            this.lootComplete = true;
            StorageHelper.closeScreen();
            return null;
         } else {
            this.emptyContainerTicks = 0;
            this.setDebugState("Looting items: " + this.targets);
            mod.getSlotHandler().clickSlot(optimal.get(), 0, ContainerInput.PICKUP);
            return null;
         }
      }
   }

   @Override
   protected void onStop(Task task) {
      AltoClef mod = AltoClef.getInstance();
      ItemStack cursorStack = StorageHelper.getItemStackInCursorSlot();
      if (!cursorStack.isEmpty()) {
         Optional<Slot> moveTo = mod.getItemStorage().getSlotThatCanFitInPlayerInventory(cursorStack, false);
         moveTo.ifPresent(slot -> mod.getSlotHandler().clickSlot(slot, 0, ContainerInput.PICKUP));
         if (moveTo.isEmpty() && ItemHelper.canThrowAwayStack(mod, cursorStack)) {
            mod.getSlotHandler().clickSlot(Slot.UNDEFINED, 0, ContainerInput.PICKUP);
         }
      }

      StorageHelper.closeScreen();
      mod.getBehaviour().pop();
   }

   @Override
   protected boolean isEqual(Task other) {
      return !(other instanceof LootContainerTask lootContainerTask)
         ? false
         : this.targets.equals(lootContainerTask.targets) && this.chest.equals(lootContainerTask.chest);
   }

   private Optional<Slot> getAMatchingSlot(AltoClef mod) {
      for (Item item : this.targets) {
         List<Slot> slots = mod.getItemStorage().getSlotsWithItemContainer(item);
         if (!slots.isEmpty()) {
            for (Slot slot : slots) {
               if (this.check.test(StorageHelper.getItemStackInSlot(slot))) {
                  return Optional.of(slot);
               }
            }
         }
      }

      return Optional.empty();
   }

   private void markContainerOpened(AltoClef mod) {
      BlockPos chestLeft = WorldHelper.getChestLeft(this.chest);
      BlockPos target = chestLeft != null ? chestLeft : this.chest;
      mod.getItemStorage().markContainerOpened(target, ContainerType.CHEST);
   }

   private static boolean isChestScreenOpen() {
      return Minecraft.getInstance().player != null && Minecraft.getInstance().player.containerMenu instanceof ChestMenu;
   }

   @Override
   public boolean isFinished() {
      return this.lootComplete && StorageHelper.getItemStackInCursorSlot().isEmpty() && !isChestScreenOpen();
   }

   public boolean hasFinishedLooting() {
      return this.lootComplete;
   }

   @Override
   protected String toDebugString() {
      return "Looting a container";
   }
}
