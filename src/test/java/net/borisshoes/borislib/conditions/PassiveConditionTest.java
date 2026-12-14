package net.borisshoes.borislib.conditions;

import net.minecraft.SharedConstants;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.effect.MobEffectCategory;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PassiveConditionTest {

   @BeforeAll
   static void bootstrap(){
      // Particle specs reference the particle registry
      SharedConstants.tryDetectVersion();
      Bootstrap.bootStrap();
   }

   @Test
   void passesItsSettingsThrough(){
      ConditionParticles particles = ConditionParticles.of(ParticleTypes.HEART, 1.0f, 2, 0.0f);
      for(ConditionMath.Scale scale : ConditionMath.Scale.values()){
         PassiveCondition condition = new PassiveCondition(Identifier.fromNamespaceAndPath("test", "passive"), MobEffectCategory.HARMFUL, 7.0f, scale, particles);
         assertEquals(scale, condition.getScale());
         assertSame(particles, condition.getDefaultParticles());
         assertEquals(7.0f, condition.getCap());
         assertTrue(condition.isHarmful());
      }
   }

   @Test
   void tickDoesNothing(){
      PassiveCondition condition = new PassiveCondition(Identifier.fromNamespaceAndPath("test", "passive"), MobEffectCategory.NEUTRAL, Float.POSITIVE_INFINITY, ConditionMath.Scale.LINEAR, ConditionParticles.NONE);
      assertDoesNotThrow(() -> condition.onTick(null, null, 1.0f));
   }

   @Test
   void rejectsInvalidCap(){
      assertThrows(IllegalArgumentException.class, () -> new PassiveCondition(Identifier.fromNamespaceAndPath("test", "passive"), MobEffectCategory.NEUTRAL, 0.0f, ConditionMath.Scale.LINEAR, ConditionParticles.NONE));
   }
}
