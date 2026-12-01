package adris.altoclef.trackers.storage;

import adris.altoclef.Debug;
import adris.altoclef.eventbus.EventBus;
import adris.altoclef.eventbus.events.BlockInteractEvent;
import adris.altoclef.eventbus.events.ScreenOpenEvent;
import adris.altoclef.multiversion.blockpos.BlockPosVer;
import adris.altoclef.trackers.Tracker;
import adris.altoclef.trackers.TrackerManager;
import adris.altoclef.util.Dimension;
import adris.altoclef.util.helpers.WorldHelper;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.BlastFurnaceScreen;
import net.minecraft.client.gui.screens.inventory.BrewingStandScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.DispenserScreen;
import net.minecraft.client.gui.screens.inventory.FurnaceScreen;
import net.minecraft.client.gui.screens.inventory.HopperScreen;
import net.minecraft.client.gui.screens.inventory.ShulkerBoxScreen;
import net.minecraft.client.gui.screens.inventory.SmokerScreen;
import net.minecraft.core.BlockPos;
import adris.altoclef.util.Tuple;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public class ContainerSubTracker extends Tracker {
   private final HashMap<Dimension, HashMap<BlockPos, ContainerCache>> containerCaches = new HashMap<>();
   private boolean containerOpen;
   private BlockPos lastBlockPosInteraction;
   private Block lastBlockInteraction;
   private ContainerCache enderChestCache;
   private boolean hasSentError;

   public ContainerSubTracker(TrackerManager manager) {
      super(manager);

      for (Dimension dimension : Dimension.values()) {
         this.containerCaches.put(dimension, new HashMap<>());
      }

      EventBus.subscribe(BlockInteractEvent.class, evt -> {
         BlockPos blockPos = evt.hitResult.getBlockPos();
         BlockState bs = this.mod.getWorld().getBlockState(blockPos);
         this.onBlockInteract(blockPos, bs.getBlock());
      });
      EventBus.subscribe(ScreenOpenEvent.class, evt -> {
         if (evt.preOpen) {
            this.onScreenOpenFirstTick(evt.screen);
         } else if (evt.screen == null) {
            this.onScreenClose();
         }
      });
   }

   private void onBlockInteract(BlockPos pos, Block block) {
      if (block instanceof AbstractFurnaceBlock
         || block instanceof ChestBlock
         || block.equals(Blocks.ENDER_CHEST)
         || block instanceof HopperBlock
         || block instanceof ShulkerBoxBlock
         || block instanceof DispenserBlock
         || block instanceof BarrelBlock) {
         this.lastBlockPosInteraction = this.normalizeContainerPos(pos);
         this.lastBlockInteraction = block;
      }
   }

   private void onScreenOpenFirstTick(Screen screen) {
      if (!isContainerScreen(screen)) {
         this.onScreenClose();
         return;
      }

      this.containerOpen = true;
   }

   private static boolean isContainerScreen(Screen screen) {
      return screen instanceof FurnaceScreen
         || screen instanceof ContainerScreen
         || screen instanceof SmokerScreen
         || screen instanceof BlastFurnaceScreen
         || screen instanceof DispenserScreen
         || screen instanceof BrewingStandScreen
         || screen instanceof HopperScreen
         || screen instanceof ShulkerBoxScreen;
   }

   private BlockPos normalizeContainerPos(BlockPos pos) {
      if (this.mod.getWorld() == null) {
         return pos;
      }

      BlockState state = this.mod.getWorld().getBlockState(pos);
      if (state.getBlock() instanceof ChestBlock) {
         BlockPos leftChest = WorldHelper.getChestLeft(pos);
         if (leftChest != null) {
            return leftChest;
         }
      }

      return pos;
   }

   private void onScreenClose() {
      this.containerOpen = false;
      this.lastBlockPosInteraction = null;
      this.lastBlockInteraction = null;
      this.hasSentError = false;
   }

   public void onServerTick() {
      if (Minecraft.getInstance().player != null) {
         Gui gui = Minecraft.getInstance().gui;
         if (gui == null || !isContainerScreen(gui.screen())) {
            if (this.containerOpen) {
               this.onScreenClose();
            }

            return;
         }

         this.containerOpen = true;
         if (this.containerOpen
            && this.lastBlockPosInteraction == null
            && this.lastBlockInteraction == null
            && Minecraft.getInstance().hitResult instanceof BlockHitResult bhit) {
            Debug.logWarning("Screen open but no block interaction detected, using the block we're currently looking at.");
            this.lastBlockPosInteraction = this.normalizeContainerPos(bhit.getBlockPos());
            this.lastBlockInteraction = this.mod.getWorld().getBlockState(this.lastBlockPosInteraction).getBlock();
         }

         if (this.containerOpen && this.lastBlockPosInteraction != null && this.lastBlockInteraction != null) {
            BlockPos containerPos = this.lastBlockPosInteraction;
            AbstractContainerMenu handler = Minecraft.getInstance().player.containerMenu;
            if (handler == null) {
               return;
            }

            HashMap<BlockPos, ContainerCache> dimCache = this.containerCaches.get(WorldHelper.getCurrentDimension());
            if (dimCache.containsKey(containerPos)) {
               ContainerType currentType = dimCache.get(containerPos).getContainerType();
               if (!ContainerType.screenHandlerMatches(currentType, handler)) {
                  if (!this.hasSentError) {
                     Debug.logMessage(
                        "Mismatched container screen at "
                           + containerPos.toShortString()
                           + ", will overwrite container data: "
                           + handler.getType()
                           + " ?=> "
                           + currentType
                     );
                     this.hasSentError = true;
                  }

                  dimCache.remove(containerPos);
               }
            }

            if (!dimCache.containsKey(containerPos)) {
               Block containerBlock = this.lastBlockInteraction;
               ContainerType interactType = ContainerType.getFromBlock(containerBlock);
               ContainerCache newCache = new ContainerCache(WorldHelper.getCurrentDimension(), containerPos, interactType);
               dimCache.put(containerPos, newCache);
               if (interactType == ContainerType.ENDER_CHEST) {
                  this.enderChestCache = newCache;
               }
            }

            ContainerCache toUpdate = dimCache.get(containerPos);
            toUpdate.update(handler, stack -> {});
         }
      }
   }

   private boolean isContainerCacheValid(Dimension dimension, ContainerCache cache) {
      BlockPos pos = cache.getBlockPos();
      if (WorldHelper.getCurrentDimension() == dimension && this.mod.getChunkTracker().isChunkLoaded(pos)) {
         ContainerType actualType = ContainerType.getFromBlock(this.mod.getWorld().getBlockState(pos).getBlock());
         return actualType == ContainerType.EMPTY ? false : actualType == cache.getContainerType();
      } else {
         return true;
      }
   }

   public Optional<ContainerCache> getContainerAtPosition(Dimension dimension, BlockPos pos) {
      BlockPos cachePos = this.normalizeContainerPos(pos);
      Optional<ContainerCache> cache = Optional.ofNullable(this.containerCaches.get(dimension).getOrDefault(cachePos, null));
      if (cache.isPresent() && !this.isContainerCacheValid(dimension, cache.get())) {
         this.containerCaches.get(dimension).remove(cachePos);
         return Optional.empty();
      } else {
         return cache;
      }
   }

   public void markContainerOpened(BlockPos pos, ContainerType type) {
      if (type == null || type == ContainerType.EMPTY) {
         return;
      }

      Dimension dimension = WorldHelper.getCurrentDimension();
      BlockPos cachePos = this.normalizeContainerPos(pos);
      this.containerCaches.get(dimension).computeIfAbsent(cachePos, key -> new ContainerCache(dimension, key, type));
   }

   public Optional<ContainerCache> getContainerAtPosition(BlockPos pos) {
      return this.getContainerAtPosition(WorldHelper.getCurrentDimension(), pos);
   }

   public Optional<ContainerCache> getEnderChestStorage() {
      return Optional.ofNullable(this.enderChestCache);
   }

   public List<ContainerCache> getCachedContainers(Predicate<ContainerCache> accept) {
      List<ContainerCache> result = new ArrayList<>();
      List<Tuple<Dimension, BlockPos>> toRemove = new ArrayList<>();

      for (Dimension dim : this.containerCaches.keySet()) {
         HashMap<BlockPos, ContainerCache> map = this.containerCaches.get(dim);

         for (ContainerCache cache : map.values()) {
            if (!this.isContainerCacheValid(dim, cache)) {
               toRemove.add(new Tuple(dim, cache.getBlockPos()));
            } else if (accept.test(cache)) {
               result.add(cache);
            }
         }
      }

      for (Tuple<Dimension, BlockPos> remove : toRemove) {
         this.containerCaches.get(remove.getA()).remove(remove.getB());
      }

      return result;
   }

   public List<ContainerCache> getCachedContainers(ContainerType... types) {
      Set<ContainerType> typeSet = new HashSet<>(Arrays.asList(types));
      return this.getCachedContainers(cache -> typeSet.contains(cache.getContainerType()));
   }

   public Optional<ContainerCache> getClosestTo(Vec3 pos, Predicate<ContainerCache> accept) {
      double bestDist = Double.POSITIVE_INFINITY;
      Dimension dim = WorldHelper.getCurrentDimension();
      List<BlockPos> toRemove = new ArrayList<>();
      ContainerCache bestCache = null;

      for (ContainerCache cache : this.containerCaches.get(dim).values()) {
         if (!this.isContainerCacheValid(dim, cache)) {
            toRemove.add(cache.getBlockPos());
         } else {
            double dist = BlockPosVer.getSquaredDistance(cache.getBlockPos(), pos);
            if (dist < bestDist && accept.test(cache)) {
               bestDist = dist;
               bestCache = cache;
            }
         }
      }

      for (BlockPos remove : toRemove) {
         this.containerCaches.get(dim).remove(remove);
      }

      return Optional.ofNullable(bestCache);
   }

   public Optional<ContainerCache> getClosestTo(Vec3 pos, ContainerType... types) {
      Set<ContainerType> typeSet = new HashSet<>(Arrays.asList(types));
      return this.getClosestTo(pos, cache -> typeSet.contains(cache.getContainerType()));
   }

   public List<ContainerCache> getContainersWithItem(Item... items) {
      return this.getCachedContainers(cache -> cache.hasItem(items));
   }

   public Optional<ContainerCache> getClosestWithItem(Vec3 pos, Item... items) {
      return this.getClosestTo(pos, cache -> cache.hasItem(items));
   }

   public boolean hasItem(Predicate<ContainerCache> accept, Item... items) {
      for (HashMap<BlockPos, ContainerCache> map : this.containerCaches.values()) {
         for (ContainerCache cache : map.values()) {
            if (cache.hasItem(items) && accept.test(cache)) {
               return true;
            }
         }
      }

      return false;
   }

   public boolean hasItem(Item... items) {
      return this.hasItem(cache -> true, items);
   }

   public BlockPos getLastBlockPosInteraction() {
      return this.lastBlockPosInteraction;
   }

   @Override
   protected void updateState() {
   }

   @Override
   protected void reset() {
      for (Dimension key : this.containerCaches.keySet()) {
         this.containerCaches.get(key).clear();
      }
   }
}
