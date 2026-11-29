package adris.altoclef.util.slots;

public class ChestSlot extends Slot {
   private final boolean big;

   public ChestSlot(int slot, boolean big) {
      this(slot, big, false);
   }

   public ChestSlot(int slot, boolean big, boolean inventory) {
      super(slot, inventory);
      this.big = big;
   }

   @Override
   public int inventorySlotToWindowSlot(int inventorySlot) {
      return inventorySlot < 9 ? inventorySlot + (this.big ? 81 : 54) : inventorySlot - 9 + (this.big ? 54 : 27);
   }

   @Override
   protected int windowSlotToInventorySlot(int windowSlot) {
      int bottomStart = this.big ? 81 : 54;
      return windowSlot >= bottomStart ? windowSlot - bottomStart : windowSlot + 9 - (this.big ? 54 : 27);
   }

   @Override
   protected String getName() {
      return "Chest";
   }
}
