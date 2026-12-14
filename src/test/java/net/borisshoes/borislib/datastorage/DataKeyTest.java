package net.borisshoes.borislib.datastorage;

import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class DataKeyTest {
   private static final Identifier ID = Identifier.fromNamespaceAndPath("mymod", "economy");

   @BeforeAll
   static void bootstrap(){
      TestServer.bootstrap();
   }

   @Test
   void factoriesSetOnlyTheirScope(){
      DataKey<TestData> global = DataKey.ofGlobal(ID, TestData::new);
      assertEquals(DataKey.StorageScope.GLOBAL, global.scope());
      assertNotNull(global.globalDef());
      assertNull(global.worldDef());
      assertNull(global.playerDef());

      DataKey<TestData> world = DataKey.ofWorld(ID, w -> new TestData());
      assertEquals(DataKey.StorageScope.WORLD, world.scope());
      assertNull(world.globalDef());
      assertNotNull(world.worldDef());
      assertNull(world.playerDef());

      DataKey<TestData> player = DataKey.ofPlayer(ID, u -> new TestData());
      assertEquals(DataKey.StorageScope.PLAYER, player.scope());
      assertNull(player.globalDef());
      assertNull(player.worldDef());
      assertNotNull(player.playerDef());
   }

   @Test
   void modIdAndKeyAreTheOnDiskNamespaceAndPath(){
      DataKey<TestData> key = DataKey.ofGlobal(Identifier.fromNamespaceAndPath("mymod", "nested/stats"), TestData::new);
      assertEquals("mymod", key.modId());
      assertEquals("nested/stats", key.key());
   }

   @Test
   void rejectsMissingOrExtraFactories(){
      assertThrows(NullPointerException.class, () -> new DataKey<TestData>(null, DataKey.StorageScope.GLOBAL, TestData::new, null, null));
      assertThrows(NullPointerException.class, () -> new DataKey<TestData>(ID, null, TestData::new, null, null));
      assertThrows(NullPointerException.class, () -> new DataKey<TestData>(ID, DataKey.StorageScope.GLOBAL, null, null, null));
      assertThrows(NullPointerException.class, () -> new DataKey<TestData>(ID, DataKey.StorageScope.WORLD, TestData::new, null, null));
      assertThrows(NullPointerException.class, () -> new DataKey<TestData>(ID, DataKey.StorageScope.PLAYER, null, w -> new TestData(), null));
      assertThrows(IllegalArgumentException.class, () -> new DataKey<TestData>(ID, DataKey.StorageScope.GLOBAL, TestData::new, w -> new TestData(), null));
      assertThrows(IllegalArgumentException.class, () -> new DataKey<TestData>(ID, DataKey.StorageScope.WORLD, null, w -> new TestData(), u -> new TestData()));
      assertThrows(IllegalArgumentException.class, () -> new DataKey<TestData>(ID, DataKey.StorageScope.PLAYER, TestData::new, null, u -> new TestData()));
   }

   @Test
   void defaultFactoriesReceiveTheirContext(){
      UUID uuid = UUID.randomUUID();
      DataKey<TestData> player = DataKey.ofPlayer(ID, u -> new TestData(0, u.toString()));
      assertEquals(uuid.toString(), player.makeDefaultPlayer(uuid).name);

      DataKey<TestData> world = DataKey.ofWorld(ID, w -> new TestData(0, w.identifier().toString()));
      assertEquals("minecraft:the_nether", world.makeDefaultWorld(Level.NETHER).name);

      DataKey<TestData> global = DataKey.ofGlobal(ID, () -> new TestData(7, "global"));
      assertEquals(7, global.makeDefaultGlobal().value);
      // Every call is a fresh object
      assertNotSame(global.makeDefaultGlobal(), global.makeDefaultGlobal());
   }

   @Test
   void undecodableSuffixCannotCollideWithARealKey(){
      // Pinned: the suffix is part of the on-disk format
      assertEquals("$undecodable", DataKey.UNDECODABLE_SUFFIX);
      assertNull(Identifier.tryBuild("mymod", "economy" + DataKey.UNDECODABLE_SUFFIX));
      assertThrows(Exception.class, () -> Identifier.parse("mymod:economy" + DataKey.UNDECODABLE_SUFFIX));
   }
}
