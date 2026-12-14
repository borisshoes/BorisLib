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

class FortitudeConditionTest {
   private static final float INF = Float.POSITIVE_INFINITY;

   @BeforeAll
   static void bootstrap(){
      // Built-in conditions are registered with particles from the particle registry
      SharedConstants.tryDetectVersion();
      Bootstrap.bootStrap();
   }

   private static float fortitude(ConditionInstance... instances){
      return ConditionMath.combine(List.of(instances), Conditions.FORTITUDE.value()).value();
   }

   private static ConditionInstance resist(String source, float percent){
      return new ConditionInstance(Conditions.FORTITUDE, Identifier.fromNamespaceAndPath("test", source), 20, percent, Operation.ADD_MULTIPLIED_BASE);
   }

   @Test
   void definition(){
      Condition fortitude = assertInstanceOf(FortitudeCondition.class, Conditions.FORTITUDE.value());
      assertEquals(Identifier.fromNamespaceAndPath("borislib", "fortitude"), fortitude.getId());
      assertEquals(MobEffectCategory.BENEFICIAL, fortitude.getCategory());
      assertTrue(fortitude.supportsInfinity());
      assertEquals(ConditionMath.Scale.ATTENUATE, fortitude.getScale());

      ConditionParticles particles = fortitude.getDefaultParticles();
      assertSame(ParticleTypes.FALLING_OBSIDIAN_TEAR, particles.particle());
      assertEquals(2.0f, particles.perSecond());
      assertEquals(20, particles.burst());
      assertEquals(0.0f, particles.speed());
   }

   @Test
   void magnitudeAttenuatesDamageTaken(){
      // The damage hook multiplies incoming damage by ratio(vulnerability, fortitude)
      assertEquals(0.5f, ConditionMath.ratio(0.0f, 1.0f));
      assertEquals(0.25f, ConditionMath.ratio(0.0f, 3.0f));
      assertEquals(0.0f, ConditionMath.ratio(0.0f, INF));
      // Infinite Fortitude beats infinite Vulnerability
      assertEquals(0.0f, ConditionMath.ratio(INF, INF));
   }

   @Test
   void resistancePercentagesAddUp(){
      float m = fortitude(resist("armor", 0.15f), resist("potion", 0.20f));
      assertEquals(0.65f, ConditionMath.ratio(0.0f, m), 1e-6f);
      assertEquals(INF, fortitude(resist("armor", 0.6f), resist("potion", 0.4f)));
   }

   @Test
   void tickDoesNothing(){
      assertDoesNotThrow(() -> Conditions.FORTITUDE.value().onTick(null, null, 1.0f));
   }
}
