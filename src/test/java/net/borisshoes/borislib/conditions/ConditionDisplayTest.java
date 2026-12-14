package net.borisshoes.borislib.conditions;

import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.data.AtlasIds;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.chat.contents.objects.AtlasSprite;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ConditionDisplayTest {
   private static final float INF = Float.POSITIVE_INFINITY;
   private static final Identifier ID = Identifier.fromNamespaceAndPath("test", "source");

   @BeforeAll
   static void bootstrap(){
      // Icons of the built-in conditions come from the graphic element registry
      SharedConstants.tryDetectVersion();
      Bootstrap.bootStrap();
   }

   private static Condition condition(MobEffectCategory category){
      return new Condition(Identifier.fromNamespaceAndPath("test", "condition"), category, INF) {
         @Override
         public void onTick(MinecraftServer server, LivingEntity entity, float value){
         }

         @Override
         public ConditionMath.Scale getScale(){
            return ConditionMath.Scale.ATTENUATE;
         }
      };
   }

   private static ConditionInstance instance(float value, Operation operation){
      return new ConditionInstance(Holder.direct(condition(MobEffectCategory.NEUTRAL)), ID, 20, value, operation);
   }

   private static String value(float value){
      return ConditionDisplay.value(instance(value, Operation.ADD_VALUE)).getString();
   }

   private static Object[] percentArgs(float value, Operation operation, String key){
      TranslatableContents contents = (TranslatableContents) ConditionDisplay.value(instance(value, operation)).getContents();
      assertEquals(key, contents.getKey());
      return contents.getArgs();
   }

   @Test
   void secondsRoundUp(){
      assertEquals(0, ConditionDisplay.secondsLeft(0));
      assertEquals(1, ConditionDisplay.secondsLeft(1));
      assertEquals(1, ConditionDisplay.secondsLeft(20));
      assertEquals(2, ConditionDisplay.secondsLeft(21));
      assertEquals(60, ConditionDisplay.secondsLeft(1200));
      assertEquals(107374183, ConditionDisplay.secondsLeft(Integer.MAX_VALUE));
      assertEquals(107374182, ConditionDisplay.secondsLeft(Integer.MAX_VALUE - 7));
   }

   @Test
   void timeLeftFormats(){
      assertEquals("∞", ConditionDisplay.timeLeft(ConditionInstance.INFINITE_DURATION).getString());
      assertEquals("0:00", ConditionDisplay.timeLeft(0).getString());
      assertEquals("0:01", ConditionDisplay.timeLeft(1).getString());
      assertEquals("0:01", ConditionDisplay.timeLeft(20).getString());
      assertEquals("0:59", ConditionDisplay.timeLeft(1180).getString());
      assertEquals("1:00", ConditionDisplay.timeLeft(1200).getString());
      assertEquals("1:01", ConditionDisplay.timeLeft(1201).getString());
      assertEquals("59:59", ConditionDisplay.timeLeft(71980).getString());
      assertEquals("1:00:00", ConditionDisplay.timeLeft(71981).getString());
      assertEquals("10:05:09", ConditionDisplay.timeLeft((10 * 3600 + 5 * 60 + 9) * 20).getString());
      assertEquals("29826:09:43", ConditionDisplay.timeLeft(Integer.MAX_VALUE).getString());
   }

   @Test
   void timeLeftOfAnInstance(){
      Holder<Condition> holder = Holder.direct(condition(MobEffectCategory.NEUTRAL));
      ConditionInstance timed = new ConditionInstance(holder, ID, 1200, 1.0f);
      timed.setTimer(1100);
      assertEquals("0:05", ConditionDisplay.timeLeft(timed).getString());
      assertEquals("∞", ConditionDisplay.timeLeft(new ConditionInstance(holder, ID, ConditionInstance.INFINITE_DURATION, 1.0f)).getString());
   }

   @Test
   void magnitudesAreSignedAndTrimmed(){
      assertEquals("+1.5", value(1.5f));
      assertEquals("+2", value(2.0f));
      assertEquals("+10", value(10.0f));
      assertEquals("+100", value(100.0f));
      assertEquals("+1.23", value(1.234f));
      assertEquals("+0.05", value(0.05f));
      assertEquals("-0.25", value(-0.25f));
      assertEquals("-3", value(-3.0f));
      assertEquals("+0", value(0.0f));
      // Tiny negatives round to zero instead of showing -0
      assertEquals("+0", value(-0.001f));
      assertEquals("+∞", value(INF));
   }

   @Test
   void percentagesUseTheirOwnKeys(){
      assertArrayEquals(new Object[]{"+15"}, percentArgs(0.15f, Operation.ADD_MULTIPLIED_BASE, "text.borislib.condition_value.multiplied_base"));
      assertArrayEquals(new Object[]{"-20"}, percentArgs(-0.2f, Operation.ADD_MULTIPLIED_TOTAL, "text.borislib.condition_value.multiplied_total"));
      assertArrayEquals(new Object[]{"+12.5"}, percentArgs(0.125f, Operation.ADD_MULTIPLIED_BASE, "text.borislib.condition_value.multiplied_base"));
      assertArrayEquals(new Object[]{"+∞"}, percentArgs(INF, Operation.ADD_MULTIPLIED_TOTAL, "text.borislib.condition_value.multiplied_total"));
   }

   @Test
   void labelPrefersTheName(){
      ConditionInstance unnamed = instance(1.0f, Operation.ADD_VALUE);
      MutableComponent idLabel = ConditionDisplay.label(unnamed, TextColor.AQUA);
      assertEquals("test:source", idLabel.getString());
      assertEquals(TextColor.AQUA, idLabel.getStyle().getColor());

      MutableComponent nameLabel = ConditionDisplay.label(unnamed.withName(Component.literal("Battle Cry")), TextColor.GOLD);
      assertEquals("Battle Cry", nameLabel.getString());
      assertEquals(TextColor.GOLD, nameLabel.getStyle().getColor());
      assertEquals(List.of(Component.literal("Battle Cry")), nameLabel.getSiblings());
   }

   @Test
   void categoryColors(){
      assertEquals(TextColor.GREEN, ConditionDisplay.categoryColor(MobEffectCategory.BENEFICIAL));
      assertEquals(TextColor.RED, ConditionDisplay.categoryColor(MobEffectCategory.HARMFUL));
      assertEquals(TextColor.YELLOW, ConditionDisplay.categoryColor(MobEffectCategory.NEUTRAL));
   }

   @Test
   void totalRoundsAndColors(){
      Condition harmful = condition(MobEffectCategory.HARMFUL);
      MutableComponent total = ConditionDisplay.total(harmful, 1.23456f, false);
      TranslatableContents contents = (TranslatableContents) total.getContents();
      assertEquals("condition.test.condition.name_value", contents.getKey());
      assertArrayEquals(new Object[]{1.23f}, contents.getArgs());
      assertEquals(TextColor.RED, total.getStyle().getColor());

      TranslatableContents infinite = (TranslatableContents) ConditionDisplay.total(harmful, INF, false).getContents();
      assertArrayEquals(new Object[]{"∞"}, infinite.getArgs());

      assertEquals(TextColor.GREEN, ConditionDisplay.total(condition(MobEffectCategory.BENEFICIAL), 1.0f, false).getStyle().getColor());
   }

   @Test
   void iconsAreOnlyAddedWhenAsked(){
      Condition fortitude = Conditions.FORTITUDE.value();
      Component text = Component.literal("text");

      MutableComponent plain = ConditionDisplay.withIcon(fortitude, text, false);
      assertEquals(text, plain);
      assertNotSame(text, plain);

      // A condition without an icon leaves the text alone
      assertEquals(text, ConditionDisplay.withIcon(condition(MobEffectCategory.NEUTRAL), text, true));
      assertEquals(Component.empty(), ConditionDisplay.icon(condition(MobEffectCategory.NEUTRAL)));
   }

   @Test
   void iconIsTheItemAtlasSprite(){
      MutableComponent expected = Component.object(new AtlasSprite(AtlasIds.ITEMS, Identifier.fromNamespaceAndPath("borislib", "item/gui/fortitude")));
      assertEquals(expected, ConditionDisplay.icon(Conditions.FORTITUDE.value()));

      Component text = Component.literal("text");
      MutableComponent labeled = ConditionDisplay.withIcon(Conditions.FORTITUDE.value(), text, true);
      assertEquals(List.of(expected, Component.literal(" "), text), labeled.getSiblings());
   }

   @Test
   void withIconsSkipsConditionsWithoutIcons(){
      Component text = Component.literal("text");
      Condition none = condition(MobEffectCategory.NEUTRAL);
      MutableComponent labeled = ConditionDisplay.withIcons(List.of(Conditions.MIGHT.value(), none, Conditions.FEEBLE.value()), text, true);
      assertEquals(List.of(ConditionDisplay.icon(Conditions.MIGHT.value()), ConditionDisplay.icon(Conditions.FEEBLE.value()), Component.literal(" "), text), labeled.getSiblings());
      assertEquals(text, ConditionDisplay.withIcons(List.of(), text, true));
   }
}
