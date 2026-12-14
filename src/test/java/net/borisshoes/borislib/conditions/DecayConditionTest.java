package net.borisshoes.borislib.conditions;

import net.minecraft.SharedConstants;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DecayConditionTest {

   @BeforeAll
   static void bootstrap(){
      // Built-in conditions are registered with particles from the particle registry
      SharedConstants.tryDetectVersion();
      Bootstrap.bootStrap();
   }

   @Test
   void definition(){
      Condition decay = assertInstanceOf(DecayCondition.class, Conditions.DECAY.value());
      assertEquals(Identifier.fromNamespaceAndPath("borislib", "decay"), decay.getId());
      assertEquals(MobEffectCategory.HARMFUL, decay.getCategory());
      assertEquals(Float.MAX_VALUE, decay.getCap());
      assertEquals(ConditionMath.Scale.LINEAR, decay.getScale());

      ConditionParticles particles = decay.getDefaultParticles();
      assertSame(ParticleTypes.ENTITY_EFFECT, particles.particle().getType());
      assertEquals(20, particles.burst());
      assertEquals(0.01f, particles.speed());
      // Above the emitter's cap on its own, so it is scaled down when pooled
      assertEquals(40.0f, particles.perSecond());
      assertTrue(particles.perSecond() > ConditionParticleEmitter.MAX_PARTICLES_PER_SECOND);
   }

   @Test
   void percentagesScaleTheDamageRate(){
      List<ConditionInstance> instances = List.of(
            new ConditionInstance(Conditions.DECAY, Identifier.fromNamespaceAndPath("test", "wither"), 20, 2.0f),
            new ConditionInstance(Conditions.DECAY, Identifier.fromNamespaceAndPath("test", "amplifier"), 20, 0.5f, Operation.ADD_MULTIPLIED_BASE));
      assertEquals(3.0f, ConditionMath.combine(instances, Conditions.DECAY.value()).value(), 1e-6f);
   }
}
