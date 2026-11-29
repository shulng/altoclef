package adris.altoclef.util.helpers;

import adris.altoclef.AltoClef;
import adris.altoclef.Debug;
import adris.altoclef.TaskCatalogue;
import adris.altoclef.mixins.AbstractFurnaceScreenHandlerAccessor;
import adris.altoclef.multiversion.ToolMaterialVer;
import adris.altoclef.multiversion.item.ItemVer;
import adris.altoclef.multiversion.versionedfields.Blocks;
import adris.altoclef.tasks.CraftInInventoryTask;
import adris.altoclef.trackers.storage.ItemStorageTracker;
import adris.altoclef.util.CraftingRecipe;
import adris.altoclef.util.ItemTarget;
import adris.altoclef.util.MiningRequirement;
import adris.altoclef.util.RecipeTarget;
import adris.altoclef.util.slots.CraftingTableSlot;
import adris.altoclef.util.slots.CursorSlot;
import adris.altoclef.util.slots.PlayerSlot;
import adris.altoclef.util.slots.Slot;
import baritone.utils.ToolSet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import net.minecraft.world.inventory.BlastFurnaceMenu;
import net.minecraft.world.inventory.BrewingStandMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.FurnaceMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.SmokerMenu;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.apache.commons.lang3.ArrayUtils;

public class StorageHelper {
   public static List<PlayerSlot> INACCESSIBLE_PLAYER_SLOTS = Stream.concat(Stream.of(PlayerSlot.CRAFT_INPUT_SLOTS), Stream.of(PlayerSlot.ARMOR_SLOTS))
      .toList();
   private static final int OFF_HAND_SLOT = 40;

   public static void closeScreen() {
      if (Minecraft.getInstance().player != null) {
         Screen screen = Minecraft.getInstance().gui.screen();
         if (screen != null && !(screen instanceof PauseScreen) && !(screen instanceof OptionsSubScreen) && !(screen instanceof ChatScreen)) {
            Minecraft.getInstance().player.closeContainer();
         }
      }
   }

   public static ItemStack getItemStackInSlot(Slot slot) {
      LocalPlayer player = Minecraft.getInstance().player;
      if (player == null) {
         return ItemStack.EMPTY;
      }

      if (Slot.isCursor(slot)) {
         return getItemStackInCursorSlot();
      }

      Inventory inv = player.getInventory();
      if (inv != null) {
         if (slot.equals(PlayerSlot.OFFHAND_SLOT)) {
            return player.getOffhandItem();
         }

         if (slot.equals(PlayerSlot.ARMOR_HELMET_SLOT)) {
            return player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD);
         }

         if (slot.equals(PlayerSlot.ARMOR_CHESTPLATE_SLOT)) {
            return player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST);
         }

