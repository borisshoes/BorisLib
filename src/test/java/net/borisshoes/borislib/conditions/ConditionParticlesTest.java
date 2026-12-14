package net.borisshoes.borislib.conditions;

import net.minecraft.SharedConstants;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ConditionParticlesTest {

   @BeforeAll
   static void bootstrap(){
      // The particle codec references the particle registry
      SharedConstants.tryDetectVersion();
      Bootstrap.bootStrap();
   }

   @Test
   void roundTripsValidSpec(){
      ConditionParticles spec = ConditionParticles.of(ParticleTypes.HEART, 2.0f, 5, 0.1f);
      CompoundTag tag = (CompoundTag) ConditionParticles.CODEC.encodeStart(NbtOps.INSTANCE, spec).getOrThrow();
      assertEquals(spec, ConditionParticles.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow());
   }

   @Test
   void invalidSavedSpecDecodesToErrorInsteadOfThrowing(){
      CompoundTag tag = (CompoundTag) ConditionParticles.CODEC.encodeStart(NbtOps.INSTANCE, ConditionParticles.of(ParticleTypes.HEART, 2.0f, 5, 0.1f)).getOrThrow();
      tag.putInt("burst", -5);
      var result = assertDoesNotThrow(() -> ConditionParticles.CODEC.parse(NbtOps.INSTANCE, tag));
      assertTrue(result.isError());
   }

   @Test
   void constructorValidates(){
      assertThrows(IllegalArgumentException.class, () -> ConditionParticles.of(null, 1.0f, 1, 0.0f));
      assertThrows(IllegalArgumentException.class, () -> ConditionParticles.of(ParticleTypes.HEART, -1.0f, 1, 0.0f));
      assertThrows(IllegalArgumentException.class, () -> ConditionParticles.of(ParticleTypes.HEART, Float.NaN, 1, 0.0f));
      assertThrows(IllegalArgumentException.class, () -> ConditionParticles.of(ParticleTypes.HEART, Float.POSITIVE_INFINITY, 1, 0.0f));
      assertThrows(IllegalArgumentException.class, () -> ConditionParticles.of(ParticleTypes.HEART, 1.0f, -1, 0.0f));
      assertThrows(IllegalArgumentException.class, () -> ConditionParticles.of(ParticleTypes.HEART, 1.0f, 1, -0.1f));
      assertThrows(IllegalArgumentException.class, () -> ConditionParticles.of(ParticleTypes.HEART, 1.0f, 1, Float.NaN));
      assertDoesNotThrow(() -> ConditionParticles.of(ParticleTypes.HEART, 0.0f, 0, 0.0f));
      assertDoesNotThrow(() -> ConditionParticles.of(ParticleTypes.HEART, 1.0f, 1, Float.POSITIVE_INFINITY));
   }

   @Test
   void ofMatchesTheConstructor(){
      assertEquals(new ConditionParticles(ParticleTypes.HEART, 2.0f, 5, 0.1f), ConditionParticles.of(ParticleTypes.HEART, 2.0f, 5, 0.1f));
      assertNotEquals(ConditionParticles.of(ParticleTypes.HEART, 2.0f, 5, 0.1f), ConditionParticles.of(ParticleTypes.HEART, 2.0f, 5, 0.2f));
   }

   @Test
   void noneShowsNothing(){
      assertTrue(ConditionParticles.NONE.isNone());
      assertTrue(ConditionParticles.of(ParticleTypes.HEART, 0.0f, 0, 1.0f).isNone());
      assertFalse(ConditionParticles.of(ParticleTypes.HEART, 0.5f, 0, 0.0f).isNone());
      assertFalse(ConditionParticles.of(ParticleTypes.HEART, 0.0f, 3, 0.0f).isNone());
   }

   @Test
   void savedKeysAreStable(){
      CompoundTag tag = (CompoundTag) ConditionParticles.CODEC.encodeStart(NbtOps.INSTANCE, ConditionParticles.of(ParticleTypes.HEART, 2.0f, 5, 0.1f)).getOrThrow();
      assertEquals(Set.of("particle", "perSecond", "burst", "speed"), tag.keySet());
      assertEquals(2.0f, tag.getFloatOr("perSecond", 0.0f));
      assertEquals(5, tag.getIntOr("burst", 0));
      assertEquals(0.1f, tag.getFloatOr("speed", 0.0f));
   }

   @Test
   void roundTripsNoneAndOptionParticles(){
      CompoundTag none = (CompoundTag) ConditionParticles.CODEC.encodeStart(NbtOps.INSTANCE, ConditionParticles.NONE).getOrThrow();
      ConditionParticles decodedNone = ConditionParticles.CODEC.parse(NbtOps.INSTANCE, none).getOrThrow();
      assertEquals(ConditionParticles.NONE, decodedNone);
      assertTrue(decodedNone.isNone());

      // Dust options are compared through their encoding, since they do not implement equals
      ConditionParticles dust = ConditionParticles.of(new DustParticleOptions(0xA1E1F5, 0.75f), 2.0f, 10, 0.01f);
      CompoundTag tag = (CompoundTag) ConditionParticles.CODEC.encodeStart(NbtOps.INSTANCE, dust).getOrThrow();
      ConditionParticles decoded = ConditionParticles.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow();
      assertSame(ParticleTypes.DUST, decoded.particle().getType());
      assertEquals(tag, ConditionParticles.CODEC.encodeStart(NbtOps.INSTANCE, decoded).getOrThrow());
   }

   @Test
   void invalidSavedRatesDecodeToError(){
      CompoundTag tag = (CompoundTag) ConditionParticles.CODEC.encodeStart(NbtOps.INSTANCE, ConditionParticles.of(ParticleTypes.HEART, 2.0f, 5, 0.1f)).getOrThrow();
      CompoundTag nan = tag.copy();
      nan.putFloat("perSecond", Float.NaN);
      CompoundTag negativeSpeed = tag.copy();
      negativeSpeed.putFloat("speed", -1.0f);
      CompoundTag unknownParticle = tag.copy();
      unknownParticle.getCompoundOrEmpty("particle").putString("type", "test:missing");
      for(CompoundTag invalid : new CompoundTag[]{nan, negativeSpeed, unknownParticle}){
         assertTrue(assertDoesNotThrow(() -> ConditionParticles.CODEC.parse(NbtOps.INSTANCE, invalid)).isError(), invalid.toString());
      }
   }
}
