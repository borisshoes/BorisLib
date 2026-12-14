package net.borisshoes.borislib.conditions;

import net.borisshoes.borislib.conditions.AttributeCondition.Curve;
import net.minecraft.SharedConstants;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TorporConditionTest {

   @BeforeAll
   static void bootstrap(){
      // Built-in conditions are registered with particles and attributes from the vanilla registries
      SharedConstants.tryDetectVersion();
      Bootstrap.bootStrap();
   }

   @Test
   void definition(){
      AttributeCondition torpor = assertInstanceOf(TorporCondition.class, Conditions.TORPOR.value());
      assertEquals(Identifier.fromNamespaceAndPath("borislib", "torpor"), torpor.getId());
      assertEquals(MobEffectCategory.HARMFUL, torpor.getCategory());
      assertTrue(torpor.supportsInfinity());
      assertEquals(List.of(Attributes.MOVEMENT_SPEED), torpor.getAttributes());
      assertSame(Curve.ATTENUATE_TOTAL, torpor.getCurve());
      assertEquals(ConditionMath.Scale.ATTENUATE, torpor.getScale());
      assertEquals(Operation.ADD_MULTIPLIED_TOTAL, torpor.modifierOperation());

      ConditionParticles particles = torpor.getDefaultParticles();
      assertSame(ParticleTypes.DUST, particles.particle().getType());
      assertEquals(2.0f, particles.perSecond());
      assertEquals(10, particles.burst());
      assertEquals(0.01f, particles.speed());
   }

   @Test
   void magnitudeAttenuatesSpeed(){
      AttributeCondition torpor = (AttributeCondition) Conditions.TORPOR.value();
      assertEquals(0.05, AttributeConditionTest.effect(torpor, Attributes.MOVEMENT_SPEED, 0.1, 1.0f), 1e-9);
      assertEquals(0.025, AttributeConditionTest.effect(torpor, Attributes.MOVEMENT_SPEED, 0.1, 3.0f), 1e-9);
      // Infinity is a full root
      assertEquals(-1.0, torpor.modifierValue(Float.POSITIVE_INFINITY));
      assertEquals(0.0, AttributeConditionTest.effect(torpor, Attributes.MOVEMENT_SPEED, 0.1, Float.POSITIVE_INFINITY), 1e-9);
   }

   @Test
   void percentagesReduceSpeed(){
      // 15% + 20% slow leaves 65% of the speed
      List<ConditionInstance> instances = List.of(
            new ConditionInstance(Conditions.TORPOR, Identifier.fromNamespaceAndPath("test", "web"), 20, 0.15f, Operation.ADD_MULTIPLIED_BASE),
            new ConditionInstance(Conditions.TORPOR, Identifier.fromNamespaceAndPath("test", "snow"), 20, 0.20f, Operation.ADD_MULTIPLIED_BASE));
      float m = ConditionMath.combine(instances, Conditions.TORPOR.value()).value();
      assertEquals(0.065, AttributeConditionTest.effect((AttributeCondition) Conditions.TORPOR.value(), Attributes.MOVEMENT_SPEED, 0.1, m), 1e-7);
   }
}