         if (slot.equals(PlayerSlot.ARMOR_LEGGINGS_SLOT)) {
            return player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.LEGS);
         }

         if (slot.equals(PlayerSlot.ARMOR_BOOTS_SLOT)) {
            return player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.FEET);
         }
      }

      try {
         net.minecraft.world.inventory.Slot mcSlot = player.containerMenu.getSlot(slot.getWindowSlot());
         return mcSlot != null ? mcSlot.getItem() : ItemStack.EMPTY;
      } catch (Exception e) {
         Debug.logWarning("Screen Slot Error (ignored)");
         e.printStackTrace();
         return ItemStack.EMPTY;
      }
   }

   public static MiningRequirement getCurrentMiningRequirement() {
      MiningRequirement[] order = new MiningRequirement[]{MiningRequirement.DIAMOND, MiningRequirement.IRON, MiningRequirement.STONE, MiningRequirement.WOOD};

      for (MiningRequirement check : order) {
         if (miningRequirementMet(check)) {
            return check;
         }
      }

      return MiningRequirement.HAND;
   }

   private static boolean h(boolean inventoryOnly, Item... items) {
      return inventoryOnly ? AltoClef.getInstance().getItemStorage().hasItemInventoryOnly(items) : AltoClef.getInstance().getItemStorage().hasItem(items);
   }

   private static boolean miningRequirementMetInner(boolean inventoryOnly, MiningRequirement requirement) {
      return switch (requirement) {
         case HAND -> true;
         case WOOD -> h(inventoryOnly, Items.WOODEN_PICKAXE)
            || h(inventoryOnly, Items.STONE_PICKAXE)
            || h(inventoryOnly, Items.IRON_PICKAXE)
            || h(inventoryOnly, Items.GOLDEN_PICKAXE)
            || h(inventoryOnly, Items.DIAMOND_PICKAXE)
            || h(inventoryOnly, Items.NETHERITE_PICKAXE);
         case STONE -> h(inventoryOnly, Items.STONE_PICKAXE)
            || h(inventoryOnly, Items.IRON_PICKAXE)
            || h(inventoryOnly, Items.GOLDEN_PICKAXE)
            || h(inventoryOnly, Items.DIAMOND_PICKAXE)
            || h(inventoryOnly, Items.NETHERITE_PICKAXE);
         case IRON -> h(inventoryOnly, Items.IRON_PICKAXE)
            || h(inventoryOnly, Items.GOLDEN_PICKAXE)
            || h(inventoryOnly, Items.DIAMOND_PICKAXE)
            || h(inventoryOnly, Items.NETHERITE_PICKAXE);
         case DIAMOND -> h(inventoryOnly, Items.DIAMOND_PICKAXE) || h(inventoryOnly, Items.NETHERITE_PICKAXE);
         default -> {
            Debug.logError("You missed a spot");
            yield false;
         }
      };
   }

   public static boolean miningRequirementMet(MiningRequirement requirement) {
      return miningRequirementMetInner(false, requirement);
   }

   public static boolean miningRequirementMetInventory(MiningRequirement requirement) {
      return miningRequirementMetInner(true, requirement);
   }

   public static Optional<Slot> getBestToolSlot(AltoClef mod, BlockState state) {
      if (state.getDestroySpeed(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO) == 0.0F) {
         return Optional.ofNullable(PlayerSlot.getEquipSlot());
      }

      Slot bestToolSlot = null;
      double highestSpeed = Double.NEGATIVE_INFINITY;

      for (Slot slot : Slot.getCurrentScreenSlots()) {
         if (slot.isSlotInPlayerInventory()) {
            ItemStack stack = getItemStackInSlot(slot);
            if (adris.altoclef.multiversion.item.ItemHelper.isMiningTool(stack.getItem()) && stack.isCorrectToolForDrops(state)) {
               if (shouldSaveStack(mod, state.getBlock(), stack)) {
                  continue;
               }

               double speed = ToolSet.calculateSpeedVsBlock(stack, state);
               if (speed > highestSpeed) {
                  highestSpeed = speed;
                  bestToolSlot = slot;
               }
            }

            if (stack.getItem() == Items.SHEARS && ItemHelper.areShearsEffective(state.getBlock())) {
               bestToolSlot = slot;
               break;
            }
         }
      }

      return Optional.ofNullable(bestToolSlot);
   }

   public static boolean shouldSaveStack(AltoClef mod, Block block, ItemStack stack) {
      if (stack.getItem().equals(Items.IRON_PICKAXE) && !mod.getItemStorage().hasItem(Items.DIAMOND_PICKAXE)) {
         boolean diamondRelatedBlock = block.equals(Blocks.DIAMOND_BLOCK) || block.equals(Blocks.DIAMOND_ORE) || block.equals(Blocks.DEEPSLATE_DIAMOND_ORE);
         if (stack.getDamageValue() + 8 > stack.getMaxDamage()) {
            return diamondRelatedBlock;
         } else {
            return stack.getDamageValue() + 30 > stack.getMaxDamage()
               ? !MiningRequirement.getMinimumRequirementForBlock(block).equals(MiningRequirement.IRON)
               : false;
         }
      } else {
         return false;
      }
   }

   public static Optional<Slot> getGarbageSlot(AltoClef mod) {
      Slot throwawayStackSlot = null;
      int throwawayStackBlockCount = Integer.MAX_VALUE;
      int totalBlockCount = 0;
      if (!mod.getItemStorage().getSlotsWithItemPlayerInventory(false, mod.getModSettings().getThrowawayItems(mod)).isEmpty()) {
         for (Slot slot : mod.getItemStorage().getSlotsWithItemPlayerInventory(false, mod.getModSettings().getThrowawayItems(mod))) {
            if (!Slot.isCursor(slot)) {
               ItemStack stack = getItemStackInSlot(slot);
               if (ItemHelper.canThrowAwayStack(mod, stack)) {
                  if (!(stack.getItem() instanceof BlockItem)) {
                     return Optional.of(slot);
                  }

                  totalBlockCount += stack.getCount();
                  if (stack.getCount() < throwawayStackBlockCount) {
                     throwawayStackBlockCount = stack.getCount();
                     throwawayStackSlot = slot;
                  }
               }
            }
         }
      }

      if (throwawayStackSlot != null && totalBlockCount - throwawayStackBlockCount > mod.getModSettings().getReservedBuildingBlockCount()) {
         return Optional.of(throwawayStackSlot);
      }

      HashMap<Class, Integer> bestMaterials = new HashMap<>();
      HashMap<Class, Slot> bestToolSlot = new HashMap<>();

      for (Slot slot : PlayerSlot.getCurrentScreenSlots()) {
         ItemStack stack = getItemStackInSlot(slot);
         if (ItemHelper.canThrowAwayStack(mod, stack) && adris.altoclef.multiversion.item.ItemHelper.isMiningTool(stack.getItem())) {
            Item tool = stack.getItem();
            Class clazz = tool.getClass();
            int level = ToolMaterialVer.getMiningLevel(tool);
            int prevBest = bestMaterials.getOrDefault(clazz, 0);
            if (level > prevBest) {
               if (bestMaterials.containsKey(clazz)) {
                  return Optional.of(bestToolSlot.get(clazz));
               }

               bestMaterials.put(clazz, level);
               bestToolSlot.put(clazz, slot);
            } else if (level < prevBest) {
               return Optional.of(slot);
            }
         }
      }

      if (mod.getModSettings().shouldThrowawayUnusedItems()) {
         int calcTotalFoodScore = 0;
         List<Slot> possibleSlots = new ArrayList<>();

         for (Slot slot : PlayerSlot.getCurrentScreenSlots()) {
            ItemStack stack = getItemStackInSlot(slot);
            if (!(
               slot instanceof PlayerSlot playerSlot
                  && (ArrayUtils.contains(PlayerSlot.ARMOR_SLOTS, playerSlot) || playerSlot.getWindowSlot() == PlayerSlot.OFFHAND_SLOT.getWindowSlot())
            )) {
               if (ItemHelper.canThrowAwayStack(mod, stack)) {
                  possibleSlots.add(slot);
               }

               if (ItemVer.isFood(stack)) {
                  calcTotalFoodScore += Objects.requireNonNull(ItemVer.getFoodComponent(stack.getItem())).getHunger();
               }
            }
         }

         int totalFoodScore = calcTotalFoodScore;
         if (!possibleSlots.isEmpty()) {
            return possibleSlots.stream()
               .min(
                  (leftSlot, rightSlot) -> {
                     ItemStack left = getItemStackInSlot(leftSlot);
                     ItemStack right = getItemStackInSlot(rightSlot);
                     boolean leftIsTool = adris.altoclef.multiversion.item.ItemHelper.isMiningTool(left.getItem());
                     boolean rightIsTool = adris.altoclef.multiversion.item.ItemHelper.isMiningTool(right.getItem());
                     if (rightIsTool && !leftIsTool) {
                        return -1;
                     }

                     if (leftIsTool && !rightIsTool) {
                        return 1;
                     }

                     if (rightIsTool) {
                        Item leftTool = left.getItem();
                        Item rightTool = right.getItem();
                        return ToolMaterialVer.getMiningLevel(leftTool) != ToolMaterialVer.getMiningLevel(rightTool)
                           ? ToolMaterialVer.getMiningLevel(leftTool) - ToolMaterialVer.getMiningLevel(rightTool)
                           : left.getDamageValue() - right.getDamageValue();
                     }

                     boolean lacksFood = totalFoodScore < 8;
                     boolean leftIsFood = ItemVer.isFood(left) && left.getItem() != Items.SPIDER_EYE;
                     boolean rightIsFood = ItemVer.isFood(right) && right.getItem() != Items.SPIDER_EYE;
                     if (lacksFood) {
                        if (rightIsFood && !leftIsFood) {
                           return -1;
                        }

                        if (leftIsFood && !rightIsFood) {
                           return 1;
                        }
                     }

                     if (!leftIsFood || !rightIsFood) {
                        return left.getCount() - right.getCount();
                     }

                     assert ItemVer.getFoodComponent(left.getItem()) != null;
                     assert ItemVer.getFoodComponent(right.getItem()) != null;
                     int leftCost = ItemVer.getFoodComponent(left.getItem()).getHunger() * left.getCount();
                     int rightCost = ItemVer.getFoodComponent(right.getItem()).getHunger() * right.getCount();
                     return -1 * (leftCost - rightCost);
                  }
               );
         }
      }

      return Optional.empty();
   }

   public static int getNumberOfThrowawayBlocks(AltoClef mod) {
      int totalBlockThrowaways = 0;
      if (!mod.getItemStorage().getSlotsWithItemPlayerInventory(false, mod.getModSettings().getThrowawayItems(mod)).isEmpty()) {
         for (Slot slot : mod.getItemStorage().getSlotsWithItemPlayerInventory(false, mod.getModSettings().getThrowawayItems(mod))) {
            ItemStack stack = getItemStackInSlot(slot);
            if (ItemHelper.canThrowAwayStack(mod, stack) && stack.getItem() instanceof BlockItem) {
               totalBlockThrowaways += stack.getCount();
            }
         }
      }

      return totalBlockThrowaways;
   }

   public static Optional<Slot> getSlotWithThrowawayBlock(AltoClef mod) {
      return getSlotWithThrowawayBlock(mod, false);
   }

   public static Optional<Slot> getSlotWithThrowawayBlock(AltoClef mod, boolean limitToHotbar) {
      List<Slot> throwawayBlockItems = new ArrayList<>();
      int totalBlockThrowaways = 0;
      if (!mod.getItemStorage().getSlotsWithItemPlayerInventory(false, mod.getModSettings().getThrowawayItems(mod)).isEmpty()) {
         for (Slot slot : mod.getItemStorage().getSlotsWithItemPlayerInventory(false, mod.getModSettings().getThrowawayItems(mod))) {
            if (!Slot.isCursor(slot) && (!limitToHotbar || slot.getInventorySlot() <= 8 && slot.getInventorySlot() >= 0)) {
               ItemStack stack = getItemStackInSlot(slot);
               if (ItemHelper.canThrowAwayStack(mod, stack) && stack.getItem() instanceof BlockItem) {
                  totalBlockThrowaways += stack.getCount();
                  throwawayBlockItems.add(slot);
               }
            }
         }
      }

      if (!throwawayBlockItems.isEmpty()) {
         Iterator var7 = throwawayBlockItems.iterator();
         if (var7.hasNext()) {
            Slot throwawayBlockItem = (Slot)var7.next();
            return Optional.ofNullable(throwawayBlockItem);
         }
      }

      return Optional.empty();
   }

   public static boolean itemTargetsMet(AltoClef mod, ItemTarget... targetsToMeet) {
      return Arrays.stream(targetsToMeet).allMatch(target -> mod.getItemStorage().getItemCount(target.getMatches()) >= target.getTargetCount());
   }

   public static boolean itemTargetsMetInventory(ItemTarget... targetsToMeet) {
      return Arrays.stream(targetsToMeet)
         .allMatch(target -> AltoClef.getInstance().getItemStorage().getItemCountInventoryOnly(target.getMatches()) >= target.getTargetCount());
   }

   public static boolean itemTargetsMetInventoryNoCursor(ItemTarget... targetsToMeet) {
      ItemStack cursorStack = getItemStackInCursorSlot();
      return Arrays.stream(targetsToMeet).allMatch(target -> {
         int count = AltoClef.getInstance().getItemStorage().getItemCountInventoryOnly(target.getMatches());
         if (target.matches(cursorStack.getItem())) {
            count -= cursorStack.getCount();
         }

         return count >= target.getTargetCount();
      });
   }

   public static boolean isArmorEquipped(Item... any) {
      LocalPlayer player = AltoClef.getInstance().getPlayer();

      for (Item item : any) {
         var equipment = adris.altoclef.multiversion.item.ItemHelper.equipmentOf(item);
         if (equipment.isPresent()) {
            ItemStack equippedStack = player.getItemBySlot(equipment.get().slot());
            if (equippedStack.getItem().equals(item)) {
               return true;
            }
         }

         if (item instanceof ShieldItem shield) {
            ItemStack equippedStack = player.getOffhandItem();
            if (equippedStack.getItem().equals(item)) {
               return true;
            }
         }
      }

      return false;
   }

   public static int getBuildingMaterialCount() {
      return AltoClef.getInstance()
         .getItemStorage()
         .getItemCount(
            Arrays.stream(AltoClef.getInstance().getModSettings().getThrowawayItems(true))
               .filter(item -> item instanceof BlockItem && !item.equals(Items.GRAVEL) && !item.equals(Items.SAND))
               .toArray(Item[]::new)
         );
   }

   private static boolean isScreenOpenInner(Predicate<AbstractContainerMenu> pNotNull) {
      LocalPlayer player = Minecraft.getInstance().player;
      return player != null ? pNotNull.test(player.containerMenu) : false;
   }

   public static boolean isBigCraftingOpen() {
      return isScreenOpenInner(screen -> screen instanceof CraftingMenu);
   }

   public static boolean isPlayerInventoryOpen() {
      return isScreenOpenInner(screen -> screen instanceof InventoryMenu);
   }

   public static boolean isFurnaceOpen() {
      return isScreenOpenInner(screen -> screen instanceof FurnaceMenu);
   }

   public static boolean isChestOpen() {
      return isScreenOpenInner(screen -> screen instanceof ChestMenu);
   }

   public static boolean isSmokerOpen() {
      return isScreenOpenInner(screen -> screen instanceof SmokerMenu);
   }

   public static boolean isBlastFurnaceOpen() {
      return isScreenOpenInner(screen -> screen instanceof BlastFurnaceMenu);
   }

   public static boolean isArmorEquippedAll(Item... items) {
      return Arrays.stream(items).allMatch(item -> isArmorEquipped(item));
   }

   public static boolean isEquipped(Item... items) {
      return ArrayUtils.contains(items, getItemStackInSlot(PlayerSlot.getEquipSlot()).getItem());
   }

   public static int calculateInventoryFoodScore() {
      ItemStorageTracker itemStorage = AltoClef.getInstance().getItemStorage();
      int result = 0;
      if (!itemStorage.getItemStacksPlayerInventory(true).isEmpty()) {
         for (ItemStack stack : itemStorage.getItemStacksPlayerInventory(true)) {
            if (ItemVer.isFood(stack)) {
               result += Objects.requireNonNull(ItemVer.getFoodComponent(stack.getItem())).getHunger() * stack.getCount();
            }
         }
      }

      return result;
   }

   public static double calculateInventoryFuelCount(AltoClef mod) {
      double result = 0.0;
      if (!mod.getItemStorage().getItemStacksPlayerInventory(true).isEmpty()) {
         for (ItemStack stack : mod.getItemStorage().getItemStacksPlayerInventory(true)) {
            if (mod.getModSettings().isSupportedFuel(stack.getItem())) {
               result += ItemHelper.getFuelAmount(stack.getItem()) * stack.getCount();
            }
         }
      }

      return result;
   }

   public static boolean hasRecipeMaterialsOrTarget(AltoClef mod, RecipeTarget... targets) {
      HashMap<Integer, Integer> slotUsedCounts = new HashMap<>();

      for (RecipeTarget target : targets) {
         CraftingRecipe recipe = target.getRecipe();
         int need = 0;
         if (target.getOutputItem() != null) {
            need = target.getTargetCount();
            need -= mod.getItemStorage().getItemCount(target.getOutputItem());
         }

         int materialsPerSlotNeeded = (int)Math.ceil((float)need / target.getRecipe().outputCount());

         for (int i = 0; i < materialsPerSlotNeeded; i++) {
            for (int slot = 0; slot < recipe.getSlotCount(); slot++) {
               ItemTarget needs = recipe.getSlot(slot);
               if (needs != null && !needs.isEmpty()) {
                  List<Slot> slotsWithItem = mod.getItemStorage().getSlotsWithItemPlayerInventory(false, needs.getMatches());
                  AbstractContainerMenu screen = mod.getPlayer().containerMenu;
                  if (screen instanceof InventoryMenu || screen instanceof CraftingMenu) {
                     boolean bigCrafting = screen instanceof CraftingMenu;
                     boolean bigRecipe = recipe.isBig();

                     for (int craftSlotIndex = 0; craftSlotIndex < (bigCrafting ? 9 : 4); craftSlotIndex++) {
                        Slot craftSlot = bigCrafting ? CraftingTableSlot.getInputSlot(craftSlotIndex, bigRecipe) : PlayerSlot.getCraftInputSlot(craftSlotIndex);
                        ItemStack stack = getItemStackInSlot(craftSlot);
                        if (needs.matches(stack.getItem())) {
                           slotsWithItem.add(craftSlot);
                        }
                     }
                  }

                  boolean satisfied = false;
                  if (!slotsWithItem.isEmpty()) {
                     for (Slot checkSlot : slotsWithItem) {
                        int windowSlot = checkSlot.getWindowSlot();
                        if (!slotUsedCounts.containsKey(windowSlot)) {
                           slotUsedCounts.put(windowSlot, 0);
                        }

                        int usedFromSlot = slotUsedCounts.get(windowSlot);
                        ItemStack stack = getItemStackInSlot(checkSlot);
                        if (usedFromSlot < stack.getCount()) {
                           slotUsedCounts.put(windowSlot, slotUsedCounts.get(windowSlot) + 1);
                           satisfied = true;
                           break;
                        }
                     }
                  }

                  if (!satisfied) {
                     return false;
                  }
               }
            }
         }
      }

      return true;
   }

   public static boolean hasCataloguedItem(AltoClef mod, String cataloguedName) {
      return mod.getItemStorage().hasItem(TaskCatalogue.getItemMatches(cataloguedName));
   }

   public static Optional<Slot> getFilledInventorySlotInaccessibleToContainer(AltoClef mod, ItemTarget withItem) {
      if (isPlayerInventoryOpen() && !withItem.isEmpty() && !itemTargetsMetInventory(withItem)) {
         for (Slot slot : INACCESSIBLE_PLAYER_SLOTS) {
            if (withItem.matches(getItemStackInSlot(slot).getItem())) {
               return Optional.of(slot);
            }
         }

         return isPlayerInventoryOpen()
               && withItem.matches(getItemStackInCursorSlot().getItem())
               && !mod.getUserTaskChain()
                  .getCurrentTask()
                  .thisOrChildSatisfies(
                     task -> task instanceof CraftInInventoryTask invCraft ? withItem.matches(invCraft.getRecipeTarget().getOutputItem()) : false
                  )
            ? Optional.of(CursorSlot.SLOT)
            : Optional.empty();
      } else {
         return Optional.empty();
      }
   }

   public static boolean isItemInaccessibleToContainer(AltoClef mod, ItemTarget item) {
      return getFilledInventorySlotInaccessibleToContainer(mod, item).isPresent();
   }

   public static ItemStack getItemStackInCursorSlot() {
      return Minecraft.getInstance().player != null && Minecraft.getInstance().player.containerMenu != null
         ? Minecraft.getInstance().player.containerMenu.getCarried()
         : ItemStack.EMPTY;
   }

   public static int getBrewingStandFuel() {
      return Minecraft.getInstance().player != null && Minecraft.getInstance().player.containerMenu instanceof BrewingStandMenu stand
         ? getBrewingStandFuel(stand)
         : -1;
   }

   public static int getBrewingStandFuel(BrewingStandMenu handler) {
      return handler.getFuel();
   }

   public static double getFurnaceFuel(AbstractFurnaceMenu handler) {
      ContainerData d = ((AbstractFurnaceScreenHandlerAccessor)handler).getPropertyDelegate();
      return d.get(0) / 200.0;
   }

   public static double getSmokerFuel(AbstractFurnaceMenu handler) {
      ContainerData d = ((AbstractFurnaceScreenHandlerAccessor)handler).getPropertyDelegate();
      return d.get(0) / 200.0;
   }

   public static double getBlastFurnaceFuel(AbstractFurnaceMenu handler) {
      ContainerData d = ((AbstractFurnaceScreenHandlerAccessor)handler).getPropertyDelegate();
      return d.get(0) / 200.0;
   }

   public static double getFurnaceFuel() {
      return Minecraft.getInstance().player != null && Minecraft.getInstance().player.containerMenu instanceof AbstractFurnaceMenu furnace
         ? getFurnaceFuel(furnace)
         : -1.0;
   }

   public static double getSmokerFuel() {
      return Minecraft.getInstance().player != null && Minecraft.getInstance().player.containerMenu instanceof AbstractFurnaceMenu smoker
         ? getSmokerFuel(smoker)
         : -1.0;
   }

   public static double getBlastFurnaceFuel() {
      return Minecraft.getInstance().player != null && Minecraft.getInstance().player.containerMenu instanceof AbstractFurnaceMenu blastFurnace
         ? getBlastFurnaceFuel(blastFurnace)
         : -1.0;
   }

   public static double getFurnaceCookPercent(AbstractFurnaceMenu handler) {
      return handler.getBurnProgress() / 24.0;
   }

   public static double getSmokerCookPercent(AbstractFurnaceMenu handler) {
      return handler.getBurnProgress() / 24.0;
   }

   public static double getBlastFurnaceCookPercent(AbstractFurnaceMenu handler) {
      return handler.getBurnProgress() / 24.0;
   }

   public static double getFurnaceCookPercent() {
      return Minecraft.getInstance().player != null && Minecraft.getInstance().player.containerMenu instanceof AbstractFurnaceMenu furnace
         ? getFurnaceCookPercent(furnace)
         : -1.0;
   }

   public static double getSmokerCookPercent() {
      return Minecraft.getInstance().player != null && Minecraft.getInstance().player.containerMenu instanceof AbstractFurnaceMenu smoker
         ? getSmokerCookPercent(smoker)
         : -1.0;
   }

   public static double getBlastFurnaceCookPercent() {
      return Minecraft.getInstance().player != null && Minecraft.getInstance().player.containerMenu instanceof AbstractFurnaceMenu blastFurnace
         ? getBlastFurnaceCookPercent(blastFurnace)
         : -1.0;
   }

   public static ItemTarget[] getAllInventoryItemsAsTargets(Predicate<Slot> accept) {
      HashMap<Item, Integer> counts = new HashMap<>();

      for (Slot slot : Slot.getCurrentScreenSlots()) {
         if (slot.isSlotInPlayerInventory() && accept.test(slot)) {
            ItemStack stack = getItemStackInSlot(slot);
            if (!stack.isEmpty()) {
               counts.put(stack.getItem(), counts.getOrDefault(stack.getItem(), 0) + stack.getCount());
            }
         }
      }

      ItemTarget[] results = new ItemTarget[counts.size()];
      int i = 0;
      if (!counts.keySet().isEmpty()) {
         for (Item item : counts.keySet()) {
            results[i++] = new ItemTarget(item, counts.get(item));
         }
      }

      return results;
   }
}
