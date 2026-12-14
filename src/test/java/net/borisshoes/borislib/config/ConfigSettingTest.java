package net.borisshoes.borislib.config;

import net.borisshoes.borislib.config.values.BooleanConfigValue;
import net.borisshoes.borislib.config.values.IntConfigValue;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ConfigSettingTest {

   @Test
   void idIsTheSnakeCaseName(){
      assertEquals("testmod_features_enabled", new ConfigSetting<>(new BooleanConfigValue("testmodFeaturesEnabled", false)).getId());
      assertEquals("simple", new ConfigSetting<>(new BooleanConfigValue("simple", false)).getId());
   }

   @Test
   void nameIsTheValueName(){
      assertEquals("conditionRecordExpiryDays", new ConfigSetting<>(new IntConfigValue("conditionRecordExpiryDays", 0)).getName());
   }

   @Test
   void makeConfigValueReturnsTheSameInstance(){
      IntConfigValue value = new IntConfigValue("count", 0);
      IConfigSetting<Integer> setting = new ConfigSetting<>(value);
      assertSame(value, setting.makeConfigValue());
      assertSame(value, setting.makeConfigValue());
   }

   @Test
   void rejectsNullValue(){
      assertThrows(NullPointerException.class, () -> new ConfigSetting<Integer>(null));
   }

   @Test
   void equalityFollowsTheWrappedValue(){
      IntConfigValue value = new IntConfigValue("count", 0);
      assertEquals(new ConfigSetting<>(value), new ConfigSetting<>(value));
      assertNotEquals(new ConfigSetting<>(value), new ConfigSetting<>(new IntConfigValue("count", 0)));
   }
}
