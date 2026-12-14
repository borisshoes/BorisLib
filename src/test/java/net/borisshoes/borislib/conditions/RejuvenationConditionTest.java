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

class RejuvenationConditionTest {

   @BeforeAll
   static void bootstrap(){
      // Built-in conditions are registered with particles from the particle registry
      SharedConstants.tryDetectVersion();
      Bootstrap.bootStrap();
   }

   @Test
   void definition(){
      Condition rejuvenation = assertInstanceOf(RejuvenationCondition.class, Conditions.REJUVENATION.value());
      assertEquals(Identifier.fromNamespaceAndPath("borislib", "rejuvenation"), rejuvenation.getId());
      assertEquals(MobEffectCategory.BENEFICIAL, rejuvenation.getCategory());
      assertTrue(rejuvenation.supportsInfinity());
      assertEquals(ConditionMath.Scale.LINEAR, rejuvenation.getScale());

      ConditionParticles particles = rejuvenation.getDefaultParticles();
      assertSame(ParticleTypes.HEART, particles.particle());
      assertEquals(0.5f, particles.perSecond());
      assertEquals(3, particles.burst());
      assertEquals(0.0f, particles.speed());
   }

   @Test
   void linearPercentagesScaleTheHealRate(){
      List<ConditionInstance> instances = List.of(
            new ConditionInstance(Conditions.REJUVENATION, Identifier.fromNamespaceAndPath("test", "regen"), 20, 4.0f),
            new ConditionInstance(Conditions.REJUVENATION, Identifier.fromNamespaceAndPath("test", "boost"), 20, 0.25f, Operation.ADD_MULTIPLIED_TOTAL));
      assertEquals(5.0f, ConditionMath.combine(instances, Conditions.REJUVENATION.value()).value(), 1e-6f);
   }

   @Test
   void nonStackingPercentagesAreRejected(){
      // A lone percentage of a linear condition could only ever be 0
      assertThrows(IllegalArgumentException.class, () -> new ConditionInstance(Conditions.REJUVENATION, Identifier.fromNamespaceAndPath("test", "boost"), 20, 0.25f, false, true, Operation.ADD_MULTIPLIED_BASE));
   }

   @Test
   void infinitySurvivesTheCap(){
      ConditionInstance endless = new ConditionInstance(Conditions.REJUVENATION, Identifier.fromNamespaceAndPath("test", "endless"), 20, Float.POSITIVE_INFINITY);
      assertEquals(Float.POSITIVE_INFINITY, ConditionMath.combine(List.of(endless), Conditions.REJUVENATION.value()).value());
   }
}
