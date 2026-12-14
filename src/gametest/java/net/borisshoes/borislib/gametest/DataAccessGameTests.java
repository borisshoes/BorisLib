package net.borisshoes.borislib.gametest;

import net.borisshoes.borislib.BorisLib;
import net.borisshoes.borislib.datastorage.DataAccess;
import net.borisshoes.borislib.datastorage.DataBackups;
import net.borisshoes.borislib.datastorage.DataKey;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import static net.borisshoes.borislib.gametest.BorisLibGameTests.GLOBAL_COUNTER;
import static net.borisshoes.borislib.gametest.BorisLibGameTests.MOD_ID;
import static net.borisshoes.borislib.gametest.BorisLibGameTests.PLAYER_COUNTER;
import static net.borisshoes.borislib.gametest.BorisLibGameTests.WORLD_COUNTER;

public class DataAccessGameTests {

   private static int randomValue(){
      return ThreadLocalRandom.current().nextInt(1, Integer.MAX_VALUE);
   }

   private static Path playerFile(MinecraftServer server, UUID uuid){
      return server.getWorldPath(LevelResource.ROOT).resolve("players").resolve(BorisLib.MOD_ID).resolve(uuid + ".dat");
   }

   private static CompoundTag readPlayerFile(GameTestHelper helper, UUID uuid){
      Path file = playerFile(helper.getLevel().getServer(), uuid);
      helper.assertTrue(Files.exists(file), "player data file exists at " + file);
      try{
         return NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
      }catch(Exception e){
         throw helper.assertionException("Could not read player data file %s: %s", file, e.getMessage());
      }
   }

   private static void writePlayerFile(GameTestHelper helper, UUID uuid, CompoundTag root){
      Path file = playerFile(helper.getLevel().getServer(), uuid);
      try{
         Files.createDirectories(file.getParent());
         NbtIo.writeCompressed(root, file);
      }catch(Exception e){
         throw helper.assertionException("Could not write player data file %s: %s", file, e.getMessage());
      }
   }

   private static CompoundTag counterTag(int value){
      CompoundTag tag = new CompoundTag();
      tag.putInt("value", value);
      return tag;
   }

   private static CompoundTag namespaced(String modId, String key, CompoundTag tag){
      CompoundTag inner = new CompoundTag();
      inner.put(key, tag);
      CompoundTag root = new CompoundTag();
      root.put(modId, inner);
      return root;
   }

   private static int storedValue(CompoundTag root, DataKey<?> key){
      return root.getCompoundOrEmpty(key.modId()).getCompoundOrEmpty(key.key()).getIntOr("value", -1);
   }

   @GameTest(maxTicks = 100)
   public void globalDataSurvivesASaveAsTheSameObject(GameTestHelper helper){
      MinecraftServer server = helper.getLevel().getServer();
      int value = randomValue();
      CounterData data = DataAccess.getGlobal(GLOBAL_COUNTER);
      data.value = value;

      server.saveEverything(true, false, false);

      helper.assertTrue(DataAccess.getGlobal(GLOBAL_COUNTER) == data, "global data is the same live object after a save");
      helper.assertValueEqual(data.value, value, "global value after a save");
      // The pre-save hook writes the global backup from the live state on the backup thread
      helper.succeedWhen(() -> {
         CompoundTag backup = DataBackups.read(DataBackups.globalName());
         helper.assertTrue(backup != null, "global backup written");
         helper.assertValueEqual(storedValue(backup, GLOBAL_COUNTER), value, "value in the global backup");
      });
   }

   @GameTest(maxTicks = 100)
   public void worldDataIsPerDimensionAndSurvivesASave(GameTestHelper helper){
      MinecraftServer server = helper.getLevel().getServer();
      int overworldValue = randomValue();
      CounterData overworld = DataAccess.getWorld(Level.OVERWORLD, WORLD_COUNTER);
      overworld.value = overworldValue;
      ServerLevel nether = server.getLevel(Level.NETHER);
      CounterData netherData = nether == null ? null : DataAccess.getWorld(Level.NETHER, WORLD_COUNTER);
      if(netherData != null){
         helper.assertTrue(netherData != overworld, "each dimension has its own world data object");
         netherData.value = overworldValue - 1;
      }

      server.saveEverything(true, false, false);

      helper.assertTrue(DataAccess.getWorld(Level.OVERWORLD, WORLD_COUNTER) == overworld, "world data is the same live object after a save");
      helper.assertValueEqual(overworld.value, overworldValue, "overworld value after a save");
      if(netherData != null){
         helper.assertTrue(DataAccess.getWorld(Level.NETHER, WORLD_COUNTER) == netherData, "nether data is the same live object after a save");
         helper.assertValueEqual(netherData.value, overworldValue - 1, "nether value after a save");
      }
      helper.succeedWhen(() -> {
         CompoundTag backup = DataBackups.read(DataBackups.worldName(Level.OVERWORLD));
         helper.assertTrue(backup != null, "overworld backup written");
         helper.assertValueEqual(storedValue(backup, WORLD_COUNTER), overworldValue, "value in the overworld backup");
      });
   }

