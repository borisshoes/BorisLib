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

class CelerityConditionTest {

   @BeforeAll
   static void bootstrap(){
      // Built-in conditions are registered with particles and attributes from the vanilla registries
      SharedConstants.tryDetectVersion();
      Bootstrap.bootStrap();
   }

   @Test
   void definition(){
      AttributeCondition celerity = assertInstanceOf(CelerityCondition.class, Conditions.CELERITY.value());
      assertEquals(Identifier.fromNamespaceAndPath("borislib", "celerity"), celerity.getId());
      assertEquals(MobEffectCategory.BENEFICIAL, celerity.getCategory());
      assertEquals(Float.MAX_VALUE, celerity.getCap());
      assertEquals(List.of(Attributes.MOVEMENT_SPEED), celerity.getAttributes());
      assertSame(Curve.AMPLIFY_BASE, celerity.getCurve());
      assertEquals(ConditionMath.Scale.AMPLIFY, celerity.getScale());
      assertEquals(Operation.ADD_MULTIPLIED_BASE, celerity.modifierOperation());

      ConditionParticles particles = celerity.getDefaultParticles();
      assertSame(ParticleTypes.DUST, particles.particle().getType());
      assertEquals(2.0f, particles.perSecond());
      assertEquals(10, particles.burst());
      assertEquals(0.01f, particles.speed());
   }

   @Test
   void magnitudeAddsBaseSpeed(){
      AttributeCondition celerity = (AttributeCondition) Conditions.CELERITY.value();
      // A magnitude of 0.5 adds 50% of base speed
      assertEquals(0.15, AttributeConditionTest.effect(celerity, Attributes.MOVEMENT_SPEED, 0.1, 0.5f), 1e-9);
      assertEquals(0.1, AttributeConditionTest.effect(celerity, Attributes.MOVEMENT_SPEED, 0.1, 0.0f), 1e-9);
   }

   @Test
   void percentagesAddUp(){
      List<ConditionInstance> instances = List.of(
            new ConditionInstance(Conditions.CELERITY, Identifier.fromNamespaceAndPath("test", "boots"), 20, 0.15f, Operation.ADD_MULTIPLIED_BASE),
            new ConditionInstance(Conditions.CELERITY, Identifier.fromNamespaceAndPath("test", "potion"), 20, 0.20f, Operation.ADD_MULTIPLIED_BASE));
      assertEquals(0.35f, ConditionMath.combine(instances, Conditions.CELERITY.value()).value(), 1e-6f);
   }

   @Test
   void infinityClampsToTheCap(){
      ConditionInstance endless = new ConditionInstance(Conditions.CELERITY, Identifier.fromNamespaceAndPath("test", "endless"), 20, Float.POSITIVE_INFINITY);
      assertEquals(Float.MAX_VALUE, ConditionMath.combine(List.of(endless), Conditions.CELERITY.value()).value());
   }
}
