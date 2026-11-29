package adris.altoclef.mixins;

import adris.altoclef.eventbus.EventBus;
import adris.altoclef.eventbus.events.SlotClickChangedEvent;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractContainerMenu.class)
public abstract class SlotClickMixin {
   private List<ItemStack> beforeStacks;

   @Inject(method = "clicked", at = @At("HEAD"))
   private void beforeSlotClick(int slotIndex, int button, ContainerInput actionType, Player player, CallbackInfo ci) {
      AbstractContainerMenu self = (AbstractContainerMenu)(Object)this;
      this.beforeStacks = new ArrayList<>(self.slots.size());
      for (Slot slot : self.slots) {
         this.beforeStacks.add(slot.getItem().copy());
      }
   }

   @Inject(method = "clicked", at = @At("TAIL"))
   private void afterSlotClick(int slotIndex, int button, ContainerInput actionType, Player player, CallbackInfo ci) {
      AbstractContainerMenu self = (AbstractContainerMenu)(Object)this;
      if (this.beforeStacks == null) {
         return;
      }

      for (int i = 0; i < this.beforeStacks.size(); i++) {
         ItemStack before = this.beforeStacks.get(i);
         ItemStack after = self.slots.get(i).getItem();
         if (!ItemStack.matches(before, after)) {
            adris.altoclef.util.slots.Slot slot = adris.altoclef.util.slots.Slot.getFromCurrentScreen(i);
            EventBus.publish(new SlotClickChangedEvent(slot, before, after));
         }
      }

      this.beforeStacks = null;
   }
}
