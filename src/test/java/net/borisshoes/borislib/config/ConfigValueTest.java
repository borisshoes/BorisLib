package net.borisshoes.borislib.config;

import net.borisshoes.borislib.config.values.IntConfigValue;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ConfigValueTest {

   @Test
   void translationKeysUseSnakeCaseNames(){
      assertEquals("command.mymod.max_power.comment", ConfigValue.getTranslation("maxPower", "mymod", "comment"));
      assertEquals("command.mymod.enabled.getter_setter", ConfigValue.getTranslation("enabled", "mymod", "getter_setter"));
      assertEquals("command.mymod.a_long_setting_name.comment", ConfigValue.getTranslation("aLongSettingName", "mymod", "comment"));
      // A run of capitals is one word
      assertEquals("command.mymod.max_hpvalue.comment", ConfigValue.getTranslation("maxHPValue", "mymod", "comment"));
      assertEquals("command.mymod.already_snake.comment", ConfigValue.getTranslation("already_snake", "mymod", "comment"));
   }

   @Test
   void commentAndErrorKeys(){
      IntConfigValue value = new IntConfigValue("conditionRecordExpiryDays", 0);
      assertEquals("command.borislib.condition_record_expiry_days.comment", value.getComment("borislib"));
      assertEquals("command.borislib.error", ConfigValue.getErrorTranslation("borislib"));
   }

   @Test
   void nameIsKeptAsGiven(){
      assertEquals("maxPower", new IntConfigValue("maxPower", 1).getName());
   }

   @Test
   void setValueFiresOnSet(){
      List<Integer> seen = new ArrayList<>();
      IntConfigValue value = new IntConfigValue("count", 3);
      assertSame(value, value.setOnSet(seen::add));
      value.setValue(5);
      value.setValue(5);
      assertEquals(List.of(5, 5), seen);
      assertEquals("5", value.getValueString());
   }

   @Test
   void resetValueRestoresDefaultAndFiresOnSet(){
      List<Integer> seen = new ArrayList<>();
      IntConfigValue value = new IntConfigValue("count", 3);
      value.setValue(9);
      value.setOnSet(seen::add);
      value.resetValue();
      assertEquals("3", value.getValueString());
      assertEquals(List.of(3), seen);
   }

   @Test
   void defaultValueStringDoesNotDisturbTheValue(){
      List<Integer> seen = new ArrayList<>();
      IntConfigValue value = new IntConfigValue("count", 3);
      value.setValue(9);
      value.setOnSet(seen::add);
      assertEquals("3", value.getDefaultValueString());
      assertEquals("9", value.getValueString());
      assertEquals(List.of(), seen);
   }

   @Test
   void validatePassesWithoutValidator(){
      assertTrue(new IntConfigValue("count", 3).validate(-100, null));
   }

   @Test
   void validateRunsPredicateAndReportsFailures(){
      List<Integer> failures = new ArrayList<>();
      IntConfigValue value = new IntConfigValue("count", 3);
      Validator<Integer> validator = new Validator<>(i -> i % 2 == 0, (i, ctx) -> {
         assertNull(ctx);
         failures.add(i);
      });
      assertSame(value, value.setValidator(validator));
      assertTrue(value.validate(4, null));
      assertFalse(value.validate(5, null));
      assertFalse(value.validate(7, null));
      assertEquals(List.of(5, 7), failures);
   }

   @Test
   void validateDoesNotChangeTheValue(){
      IntConfigValue value = new IntConfigValue("count", 3);
      value.setValidator(new Validator<>(i -> false, (i, ctx) -> {}));
      value.validate(8, null);
      assertEquals("3", value.getValueString());
   }
}
