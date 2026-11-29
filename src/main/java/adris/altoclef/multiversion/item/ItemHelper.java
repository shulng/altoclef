package adris.altoclef.multiversion.item;

import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.equipment.Equippable;

public final class ItemHelper {
   private ItemHelper() {
   }

   public static boolean isMiningTool(Item item) {
      return item.getDefaultInstance().has(DataComponents.TOOL);
   }

   public static boolean isWeapon(Item item) {
      return item.getDefaultInstance().has(DataComponents.WEAPON);
   }

   public static float weaponDamage(Item item) {
      ItemAttributeModifiers modifiers = item.getDefaultInstance().get(DataComponents.ATTRIBUTE_MODIFIERS);
      return modifiers == null ? 0.0F : (float)modifiers.compute(Attributes.ATTACK_DAMAGE, 0.0, EquipmentSlot.MAINHAND);
   }

   public static Optional<Equippable> equipmentOf(Item item) {
      return Optional.ofNullable(item.getDefaultInstance().get(DataComponents.EQUIPPABLE));
   }
}
