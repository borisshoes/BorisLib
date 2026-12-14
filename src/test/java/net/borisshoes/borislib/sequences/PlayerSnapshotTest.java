package net.borisshoes.borislib.sequences;

import net.borisshoes.borislib.datastorage.DataKey;
import net.minecraft.SharedConstants;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.TagValueInput;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PlayerSnapshotTest {
   private static final UUID PLAYER = UUID.fromString("0c8f1b2a-3d4e-4f50-8a6b-7c8d9e0f1a2b");

   @BeforeAll
   static void bootstrap(){
      SharedConstants.tryDetectVersion();
      Bootstrap.bootStrap();
   }

   private static CompoundTag write(PlayerSnapshot snapshot){
      CompoundTag tag = new CompoundTag();
      snapshot.writeNbt(tag);
      return tag;
   }

   private static PlayerSnapshot read(CompoundTag tag){
      PlayerSnapshot snapshot = new PlayerSnapshot(PLAYER);
      snapshot.read(TagValueInput.create(ProblemReporter.DISCARDING, RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY), tag));
      return snapshot;
   }

   @Test
   void keyIsPinned(){
      assertEquals(Identifier.fromNamespaceAndPath("borislib", "sequence_snapshot"), PlayerSnapshot.KEY.id());
      assertEquals(DataKey.StorageScope.PLAYER, PlayerSnapshot.KEY.scope());
      assertEquals(PLAYER, PlayerSnapshot.KEY.makeDefaultPlayer(PLAYER).getPlayerUUID());
   }

   @Test
   void everyFieldRoundTrips(){
      PlayerSnapshot snapshot = new PlayerSnapshot(PLAYER);
      snapshot.setActive(true);
      snapshot.setSequenceType("cutscene");
      snapshot.setGameMode(GameType.ADVENTURE);
      snapshot.setDimension("minecraft:the_nether");
      snapshot.setPosition(1.5, -60.25, 1e7);
      snapshot.setRotation(-90.5f, 45.0f);
      snapshot.setWasInvulnerable(true);
      snapshot.setWasAllowFlying(true);
      snapshot.setWasFlying(true);
      snapshot.setCameraEntityUUID("6f0e2d4c-0000-4000-8000-000000000001");

      PlayerSnapshot copy = read(write(snapshot));
      assertTrue(copy.isActive());
      assertEquals("cutscene", copy.getSequenceType());
      assertEquals(GameType.ADVENTURE, copy.getGameMode());
      assertEquals("minecraft:the_nether", copy.getDimension());
      assertEquals(1.5, copy.getX());
      assertEquals(-60.25, copy.getY());
      assertEquals(1e7, copy.getZ());
      assertEquals(-90.5f, copy.getYaw());
      assertEquals(45.0f, copy.getPitch());
      assertTrue(copy.wasInvulnerable());
      assertTrue(copy.wasAllowFlying());
      assertTrue(copy.wasFlying());
      assertEquals("6f0e2d4c-0000-4000-8000-000000000001", copy.getCameraEntityUUID());
      assertEquals(write(snapshot), write(copy));
   }

   @Test
   void writesASingleSnapV1Entry(){
      CompoundTag tag = write(new PlayerSnapshot(PLAYER));
      assertEquals(1, tag.size());
      ListTag list = tag.getListOrEmpty("snap_v1");
      assertEquals(1, list.size());
      CompoundTag data = list.getCompoundOrEmpty(0);
      assertFalse(data.getBooleanOr("active", true));
      assertEquals(GameType.SURVIVAL.getId(), data.getIntOr("gameModeId", -1));
      assertEquals("minecraft:overworld", data.getStringOr("dimension", ""));
      assertEquals(64.0, data.getDoubleOr("y", 0.0));
      assertEquals("", data.getStringOr("cameraEntityUUID", "x"));
   }

   @Test
   void missingDataLoadsTheInactiveDefaults(){
      PlayerSnapshot snapshot = read(new CompoundTag());
      assertFalse(snapshot.isActive());
      assertEquals("", snapshot.getSequenceType());
      assertEquals(GameType.SURVIVAL, snapshot.getGameMode());
      assertEquals("minecraft:overworld", snapshot.getDimension());
      assertEquals(64.0, snapshot.getY());
      assertEquals("", snapshot.getCameraEntityUUID());
   }

   @Test
   void missingFieldsInsideTheEntryFallBackIndividually(){
      CompoundTag data = new CompoundTag();
      data.putBoolean("active", true);
      data.putDouble("x", 12.0);
      ListTag list = new ListTag();
      list.add(data);
      CompoundTag tag = new CompoundTag();
      tag.put("snap_v1", list);
      PlayerSnapshot snapshot = read(tag);
      assertTrue(snapshot.isActive());
      assertEquals(12.0, snapshot.getX());
      assertEquals(64.0, snapshot.getY());
      assertEquals(GameType.SURVIVAL, snapshot.getGameMode());
   }

   @Test
   void nullCameraUuidIsWrittenAsEmpty(){
      PlayerSnapshot snapshot = new PlayerSnapshot(PLAYER);
      snapshot.setCameraEntityUUID(null);
      assertEquals("", read(write(snapshot)).getCameraEntityUUID());
   }

   @Test
   void settersMarkDirty(){
      PlayerSnapshot snapshot = new PlayerSnapshot(PLAYER);
      int[] calls = {0};
      snapshot.setDirtyCallback(() -> calls[0]++);
      snapshot.setActive(true);
      snapshot.setSequenceType("x");
      snapshot.setGameMode(GameType.CREATIVE);
      snapshot.setDimension("minecraft:the_end");
      snapshot.setPosition(0, 0, 0);
      snapshot.setRotation(0, 0);
      snapshot.setWasInvulnerable(true);
      snapshot.setWasAllowFlying(true);
      snapshot.setWasFlying(true);
      snapshot.setCameraEntityUUID("");
      assertEquals(10, calls[0]);
   }
}
