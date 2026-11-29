package adris.altoclef.trackers.storage;

import adris.altoclef.trackers.Tracker;
import adris.altoclef.trackers.TrackerManager;
import adris.altoclef.util.helpers.ItemHelper;
import adris.altoclef.util.helpers.StorageHelper;
import adris.altoclef.util.slots.CraftingTableSlot;
import adris.altoclef.util.slots.CursorSlot;
import adris.altoclef.util.slots.PlayerSlot;
import adris.altoclef.util.slots.Slot;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class InventorySubTracker extends Tracker {
   private final HashMap<Item, List<Slot>> itemToSlotPlayer = new HashMap<>();
   private final HashMap<Item, List<Slot>> itemToSlotContainer = new HashMap<>();
   private final HashMap<Item, Integer> itemCountsPlayer = new HashMap<>();
   private final HashMap<Item, Integer> itemCountsContainer = new HashMap<>();
   private AbstractContainerMenu _prevScreenHandler;

   public InventorySubTracker(TrackerManager manager) {
      super(manager);
   }

   private static boolean shouldIgnoreSlotForContainer(Slot slot) {
      if (slot instanceof CraftingTableSlot && slot.equals(CraftingTableSlot.OUTPUT_SLOT)) {
         return true;
      }

      if (!(slot instanceof PlayerSlot)) {
         return false;
      }

      int window = slot.getWindowSlot();
      return window < 9 || window > 44;
   }

   public int getItemCount(boolean playerInventory, boolean containerInventory, Item... items) {
      this.ensureUpdated();
      int result = 0;
      ItemStack cursorStack = StorageHelper.getItemStackInCursorSlot();

      for (Item item : items) {
         if (playerInventory && cursorStack.getItem().equals(item)) {
            result += cursorStack.getCount();
         }

         if (playerInventory) {
            result += this.itemCountsPlayer.getOrDefault(item, 0);
         }

         if (containerInventory) {
            result += this.itemCountsContainer.getOrDefault(item, 0);
         }
      }

      return result;
   }

   public boolean hasItem(boolean playerInventoryOnly, Item... items) {
      this.ensureUpdated();
      ItemStack cursorStack = StorageHelper.getItemStackInCursorSlot();

      for (Item item : items) {
         if (cursorStack.getItem().equals(item)) {
            return true;
         }

         if (this.itemCountsPlayer.containsKey(item)) {
            return true;
         }

         if (!playerInventoryOnly && this.itemCountsContainer.containsKey(item)) {
            return true;
         }
      }

      return false;
   }

   public List<Slot> getSlotsWithItems(boolean playerInventory, boolean containerInventory, Item... items) {
      this.ensureUpdated();
      List<Slot> result = new ArrayList<>();
      ItemStack cursorStack = StorageHelper.getItemStackInCursorSlot();

      for (Item item : items) {
         if (playerInventory && cursorStack.getItem().equals(item)) {
            result.add(CursorSlot.SLOT);
         }

         if (playerInventory) {
            result.addAll(this.itemToSlotPlayer.getOrDefault(item, Collections.emptyList()));
         }

         if (containerInventory) {
            result.addAll(this.itemToSlotContainer.getOrDefault(item, Collections.emptyList()));
         }
      }

      return result;
   }

   public List<ItemStack> getInventoryStacks(boolean includeCursor) {
      LocalPlayer player = Minecraft.getInstance().player;
      if (player != null && player.getInventory() != null) {
         Inventory inv = player.getInventory();
         List<ItemStack> result = new ArrayList<>(41 + (includeCursor ? 1 : 0));
         if (includeCursor) {
            result.add(StorageHelper.getItemStackInCursorSlot());
         }

         for (int i = 0; i < inv.getContainerSize(); i++) {
            result.add(inv.getItem(i));
         }
         return result;
      } else {
         return Collections.emptyList();
      }
   }

   private List<Slot> getSlotsThatCanFit(HashMap<Item, List<Slot>> list, ItemStack item, boolean acceptPartial) {
      List<Slot> result = new ArrayList<>();

      for (Slot toCheckStackable : list.getOrDefault(item.getItem(), Collections.emptyList())) {
         if (!Slot.isCursor(toCheckStackable)) {
            ItemStack stackToAddTo = StorageHelper.getItemStackInSlot(toCheckStackable);
            if (!stackToAddTo.isEmpty() && ItemHelper.canStackTogether(item, stackToAddTo)) {
               int roomLeft = stackToAddTo.get(DataComponents.MAX_STACK_SIZE) - stackToAddTo.getCount();
               if (acceptPartial || roomLeft > item.getCount()) {
                  result.add(toCheckStackable);
               }
            }
         }
      }

      if (Minecraft.getInstance().player != null) {
         AbstractContainerMenu handler = Minecraft.getInstance().player.containerMenu;

         for (Slot airSlot : list.getOrDefault(Items.AIR, Collections.emptyList())) {
            if (!airSlot.equals(CursorSlot.SLOT)) {
               int windowCheck = airSlot.getWindowSlot();
               if (windowCheck < handler.slots.size() && handler.getSlot(windowCheck).mayPlace(item)) {
                  result.add(airSlot);
               }
            }
         }
      }

      return result;
   }

   public List<Slot> getSlotsThatCanFit(boolean includePlayer, boolean includeContainer, ItemStack item, boolean acceptPartial) {
      this.ensureUpdated();
      List<Slot> result = new ArrayList<>();
      if (includePlayer) {
         result.addAll(this.getSlotsThatCanFit(this.itemToSlotPlayer, item, acceptPartial));
      }

      if (includeContainer) {
         result.addAll(this.getSlotsThatCanFit(this.itemToSlotContainer, item, acceptPartial));
      }

      return result;
   }

   public boolean hasEmptySlot(boolean playerInventoryOnly) {
      return this.hasItem(playerInventoryOnly, Items.AIR);
   }

   private void registerItem(ItemStack stack, Slot slot, boolean isSlotPlayerInventory) {
      Item item = stack.getItem();
      int count = stack.getCount();
      if (stack.isEmpty()) {
         item = Items.AIR;
         count = 0;
      }

      if (isSlotPlayerInventory) {
         this.itemCountsPlayer.put(item, this.itemCountsPlayer.getOrDefault(item, 0) + count);
      } else {
         this.itemCountsContainer.put(item, this.itemCountsContainer.getOrDefault(item, 0) + count);
      }

      if (slot != null) {
         HashMap<Item, List<Slot>> toAdd = isSlotPlayerInventory ? this.itemToSlotPlayer : this.itemToSlotContainer;
         if (!toAdd.containsKey(item)) {
            toAdd.put(item, new ArrayList<>());
         }

         toAdd.get(item).add(slot);
      }
   }

   @Override
   protected void updateState() {
      this._prevScreenHandler = Minecraft.getInstance().player != null ? Minecraft.getInstance().player.containerMenu : null;
      this.itemToSlotPlayer.clear();
      this.itemToSlotContainer.clear();
      this.itemCountsPlayer.clear();
      this.itemCountsContainer.clear();
      if (Minecraft.getInstance().player != null) {
         AbstractContainerMenu handler = Minecraft.getInstance().player.containerMenu;
         if (handler != null) {
            for (Slot slot : Slot.getCurrentScreenSlots()) {
               if (!slot.equals(CursorSlot.SLOT)) {
                  ItemStack stack = StorageHelper.getItemStackInSlot(slot);
                  if (!shouldIgnoreSlotForContainer(slot)) {
                     this.registerItem(stack, slot, slot.isSlotInPlayerInventory());
                  }
               }
            }
         }
      }
   }

   @Override
   protected void reset() {
      this.itemToSlotPlayer.clear();
      this.itemToSlotContainer.clear();
      this.itemCountsPlayer.clear();
      this.itemCountsContainer.clear();
   }

   @Override
   protected boolean isDirty() {
      AbstractContainerMenu handler = Minecraft.getInstance().player != null ? Minecraft.getInstance().player.containerMenu : null;
      return super.isDirty() || handler != this._prevScreenHandler;
   }
}
