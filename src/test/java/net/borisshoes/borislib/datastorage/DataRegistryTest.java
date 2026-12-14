package net.borisshoes.borislib.datastorage;

import net.borisshoes.borislib.BorisLib;
import net.borisshoes.borislib.callbacks.PendingItemReturns;
import net.borisshoes.borislib.sequences.PlayerSnapshot;
import net.borisshoes.borislib.sequences.TrackedCameraEntities;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DataRegistryTest {

   @BeforeAll
   static void bootstrap(){
      TestServer.bootstrap();
   }

   @Test
   void registerReturnsTheSameKeyAndLooksItUp(){
      Identifier id = TestData.uniqueId("registry");
      DataKey<TestData> key = DataKey.ofGlobal(id, TestData::new);
      assertSame(key, DataRegistry.register(key));
      assertSame(key, DataRegistry.get(id.getNamespace(), id.getPath(), DataKey.StorageScope.GLOBAL));
      assertSame(key, DataRegistry.get(id, DataKey.StorageScope.GLOBAL));
   }

   @Test
   void unknownKeysAreNull(){
      Identifier id = TestData.uniqueId("missing");
      assertNull(DataRegistry.get(id, DataKey.StorageScope.GLOBAL));
      assertNull(DataRegistry.get(id.getNamespace(), id.getPath(), DataKey.StorageScope.PLAYER));
   }

   @Test
   void sameIdMayBeRegisteredOncePerScope(){
      Identifier id = TestData.uniqueId("scoped");
      DataKey<TestData> global = DataRegistry.register(DataKey.ofGlobal(id, TestData::new));
      DataKey<TestData> world = DataRegistry.register(DataKey.ofWorld(id, w -> new TestData()));
      DataKey<TestData> player = DataRegistry.register(DataKey.ofPlayer(id, u -> new TestData()));
      assertSame(global, DataRegistry.get(id, DataKey.StorageScope.GLOBAL));
      assertSame(world, DataRegistry.get(id, DataKey.StorageScope.WORLD));
      assertSame(player, DataRegistry.get(id, DataKey.StorageScope.PLAYER));
   }

   @Test
   void duplicateRegistrationThrowsAndKeepsTheFirstKey(){
      Identifier id = TestData.uniqueId("duplicate");
      DataKey<TestData> first = DataRegistry.register(DataKey.ofPlayer(id, u -> new TestData()));
      assertThrows(IllegalStateException.class, () -> DataRegistry.register(DataKey.ofPlayer(id, u -> new TestData())));
      assertSame(first, DataRegistry.get(id, DataKey.StorageScope.PLAYER));
   }

   @Test
   void builtInKeysKeepTheirIds(){
      // These ids are where existing worlds keep BorisLib's own data
      assertBuiltIn(ConditionData.KEY, "borislib:condition_data", DataKey.StorageScope.GLOBAL);
      assertBuiltIn(TrackedCameraEntities.KEY, "borislib:sequence_entities", DataKey.StorageScope.GLOBAL);
      assertBuiltIn(BorisLib.PLAYER_DATA_KEY, "borislib:playerdata", DataKey.StorageScope.PLAYER);
      assertBuiltIn(BorisLib.LOGIN_CALLBACKS_KEY, "borislib:login_callbacks", DataKey.StorageScope.PLAYER);
      assertBuiltIn(PendingItemReturns.KEY, "borislib:pending_items", DataKey.StorageScope.PLAYER);
      assertBuiltIn(PlayerSnapshot.KEY, "borislib:sequence_snapshot", DataKey.StorageScope.PLAYER);
   }

   private static void assertBuiltIn(DataKey<?> key, String id, DataKey.StorageScope scope){
      assertEquals(Identifier.parse(id), key.id());
      assertEquals(scope, key.scope());
      assertSame(key, DataRegistry.get(Identifier.parse(id), scope));
   }
}
