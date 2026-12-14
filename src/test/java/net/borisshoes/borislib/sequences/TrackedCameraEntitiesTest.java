package net.borisshoes.borislib.sequences;

import net.borisshoes.borislib.datastorage.DataKey;
import net.minecraft.SharedConstants;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueInput;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class TrackedCameraEntitiesTest {

   @BeforeAll
   static void bootstrap(){
      SharedConstants.tryDetectVersion();
      Bootstrap.bootStrap();
   }

   private static CompoundTag write(TrackedCameraEntities tracked){
      CompoundTag tag = new CompoundTag();
      tracked.writeNbt(tag);
      return tag;
   }

   private static TrackedCameraEntities read(CompoundTag tag){
      TrackedCameraEntities tracked = new TrackedCameraEntities();
      tracked.read(TagValueInput.create(ProblemReporter.DISCARDING, RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY), tag));
      return tracked;
   }

   @Test
   void keyIsPinned(){
      assertEquals(Identifier.fromNamespaceAndPath("borislib", "sequence_entities"), TrackedCameraEntities.KEY.id());
      assertEquals(DataKey.StorageScope.GLOBAL, TrackedCameraEntities.KEY.scope());
   }

   @Test
   void entitiesRoundTripInOrder(){
      UUID first = UUID.randomUUID();
      UUID second = UUID.randomUUID();
      UUID third = UUID.randomUUID();
      TrackedCameraEntities tracked = new TrackedCameraEntities();
      tracked.add(first);
      tracked.add(second);
      tracked.add(third);
      TrackedCameraEntities copy = read(write(tracked));
      assertEquals(List.of(first, second, third), copy.getAll());
      assertTrue(copy.contains(second));
   }

   @Test
   void writesUuidStrings(){
      UUID uuid = UUID.fromString("6f0e2d4c-0000-4000-8000-000000000001");
      TrackedCameraEntities tracked = new TrackedCameraEntities();
      tracked.add(uuid);
      ListTag expected = new ListTag();
      expected.add(StringTag.valueOf(uuid.toString()));
      CompoundTag tag = new CompoundTag();
      tag.put("entities", expected);
      assertEquals(tag, write(tracked));
   }

   @Test
   void invalidUuidsAreSkipped(){
      UUID uuid = UUID.randomUUID();
      ListTag list = new ListTag();
      list.add(StringTag.valueOf("not-a-uuid"));
      list.add(StringTag.valueOf(uuid.toString()));
      CompoundTag tag = new CompoundTag();
      tag.put("entities", list);
      assertEquals(List.of(uuid), read(tag).getAll());
   }

   @Test
   void readReplacesThePreviousContents(){
      TrackedCameraEntities tracked = new TrackedCameraEntities();
      tracked.add(UUID.randomUUID());
      tracked.read(TagValueInput.create(ProblemReporter.DISCARDING, RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY), new CompoundTag()));
      assertTrue(tracked.getAll().isEmpty());
   }

   @Test
   void onlyActualChangesMarkDirty(){
      TrackedCameraEntities tracked = new TrackedCameraEntities();
      int[] calls = {0};
      tracked.setDirtyCallback(() -> calls[0]++);
      UUID uuid = UUID.randomUUID();
      tracked.add(uuid);
      tracked.add(uuid);
      assertEquals(1, calls[0]);
      tracked.remove(UUID.randomUUID());
      assertEquals(1, calls[0]);
      tracked.remove(uuid);
      assertEquals(2, calls[0]);
      assertFalse(tracked.contains(uuid));
   }
}
