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

class FeebleConditionTest {
   private static final float INF = Float.POSITIVE_INFINITY;

   @BeforeAll
   static void bootstrap(){
      // Built-in conditions are registered with particles from the particle registry
      SharedConstants.tryDetectVersion();
      Bootstrap.bootStrap();
   }

   @Test
   void definition(){
      Condition feeble = assertInstanceOf(FeebleCondition.class, Conditions.FEEBLE.value());
      assertEquals(Identifier.fromNamespaceAndPath("borislib", "feeble"), feeble.getId());
      assertEquals(MobEffectCategory.HARMFUL, feeble.getCategory());
      assertTrue(feeble.supportsInfinity());
      assertEquals(ConditionMath.Scale.ATTENUATE, feeble.getScale());

      ConditionParticles particles = feeble.getDefaultParticles();
      assertSame(ParticleTypes.FALLING_HONEY, particles.particle());
      assertEquals(2.0f, particles.perSecond());
      assertEquals(20, particles.burst());
      assertEquals(0.01f, particles.speed());
   }

   @Test
   void magnitudeAttenuatesDamageDealt(){
      assertEquals(0.5f, ConditionMath.ratio(0.0f, 1.0f));
      // At infinity no direct damage is dealt, whatever the Might
      assertEquals(0.0f, ConditionMath.ratio(INF, INF));
   }

   @Test
   void nonStackingWeaknessWins(){
      List<ConditionInstance> instances = List.of(
            new ConditionInstance(Conditions.FEEBLE, Identifier.fromNamespaceAndPath("test", "curse"), 20, 0.5f, false, true, Operation.ADD_MULTIPLIED_BASE),
            new ConditionInstance(Conditions.FEEBLE, Identifier.fromNamespaceAndPath("test", "poison"), 20, 0.25f));
      PrevailingCondition prevailing = ConditionMath.combine(instances, Conditions.FEEBLE.value());
      assertFalse(prevailing.fromStacking());
      assertEquals(0.5f, ConditionMath.ratio(0.0f, prevailing.value()), 1e-6f);
   }
}
