package net.borisshoes.borislib.utils;

import net.borisshoes.borislib.TestBootstrap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ItemModDataHandlerTest {
   private final ItemModDataHandler data = new ItemModDataHandler("testmod");

   @BeforeAll
   static void bootstrap(){
      // Item stacks need their default components bound
      TestBootstrap.init();
   }

   private static ItemStack stack(){
      return new ItemStack(Items.STICK);
   }

   @Test
   void missingPropertiesReturnDefaults(){
      ItemStack stack = stack();
      assertEquals(0, data.getIntProperty(stack, "x"));
      assertEquals("", data.getStringProperty(stack, "x"));
      assertFalse(data.getBooleanProperty(stack, "x"));
      assertEquals(0.0, data.getDoubleProperty(stack, "x"));
      assertEquals(0.0f, data.getFloatProperty(stack, "x"));
      assertEquals(0L, data.getLongProperty(stack, "x"));
      assertTrue(data.getListProperty(stack, "x").isEmpty());
      assertTrue(data.getCompoundProperty(stack, "x").isEmpty());
      assertTrue(data.getDataTag(stack).isEmpty());
      assertFalse(data.hasProperty(stack, "x"));
   }

   @Test
   void nullStackReturnsDefaults(){
      assertEquals(0, data.getIntProperty(null, "x"));
      assertEquals("", data.getStringProperty(null, "x"));
      assertFalse(data.getBooleanProperty(null, "x"));
      assertEquals(0.0, data.getDoubleProperty(null, "x"));
      assertEquals(0.0f, data.getFloatProperty(null, "x"));
      assertEquals(0L, data.getLongProperty(null, "x"));
      assertTrue(data.getListProperty(null, "x").isEmpty());
      assertTrue(data.getCompoundProperty(null, "x").isEmpty());
      assertTrue(data.getDataTag(null).isEmpty());
      assertFalse(data.hasProperty(null, "x"));
   }

   @Test
   void primitivePropertiesRoundTrip(){
      ItemStack stack = stack();
      data.putProperty(stack, "int", 42);
      data.putProperty(stack, "negative", -7);
      data.putProperty(stack, "bool", true);
      data.putProperty(stack, "double", 2.5);
      data.putProperty(stack, "float", 1.25f);
      data.putProperty(stack, "string", "hello");
      data.putProperty(stack, "long", LongTag.valueOf(9_000_000_000L));
      assertEquals(42, data.getIntProperty(stack, "int"));
      assertEquals(-7, data.getIntProperty(stack, "negative"));
      assertTrue(data.getBooleanProperty(stack, "bool"));
      assertEquals(2.5, data.getDoubleProperty(stack, "double"));
      assertEquals(1.25f, data.getFloatProperty(stack, "float"));
      assertEquals("hello", data.getStringProperty(stack, "string"));
      assertEquals(9_000_000_000L, data.getLongProperty(stack, "long"));
   }

   @Test
   void falseBooleanIsStoredButReadsFalse(){
      ItemStack stack = stack();
      data.putProperty(stack, "flag", false);
      assertTrue(data.hasProperty(stack, "flag"));
      assertFalse(data.getBooleanProperty(stack, "flag"));
   }

   @Test
   void putOverwritesExistingValues(){
      ItemStack stack = stack();
      data.putProperty(stack, "charges", 100);
      data.putProperty(stack, "charges", 5);
      assertEquals(5, data.getIntProperty(stack, "charges"));
   }

   @Test
   void mismatchedTypesReturnDefaults(){
      ItemStack stack = stack();
      data.putProperty(stack, "text", "not a number");
      data.putProperty(stack, "number", 3);
      assertEquals(0, data.getIntProperty(stack, "text"));
      assertEquals("", data.getStringProperty(stack, "number"));
      assertTrue(data.getListProperty(stack, "number").isEmpty());
      assertTrue(data.getCompoundProperty(stack, "text").isEmpty());
   }

   @Test
   void numericPropertiesWidenAcrossTypes(){
      ItemStack stack = stack();
      data.putProperty(stack, "number", 3);
      assertEquals(3.0, data.getDoubleProperty(stack, "number"));
      assertEquals(3L, data.getLongProperty(stack, "number"));
   }

   @Test
   void listAndCompoundPropertiesRoundTrip(){
      ItemStack stack = stack();
      ListTag list = new ListTag();
      list.add(IntTag.valueOf(1));
      list.add(IntTag.valueOf(2));
      CompoundTag compound = new CompoundTag();
      compound.putString("owner", "Steve");
      data.putProperty(stack, "list", list);
      data.putProperty(stack, "compound", compound);
      assertEquals(list, data.getListProperty(stack, "list"));
      assertEquals(compound, data.getCompoundProperty(stack, "compound"));
   }

   @Test
   void returnedTagsAreCopies(){
      ItemStack stack = stack();
      ListTag list = new ListTag();
      list.add(StringTag.valueOf("a"));
      CompoundTag compound = new CompoundTag();
      compound.putInt("x", 1);
      data.putProperty(stack, "list", list);
      data.putProperty(stack, "compound", compound);
      data.putProperty(stack, "value", 1);
      data.getListProperty(stack, "list").add(StringTag.valueOf("b"));
      data.getCompoundProperty(stack, "compound").putInt("x", 2);
      data.getDataTag(stack).putInt("value", 2);
      assertEquals(1, data.getListProperty(stack, "list").size());
      assertEquals(1, data.getCompoundProperty(stack, "compound").getIntOr("x", 0));
      assertEquals(1, data.getIntProperty(stack, "value"));
   }

   @Test
   void storedTagIsNotTheCallersInstance(){
      ItemStack stack = stack();
      CompoundTag compound = new CompoundTag();
      compound.putInt("x", 1);
      data.putProperty(stack, "compound", compound);
      compound.putInt("x", 2);
      assertEquals(1, data.getCompoundProperty(stack, "compound").getIntOr("x", 0));
   }

   @Test
   void dataIsStoredUnderTheModKey(){
      ItemStack stack = stack();
      data.putProperty(stack, "charges", 3);
      CompoundTag root = stack.get(DataComponents.CUSTOM_DATA).copyTag();
      assertEquals(3, root.getCompoundOrEmpty("testmod").getIntOr("charges", 0));
      assertEquals(3, data.getDataTag(stack).getIntOr("charges", 0));
   }

   @Test
   void handlersWithDifferentKeysAreIsolated(){
      ItemModDataHandler other = new ItemModDataHandler("othermod");
      ItemStack stack = stack();
      data.putProperty(stack, "value", 1);
      other.putProperty(stack, "value", 2);
      assertEquals(1, data.getIntProperty(stack, "value"));
      assertEquals(2, other.getIntProperty(stack, "value"));
      data.removeProperty(stack, "value");
      assertFalse(data.hasProperty(stack, "value"));
      assertEquals(2, other.getIntProperty(stack, "value"));
   }

   @Test
   void putKeepsForeignCustomData(){
      ItemStack stack = stack();
      CompoundTag foreign = new CompoundTag();
      foreign.putString("someone_else", "keep me");
      CustomData.set(DataComponents.CUSTOM_DATA, stack, foreign);
      data.putProperty(stack, "value", 1);
      CompoundTag root = stack.get(DataComponents.CUSTOM_DATA).copyTag();
      assertEquals("keep me", root.getStringOr("someone_else", ""));
      data.removeProperty(stack, "value");
      root = stack.get(DataComponents.CUSTOM_DATA).copyTag();
      assertEquals("keep me", root.getStringOr("someone_else", ""));
      assertFalse(root.contains("testmod"));
   }

   @Test
   void removePropertyReportsWhetherItExisted(){
      ItemStack stack = stack();
      assertFalse(data.removeProperty(stack, "missing"));
      data.putProperty(stack, "a", 1);
      data.putProperty(stack, "b", 2);
      assertTrue(data.removeProperty(stack, "a"));
      assertFalse(data.hasProperty(stack, "a"));
      assertTrue(data.hasProperty(stack, "b"));
      assertFalse(data.removeProperty(stack, "a"));
   }

   @Test
   void removingTheLastPropertyClearsTheComponent(){
      ItemStack stack = stack();
      data.putProperty(stack, "only", 1);
      assertTrue(stack.has(DataComponents.CUSTOM_DATA));
      data.removeProperty(stack, "only");
      assertFalse(stack.has(DataComponents.CUSTOM_DATA));
      assertTrue(data.getDataTag(stack).isEmpty());
   }

   @Test
   void copiedStacksDoNotShareData(){
      ItemStack original = stack();
      data.putProperty(original, "value", 1);
      ItemStack copy = original.copy();
      data.putProperty(copy, "value", 2);
      data.putProperty(copy, "extra", true);
      assertEquals(1, data.getIntProperty(original, "value"));
      assertFalse(data.hasProperty(original, "extra"));
      assertEquals(2, data.getIntProperty(copy, "value"));
   }

   @Test
   void stacksWithSameDataAreEqual(){
      ItemStack a = stack();
      ItemStack b = stack();
      data.putProperty(a, "value", 1);
      data.putProperty(b, "value", 1);
      assertTrue(ItemStack.isSameItemSameComponents(a, b));
      data.putProperty(b, "value", 2);
      assertFalse(ItemStack.isSameItemSameComponents(a, b));
   }
}
