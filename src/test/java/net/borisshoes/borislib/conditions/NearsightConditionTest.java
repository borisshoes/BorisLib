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

class NearsightConditionTest {
   private static final float INF = Float.POSITIVE_INFINITY;

   @BeforeAll
   static void bootstrap(){
      // NearsightCondition's particle spec references the particle registry
      SharedConstants.tryDetectVersion();
      Bootstrap.bootStrap();
   }

   @Test
   void radiusShrinksWithIntensity(){
      assertEquals(256.0f, NearsightCondition.radiusForMagnitude(0.0f));
      assertEquals(128.0f, NearsightCondition.radiusForMagnitude(1.0f));
      assertEquals(85.33f, NearsightCondition.radiusForMagnitude(2.0f), 0.01f);
      assertEquals(64.0f, NearsightCondition.radiusForMagnitude(3.0f));
      assertEquals(16.0f, NearsightCondition.radiusForMagnitude(15.0f));
      assertEquals(NearsightCondition.MIN_RADIUS, NearsightCondition.radiusForMagnitude(1000.0f));
      assertEquals(NearsightCondition.MIN_RADIUS, NearsightCondition.radiusForMagnitude(INF));
   }

   @Test
   void magnitudeIsTheInverseOfRadius(){
      assertEquals(0.0f, NearsightCondition.magnitudeForRadius(256.0f));
      assertEquals(0.0f, NearsightCondition.magnitudeForRadius(512.0f));
      assertEquals(1.0f, NearsightCondition.magnitudeForRadius(128.0f));
      assertEquals(7.0f, NearsightCondition.magnitudeForRadius(32.0f));
      assertEquals(INF, NearsightCondition.magnitudeForRadius(NearsightCondition.MIN_RADIUS));
      assertEquals(INF, NearsightCondition.magnitudeForRadius(0.5f));
   }

   @Test
   void radiusBounds(){
      assertEquals(256.0f, NearsightCondition.REFERENCE_RADIUS);
      assertEquals(1.0f, NearsightCondition.MIN_RADIUS);
      assertEquals(32.0f, NearsightCondition.radiusForMagnitude(7.0f));
      // 255 is where the curve meets the floor
      assertEquals(NearsightCondition.MIN_RADIUS, NearsightCondition.radiusForMagnitude(255.0f));
      assertEquals(NearsightCondition.MIN_RADIUS, NearsightCondition.radiusForMagnitude(Float.MAX_VALUE));
      for(float m = 0.0f; m < 300.0f; m += 0.5f){
         float radius = NearsightCondition.radiusForMagnitude(m);
         assertTrue(radius >= NearsightCondition.MIN_RADIUS && radius <= NearsightCondition.REFERENCE_RADIUS, "m=" + m);
         assertTrue(radius >= NearsightCondition.radiusForMagnitude(m + 0.5f), "radius must not grow with m=" + m);
      }
   }

   @Test
   void radiusRoundTripsThroughMagnitude(){
      for(float m : new float[]{0.0f, 0.25f, 1.0f, 3.0f, 10.0f, 100.0f, 254.0f}){
         assertEquals(m, NearsightCondition.magnitudeForRadius(NearsightCondition.radiusForMagnitude(m)), 1e-3f, "m=" + m);
      }
      for(float r : new float[]{2.0f, 16.0f, 100.0f, 255.0f}){
         assertEquals(r, NearsightCondition.radiusForMagnitude(NearsightCondition.magnitudeForRadius(r)), 1e-3f, "r=" + r);
      }
   }

   @Test
   void builtInDefinition(){
      Condition nearsight = Conditions.NEARSIGHT.value();
      assertInstanceOf(NearsightCondition.class, nearsight);
      assertEquals(MobEffectCategory.HARMFUL, nearsight.getCategory());
      assertTrue(nearsight.supportsInfinity());
      assertEquals(ConditionMath.Scale.ATTENUATE, nearsight.getScale());
      ConditionParticles particles = nearsight.getDefaultParticles();
      assertSame(ParticleTypes.LARGE_SMOKE, particles.particle());
      assertEquals(2.0f, particles.perSecond());
      assertEquals(8, particles.burst());
      assertEquals(0.04f, particles.speed());
   }

   @Test
   void percentagesShrinkTheRadius(){
      // On the attenuating scale a 50% Nearsight halves the sight radius
      float half = ConditionMath.combine(List.of(new ConditionInstance(Conditions.NEARSIGHT, Identifier.fromNamespaceAndPath("test", "fog"), 20, 0.5f, Operation.ADD_MULTIPLIED_BASE)), Conditions.NEARSIGHT.value()).value();
      assertEquals(128.0f, NearsightCondition.radiusForMagnitude(half), 1e-3f);
   }
}
