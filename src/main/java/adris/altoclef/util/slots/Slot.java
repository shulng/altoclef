package adris.altoclef.util.slots;

import adris.altoclef.Debug;
import java.util.Iterator;
import java.util.Objects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.SmithingMenu;

public abstract class Slot {
   public static final int CURSOR_SLOT_INDEX = -1;
   private static final int UNDEFINED_SLOT_INDEX = -999;
   public static Slot UNDEFINED = new PlayerSlot(-999);
   private final int _inventorySlot;
   private final int _windowSlot;
   private final boolean _isInventory;

   public Slot(int slot, boolean inventory) {
      this._isInventory = inventory;
      if (inventory) {
         this._inventorySlot = slot;
         this._windowSlot = -999;
      } else {
         this._inventorySlot = -999;
         this._windowSlot = slot;
      }
   }

   private static Slot getFromCurrentScreenAbstract(int slot, boolean inventory) {
      switch (getCurrentType()) {
         case PLAYER:
            return new PlayerSlot(slot, inventory);
         case CRAFTING_TABLE:
            return new CraftingTableSlot(slot, inventory);
         case CHEST_SMALL:
            return new ChestSlot(slot, false, inventory);
         case CHEST_LARGE:
            return new ChestSlot(slot, true, inventory);
         case FURNACE_OR_SMITH_OR_SMOKER_OR_BLAST:
            return new FurnaceSlot(slot, inventory);
         default:
            Debug.logWarning("Unhandled slot for inventory check: " + getCurrentType());
            return null;
      }
   }

   public static Slot getFromCurrentScreen(int windowSlot) {
      return getFromCurrentScreenAbstract(windowSlot, false);
   }

   public static Slot getFromCurrentScreenInventory(int inventorySlot) {
      return getFromCurrentScreenAbstract(inventorySlot, true);
   }

   private static Slot.ContainerType getCurrentType() {
      AbstractContainerMenu handler = Minecraft.getInstance().player != null ? Minecraft.getInstance().player.containerMenu : null;
      if (handler instanceof AbstractFurnaceMenu || handler instanceof SmithingMenu) {
         return Slot.ContainerType.FURNACE_OR_SMITH_OR_SMOKER_OR_BLAST;
      } else if (handler instanceof ChestMenu chest) {
         boolean big = chest.getRowCount() == 6;
         return big ? Slot.ContainerType.CHEST_LARGE : Slot.ContainerType.CHEST_SMALL;
      } else {
         return handler instanceof CraftingMenu ? Slot.ContainerType.CRAFTING_TABLE : Slot.ContainerType.PLAYER;
      }
   }

   public static boolean isCursor(Slot slot) {
      return slot instanceof CursorSlot;
   }

   public static Iterable<Slot> getCurrentScreenSlots() {
      return () -> new Iterator<Slot>() {
         final LocalPlayer player;
         final AbstractContainerMenu handler;
         final int MAX;
         int i;

         {
            this.player = Minecraft.getInstance().player;
            this.handler = this.player != null ? this.player.containerMenu : null;
            this.MAX = this.handler != null ? this.handler.slots.size() : 0;
            this.i = -1;
         }

         @Override
         public boolean hasNext() {
            return this.i < this.MAX;
         }

         public Slot next() {
            if (this.i == -1) {
               this.i++;
               return new CursorSlot();
            } else {
               return Slot.getFromCurrentScreen(this.i++);
            }
         }
      };
   }

   public int getInventorySlot() {
      return !this._isInventory ? this.windowSlotToInventorySlot(this._windowSlot) : this._inventorySlot;
   }

   public int getWindowSlot() {
      return this._isInventory ? this.inventorySlotToWindowSlot(this._inventorySlot) : this._windowSlot;
   }

   protected abstract int inventorySlotToWindowSlot(int var1);

   protected abstract int windowSlotToInventorySlot(int var1);

   protected abstract String getName();

   @Override
   public String toString() {
      return this.getName()
         + (this._isInventory ? "InventorySlot" : "Slot")
         + "{inventory slot = "
         + this.getInventorySlot()
         + ", window slot = "
         + this.getWindowSlot()
         + "}";
   }

   @Override
   public boolean equals(Object o) {
      if (this == o) {
         return true;
      } else if (o == null) {
         return false;
      } else {
         return !(o instanceof Slot slot) ? false : this.getInventorySlot() == slot.getInventorySlot() && this.getWindowSlot() == slot.getWindowSlot();
      }
   }

   @Override
   public int hashCode() {
      return Objects.hash(this.getInventorySlot(), this.getWindowSlot());
   }

   public boolean isSlotInPlayerInventory() {
      AbstractContainerMenu handler = Minecraft.getInstance().player != null ? Minecraft.getInstance().player.containerMenu : null;
      int windowSlot = this.getWindowSlot();
      if (handler instanceof InventoryMenu) {
         return true;
      }

      int slotCount = handler != null ? handler.slots.size() : 0;
      return windowSlot >= slotCount - 36;
   }

   enum ContainerType {
      PLAYER,
      CRAFTING_TABLE,
      CHEST_SMALL,
      CHEST_LARGE,
      FURNACE_OR_SMITH_OR_SMOKER_OR_BLAST;
   }
}
