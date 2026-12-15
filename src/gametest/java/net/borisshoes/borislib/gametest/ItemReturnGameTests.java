package net.borisshoes.borislib.gametest;

import net.borisshoes.borislib.BorisLib;
import net.borisshoes.borislib.callbacks.ItemReturnTimerCallback;
import net.borisshoes.borislib.callbacks.PendingItemReturns;
import net.borisshoes.borislib.datastorage.DataAccess;
import net.borisshoes.borislib.utils.MinecraftUtils;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.LevelResource;

import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

public class ItemReturnGameTests {

   // The only mock player that is in the player list with a connection, which item delivery needs
   @SuppressWarnings("removal")
   private static ServerPlayer onlinePlayer(GameTestHelper helper){
      return helper.makeMockServerPlayerInLevel();
   }
   
   private static PendingItemReturns pending(UUID uuid){
      return DataAccess.getPlayer(uuid, PendingItemReturns.KEY);
   }

   @GameTest(maxTicks = 40)
   public void timerReturnsTheItemToThePreferredSlot(GameTestHelper helper){
      ServerPlayer player = onlinePlayer(helper);
      ItemStack stack = new ItemStack(Items.DIAMOND, 5);
      BorisLib.addTickTimerCallback(new ItemReturnTimerCallback(stack, player, 2, 7));

      helper.runAfterDelay(1, () -> helper.assertTrue(player.getInventory().getItem(7).isEmpty(), "nothing returned before the delay"));
      helper.succeedWhen(() -> {
         ItemStack inSlot = player.getInventory().getItem(7);
         helper.assertTrue(inSlot.is(Items.DIAMOND) && inSlot.getCount() == 5, "returned stack in the preferred slot, got " + inSlot);
         helper.assertTrue(stack.isEmpty(), "the timer's stack is emptied once handed over");
         helper.assertTrue(pending(player.getUUID()).isEmpty(), "nothing left owed");
      });
   }

   @GameTest(maxTicks = 80)
   public void fullInventoryKeepsTheItemOwedUntilThereIsRoom(GameTestHelper helper){
      ServerPlayer player = onlinePlayer(helper);
      // The mock player joins in creative, where a full inventory voids added items instead of refusing them
      player.setGameMode(GameType.SURVIVAL);
      helper.assertTrue(!player.hasInfiniteMaterials(), "mock player switched to survival");
      Inventory inv = player.getInventory();
      for(int i = 0; i < Inventory.INVENTORY_SIZE; i++){
         inv.setItem(i, new ItemStack(Items.STONE, 64));
      }

      ItemStack owed = new ItemStack(Items.DIAMOND, 70);
      PendingItemReturns.queue(player.getUUID(), owed, -1);
      helper.assertValueEqual(owed.getCount(), 70, "queued stack is not modified");
      List<ItemStack> items = pending(player.getUUID()).getItems();
      helper.assertValueEqual(items.size(), 2, "owed stack split into max-size stacks");
      helper.assertValueEqual(items.get(0).getCount() + items.get(1).getCount(), 70, "owed item count");
      helper.assertValueEqual(inv.countItem(Items.DIAMOND), 0, "nothing handed over to a full inventory");

      inv.setItem(3, ItemStack.EMPTY);
      inv.setItem(4, ItemStack.EMPTY);
      helper.succeedWhen(() -> {
         helper.assertValueEqual(inv.countItem(Items.DIAMOND), 70, "diamonds delivered once there is room");
         helper.assertTrue(pending(player.getUUID()).isEmpty(), "nothing left owed");
      });
   }

   private static void fillWithStone(Inventory inv){
      for(int i = 0; i < Inventory.INVENTORY_SIZE; i++){
         inv.setItem(i, new ItemStack(Items.STONE, 64));
      }
   }

   @GameTest(maxTicks = 80)
   public void creativePlayerKeepsWhatDoesNotFitOwed(GameTestHelper helper){
      ServerPlayer player = onlinePlayer(helper);
      helper.assertTrue(player.hasInfiniteMaterials(), "mock player joins in creative");
      Inventory inv = player.getInventory();
      fillWithStone(inv);
      inv.setItem(5, new ItemStack(Items.DIAMOND, 54));

      // Room for 10 more diamonds; Inventory.add would void the other 60
      PendingItemReturns.queue(player.getUUID(), new ItemStack(Items.DIAMOND, 70), -1);
      helper.assertValueEqual(inv.countItem(Items.DIAMOND), 64, "only what fits is handed over");
      List<ItemStack> items = pending(player.getUUID()).getItems();
      helper.assertValueEqual(items.stream().mapToInt(ItemStack::getCount).sum(), 60, "the rest stays owed");

      inv.setItem(3, ItemStack.EMPTY);
      helper.succeedWhen(() -> {
         helper.assertValueEqual(inv.countItem(Items.DIAMOND), 124, "the rest is delivered once there is room");
         helper.assertTrue(pending(player.getUUID()).isEmpty(), "nothing left owed");
      });
   }

