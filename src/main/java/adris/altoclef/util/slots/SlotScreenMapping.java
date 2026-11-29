package adris.altoclef.util.slots;

import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractFurnaceScreen;
import net.minecraft.client.gui.screens.inventory.BrewingStandScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.client.gui.screens.inventory.SmithingScreen;
import org.apache.commons.lang3.NotImplementedException;

public class SlotScreenMapping {
   private static final List<SlotScreenMapping.SlotScreenMappingEntry> _classList = List.of(
      e(CraftingTableSlot.class, screen -> screen instanceof CraftingScreen, CraftingTableSlot::new),
      e(FurnaceSlot.class, screen -> screen instanceof AbstractFurnaceScreen, FurnaceSlot::new),
      e(SmokerSlot.class, screen -> screen instanceof AbstractFurnaceScreen, SmokerSlot::new),
      e(BlastFurnaceSlot.class, screen -> screen instanceof AbstractFurnaceScreen, BlastFurnaceSlot::new),
      e(SmithingTableSlot.class, screen -> screen instanceof SmithingScreen, SmithingTableSlot::new),
      e(BrewingStandSlot.class, screen -> screen instanceof BrewingStandScreen, BrewingStandSlot::new),
      e(ChestSlot.class, screen -> screen instanceof ContainerScreen, ChestSlot::new),
      e(PlayerSlot.class, screen -> true, PlayerSlot::new),
      e(CursorSlot.class, screen -> true, (slot, inv) -> CursorSlot.SLOT)
   );

   public static boolean isScreenOpen(Class slotType) {
      Screen screen = Minecraft.getInstance().gui.screen();
      if (!_classList.isEmpty()) {
         for (SlotScreenMapping.SlotScreenMappingEntry entry : _classList) {
            if (slotType == entry.type || slotType.isAssignableFrom(entry.type)) {
               return entry.inScreen.test(screen);
            }
         }
      }

      throw new NotImplementedException(
         "Slot type class not registered in SlotScreenMapping: " + slotType + ". Please register! (current screen = " + screen + ")"
      );
   }

   public static Slot getFromScreen(int slot, boolean inventory) {
      Screen screen = Minecraft.getInstance().gui.screen();
      if (!_classList.isEmpty()) {
         for (SlotScreenMapping.SlotScreenMappingEntry entry : _classList) {
            if (entry.inScreen.test(screen)) {
               return entry.getSlot.apply(slot, inventory);
            }
         }
      }

      throw new NotImplementedException(
         "We should never get here, _classList should be filled with a predicate that always returns true at the bottom (for PlayerSlot & CursorSlot)"
      );
   }

   private static SlotScreenMapping.SlotScreenMappingEntry e(Class type, Predicate<Screen> inScreen, BiFunction<Integer, Boolean, Slot> getSlot) {
      return new SlotScreenMapping.SlotScreenMappingEntry(type, inScreen, getSlot);
   }

   static class SlotScreenMappingEntry {
      public Class type;
      public Predicate<Screen> inScreen;
      public BiFunction<Integer, Boolean, Slot> getSlot;

      public SlotScreenMappingEntry(Class type, Predicate<Screen> inScreen, BiFunction<Integer, Boolean, Slot> getSlot) {
         this.type = type;
         this.inScreen = inScreen;
         this.getSlot = getSlot;
      }
   }
}
