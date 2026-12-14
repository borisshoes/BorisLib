package net.borisshoes.borislib.datastorage;

import net.borisshoes.borislib.BorisLib;
import net.borisshoes.borislib.conditions.Condition;
import net.borisshoes.borislib.conditions.ConditionInstance;
import net.borisshoes.borislib.conditions.EntityConditions;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.storage.TagValueInput;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ConditionDataTest {
   private static final Identifier CONDITION_ID = Identifier.fromNamespaceAndPath("borislib_test", "persisted_condition");
   private static final Identifier SOURCE = Identifier.fromNamespaceAndPath("borislib_test", "source");
   private static Holder<Condition> condition;

   @TempDir
   Path tempDir;

   @BeforeAll
   static void bootstrap(){
      TestServer.bootstrap();
      condition = BorisLib.registerCondition(new Condition(CONDITION_ID, MobEffectCategory.HARMFUL) {
         @Override
         public void onTick(MinecraftServer server, LivingEntity entity, float value){
         }
      });
   }

   @BeforeEach
   void setUp() throws Exception{
      TestServer.install();
      GlobalStateTest.disableBackups(tempDir);
   }

   @AfterEach
   void tearDown(){
      TestServer.uninstall();
   }

   private static CompoundTag write(ConditionData data){
      CompoundTag tag = new CompoundTag();
      data.writeNbt(tag);
      return tag;
   }

   private static ConditionData read(CompoundTag tag){
      ConditionData data = new ConditionData();
      data.read(TagValueInput.create(ProblemReporter.DISCARDING, TestServer.registries(), tag));
      return data;
   }

   /** Builds stored data for one entity the way it is saved, since records only gain instances through Conditions. */
   private static ConditionData withRecord(UUID entity, long lastSeen, boolean player, ConditionInstance... instances){
      CompoundTag entry = new CompoundTag();
      entry.putString("uuid", entity.toString());
      ListTag conditions = new ListTag();
      for(ConditionInstance instance : instances){
         conditions.add(ConditionInstance.CODEC.encodeStart(NbtOps.INSTANCE, instance).getOrThrow());
      }
      entry.put("conditions", conditions);
      if(lastSeen >= 0) entry.putLong("lastSeen", lastSeen);
      if(player) entry.putBoolean("player", true);
      ListTag entities = new ListTag();
      entities.add(entry);
      CompoundTag tag = new CompoundTag();
      tag.putInt("version", ConditionData.VERSION);
      tag.put("entities", entities);
      return read(tag);
   }

   @Test
   void keyAndVersionArePinned(){
      assertEquals(Identifier.fromNamespaceAndPath("borislib", "condition_data"), ConditionData.KEY.id());
      assertEquals(DataKey.StorageScope.GLOBAL, ConditionData.KEY.scope());
      assertEquals(4, ConditionData.VERSION);
   }

   @Test
   void emptyDataWritesTheVersionAndAnEmptyList(){
      CompoundTag tag = write(new ConditionData());
      assertEquals(ConditionData.VERSION, tag.getIntOr("version", -1));
      assertEquals(0, tag.getListOrEmpty("entities").size());
   }

   @Test
   void recordsRoundTrip(){
      UUID entity = UUID.randomUUID();
      ConditionData data = withRecord(entity, 1234L, true,
            new ConditionInstance(condition, SOURCE, 200, 2.5f),
            new ConditionInstance(condition, Identifier.fromNamespaceAndPath("borislib_test", "other"), ConditionInstance.INFINITE_DURATION, 1.0f));
      EntityConditions record = data.get(entity);
      assertNotNull(record);
      assertEquals(2, record.getAllInstances().size());

      CompoundTag written = write(data);
      ConditionData reread = read(written);
      EntityConditions copy = reread.get(entity);
      assertNotNull(copy);
      assertEquals(2, copy.getAllInstances().size());
      assertEquals(record.getValue(condition), copy.getValue(condition));
      assertEquals(1234L, copy.getLastSeen());
      assertTrue(copy.isPlayer());
      assertEquals(written, write(reread));
   }

   @Test
   void missingLastSeenAndPlayerFieldsLoadAsUnknown(){
      UUID entity = UUID.randomUUID();
      ConditionData data = withRecord(entity, -1L, false, new ConditionInstance(condition, SOURCE, 200, 2.5f));
      CompoundTag written = write(data);
      CompoundTag entry = written.getListOrEmpty("entities").getCompoundOrEmpty(0);
      assertFalse(entry.contains("lastSeen"));
      assertFalse(entry.contains("player"));
      EntityConditions record = read(written).get(entity);
      assertEquals(-1L, record.getLastSeen());
      assertFalse(record.isPlayer());
   }

   @Test
   void olderVersionsAreDiscarded(){
      UUID entity = UUID.randomUUID();
      CompoundTag current = write(withRecord(entity, 5L, false, new ConditionInstance(condition, SOURCE, 200, 2.5f)));
      for(int version = 0; version < ConditionData.VERSION; version++){
         CompoundTag old = current.copy();
         old.putInt("version", version);
         assertTrue(read(old).getAllConditions().isEmpty(), "version " + version);
      }
      CompoundTag unversioned = current.copy();
      unversioned.remove("version");
      assertTrue(read(unversioned).getAllConditions().isEmpty());
      // Discarded data is gone for good: the next save writes the current version with no entities
      CompoundTag resaved = write(read(unversioned));
      assertEquals(ConditionData.VERSION, resaved.getIntOr("version", -1));
      assertEquals(0, resaved.getListOrEmpty("entities").size());
   }

   @Test
   void newerVersionsAreReadLikeTheCurrentOne(){
      UUID entity = UUID.randomUUID();
      CompoundTag tag = write(withRecord(entity, 5L, false, new ConditionInstance(condition, SOURCE, 200, 2.5f)));
      tag.putInt("version", ConditionData.VERSION + 1);
      assertNotNull(read(tag).get(entity));
   }

   @Test
   void invalidEntriesAndInstancesAreDroppedIndividually(){
      UUID good = UUID.randomUUID();
      UUID unknownOnly = UUID.randomUUID();
      CompoundTag tag = write(withRecord(good, 5L, false, new ConditionInstance(condition, SOURCE, 200, 2.5f)));
      ListTag entities = tag.getListOrEmpty("entities");
      CompoundTag goodEntry = entities.getCompoundOrEmpty(0);
      CompoundTag unknownInstance = goodEntry.getListOrEmpty("conditions").getCompoundOrEmpty(0).copy();
      unknownInstance.putString("condition", "removed_mod:gone");
      goodEntry.getListOrEmpty("conditions").add(unknownInstance);

      CompoundTag noUuid = goodEntry.copy();
      noUuid.remove("uuid");
      entities.add(noUuid);
      CompoundTag badUuid = goodEntry.copy();
      badUuid.putString("uuid", "not-a-uuid");
      entities.add(badUuid);
      CompoundTag onlyUnknown = goodEntry.copy();
      onlyUnknown.putString("uuid", unknownOnly.toString());
      ListTag unknownList = new ListTag();
      unknownList.add(unknownInstance.copy());
      onlyUnknown.put("conditions", unknownList);
      entities.add(onlyUnknown);

      assertEquals(4, tag.getListOrEmpty("entities").size());
      assertEquals(2, tag.getListOrEmpty("entities").getCompoundOrEmpty(0).getListOrEmpty("conditions").size());
      ConditionData data = read(tag);
      assertEquals(1, data.getAllConditions().size());
      assertEquals(1, data.get(good).getAllInstances().size());
      assertNull(data.get(unknownOnly));
   }

   @Test
   void emptyRecordsAreNotWritten(){
      ConditionData data = new ConditionData();
      UUID entity = UUID.randomUUID();
      assertSame(data.getOrCreate(entity), data.getOrCreate(entity));
      assertNotNull(data.get(entity));
      assertEquals(0, write(data).getListOrEmpty("entities").size());
      data.removeEntity(entity);
      assertNull(data.get(entity));
   }

   @Test
   void allConditionsViewIsReadOnly(){
      ConditionData data = new ConditionData();
      assertThrows(UnsupportedOperationException.class, () -> data.getAllConditions().put(UUID.randomUUID(), new EntityConditions()));
   }

   @Test
   void conditionDataSurvivesAGlobalStateRoundTrip(){
      UUID entity = UUID.randomUUID();
      CompoundTag stored = write(withRecord(entity, 7L, true, new ConditionInstance(condition, SOURCE, 200, 2.5f)));
      GlobalState state = GlobalState.CODEC.parse(NbtOps.INSTANCE, NbtFiles.root("borislib", "condition_data", stored)).getOrThrow();
      ConditionData data = state.getLive(ConditionData.KEY);
      assertEquals(7L, data.get(entity).getLastSeen());
      Tag saved = GlobalState.CODEC.encodeStart(NbtOps.INSTANCE, state).getOrThrow();
      assertEquals(stored, ((CompoundTag) saved).getCompoundOrEmpty("borislib").getCompoundOrEmpty("condition_data"));
   }
}