   @GameTest
   public void playerDataIsWrittenByTheServerSave(GameTestHelper helper){
      MinecraftServer server = helper.getLevel().getServer();
      UUID uuid = UUID.randomUUID();
      int value = randomValue();

      helper.assertTrue(!DataAccess.hasPlayerData(uuid, PLAYER_COUNTER), "unknown player has no data");
      helper.assertTrue(!DataAccess.hasPlayerData(uuid, PLAYER_COUNTER), "checking does not create data");
      CounterData data = DataAccess.getPlayer(uuid, PLAYER_COUNTER);
      data.value = value;
      helper.assertTrue(DataAccess.hasPlayerData(uuid, PLAYER_COUNTER), "data exists once read");

      // getPlayer marks the player dirty, so the server save writes the offline player's file
      server.saveEverything(true, false, false);

      helper.assertValueEqual(storedValue(readPlayerFile(helper, uuid), PLAYER_COUNTER), value, "value in the player file");
      helper.assertTrue(DataAccess.getPlayer(uuid, PLAYER_COUNTER) == data, "player data is the same live object after a save");
      helper.assertTrue(DataAccess.knownPlayerUuids().contains(uuid), "saved player is known");
      helper.succeed();
   }

   @GameTest
   public void savePlayerNowWritesImmediately(GameTestHelper helper){
      UUID uuid = UUID.randomUUID();
      int value = randomValue();
      CounterData data = DataAccess.getPlayer(uuid, PLAYER_COUNTER);
      data.value = value;

      DataAccess.savePlayerNow(uuid);

      helper.assertValueEqual(storedValue(readPlayerFile(helper, uuid), PLAYER_COUNTER), value, "value in the player file");
      helper.assertTrue(DataAccess.getPlayer(uuid, PLAYER_COUNTER) == data, "player data is the same live object after saving");
      helper.succeed();
   }

   @GameTest
   public void storedPlayerDataIsDecodedOnFirstAccess(GameTestHelper helper){
      UUID uuid = UUID.randomUUID();
      int value = randomValue();
      writePlayerFile(helper, uuid, namespaced(MOD_ID, PLAYER_COUNTER.key(), counterTag(value)));

      helper.assertTrue(DataAccess.hasPlayerData(uuid, PLAYER_COUNTER), "stored data is found");
      helper.assertValueEqual(DataAccess.getPlayer(uuid, PLAYER_COUNTER).value, value, "decoded value");
      helper.succeed();
   }

   @GameTest
   public void dataOfRemovedModsIsPassedThrough(GameTestHelper helper){
      UUID uuid = UUID.randomUUID();
      CompoundTag foreign = new CompoundTag();
      foreign.putString("note", "owned by a mod that is no longer installed");
      writePlayerFile(helper, uuid, namespaced("removed_mod", "thing", foreign));

      CounterData data = DataAccess.getPlayer(uuid, PLAYER_COUNTER);
      data.value = randomValue();
      DataAccess.savePlayerNow(uuid);

      CompoundTag saved = readPlayerFile(helper, uuid);
      helper.assertValueEqual(saved.getCompoundOrEmpty("removed_mod").getCompoundOrEmpty("thing"), foreign, "foreign data after a save");
      helper.assertValueEqual(storedValue(saved, PLAYER_COUNTER), data.value, "own data after a save");
      helper.succeed();
   }

   @GameTest
   public void undecodableDataIsStashedAndReplacedByTheDefault(GameTestHelper helper){
      UUID uuid = UUID.randomUUID();
      CompoundTag broken = counterTag(1234);
      broken.putBoolean(CounterData.EXPLODE, true);
      writePlayerFile(helper, uuid, namespaced(MOD_ID, PLAYER_COUNTER.key(), broken));

      CounterData data = DataAccess.getPlayer(uuid, PLAYER_COUNTER);
      helper.assertValueEqual(data.value, 0, "undecodable data falls back to the default");
      data.value = 5;
      DataAccess.savePlayerNow(uuid);

      CompoundTag saved = readPlayerFile(helper, uuid).getCompoundOrEmpty(MOD_ID);
      helper.assertValueEqual(saved.getCompoundOrEmpty(PLAYER_COUNTER.key() + DataKey.UNDECODABLE_SUFFIX), broken, "original bytes kept under the undecodable key");
      helper.assertValueEqual(saved.getCompoundOrEmpty(PLAYER_COUNTER.key()).getIntOr("value", -1), 5, "replacement value saved under the key");
      helper.succeed();
   }

   @GameTest
   public void keyThatFailsToEncodeKeepsItsLastSavedBytes(GameTestHelper helper){
      UUID uuid = UUID.randomUUID();
      writePlayerFile(helper, uuid, namespaced(MOD_ID, PLAYER_COUNTER.key(), counterTag(42)));

      CounterData data = DataAccess.getPlayer(uuid, PLAYER_COUNTER);
      helper.assertValueEqual(data.value, 42, "decoded value");
      data.value = 99;
      data.failWrite = true;
      DataAccess.savePlayerNow(uuid);
      helper.assertValueEqual(storedValue(readPlayerFile(helper, uuid), PLAYER_COUNTER), 42, "value on disk after a failed encode");

      data.failWrite = false;
      DataAccess.savePlayerNow(uuid);
      helper.assertValueEqual(storedValue(readPlayerFile(helper, uuid), PLAYER_COUNTER), 99, "value on disk once encoding works again");
      helper.succeed();
   }
}
