package net.borisshoes.borislib.conditions;

import net.minecraft.SharedConstants;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ConditionTest {
   private static final float INF = Float.POSITIVE_INFINITY;
   private static final Identifier ID = Identifier.fromNamespaceAndPath("test", "some_condition");

   @BeforeAll
   static void bootstrap(){
      // Icons and default particles go through registries
      SharedConstants.tryDetectVersion();
      Bootstrap.bootStrap();
   }

   private static Condition condition(Identifier id, MobEffectCategory category){
      return new Condition(id, category) {
         @Override
         public void onTick(MinecraftServer server, LivingEntity entity, float value){
         }
      };
   }

   private static Condition condition(Identifier id, float cap){
      return new Condition(id, MobEffectCategory.NEUTRAL, cap) {
         @Override
         public void onTick(MinecraftServer server, LivingEntity entity, float value){
         }
      };
   }

   private static TranslatableContents translatable(Component component){
      return (TranslatableContents) component.getContents();
   }

   @Test
   void shortConstructorIsFinite(){
      Condition finite = condition(ID, MobEffectCategory.HARMFUL);
      assertEquals(Float.MAX_VALUE, finite.getCap());
      assertFalse(finite.supportsInfinity());
      assertEquals(ID, finite.getId());
      assertEquals(MobEffectCategory.HARMFUL, finite.getCategory());
   }

   @Test
   void infiniteCapOptsIn(){
      Condition infinite = condition(ID, INF);
      assertEquals(INF, infinite.getCap());
      assertTrue(infinite.supportsInfinity());
      assertFalse(condition(ID, 5.0f).supportsInfinity());
      assertEquals(Float.MIN_VALUE, condition(ID, Float.MIN_VALUE).getCap());
   }

   @Test
   void rejectsNonPositiveCaps(){
      assertThrows(IllegalArgumentException.class, () -> condition(ID, -0.0f));
      assertThrows(IllegalArgumentException.class, () -> condition(ID, Float.NEGATIVE_INFINITY));
   }

   @Test
   void categoryPredicates(){
      Condition good = condition(ID, MobEffectCategory.BENEFICIAL);
      assertTrue(good.isBeneficial());
      assertFalse(good.isHarmful());
      assertFalse(good.isNeutral());

      Condition bad = condition(ID, MobEffectCategory.HARMFUL);
      assertFalse(bad.isBeneficial());
      assertTrue(bad.isHarmful());
      assertFalse(bad.isNeutral());

      Condition neither = condition(ID, MobEffectCategory.NEUTRAL);
      assertFalse(neither.isBeneficial());
      assertFalse(neither.isHarmful());
      assertTrue(neither.isNeutral());
   }

   @Test
   void defaults(){
      Condition plain = condition(ID, MobEffectCategory.NEUTRAL);
      assertEquals(ConditionMath.Scale.LINEAR, plain.getScale());
      assertSame(ConditionParticles.NONE, plain.getDefaultParticles());
      assertNull(plain.getIcon());
   }

   @Test
   void translationKeys(){
      Condition plain = condition(ID, MobEffectCategory.NEUTRAL);
      assertEquals("condition.test.some_condition.name", plain.getTranslationKey());
      assertEquals("condition.test.some_condition.name", translatable(plain.getName()).getKey());
      assertEquals(0, translatable(plain.getName()).getArgs().length);
   }

   @Test
   void nameWithValueEmbedsTheMagnitude(){
      Condition plain = condition(ID, INF);
      TranslatableContents finite = translatable(plain.getNameWithValue(2.5f));
      assertEquals("condition.test.some_condition.name_value", finite.getKey());
      assertArrayEquals(new Object[]{2.5f}, finite.getArgs());

      TranslatableContents zero = translatable(plain.getNameWithValue(0.0f));
      assertArrayEquals(new Object[]{0.0f}, zero.getArgs());

      TranslatableContents infinite = translatable(plain.getNameWithValue(INF));
      assertArrayEquals(new Object[]{"∞"}, infinite.getArgs());
   }

   @Test
   void equalityIsById(){
      Condition first = condition(ID, MobEffectCategory.HARMFUL);
      Condition sameId = condition(ID, INF);
      Condition otherId = condition(Identifier.fromNamespaceAndPath("test", "other"), MobEffectCategory.HARMFUL);
      assertEquals(first, first);
      assertEquals(first, sameId);
      assertEquals(first.hashCode(), sameId.hashCode());
      assertNotEquals(first, otherId);
      assertNotEquals(first, null);
      assertNotEquals(first, ID);
   }

   @Test
   void sanitizeValueEdges(){
      Condition finite = condition(ID, MobEffectCategory.NEUTRAL);
      assertEquals(Float.MAX_VALUE, finite.sanitizeValue(INF));
      assertEquals(0.0f, finite.sanitizeValue(Float.NEGATIVE_INFINITY));
      // Negative zero comes back as positive zero
      assertEquals(0.0f, finite.sanitizeValue(-0.0f));
      assertEquals(Float.MIN_VALUE, finite.sanitizeValue(Float.MIN_VALUE));
      assertEquals(Float.MAX_VALUE, finite.sanitizeValue(Float.MAX_VALUE));

      Condition infinite = condition(ID, INF);
      assertEquals(INF, infinite.sanitizeValue(INF));
      assertEquals(0.0f, infinite.sanitizeValue(Float.NaN));
      assertEquals(123.5f, infinite.sanitizeValue(123.5f));
   }

   @Test
   void builtInConditionsHaveIcons(){
      Condition fortitude = Conditions.FORTITUDE.value();
      assertNotNull(fortitude.getIcon());
      assertEquals(fortitude.getId(), fortitude.getIcon().id());
   }
}
