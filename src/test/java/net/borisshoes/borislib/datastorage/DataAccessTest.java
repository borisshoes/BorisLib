package net.borisshoes.borislib.datastorage;

import net.minecraft.world.level.Level;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class DataAccessTest {
   private static final DataKey<TestData> GLOBAL = DataKey.ofGlobal(TestData.uniqueId("access"), TestData::new);
   private static final DataKey<TestData> WORLD = DataKey.ofWorld(TestData.uniqueId("access"), w -> new TestData());
   private static final DataKey<TestData> PLAYER = DataKey.ofPlayer(TestData.uniqueId("access"), u -> new TestData());

   @BeforeAll
   static void bootstrap(){
      TestServer.bootstrap();
   }

   @AfterEach
   void tearDown(){
      TestServer.uninstall();
   }

   private static void assertRejected(Executable call){
      assertThrows(IllegalStateException.class, call);
   }

   private static void assertEveryAccessorIsRejected(){
      UUID uuid = UUID.randomUUID();
      assertRejected(() -> DataAccess.getGlobal(GLOBAL));
      assertRejected(() -> DataAccess.setGlobal(GLOBAL, new TestData()));
      assertRejected(() -> DataAccess.getWorld(Level.OVERWORLD, WORLD));
      assertRejected(() -> DataAccess.setWorld(null, WORLD, new TestData()));
      assertRejected(() -> DataAccess.getPlayer(uuid, PLAYER));
      assertRejected(() -> DataAccess.setPlayer(uuid, PLAYER, new TestData()));
      assertRejected(() -> DataAccess.hasPlayerData(uuid, PLAYER));
      assertRejected(() -> DataAccess.markPlayerDirty(uuid));
      assertRejected(() -> DataAccess.markGlobalDirty());
      assertRejected(() -> DataAccess.markWorldDirty(Level.OVERWORLD));
      assertRejected(() -> DataAccess.savePlayerNow(uuid));
      assertRejected(() -> DataAccess.savePlayerKeyNow(uuid, PLAYER));
      assertRejected(() -> DataAccess.allPlayerDataFor(PLAYER));
      assertRejected(() -> DataAccess.snapshotAllPlayerData(PLAYER));
      assertRejected(DataAccess::knownPlayerUuids);
   }

   @Test
   void accessWithoutAServerIsRejected(){
      assertEveryAccessorIsRejected();
   }

   @Test
   void accessWithAServerButNoOpenStoreIsRejected(){
      TestServer.install();
      assertEveryAccessorIsRejected();
   }

   @Test
   void accessAfterTheServerStoppedSaysSo(){
      DataAccess.onServerStop(null);
      IllegalStateException e = assertThrows(IllegalStateException.class, () -> DataAccess.getPlayer(UUID.randomUUID(), PLAYER));
      assertTrue(e.getMessage().contains("after the server stopped"), e.getMessage());
   }

   @Test
   void saveHooksWithoutAnOpenStoreDoNotThrow(){
      DataAccess.onServerStop(null);
      assertDoesNotThrow(() -> DataAccess.onServerSave(null, false, false));
      // The stand-in server has no levels; the pre-save hook logs instead of throwing into vanilla's save
      assertDoesNotThrow(() -> DataAccess.onServerPreSave(TestServer.install(), false, false));
   }
}
