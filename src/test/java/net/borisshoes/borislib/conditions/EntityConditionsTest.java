package net.borisshoes.borislib.conditions;

import com.mojang.serialization.Codec;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EntityConditionsTest {
   private static final float INF = Float.POSITIVE_INFINITY;

   @BeforeAll
   static void bootstrap(){
      // The codec round trip resolves built-in conditions through the registry
      SharedConstants.tryDetectVersion();
      Bootstrap.bootStrap();
   }

   private static Holder<Condition> condition(String path, ConditionMath.Scale scale){
      return Holder.direct(new Condition(Identifier.fromNamespaceAndPath("test", path), MobEffectCategory.NEUTRAL, INF) {
         @Override
         public void onTick(MinecraftServer server, LivingEntity entity, float value){
         }

         @Override
         public ConditionMath.Scale getScale(){
            return scale;
         }
      });
   }

   private static Holder<Condition> condition(String path){
      return condition(path, ConditionMath.Scale.LINEAR);
   }

   private static Identifier id(String path){
      return Identifier.fromNamespaceAndPath("test", path);
   }

   @Test
   void newRecordIsEmpty(){
      EntityConditions record = new EntityConditions();
      Holder<Condition> holder = condition("a");
      assertTrue(record.isEmpty());
      assertEquals(0.0f, record.getValue(holder));
      assertNull(record.getState(holder));
      assertTrue(record.getTypes().isEmpty());
      assertTrue(record.getAllInstances().isEmpty());
      assertEquals(-1L, record.getLastSeen());
      assertFalse(record.isPlayer());
      assertNotNull(record.emitter());
   }

   @Test
   void playerFlagIsSticky(){
      EntityConditions record = new EntityConditions();
      record.markSeen(100L, false);
      assertEquals(100L, record.getLastSeen());
      assertFalse(record.isPlayer());

      record.markSeen(200L, true);
      record.markSeen(300L, false);
      assertEquals(300L, record.getLastSeen());
      assertTrue(record.isPlayer());

      // Restoring saved bookkeeping overwrites both fields
      record.restoreSeen(-1L, false);
      assertEquals(-1L, record.getLastSeen());
      assertFalse(record.isPlayer());
   }

   @Test
   void fromInstancesGroupsByTypeAndComputesValues(){
      Holder<Condition> linear = condition("linear");
      Holder<Condition> resist = condition("resist", ConditionMath.Scale.ATTENUATE);
      List<ConditionInstance> instances = List.of(
            new ConditionInstance(linear, id("one"), 20, 1.0f),
            new ConditionInstance(resist, id("armor"), 20, 0.15f, Operation.ADD_MULTIPLIED_BASE),
            new ConditionInstance(linear, id("two"), 20, 2.5f),
            new ConditionInstance(resist, id("potion"), 20, 0.20f, Operation.ADD_MULTIPLIED_BASE),
            new ConditionInstance(linear, id("solo"), 20, 5.0f, false, true, Operation.ADD_VALUE));
      EntityConditions record = EntityConditions.fromInstances(instances);

      assertFalse(record.isEmpty());
      assertEquals(2, record.getTypes().size());
      assertEquals(5, record.getAllInstances().size());

      EntityConditions.TypeState linearState = record.getState(linear);
      assertEquals(5.0f, linearState.getValue());
      assertEquals(5.0f, record.getValue(linear));
      assertFalse(linearState.isFromStacking());
      assertTrue(linearState.isActive());
      // Insertion order within a type is kept
      assertEquals(List.of(id("one"), id("two"), id("solo")), linearState.getInstances().stream().map(ConditionInstance::getId).toList());

      assertEquals(0.35f, ConditionMath.magnitudeToReduction(record.getValue(resist)), 1e-6f);
      assertTrue(record.getState(resist).isFromStacking());
   }

   @Test
   void fromInstancesKeepsInactiveTypes(){
      Holder<Condition> holder = condition("weak");
      EntityConditions record = EntityConditions.fromInstances(List.of(new ConditionInstance(holder, id("negative"), 20, -3.0f)));
      assertFalse(record.isEmpty());
      EntityConditions.TypeState state = record.getState(holder);
      assertNotNull(state);
      assertFalse(state.isActive());
      assertEquals(0.0f, state.getValue());
      assertEquals(1, state.getInstances().size());
   }

   @Test
   void fromNoInstancesIsEmpty(){
      assertTrue(EntityConditions.fromInstances(List.of()).isEmpty());
   }

   @Test
   void typesAreKeyedByHolderIdentity(){
      // Two holders of conditions that are equal by id are still separate types
      Holder<Condition> first = condition("same");
      Holder<Condition> second = condition("same");
      assertEquals(first.value(), second.value());

      EntityConditions record = EntityConditions.fromInstances(List.of(
            new ConditionInstance(first, id("a"), 20, 1.0f),
            new ConditionInstance(second, id("b"), 20, 4.0f)));
      assertEquals(2, record.getTypes().size());
      assertEquals(1.0f, record.getValue(first));
      assertEquals(4.0f, record.getValue(second));
      assertNotSame(record.getState(first), record.getState(second));
   }

   @Test
   void exposedCollectionsAreCopiesOrReadOnly(){
      Holder<Condition> holder = condition("a");
      EntityConditions record = EntityConditions.fromInstances(List.of(new ConditionInstance(holder, id("a"), 20, 1.0f)));

      List<Holder<Condition>> types = record.getTypes();
      types.clear();
      assertEquals(1, record.getTypes().size());

      List<ConditionInstance> all = record.getAllInstances();
      all.clear();
      assertEquals(1, record.getAllInstances().size());

      List<ConditionInstance> view = record.getState(holder).getInstances();
      assertThrows(UnsupportedOperationException.class, () -> view.add(new ConditionInstance(holder, id("b"), 20, 1.0f)));
      assertThrows(UnsupportedOperationException.class, view::clear);
   }

   @Test
   void getOrCreateStateReusesTheState(){
      EntityConditions record = new EntityConditions();
      Holder<Condition> holder = condition("a");
      EntityConditions.TypeState state = record.getOrCreateState(holder);
      assertSame(state, record.getOrCreateState(holder));
      assertSame(state, record.getState(holder));
      assertFalse(record.isEmpty());

      // A fresh state is inactive and counts as stacking
      assertEquals(0.0f, state.getValue());
      assertTrue(state.isFromStacking());
      assertFalse(state.isActive());
      assertTrue(state.getInstances().isEmpty());
   }

   @Test
   void setCachesThePrevailingState(){
      EntityConditions.TypeState state = new EntityConditions().getOrCreateState(condition("a"));
      state.set(new PrevailingCondition(INF, false));
      assertEquals(INF, state.getValue());
      assertFalse(state.isFromStacking());
      assertTrue(state.isActive());

      state.set(PrevailingCondition.NONE);
      assertEquals(0.0f, state.getValue());
      assertTrue(state.isFromStacking());
      assertFalse(state.isActive());
   }

   @Test
   void tickTimersDropsExpiredInstances(){
      Holder<Condition> holder = condition("a");
      EntityConditions record = EntityConditions.fromInstances(List.of(
            new ConditionInstance(holder, id("short"), 1, 1.0f),
            new ConditionInstance(holder, id("endless"), ConditionInstance.INFINITE_DURATION, 1.0f),
            new ConditionInstance(holder, id("medium"), 2, 1.0f),
            new ConditionInstance(holder, id("long"), 3, 1.0f)));
      EntityConditions.TypeState state = record.getState(holder);

      assertTrue(state.tickTimers());
      assertEquals(List.of(id("endless"), id("medium"), id("long")), state.getInstances().stream().map(ConditionInstance::getId).toList());
      assertTrue(state.tickTimers());
      assertTrue(state.tickTimers());
      assertEquals(List.of(id("endless")), state.getInstances().stream().map(ConditionInstance::getId).toList());
      assertFalse(state.tickTimers());

      // Ticking does not recompute the cached value; that is the recompute path's job
      assertEquals(4.0f, state.getValue());
   }

   @Test
   void snapshotCopiesHoldersIntoScratch(){
      EntityConditions record = new EntityConditions();
      assertEquals(0, record.snapshot());

      List<Holder<Condition>> holders = new ArrayList<>();
      for(int i = 0; i < 5; i++){
         Holder<Condition> holder = condition("type_" + i);
         holders.add(holder);
         record.getOrCreateState(holder);
      }
      int count = record.snapshot();
      assertEquals(5, count);
      Holder<?>[] scratch = record.scratch();
      assertTrue(scratch.length >= 5);
      List<Holder<?>> copied = new ArrayList<>();
      for(int i = 0; i < count; i++){
         copied.add(scratch[i]);
      }
      assertTrue(copied.containsAll(holders));

      // The scratch array is reused while it is big enough, so mutation during iteration is safe
      record.types().remove(holders.get(0));
      assertEquals(4, record.snapshot());
      assertSame(scratch, record.scratch());
   }

   @Test
   void codecRoundTripRebuildsTheSameRecord(){
      List<ConditionInstance> instances = List.of(
            new ConditionInstance(Conditions.FORTITUDE, id("armor"), 200, 0.15f, Operation.ADD_MULTIPLIED_BASE),
            new ConditionInstance(Conditions.FORTITUDE, id("potion"), 200, 0.20f, Operation.ADD_MULTIPLIED_BASE),
            new ConditionInstance(Conditions.MIGHT, id("rage"), ConditionInstance.INFINITE_DURATION, 1.5f, false, true, Operation.ADD_VALUE));
      EntityConditions original = EntityConditions.fromInstances(instances);

      Codec<List<ConditionInstance>> codec = ConditionInstance.CODEC.listOf();
      Tag tag = codec.encodeStart(NbtOps.INSTANCE, original.getAllInstances()).getOrThrow();
      EntityConditions decoded = EntityConditions.fromInstances(codec.parse(NbtOps.INSTANCE, tag).getOrThrow());

      assertEquals(original.getTypes().size(), decoded.getTypes().size());
      for(Holder<Condition> holder : original.getTypes()){
         assertEquals(original.getValue(holder), decoded.getValue(holder));
         assertEquals(original.getState(holder).isFromStacking(), decoded.getState(holder).isFromStacking());
         assertEquals(original.getState(holder).getInstances().size(), decoded.getState(holder).getInstances().size());
      }
      assertEquals(1.5f, decoded.getValue(Conditions.MIGHT));
      assertFalse(decoded.getState(Conditions.MIGHT).isFromStacking());
   }
}
