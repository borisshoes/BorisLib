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

class MightConditionTest {
   private static final float INF = Float.POSITIVE_INFINITY;

   @BeforeAll
   static void bootstrap(){
      // Built-in conditions are registered with particles from the particle registry
      SharedConstants.tryDetectVersion();
      Bootstrap.bootStrap();
   }

   @Test
   void definition(){
      Condition might = assertInstanceOf(MightCondition.class, Conditions.MIGHT.value());
      assertEquals(Identifier.fromNamespaceAndPath("borislib", "might"), might.getId());
      assertEquals(MobEffectCategory.BENEFICIAL, might.getCategory());
      assertEquals(Float.MAX_VALUE, might.getCap());
      assertFalse(might.supportsInfinity());
      assertEquals(ConditionMath.Scale.AMPLIFY, might.getScale());

      ConditionParticles particles = might.getDefaultParticles();
      assertSame(ParticleTypes.TRIAL_SPAWNER_DETECTED_PLAYER, particles.particle());
      assertEquals(2.0f, particles.perSecond());
      assertEquals(10, particles.burst());
      assertEquals(0.01f, particles.speed());
   }

   @Test
   void magnitudeAmplifiesDamageDealt(){
      // The damage hook multiplies outgoing damage by ratio(might, feeble)
      assertEquals(2.0f, ConditionMath.ratio(1.0f, 0.0f));
      assertEquals(1.0f, ConditionMath.ratio(1.0f, 1.0f));
      // The largest finite Might still loses to infinite Feeble
      assertEquals(0.0f, ConditionMath.ratio(Float.MAX_VALUE, INF));
   }

   @Test
   void compoundingPercentages(){
      List<ConditionInstance> instances = List.of(
            new ConditionInstance(Conditions.MIGHT, Identifier.fromNamespaceAndPath("test", "rage"), 20, 0.15f, Operation.ADD_MULTIPLIED_TOTAL),
            new ConditionInstance(Conditions.MIGHT, Identifier.fromNamespaceAndPath("test", "potion"), 20, 0.20f, Operation.ADD_MULTIPLIED_TOTAL));
      float m = ConditionMath.combine(instances, Conditions.MIGHT.value()).value();
      assertEquals(1.38f, ConditionMath.amplify(m), 1e-6f);
   }
}