   @GameTest(maxTicks = 700)
   public void creativePlayerWithFullInventoryIsNeverDroppedItems(GameTestHelper helper){
      ServerPlayer player = onlinePlayer(helper);
      Inventory inv = player.getInventory();
      fillWithStone(inv);
      PendingItemReturns.queue(player.getUUID(), new ItemStack(Items.DIAMOND, 5), -1);

      // Past the 30 failed attempts after which a survival player's items are dropped
      helper.runAfterDelay(30 * PendingItemReturns.RETRY_INTERVAL + 40, () -> {
         helper.assertValueEqual(pending(player.getUUID()).getItems().size(), 1, "the diamonds are still owed");
         helper.assertTrue(helper.getLevel().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(8)).isEmpty(), "nothing was dropped");
         helper.succeed();
      });
   }

   @GameTest
   public void insertIntoInventoryLeavesTheRestInTheStack(GameTestHelper helper){
      ServerPlayer player = onlinePlayer(helper);
      Inventory inv = player.getInventory();
      fillWithStone(inv);
      inv.setItem(8, new ItemStack(Items.DIAMOND, 60));
      inv.setItem(20, ItemStack.EMPTY);

      ItemStack stack = new ItemStack(Items.DIAMOND, 100);
      helper.assertTrue(MinecraftUtils.insertIntoInventory(inv, stack, 20), "something was inserted");
      helper.assertValueEqual(inv.getItem(20).getCount(), 64, "the preferred slot is filled first");
      helper.assertValueEqual(inv.getItem(8).getCount(), 64, "then matching stacks");
      helper.assertValueEqual(stack.getCount(), 32, "the rest is left in the stack");
      helper.assertTrue(!MinecraftUtils.insertIntoInventory(inv, stack, -1), "nothing fits a full inventory");
      helper.assertValueEqual(stack.getCount(), 32, "and nothing is voided");
      helper.succeed();
   }

   @GameTest(maxTicks = 40)
   public void returnItemsOwesACreativePlayerTheOverflow(GameTestHelper helper){
      ServerPlayer player = onlinePlayer(helper);
      Inventory inv = player.getInventory();
      fillWithStone(inv);
      inv.setItem(0, ItemStack.EMPTY);

      MinecraftUtils.giveStacks(player, new ItemStack(Items.DIAMOND, 64), new ItemStack(Items.EMERALD, 3));
      helper.assertValueEqual(inv.countItem(Items.DIAMOND), 64, "the diamonds fill the free slot");
      List<ItemStack> owed = pending(player.getUUID()).getItems();
      helper.assertTrue(owed.size() == 1 && owed.getFirst().is(Items.EMERALD) && owed.getFirst().getCount() == 3, "the emeralds are owed, got " + owed);
      helper.assertTrue(helper.getLevel().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(8), e -> !e.getItem().is(Items.DIAMOND)).isEmpty(), "the emeralds were not dropped");
      helper.succeed();
   }

   @GameTest
   public void itemsOwedToOfflinePlayersAreSaved(GameTestHelper helper){
      UUID uuid = UUID.randomUUID();
      PendingItemReturns.queue(uuid, new ItemStack(Items.EMERALD, 3), 2);
      helper.assertValueEqual(pending(uuid).getItems().size(), 1, "owed stacks");

      DataAccess.savePlayerNow(uuid);

      Path file = helper.getLevel().getServer().getWorldPath(LevelResource.ROOT).resolve("players").resolve(BorisLib.MOD_ID).resolve(uuid + ".dat");
      CompoundTag root;
      try{
         root = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
      }catch(Exception e){
         throw helper.assertionException("Could not read player data file %s: %s", file, e.getMessage());
      }
      CompoundTag saved = root.getCompoundOrEmpty(BorisLib.MOD_ID).getCompoundOrEmpty(PendingItemReturns.KEY.key());
      helper.assertValueEqual(saved.getListOrEmpty("items").size(), 1, "owed stacks in the player file");
      helper.succeed();
   }
}
