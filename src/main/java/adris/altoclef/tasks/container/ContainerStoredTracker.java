package adris.altoclef.tasks.container;

import adris.altoclef.AltoClef;
import adris.altoclef.eventbus.EventBus;
import adris.altoclef.eventbus.Subscription;
import adris.altoclef.eventbus.events.SlotClickChangedEvent;
import adris.altoclef.util.ItemTarget;
import adris.altoclef.util.slots.Slot;
import java.util.Arrays;
import java.util.HashMap;
import java.util.function.Predicate;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public class ContainerStoredTracker {
   private final HashMap<Item, Integer> _totalDeposited = new HashMap<>();
   private final Predicate<Slot> _acceptDeposit;
   private Subscription<SlotClickChangedEvent> _slotClickChangedSubscription;

   public ContainerStoredTracker(Predicate<Slot> acceptDeposit) {
      this._acceptDeposit = acceptDeposit;
   }

   private void trackChange(Item item, int delta) {
      this._totalDeposited.put(item, this._totalDeposited.getOrDefault(item, 0) + delta);
   }

   public void startTracking() {
      this._slotClickChangedSubscription = EventBus.subscribe(SlotClickChangedEvent.class, evt -> {
         Slot slot = evt.slot;
         if (!slot.isSlotInPlayerInventory() && this._acceptDeposit.test(slot)) {
            ItemStack before = evt.before;
            ItemStack after = evt.after;
            if (before.getItem() != after.getItem()) {
               if (!before.isEmpty()) {
                  this.trackChange(before.getItem(), -1 * before.getCount());
               }

               if (!after.isEmpty()) {
                  this.trackChange(after.getItem(), after.getCount());
               }
            } else {
               this.trackChange(after.getItem(), after.getCount() - before.getCount());
            }
         }
      });
   }

   public void stopTracking() {
      EventBus.unsubscribe(this._slotClickChangedSubscription);
   }

   public int getStoredCount(Item... items) {
      int result = 0;

      for (Item item : items) {
         result += this._totalDeposited.getOrDefault(item, 0);
      }

      return result;
   }

   public boolean matches(ItemTarget target) {
      return this.getStoredCount(target.getMatches()) >= target.getTargetCount();
   }

   public ItemTarget[] getUnstoredItemTargetsYouCanStore(AltoClef mod, ItemTarget[] toStore) {
      return Arrays.stream(toStore)
         .filter(target -> !this.matches(target) && mod.getItemStorage().hasItem(target.getMatches()))
         .map(
            target -> mod.getItemStorage().getItemCount(target) < target.getTargetCount()
               ? new ItemTarget(target, mod.getItemStorage().getItemCount(target))
               : target
         )
         .toArray(ItemTarget[]::new);
   }
}
