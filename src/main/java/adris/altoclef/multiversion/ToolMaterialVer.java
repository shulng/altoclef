package adris.altoclef.multiversion;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ToolMaterial;

public final class ToolMaterialVer {
   private ToolMaterialVer() {
   }

   public static int getMiningLevel(Item item) {
      if (item == Items.NETHERITE_PICKAXE) {
         return 4;
      } else if (item == Items.DIAMOND_PICKAXE) {
         return 3;
      } else if (item == Items.IRON_PICKAXE) {
         return 2;
      } else if (item == Items.STONE_PICKAXE || item == Items.COPPER_PICKAXE) {
         return 1;
      } else {
         return 0;
      }
   }

   public static int getMiningLevel(ToolMaterial material) {
      if (material == ToolMaterial.NETHERITE) {
         return 4;
      } else if (material == ToolMaterial.DIAMOND) {
         return 3;
      } else if (material == ToolMaterial.IRON) {
         return 2;
      } else if (material == ToolMaterial.STONE || material == ToolMaterial.COPPER) {
         return 1;
      } else if (material == ToolMaterial.WOOD || material == ToolMaterial.GOLD) {
         return 0;
      } else {
         throw new IllegalStateException("Unexpected value: " + material);
      }
   }
}
