package adris.altoclef.trackers.storage;

import adris.altoclef.AltoClef;
import adris.altoclef.trackers.Tracker;
import adris.altoclef.trackers.TrackerManager;
import adris.altoclef.util.ItemTarget;
import adris.altoclef.util.helpers.StorageHelper;
import adris.altoclef.util.slots.BlastFurnaceSlot;
import adris.altoclef.util.slots.CraftingTableSlot;
import adris.altoclef.util.slots.FurnaceSlot;
import adris.altoclef.util.slots.PlayerSlot;
import adris.altoclef.util.slots.Slot;
import adris.altoclef.util.slots.SmokerSlot;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.apache.commons.lang3.ArrayUtils;

public class ItemStorageTracker extends Tracker {
   private final InventorySubTracker inventory;
   private final ContainerSubTracker containers;

   public ItemStorageTracker(AltoClef mod, TrackerManager manager, Consumer<ContainerSubTracker> containerTrackerConsumer) {
      super(manager);
      this.inventory = new InventorySubTracker(manager);
      this.containers = new ContainerSubTracker(manager);
      containerTrackerConsumer.accept(this.containers);
   }

   private static Slot[] getCurrentConversionSlots() {
      if (StorageHelper.isPlayerInventoryOpen()) {
         return PlayerSlot.CRAFT_INPUT_SLOTS;
      } else if (StorageHelper.isBigCraftingOpen()) {
         return CraftingTableSlot.INPUT_SLOTS;
      } else if (StorageHelper.isFurnaceOpen()) {
         return new Slot[]{FurnaceSlot.INPUT_SLOT_FUEL, FurnaceSlot.INPUT_SLOT_MATERIALS};
      } else if (StorageHelper.isSmokerOpen()) {
         return new Slot[]{SmokerSlot.INPUT_SLOT_FUEL, SmokerSlot.INPUT_SLOT_MATERIALS};
      } else {
         return StorageHelper.isBlastFurnaceOpen() ? new Slot[]{BlastFurnaceSlot.INPUT_SLOT_FUEL, BlastFurnaceSlot.INPUT_SLOT_MATERIALS} : new Slot[0];
      }
   }

   public int getItemCount(Item... items) {
      int inConversionSlots = Arrays.stream(getCurrentConversionSlots()).mapToInt(slot -> {
         ItemStack stack = StorageHelper.getItemStackInSlot(slot);
         return ArrayUtils.contains(items, stack.getItem()) ? stack.getCount() : 0;
      }).reduce(0, Integer::sum);
      return this.inventory.getItemCount(true, false, items) + inConversionSlots;
   }

   public int getItemCount(ItemTarget... targets) {
      return Arrays.stream(targets).mapToInt(target -> this.getItemCount(target.getMatches())).reduce(0, Integer::sum);
   }

   public int getItemCountScreen(Item... items) {
      return this.inventory.getItemCount(true, true, items);
   }

   public int getItemCountInventoryOnly(Item... items) {
      return this.inventory.getItemCount(true, false, items);
   }

   public int getItemCountContainer(Item... items) {
      return this.inventory.getItemCount(false, true, items);
   }

   public boolean hasItem(Item... items) {
      return Arrays.stream(getCurrentConversionSlots()).anyMatch(slot -> {
         ItemStack stack = StorageHelper.getItemStackInSlot(slot);
         return ArrayUtils.contains(items, stack.getItem());
      }) || this.inventory.hasItem(true, items);
   }

   public boolean hasItem(boolean playerInventoryOnly, Item... items) {
      return this.inventory.hasItem(playerInventoryOnly, items);
   }

   public boolean hasItemInOffhand(Item item) {
      ItemStack offhand = StorageHelper.getItemStackInSlot(PlayerSlot.OFFHAND_SLOT);
      return offhand.getItem() == item;
   }

   public boolean hasItemAll(Item... items) {
      return Arrays.stream(items).allMatch(this::hasItem);
   }

   public boolean hasItem(ItemTarget... targets) {
      return Arrays.stream(targets).anyMatch(target -> this.hasItem(target.getMatches()));
   }

   public boolean hasItemScreen(Item... items) {
      return this.inventory.hasItem(false, items);
   }

   public boolean hasItemInventoryOnly(Item... items) {
      return this.inventory.hasItem(true, items);
   }

   public List<Slot> getSlotsWithItemScreen(Item... items) {
      return this.inventory.getSlotsWithItems(true, true, items);
   }

   public List<Slot> getSlotsWithItemContainer(Item... items) {
      return this.inventory.getSlotsWithItems(false, true, items);
   }

