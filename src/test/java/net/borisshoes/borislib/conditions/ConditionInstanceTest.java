package net.borisshoes.borislib.conditions;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ConditionInstanceTest {
   private static final float INF = Float.POSITIVE_INFINITY;
   private static final Identifier ID = Identifier.fromNamespaceAndPath("test", "source");
   private static final UUID INFLICTER = UUID.fromString("12345678-1234-4234-8234-123456789abc");

   @BeforeAll
   static void bootstrap(){
      // The codec resolves built-in conditions and particles through their registries
      SharedConstants.tryDetectVersion();
      Bootstrap.bootStrap();
   }

   private static Holder<Condition> condition(float cap){
      return condition(cap, ConditionMath.Scale.LINEAR);
   }

   private static CompoundTag encode(ConditionInstance instance){
      return (CompoundTag) ConditionInstance.CODEC.encodeStart(NbtOps.INSTANCE, instance).getOrThrow();
   }

   private static DataResult<ConditionInstance> parse(CompoundTag tag){
      return ConditionInstance.CODEC.parse(NbtOps.INSTANCE, tag);
   }

   private static void assertSameState(ConditionInstance expected, ConditionInstance actual){
      assertSame(expected.getCondition(), actual.getCondition());
      assertEquals(expected.getId(), actual.getId());
      assertEquals(expected.getDuration(), actual.getDuration());
      assertEquals(expected.getValue(), actual.getValue());
      assertEquals(expected.isStacking(), actual.isStacking());
      assertEquals(expected.getParticles(), actual.getParticles());
      assertEquals(expected.getOperation(), actual.getOperation());
      assertEquals(expected.getTimer(), actual.getTimer());
      assertEquals(expected.isPersistent(), actual.isPersistent());
      assertEquals(expected.getInflictedBy(), actual.getInflictedBy());
      assertEquals(expected.getName(), actual.getName());
   }

   private static Holder<Condition> condition(float cap, ConditionMath.Scale scale){
      return Holder.direct(new Condition(Identifier.fromNamespaceAndPath("test", "condition"), MobEffectCategory.NEUTRAL, cap) {
         @Override
         public void onTick(MinecraftServer server, LivingEntity entity, float value){
         }

         @Override
         public ConditionMath.Scale getScale(){
            return scale;
         }
      });
   }

   @Test
   void rejectsInvalidValues(){
      Holder<Condition> holder = condition(INF);
      assertThrows(IllegalArgumentException.class, () -> new ConditionInstance(holder, ID, 20, Float.NaN));
      assertThrows(IllegalArgumentException.class, () -> new ConditionInstance(holder, ID, 20, Float.NEGATIVE_INFINITY));
      assertDoesNotThrow(() -> new ConditionInstance(holder, ID, 20, INF));
      assertDoesNotThrow(() -> new ConditionInstance(holder, ID, 20, -5.0f));
   }

   @Test
   void rejectsInvalidDurations(){
      Holder<Condition> holder = condition(INF);
      assertThrows(IllegalArgumentException.class, () -> new ConditionInstance(holder, ID, 0, 1.0f));
      assertThrows(IllegalArgumentException.class, () -> new ConditionInstance(holder, ID, -2, 1.0f));
      assertDoesNotThrow(() -> new ConditionInstance(holder, ID, ConditionInstance.INFINITE_DURATION, 1.0f));
   }

   @Test
   void rejectsNonStackingMultipliers(){
      Holder<Condition> holder = condition(INF);
      assertThrows(IllegalArgumentException.class, () -> new ConditionInstance(holder, ID, 20, 1.0f, false, true, Operation.ADD_MULTIPLIED_BASE));
      assertThrows(IllegalArgumentException.class, () -> new ConditionInstance(holder, ID, 20, 1.0f, false, true, Operation.ADD_MULTIPLIED_TOTAL));
      assertDoesNotThrow(() -> new ConditionInstance(holder, ID, 20, 1.0f, false, true, Operation.ADD_VALUE));

      // On a factor scale a lone percentage is meaningful, so it is allowed
      Holder<Condition> attenuating = condition(INF, ConditionMath.Scale.ATTENUATE);
      assertDoesNotThrow(() -> new ConditionInstance(attenuating, ID, 20, 0.2f, false, true, Operation.ADD_MULTIPLIED_BASE));
   }

   @Test
   void percentInstancesStackOnTheConditionScale(){
      Holder<Condition> resist = condition(INF, ConditionMath.Scale.ATTENUATE);
      List<ConditionInstance> instances = List.of(
            new ConditionInstance(resist, Identifier.fromNamespaceAndPath("test", "armor"), 20, 0.15f, Operation.ADD_MULTIPLIED_BASE),
            new ConditionInstance(resist, Identifier.fromNamespaceAndPath("test", "potion"), 20, 0.20f, Operation.ADD_MULTIPLIED_BASE));
      assertEquals(0.35f, ConditionMath.magnitudeToReduction(ConditionMath.combine(instances, resist.value()).value()), 1e-6f);
   }

   @Test
   void timerExpiresUnlessInfinite(){
      Holder<Condition> holder = condition(INF);
      ConditionInstance timed = new ConditionInstance(holder, ID, 2, 1.0f);
      assertFalse(timed.tick());
      assertTrue(timed.tick());

      ConditionInstance endless = new ConditionInstance(holder, ID, ConditionInstance.INFINITE_DURATION, 1.0f);
      for(int i = 0; i < 1000; i++){
         assertFalse(endless.tick());
      }
   }

   @Test
   void withNameKeepsEverythingElse(){
      Holder<Condition> holder = condition(INF);
      ConditionInstance plain = new ConditionInstance(holder, ID, 40, 1.5f, Operation.ADD_MULTIPLIED_BASE);
      assertNull(plain.getName());
      plain.tick();

      ConditionInstance named = plain.withName(Component.literal("Battle Cry"));
      assertEquals(Component.literal("Battle Cry"), named.getName());
      assertNull(plain.getName());
      assertEquals(plain.getId(), named.getId());
      assertEquals(plain.getValue(), named.getValue());
      assertEquals(plain.getOperation(), named.getOperation());
      assertEquals(plain.getDuration(), named.getDuration());
      assertEquals(1, named.getTimer());
   }

   @Test
   void remainingTicksCountDown(){
      Holder<Condition> holder = condition(INF);
      ConditionInstance timed = new ConditionInstance(holder, ID, 3, 1.0f);
      assertEquals(3, timed.getRemainingTicks());
      timed.tick();
      assertEquals(2, timed.getRemainingTicks());

      ConditionInstance endless = new ConditionInstance(holder, ID, ConditionInstance.INFINITE_DURATION, 1.0f);
      endless.tick();
      assertEquals(ConditionInstance.INFINITE_DURATION, endless.getRemainingTicks());
   }

   @Test
   void combineUsesTheConditionCap(){
      Holder<Condition> finite = condition(Float.MAX_VALUE);
      assertFalse(finite.value().supportsInfinity());
      assertEquals(Float.MAX_VALUE, ConditionMath.combine(List.of(new ConditionInstance(finite, ID, 20, INF)), finite.value()).value());

      Holder<Condition> infinite = condition(INF);
      assertTrue(infinite.value().supportsInfinity());
      assertEquals(INF, ConditionMath.combine(List.of(new ConditionInstance(infinite, ID, 20, INF)), infinite.value()).value());
   }

   @Test
   void conditionRejectsInvalidCaps(){
      assertThrows(IllegalArgumentException.class, () -> condition(0.0f));
      assertThrows(IllegalArgumentException.class, () -> condition(-1.0f));
      assertThrows(IllegalArgumentException.class, () -> condition(Float.NaN));
   }

   @Test
   void sanitizeClampsToCap(){
      Condition capped = condition(10.0f).value();
      assertEquals(0.0f, capped.sanitizeValue(Float.NaN));
      assertEquals(0.0f, capped.sanitizeValue(-3.0f));
      assertEquals(10.0f, capped.sanitizeValue(INF));
      assertEquals(4.0f, capped.sanitizeValue(4.0f));
   }

   @Test
   void infinitySurvivesNbtRoundTrip(){
      Tag encoded = Codec.FLOAT.encodeStart(NbtOps.INSTANCE, INF).getOrThrow();
      assertEquals(INF, Codec.FLOAT.parse(NbtOps.INSTANCE, encoded).getOrThrow());
   }

   @Test
   void convenienceConstructorDefaults(){
      Holder<Condition> holder = condition(INF);
      ConditionInstance plain = new ConditionInstance(holder, ID, 20, 1.0f);
      assertSame(holder, plain.getCondition());
      assertEquals(ID, plain.getId());
      assertEquals(20, plain.getDuration());
      assertEquals(1.0f, plain.getValue());
      assertTrue(plain.isStacking());
      assertEquals(Optional.empty(), plain.getParticles());
      assertFalse(plain.isPersistent());
      assertEquals(Operation.ADD_VALUE, plain.getOperation());
      assertNull(plain.getInflictedBy());
      assertNull(plain.getName());
      assertEquals(0, plain.getTimer());

      ConditionInstance percent = new ConditionInstance(holder, ID, 20, 0.5f, Operation.ADD_MULTIPLIED_TOTAL);
      assertEquals(Operation.ADD_MULTIPLIED_TOTAL, percent.getOperation());
      assertTrue(percent.isStacking());
      assertEquals(Optional.empty(), percent.getParticles());
      assertFalse(percent.isPersistent());
   }

   @Test
   void particleSwitchPicksDefaultOrNone(){
      Holder<Condition> holder = condition(INF);
      assertEquals(Optional.empty(), new ConditionInstance(holder, ID, 20, 1.0f, true, true, Operation.ADD_VALUE).getParticles());
      assertEquals(Optional.of(ConditionParticles.NONE), new ConditionInstance(holder, ID, 20, 1.0f, true, false, Operation.ADD_VALUE).getParticles());

      ConditionInstance soloQuiet = new ConditionInstance(holder, ID, 20, 1.0f, false, false, Operation.ADD_VALUE);
      assertFalse(soloQuiet.isStacking());
      assertFalse(soloQuiet.isPersistent());
      assertNull(soloQuiet.getInflictedBy());
   }

   @Test
   void fullConstructorsKeepEveryField(){
      Holder<Condition> holder = condition(INF, ConditionMath.Scale.AMPLIFY);
      ConditionInstance switched = new ConditionInstance(holder, ID, 40, 0.3f, false, false, true, Operation.ADD_MULTIPLIED_BASE, INFLICTER);
      assertFalse(switched.isStacking());
      assertEquals(Optional.of(ConditionParticles.NONE), switched.getParticles());
      assertTrue(switched.isPersistent());
      assertEquals(Operation.ADD_MULTIPLIED_BASE, switched.getOperation());
      assertEquals(INFLICTER, switched.getInflictedBy());
      assertNull(switched.getName());

      ConditionParticles hearts = ConditionParticles.of(ParticleTypes.HEART, 1.0f, 2, 0.0f);
      ConditionInstance spec = new ConditionInstance(holder, ID, 40, 0.3f, true, Optional.of(hearts), false, Operation.ADD_VALUE, null);
      assertEquals(Optional.of(hearts), spec.getParticles());
      assertNull(spec.getName());

      ConditionInstance named = new ConditionInstance(holder, ID, 40, 0.3f, true, Optional.empty(), true, Operation.ADD_VALUE, INFLICTER, Component.literal("Aura"));
      assertEquals(Component.literal("Aura"), named.getName());
      assertEquals(INFLICTER, named.getInflictedBy());
      assertTrue(named.isPersistent());
   }

   @Test
   void everyConstructorValidates(){
      Holder<Condition> holder = condition(INF);
      assertThrows(IllegalArgumentException.class, () -> new ConditionInstance(holder, ID, 20, Float.NaN, Operation.ADD_VALUE));
      assertThrows(IllegalArgumentException.class, () -> new ConditionInstance(holder, ID, 0, 1.0f, true, true, Operation.ADD_VALUE));
      assertThrows(IllegalArgumentException.class, () -> new ConditionInstance(holder, ID, -3, 1.0f, true, true, false, Operation.ADD_VALUE, null));
      assertThrows(IllegalArgumentException.class, () -> new ConditionInstance(holder, ID, 20, Float.NEGATIVE_INFINITY, true, Optional.empty(), false, Operation.ADD_VALUE, null));
      assertThrows(IllegalArgumentException.class, () -> new ConditionInstance(holder, ID, 20, 1.0f, false, Optional.empty(), false, Operation.ADD_MULTIPLIED_TOTAL, null, null));
      // Both factor scales accept lone percentages
      assertDoesNotThrow(() -> new ConditionInstance(condition(INF, ConditionMath.Scale.AMPLIFY), ID, 20, 0.2f, false, true, Operation.ADD_MULTIPLIED_TOTAL));
      assertDoesNotThrow(() -> new ConditionInstance(condition(INF, ConditionMath.Scale.ATTENUATE), ID, 20, 0.2f, false, true, Operation.ADD_MULTIPLIED_TOTAL));
   }

   @Test
   void valueIsKeptRawUntilCombined(){
      Holder<Condition> capped = condition(10.0f);
      ConditionInstance big = new ConditionInstance(capped, ID, 20, 50.0f);
      assertEquals(50.0f, big.getValue());
      assertEquals(10.0f, ConditionMath.combine(List.of(big), capped.value()).value());

      ConditionInstance negative = new ConditionInstance(capped, ID, 20, -2.0f);
      assertEquals(-2.0f, negative.getValue());
      assertEquals(INF, new ConditionInstance(capped, ID, 20, INF).getValue());
   }

   @Test
   void singleTickDurationExpiresOnFirstTick(){
      ConditionInstance blink = new ConditionInstance(condition(INF), ID, 1, 1.0f);
      assertEquals(1, blink.getRemainingTicks());
      assertTrue(blink.tick());
      assertEquals(0, blink.getRemainingTicks());
      // Ticking past the end keeps reporting expiry
      assertTrue(blink.tick());
      assertEquals(2, blink.getTimer());
      assertEquals(0, blink.getRemainingTicks());
   }

   @Test
   void setTimerMovesTheExpiry(){
      Holder<Condition> holder = condition(INF);
      ConditionInstance timed = new ConditionInstance(holder, ID, 10, 1.0f);
      timed.setTimer(5);
      assertEquals(5, timed.getTimer());
      assertEquals(5, timed.getRemainingTicks());

      timed.setTimer(9);
      assertTrue(timed.tick());

      timed.setTimer(50);
      assertEquals(0, timed.getRemainingTicks());
      assertTrue(timed.tick());

      // A negative timer extends the instance past its duration
      timed.setTimer(-5);
      assertEquals(15, timed.getRemainingTicks());

      ConditionInstance endless = new ConditionInstance(holder, ID, ConditionInstance.INFINITE_DURATION, 1.0f);
      endless.setTimer(1000);
      assertEquals(ConditionInstance.INFINITE_DURATION, endless.getRemainingTicks());
      assertFalse(endless.tick());
      assertEquals(1000, endless.getTimer());
   }

   @Test
   void withNameCopiesEveryOtherField(){
      Holder<Condition> holder = condition(INF, ConditionMath.Scale.ATTENUATE);
      ConditionParticles hearts = ConditionParticles.of(ParticleTypes.HEART, 1.0f, 2, 0.0f);
      ConditionInstance original = new ConditionInstance(holder, ID, 40, 0.4f, false, Optional.of(hearts), true, Operation.ADD_MULTIPLIED_BASE, INFLICTER, Component.literal("Old"));
      original.setTimer(7);

      ConditionInstance renamed = original.withName(Component.translatable("test.name"));
      assertNotSame(original, renamed);
      assertSame(holder, renamed.getCondition());
      assertFalse(renamed.isStacking());
      assertEquals(Optional.of(hearts), renamed.getParticles());
      assertTrue(renamed.isPersistent());
      assertEquals(Operation.ADD_MULTIPLIED_BASE, renamed.getOperation());
      assertEquals(INFLICTER, renamed.getInflictedBy());
      assertEquals(Component.translatable("test.name"), renamed.getName());
      assertEquals(7, renamed.getTimer());
      assertEquals(Component.literal("Old"), original.getName());

      // The copy has its own timer
      renamed.tick();
      assertEquals(8, renamed.getTimer());
      assertEquals(7, original.getTimer());

      assertNull(original.withName(null).getName());
   }

   @Test
   void codecRoundTripsEveryField(){
      ConditionParticles hearts = ConditionParticles.of(ParticleTypes.HEART, 3.0f, 4, 0.2f);
      ConditionInstance instance = new ConditionInstance(Conditions.FORTITUDE, ID, 200, 0.25f, false, Optional.of(hearts), true, Operation.ADD_MULTIPLIED_BASE, INFLICTER, Component.literal("Battle Cry"));
      instance.setTimer(37);
      ConditionInstance decoded = parse(encode(instance)).getOrThrow();
      assertSameState(instance, decoded);
      // Records are keyed by holder identity, so decoding must give the canonical holder
      assertSame(Conditions.FORTITUDE, decoded.getCondition());
   }

   @Test
   void codecRoundTripsDefaults(){
      ConditionInstance instance = new ConditionInstance(Conditions.REJUVENATION, ID, ConditionInstance.INFINITE_DURATION, INF);
      CompoundTag tag = encode(instance);
      assertFalse(tag.contains("particles"));
      assertFalse(tag.contains("inflictedBy"));
      assertFalse(tag.contains("name"));
      ConditionInstance decoded = parse(tag).getOrThrow();
      assertSameState(instance, decoded);
      assertEquals(INF, decoded.getValue());
      assertEquals(ConditionInstance.INFINITE_DURATION, decoded.getRemainingTicks());

      ConditionInstance quiet = new ConditionInstance(Conditions.MIGHT, ID, 20, -1.5f, true, false, Operation.ADD_MULTIPLIED_TOTAL);
      assertSameState(quiet, parse(encode(quiet)).getOrThrow());
      assertEquals(Optional.of(ConditionParticles.NONE), parse(encode(quiet)).getOrThrow().getParticles());
   }

   @Test
   void translatableNameRoundTrips(){
      ConditionInstance instance = new ConditionInstance(Conditions.MIGHT, ID, 20, 1.0f).withName(Component.translatable("test.aura", "Boris"));
      assertEquals(instance.getName(), parse(encode(instance)).getOrThrow().getName());
   }

   @Test
   void savedKeysAreStable(){
      ConditionInstance instance = new ConditionInstance(Conditions.FORTITUDE, ID, 200, 0.25f, false, Optional.of(ConditionParticles.NONE), true, Operation.ADD_MULTIPLIED_BASE, INFLICTER, Component.literal("Battle Cry"));
      instance.setTimer(12);
      CompoundTag tag = encode(instance);
      assertEquals(Set.of("condition", "id", "duration", "value", "stacking", "particles", "operation", "timer", "persistent", "inflictedBy", "name"), tag.keySet());
      assertEquals("borislib:fortitude", tag.getStringOr("condition", ""));
      assertEquals("test:source", tag.getStringOr("id", ""));
      assertEquals(200, tag.getIntOr("duration", 0));
      assertEquals(0.25f, tag.getFloatOr("value", 0.0f));
      assertFalse(tag.getBooleanOr("stacking", true));
      assertEquals("add_multiplied_base", tag.getStringOr("operation", ""));
      assertEquals(12, tag.getIntOr("timer", 0));
      assertTrue(tag.getBooleanOr("persistent", false));
      assertEquals(INFLICTER.toString(), tag.getStringOr("inflictedBy", ""));
   }

   @Test
   void invalidSavedInstancesDecodeToError(){
      CompoundTag valid = encode(new ConditionInstance(Conditions.REJUVENATION, ID, 200, 1.0f));

      CompoundTag nan = valid.copy();
      nan.putFloat("value", Float.NaN);
      CompoundTag negativeInfinity = valid.copy();
      negativeInfinity.putFloat("value", Float.NEGATIVE_INFINITY);
      CompoundTag zeroDuration = valid.copy();
      zeroDuration.putInt("duration", 0);
      CompoundTag badDuration = valid.copy();
      badDuration.putInt("duration", -5);
      // Rejuvenation is linear, so a non-stacking percentage is invalid
      CompoundTag linearPercent = valid.copy();
      linearPercent.putBoolean("stacking", false);
      linearPercent.putString("operation", "add_multiplied_base");
      CompoundTag unknownCondition = valid.copy();
      unknownCondition.putString("condition", "test:missing");
      CompoundTag missingField = valid.copy();
      missingField.remove("timer");

      for(CompoundTag tag : List.of(nan, negativeInfinity, zeroDuration, badDuration, linearPercent, unknownCondition, missingField)){
         DataResult<ConditionInstance> result = assertDoesNotThrow(() -> parse(tag));
         assertTrue(result.isError(), tag.toString());
      }
   }

   @Test
   void corruptParticlesFallBackToDefault(){
      CompoundTag tag = encode(new ConditionInstance(Conditions.FORTITUDE, ID, 200, 1.0f, true, Optional.of(ConditionParticles.of(ParticleTypes.HEART, 1.0f, 2, 0.0f)), false, Operation.ADD_VALUE, null));
      tag.getCompoundOrEmpty("particles").putInt("burst", -5);
      ConditionInstance decoded = parse(tag).getOrThrow();
      assertEquals(Optional.empty(), decoded.getParticles());
      assertEquals(1.0f, decoded.getValue());
   }

   @Test
   void savedTimerPastDurationStillDecodes(){
      ConditionInstance instance = new ConditionInstance(Conditions.FORTITUDE, ID, 200, 1.0f);
      instance.setTimer(500);
      ConditionInstance decoded = parse(encode(instance)).getOrThrow();
      assertEquals(500, decoded.getTimer());
      assertEquals(0, decoded.getRemainingTicks());
      assertTrue(decoded.tick());
   }
}
