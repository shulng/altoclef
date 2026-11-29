package adris.altoclef.multiversion.versionedfields;

import java.lang.reflect.Field;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import sun.misc.Unsafe;

public class VersionedFieldHelper {
   private static final Unsafe unsafe;

   public static boolean isSupported(Object obj) {
      return obj == null
         ? true
         : !(obj instanceof VersionedFieldHelper.UnsupportedBlock)
            && !(obj instanceof VersionedFieldHelper.UnsupportedItem)
            && !(obj instanceof VersionedFieldHelper.UnsupportedEntity);
   }

   protected static VersionedFieldHelper.UnsupportedBlock createUnsafeUnsupportedBlock() {
      try {
         return (VersionedFieldHelper.UnsupportedBlock)unsafe.allocateInstance(VersionedFieldHelper.UnsupportedBlock.class);
      } catch (InstantiationException e) {
         e.printStackTrace();
         return null;
      }
   }

   protected static VersionedFieldHelper.UnsupportedItem createUnsafeUnsupportedItem() {
      try {
         return (VersionedFieldHelper.UnsupportedItem)unsafe.allocateInstance(VersionedFieldHelper.UnsupportedItem.class);
      } catch (InstantiationException e) {
         e.printStackTrace();
         return null;
      }
   }

   protected static Class<? extends Entity> getUnsupportedEntityClass() {
      return VersionedFieldHelper.UnsupportedEntity.class;
   }

   static {
      try {
         Field theUnsafe = Unsafe.class.getDeclaredField("theUnsafe");
         theUnsafe.setAccessible(true);
         unsafe = (Unsafe)theUnsafe.get(null);
      } catch (NoSuchFieldException | IllegalAccessException e) {
         throw new RuntimeException(e);
      }
   }

   protected static class UnsupportedBlock extends Block {
      public UnsupportedBlock(Properties settings) {
         super(settings);
         throw new IllegalStateException("Unsupported!");
      }
   }

   protected abstract static class UnsupportedEntity extends Entity {
      public UnsupportedEntity(EntityType<?> type, Level world) {
         super(type, world);
         throw new IllegalStateException("Unsupported!");
      }
   }

   protected static class UnsupportedItem extends Item {
      public UnsupportedItem(net.minecraft.world.item.Item.Properties settings) {
         super(settings);
         throw new IllegalStateException("Unsupported!");
      }
   }
}
