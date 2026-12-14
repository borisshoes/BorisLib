package net.borisshoes.borislib.gui;

import net.borisshoes.borislib.BorisLib;
import net.minecraft.SharedConstants;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

// GraphicalItem.with/withColor and getPolymerItem build ItemStacks, which need item components bound by a server
// loading its data packs, so only the registrations and the colour table are checked here
class GraphicalItemTest {

   @BeforeAll
   static void bootstrap(){
      SharedConstants.tryDetectVersion();
      Bootstrap.bootStrap();
   }

   @Test
   void elementsAreRegisteredByTheirId(){
      assertSame(GraphicalItem.CONFIRM, BorisLib.GRAPHIC_ITEM_REGISTRY.getValue(Identifier.fromNamespaceAndPath(BorisLib.MOD_ID, "confirm")));
      assertSame(GraphicalItem.MENU_TOP_LEFT, BorisLib.GRAPHIC_ITEM_REGISTRY.getValue(GraphicalItem.MENU_TOP_LEFT.id()));
      assertSame(GraphicalItem.PAGE_BG, BorisLib.GRAPHIC_ITEM_REGISTRY.getValue(GraphicalItem.PAGE_BG.id()));
      assertNull(BorisLib.GRAPHIC_ITEM_REGISTRY.getValue(Identifier.fromNamespaceAndPath(BorisLib.MOD_ID, "not_an_element")));
   }

   @Test
   void elementIdsArePathsUnderTheModId(){
      // Model paths and saved stacks use these ids, so they are API
      assertEquals(Identifier.fromNamespaceAndPath(BorisLib.MOD_ID, "sort"), GraphicalItem.SORT.id());
      assertEquals(Identifier.fromNamespaceAndPath(BorisLib.MOD_ID, "page_bg"), GraphicalItem.PAGE_BG.id());
      assertEquals(Identifier.fromNamespaceAndPath(BorisLib.MOD_ID, "menu_bottom_right_inverted"), GraphicalItem.MENU_BOTTOM_RIGHT_INVERTED.id());
      assertEquals("graphic_id", GraphicalItem.GRAPHICS_TAG);
   }

   @Test
   void elementsKeepReplacementAndDyeability(){
      assertSame(Items.NETHER_STAR, GraphicalItem.SORT.replacement());
      assertFalse(GraphicalItem.SORT.dyeable());
      assertSame(Items.GLASS_PANE, GraphicalItem.PAGE_BG.replacement());
      assertTrue(GraphicalItem.PAGE_BG.dyeable());
      assertSame(Items.BARRIER, GraphicalItem.CANCEL.replacement());
      assertTrue(GraphicalItem.CANCEL_COLOR.dyeable());
   }

   @Test
   void everyElementIsRegistered(){
      for(GraphicalItem.GraphicElement element : BorisLib.GRAPHIC_ITEM_REGISTRY){
         assertSame(element, BorisLib.GRAPHIC_ITEM_REGISTRY.getValue(element.id()));
         assertEquals(BorisLib.MOD_ID, element.id().getNamespace());
      }
      // GraphicalItem registers 59; condition icons may add more once conditions are set up
      assertTrue(BorisLib.GRAPHIC_ITEM_REGISTRY.size() >= 59);
   }

   @Test
   void coloredItemsCoverEveryDyeColor(){
      for(DyeColor color : DyeColor.values()){
         Map<Item, Item> colored = GraphicalItem.COLORED_ITEMS.get(color);
         assertNotNull(colored, color.getSerializedName());
         assertEquals(13, colored.size(), color.getSerializedName());
         assertFalse(colored.containsValue(Items.AIR), color.getSerializedName());
      }
   }

   @Test
   void coloredItemsMapBaseItemsToTheirColoredVariant(){
      assertSame(Items.STAINED_GLASS_PANE.red(), GraphicalItem.COLORED_ITEMS.get(DyeColor.RED).get(Items.GLASS_PANE));
      assertSame(Items.DYED_TERRACOTTA.blue(), GraphicalItem.COLORED_ITEMS.get(DyeColor.BLUE).get(Items.TERRACOTTA));
      assertSame(Items.DYED_SHULKER_BOX.lime(), GraphicalItem.COLORED_ITEMS.get(DyeColor.LIME).get(Items.SHULKER_BOX));
      assertSame(Items.DYED_CANDLE.white(), GraphicalItem.COLORED_ITEMS.get(DyeColor.WHITE).get(Items.CANDLE));
      assertSame(Items.CONCRETE.black(), GraphicalItem.COLORED_ITEMS.get(DyeColor.BLACK).get(Items.CONCRETE.white()));
      // The white variant of a coloured family is its own base item
      assertSame(Items.DYE.white(), GraphicalItem.COLORED_ITEMS.get(DyeColor.WHITE).get(Items.DYE.white()));
      assertSame(Items.DYE.orange(), GraphicalItem.COLORED_ITEMS.get(DyeColor.ORANGE).get(Items.DYE.white()));
   }

   @Test
   void itemsWithoutColoredVariantsAreAbsent(){
      assertNull(GraphicalItem.COLORED_ITEMS.get(DyeColor.RED).get(Items.SPECTRAL_ARROW));
      assertNull(GraphicalItem.COLORED_ITEMS.get(DyeColor.RED).get(Items.BARRIER));
   }
}
