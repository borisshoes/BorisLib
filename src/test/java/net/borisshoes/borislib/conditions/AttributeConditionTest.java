package net.borisshoes.borislib.conditions;

import net.borisshoes.borislib.conditions.AttributeCondition.Curve;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AttributeConditionTest {
   private static final float INF = Float.POSITIVE_INFINITY;

   @BeforeAll
   static void bootstrap(){
      // Attribute holders live in the attribute registry
      SharedConstants.tryDetectVersion();
      Bootstrap.bootStrap();
   }

   private static AttributeCondition condition(Curve curve, List<Holder<Attribute>> attributes){
      return new AttributeCondition(Identifier.fromNamespaceAndPath("test", "attribute"), MobEffectCategory.NEUTRAL, INF, attributes, curve) {
      };
   }

   /** The attribute value the condition's modifier gives at magnitude {@code m}, on an attribute with the given base. */
   static double effect(AttributeCondition condition, Holder<Attribute> attribute, double base, float m){
      AttributeInstance instance = new AttributeInstance(attribute, changed -> {
      });
      instance.setBaseValue(base);
      instance.addOrUpdateTransientModifier(new AttributeModifier(condition.getId(), condition.modifierValue(m), condition.modifierOperation()));
      return instance.getValue();
   }

   @Test
   void curveOperations(){
      assertEquals(Operation.ADD_MULTIPLIED_BASE, Curve.AMPLIFY_BASE.operation());
      assertEquals(Operation.ADD_MULTIPLIED_TOTAL, Curve.ATTENUATE_TOTAL.operation());
      assertEquals(Operation.ADD_VALUE, Curve.RESISTANCE.operation());
      assertEquals(Operation.ADD_MULTIPLIED_TOTAL, Curve.LINEAR_TOTAL.operation());
   }

   @Test
   void amplifyBaseIsTheMagnitude(){
      assertEquals(0.0, Curve.AMPLIFY_BASE.value(0.0f));
      assertEquals(0.5, Curve.AMPLIFY_BASE.value(0.5f));
      assertEquals(3.0, Curve.AMPLIFY_BASE.value(3.0f));
      assertEquals(Double.POSITIVE_INFINITY, Curve.AMPLIFY_BASE.value(INF));
   }

   @Test
   void attenuateTotalScalesDownToZero(){
      assertEquals(0.0, Curve.ATTENUATE_TOTAL.value(0.0f));
      assertEquals(-0.5, Curve.ATTENUATE_TOTAL.value(1.0f));
      assertEquals(-0.75, Curve.ATTENUATE_TOTAL.value(3.0f));
      assertEquals(-1.0, Curve.ATTENUATE_TOTAL.value(INF));
   }

   @Test
   void resistanceReachesOne(){
      assertEquals(0.0, Curve.RESISTANCE.value(0.0f));
      assertEquals(0.5, Curve.RESISTANCE.value(1.0f));
      assertEquals(0.75, Curve.RESISTANCE.value(3.0f));
      assertEquals(1.0, Curve.RESISTANCE.value(INF));
   }

   @Test
   void linearTotalCanCrossZero(){
      assertEquals(0.0, Curve.LINEAR_TOTAL.value(0.0f), 0.0);
      assertEquals(-0.5, Curve.LINEAR_TOTAL.value(0.5f));
      assertEquals(-1.0, Curve.LINEAR_TOTAL.value(1.0f));
      assertEquals(-2.0, Curve.LINEAR_TOTAL.value(2.0f));
      assertEquals(Double.NEGATIVE_INFINITY, Curve.LINEAR_TOTAL.value(INF));
   }

   @Test
   void scaleFollowsTheCurve(){
      List<Holder<Attribute>> speed = List.of(Attributes.MOVEMENT_SPEED);
      assertEquals(ConditionMath.Scale.AMPLIFY, condition(Curve.AMPLIFY_BASE, speed).getScale());
      assertEquals(ConditionMath.Scale.ATTENUATE, condition(Curve.ATTENUATE_TOTAL, speed).getScale());
      assertEquals(ConditionMath.Scale.ATTENUATE, condition(Curve.RESISTANCE, speed).getScale());
      assertEquals(ConditionMath.Scale.LINEAR, condition(Curve.LINEAR_TOTAL, speed).getScale());
   }

   @Test
   void modifierDefaultsToTheCurve(){
      for(Curve curve : Curve.values()){
         AttributeCondition condition = condition(curve, List.of(Attributes.ARMOR));
         assertSame(curve, condition.getCurve());
         assertEquals(curve.operation(), condition.modifierOperation());
         assertEquals(curve.value(2.0f), condition.modifierValue(2.0f));
      }
   }

   @Test
   void attributesAreCopied(){
      List<Holder<Attribute>> source = new ArrayList<>(List.of(Attributes.ARMOR, Attributes.ARMOR_TOUGHNESS));
      AttributeCondition condition = condition(Curve.AMPLIFY_BASE, source);
      source.clear();
      assertEquals(List.of(Attributes.ARMOR, Attributes.ARMOR_TOUGHNESS), condition.getAttributes());
      assertThrows(UnsupportedOperationException.class, () -> condition.getAttributes().add(Attributes.ARMOR));
   }

   @Test
   void modifierEffectOnAnAttribute(){
      AttributeCondition amplify = condition(Curve.AMPLIFY_BASE, List.of(Attributes.ARMOR));
      assertEquals(15.0, effect(amplify, Attributes.ARMOR, 10.0, 0.5f), 1e-9);

      AttributeCondition attenuate = condition(Curve.ATTENUATE_TOTAL, List.of(Attributes.ARMOR));
      assertEquals(5.0, effect(attenuate, Attributes.ARMOR, 10.0, 1.0f), 1e-9);
      assertEquals(0.0, effect(attenuate, Attributes.ARMOR, 10.0, INF), 1e-9);

      AttributeCondition resistance = condition(Curve.RESISTANCE, List.of(Attributes.KNOCKBACK_RESISTANCE));
      assertEquals(0.75, effect(resistance, Attributes.KNOCKBACK_RESISTANCE, 0.0, 3.0f), 1e-9);
      assertEquals(1.0, effect(resistance, Attributes.KNOCKBACK_RESISTANCE, 0.0, INF), 1e-9);

      // Levity: a gravity factor of -1 reverses gravity at full strength
      AttributeCondition linear = condition(Curve.LINEAR_TOTAL, List.of(Attributes.GRAVITY));
      assertEquals(-0.08, effect(linear, Attributes.GRAVITY, 0.08, ConditionMath.levityForGravityFactor(-1.0f)), 1e-9);
      assertEquals(0.04, effect(linear, Attributes.GRAVITY, 0.08, ConditionMath.levityForGravityFactor(0.5f)), 1e-9);
   }

   @Test
   void tickDoesNothing(){
      assertDoesNotThrow(() -> condition(Curve.AMPLIFY_BASE, List.of(Attributes.ARMOR)).onTick(null, null, 1.0f));
   }
}