   public List<Slot> getSlotsWithItemPlayerInventory(boolean includeCraftArmorOffhand, Item... items) {
      List<Slot> results = this.inventory.getSlotsWithItems(true, false, items);
      if (includeCraftArmorOffhand) {
         HashSet<Item> toCheck = new HashSet<>(Arrays.asList(items));

         for (Slot otherSlot : StorageHelper.INACCESSIBLE_PLAYER_SLOTS) {
            if (toCheck.contains(StorageHelper.getItemStackInSlot(otherSlot).getItem())) {
               results.add(otherSlot);
            }
         }
      }

      return results;
   }

   public List<ItemStack> getItemStacksPlayerInventory(boolean includeCursorSlot) {
      return this.inventory.getInventoryStacks(includeCursorSlot);
   }

   public List<Slot> getSlotsThatCanFitInPlayerInventory(ItemStack stack, boolean acceptPartial) {
      return this.inventory.getSlotsThatCanFit(true, false, stack, acceptPartial);
   }

   public Optional<Slot> getSlotThatCanFitInPlayerInventory(ItemStack stack, boolean acceptPartial) {
      List<Slot> slots = this.getSlotsThatCanFitInPlayerInventory(stack, acceptPartial);
      if (!slots.isEmpty()) {
         Iterator var4 = slots.iterator();
         if (var4.hasNext()) {
            Slot slot = (Slot)var4.next();
            return Optional.ofNullable(slot);
         }
      }

      return Optional.empty();
   }

   public List<Slot> getSlotsThatCanFitInOpenContainer(ItemStack stack, boolean acceptPartial) {
      return this.inventory.getSlotsThatCanFit(false, true, stack, acceptPartial);
   }

   public Optional<Slot> getSlotThatCanFitInOpenContainer(ItemStack stack, boolean acceptPartial) {
      List<Slot> slots = this.getSlotsThatCanFitInOpenContainer(stack, acceptPartial);
      if (!slots.isEmpty()) {
         Iterator var4 = slots.iterator();
         if (var4.hasNext()) {
            Slot slot = (Slot)var4.next();
            return Optional.ofNullable(slot);
         }
      }

      return Optional.empty();
   }

   public List<Slot> getSlotsThatCanFitScreen(ItemStack stack, boolean acceptPartial) {
      return this.inventory.getSlotsThatCanFit(true, true, stack, acceptPartial);
   }

   public boolean hasEmptyInventorySlot() {
      return this.inventory.hasEmptySlot(true);
   }

   public void registerSlotAction() {
      this.inventory.setDirty();
   }

   public boolean hasItemContainer(Predicate<ContainerCache> accept, Item... items) {
      return this.containers.hasItem(accept, items);
   }

   public boolean hasItemContainer(Item... items) {
      return this.containers.hasItem(items);
   }

   public Optional<ContainerCache> getContainerAtPosition(BlockPos pos) {
      return this.containers.getContainerAtPosition(pos);
   }

   public void markContainerOpened(BlockPos pos, ContainerType type) {
      this.containers.markContainerOpened(pos, type);
   }

   public boolean isContainerCached(BlockPos pos) {
      return this.getContainerAtPosition(pos).isPresent();
   }

   public Optional<ContainerCache> getEnderChestStorage() {
      return this.containers.getEnderChestStorage();
   }

   public List<ContainerCache> getCachedContainers(Predicate<ContainerCache> accept) {
      return this.containers.getCachedContainers(accept);
   }

   public List<ContainerCache> getCachedContainers(ContainerType... types) {
      return this.containers.getCachedContainers(types);
   }

   public List<ContainerCache> getCachedContainers() {
      return this.getCachedContainers(cache -> true);
   }

   public Optional<ContainerCache> getContainerClosestTo(Vec3 pos, Predicate<ContainerCache> accept) {
      return this.containers.getClosestTo(pos, accept);
   }

   public Optional<ContainerCache> getContainerClosestTo(Vec3 pos, ContainerType... types) {
      return this.containers.getClosestTo(pos, types);
   }

   public Optional<ContainerCache> getContainerClosestTo(Vec3 pos) {
      return this.getContainerClosestTo(pos, cache -> true);
   }

   public List<ContainerCache> getContainersWithItem(Item... items) {
      return this.containers.getContainersWithItem(items);
   }

   public Optional<ContainerCache> getClosestContainerWithItem(Vec3 pos, Item... items) {
      return this.containers.getClosestWithItem(pos, items);
   }

   public Optional<BlockPos> getLastBlockPosInteraction() {
      return Optional.ofNullable(this.containers.getLastBlockPosInteraction());
   }

   @Override
   protected void updateState() {
      this.inventory.updateState();
      this.containers.updateState();
   }

   @Override
   protected void reset() {
      this.inventory.reset();
      this.containers.reset();
   }
}
