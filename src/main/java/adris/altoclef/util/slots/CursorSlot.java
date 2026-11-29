package adris.altoclef.util.slots;

public class CursorSlot extends Slot {
   public static final CursorSlot SLOT = new CursorSlot();

   public CursorSlot() {
      super(-1, true);
   }

   @Override
   protected int inventorySlotToWindowSlot(int inventorySlot) {
      return -1;
   }

   @Override
   protected int windowSlotToInventorySlot(int windowSlot) {
      return -1;
   }

   @Override
   protected String getName() {
      return "Cursor Slot";
   }
}
