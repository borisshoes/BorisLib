package net.borisshoes.borislib.conditions;

import net.borisshoes.borislib.conditions.AttributeCondition.Curve;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SimpleAttributeConditionTest {

   @BeforeAll
   static void bootstrap(){
      // Attribute holders and particles live in registries
      SharedConstants.tryDetectVersion();
      Bootstrap.bootStrap();
   }

   @Test
   void wrapsOneAttribute(){
      ConditionParticles particles = ConditionParticles.of(ParticleTypes.HEART, 1.0f, 2, 0.0f);
      Identifier id = Identifier.fromNamespaceAndPath("test", "armor_up");
      SimpleAttributeCondition condition = new SimpleAttributeCondition(id, MobEffectCategory.BENEFICIAL, Float.POSITIVE_INFINITY, Attributes.ARMOR, Curve.AMPLIFY_BASE, particles, true);
      assertEquals(id, condition.getId());
      assertEquals(MobEffectCategory.BENEFICIAL, condition.getCategory());
      assertTrue(condition.supportsInfinity());
      assertEquals(List.of(Attributes.ARMOR), condition.getAttributes());
      assertSame(Curve.AMPLIFY_BASE, condition.getCurve());
      assertEquals(ConditionMath.Scale.AMPLIFY, condition.getScale());
      assertSame(particles, condition.getDefaultParticles());
   }

   @Test
   void builtInAttributeConditions(){
      // Spot checks of the attribute and curve each built-in uses
      assertAttribute(Conditions.ALACRITY.value(), Attributes.BLOCK_BREAK_SPEED, Curve.AMPLIFY_BASE);
      assertAttribute(Conditions.LETHARGY.value(), Attributes.BLOCK_BREAK_SPEED, Curve.ATTENUATE_TOTAL);
      assertAttribute(Conditions.LEVITY.value(), Attributes.GRAVITY, Curve.LINEAR_TOTAL);
      assertAttribute(Conditions.SPAN.value(), Attributes.BLOCK_INTERACTION_RANGE, Curve.AMPLIFY_BASE);
      assertAttribute(Conditions.POISE.value(), Attributes.KNOCKBACK_RESISTANCE, Curve.RESISTANCE);
      assertAttribute(Conditions.DAMPING.value(), Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, Curve.RESISTANCE);
   }

   private static void assertAttribute(Condition condition, Holder<Attribute> attribute, Curve curve){
      SimpleAttributeCondition simple = assertInstanceOf(SimpleAttributeCondition.class, condition);
      assertEquals(List.of(attribute), simple.getAttributes());
      assertSame(curve, simple.getCurve());
      ConditionParticles particles = simple.getDefaultParticles();
      assertSame(ParticleTypes.DUST, particles.particle().getType());
      assertEquals(2.0f, particles.perSecond());
      assertEquals(10, particles.burst());
      assertEquals(0.01f, particles.speed());
   }
}
