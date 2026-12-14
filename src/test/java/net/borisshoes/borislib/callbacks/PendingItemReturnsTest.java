package net.borisshoes.borislib.callbacks;

import net.borisshoes.borislib.BorisLib;
import net.borisshoes.borislib.TestBootstrap;
import net.borisshoes.borislib.datastorage.DataKey;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.TagValueInput;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PendingItemReturnsTest {
   private static final UUID OWNER = UUID.fromString("6c5b4a39-2817-4f6e-9d4c-3b2a19087f6e");

   @BeforeAll
   static void bootstrap(){
      // Owed items are real stacks, which need their default components bound
      TestBootstrap.init();
   }

   private static CompoundTag entry(String item, int count, int slot){
      CompoundTag stack = new CompoundTag();
      stack.putString("id", item);
      stack.putInt("count", count);
      CompoundTag entry = new CompoundTag();
      entry.put("item", stack);
      entry.putInt("slot", slot);
      return entry;
   }

   private static CompoundTag stored(CompoundTag... entries){
      ListTag list = new ListTag();
      for(CompoundTag entry : entries){
         list.add(entry);
      }
      CompoundTag tag = new CompoundTag();
      tag.putString("uuid", OWNER.toString());
      tag.put("items", list);
      return tag;
   }

   private static CompoundTag write(PendingItemReturns pending){
      CompoundTag tag = new CompoundTag();
      pending.writeNbt(tag);
      return tag;
   }

   private static PendingItemReturns read(CompoundTag tag){
      PendingItemReturns pending = new PendingItemReturns(OWNER);
      pending.read(TagValueInput.create(ProblemReporter.DISCARDING, RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY), tag));
      return pending;
   }

   @Test
   void keyIsAPlayerKeyUnderItsSavedId(){
      // The id is the on-disk key, so it must never change
      assertEquals(Identifier.fromNamespaceAndPath(BorisLib.MOD_ID, "pending_items"), PendingItemReturns.KEY.id());
      assertEquals(DataKey.StorageScope.PLAYER, PendingItemReturns.KEY.scope());
   }

   @Test
   void emptyQueueWritesTheOwnerAndAnEmptyList(){
      PendingItemReturns pending = new PendingItemReturns(OWNER);
      assertTrue(pending.isEmpty());
      assertEquals(List.of(), pending.getItems());
      assertEquals(stored(), write(pending));
   }

   @Test
   void owedItemsRoundTrip(){
      CompoundTag tag = stored(entry("minecraft:diamond", 5, 3), entry("minecraft:diamond_sword", 1, -1));
      PendingItemReturns pending = read(tag);
      assertFalse(pending.isEmpty());
      List<ItemStack> items = pending.getItems();
      assertEquals(2, items.size());
      assertTrue(ItemStack.matches(new ItemStack(Items.DIAMOND, 5), items.get(0)));
      assertTrue(ItemStack.matches(new ItemStack(Items.DIAMOND_SWORD), items.get(1)));
      CompoundTag written = write(pending);
      assertEquals(tag, written);
      assertEquals(written, write(read(written)));
   }

   @Test
   void getItemsReturnsCopies(){
      PendingItemReturns pending = read(stored(entry("minecraft:diamond", 5, 3)));
      pending.getItems().get(0).setCount(1);
      assertEquals(5, pending.getItems().get(0).getCount());
   }

   @Test
   void emptyStacksAreDropped(){
      PendingItemReturns pending = read(stored(entry("minecraft:air", 1, 0), entry("minecraft:diamond", 2, 0)));
      assertEquals(1, pending.getItems().size());
   }

   @Test
   void oneUnreadableEntryDoesNotLoseTheOthers(){
      PendingItemReturns pending = read(stored(entry("minecraft:diamond", 5, 3), entry("removed_mod:gone", 1, 0), entry("minecraft:diamond", 7, -1)));
      List<ItemStack> items = pending.getItems();
      assertEquals(2, items.size());
      assertEquals(5, items.get(0).getCount());
      assertEquals(7, items.get(1).getCount());
   }

   @Test
   void entriesMissingTheirSlotOrItemAreSkipped(){
      CompoundTag missingSlot = entry("minecraft:diamond", 1, 0);
      missingSlot.remove("slot");
      CompoundTag missingItem = entry("minecraft:diamond", 1, 0);
      missingItem.remove("item");
      PendingItemReturns pending = read(stored(missingSlot, missingItem));
      assertTrue(pending.isEmpty());
      assertTrue(write(pending).getListOrEmpty("items").isEmpty());
   }

   @Test
   void missingOrMistypedListReadsAsEmpty(){
      assertTrue(read(new CompoundTag()).isEmpty());
      CompoundTag wrongType = new CompoundTag();
      wrongType.putString("items", "nope");
      assertTrue(read(wrongType).isEmpty());
   }

   @Test
   void ownerComesFromTheConstructorNotTheFile(){
      CompoundTag tag = stored();
      tag.putString("uuid", "11111111-2222-4333-8444-555555555555");
      assertEquals(OWNER.toString(), write(read(tag)).getStringOr("uuid", null));
   }
}
