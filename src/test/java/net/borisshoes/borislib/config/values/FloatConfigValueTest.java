package net.borisshoes.borislib.config.values;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.borisshoes.borislib.config.ConfigValue;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FloatConfigValueTest {

   @BeforeAll
   static void bootstrap(){
      SharedConstants.tryDetectVersion();
      Bootstrap.bootStrap();
   }

   private static FloatConfigValue limited(float min, float max){
      return new FloatConfigValue("volume", min, new FloatConfigValue.FloatLimits(min, max));
   }

   private static Object parseArgument(ConfigValue<?> value, String input) throws CommandSyntaxException{
      return value.getArgumentType().parse(new StringReader(input));
   }

   @Test
   void parsesDecimalsAndExponents(){
      FloatConfigValue value = new FloatConfigValue("volume", 1.0f);
      assertEquals(0.75f, value.getFromString("0.75"));
      assertEquals(-3.5f, value.getFromString("-3.5"));
      assertEquals(1200.0f, value.getFromString("1.2e3"));
      assertEquals(0.5f, value.getFromString("0.5f"));
   }

   @Test
   void defaultLimitsAllowNegatives(){
      FloatConfigValue value = new FloatConfigValue("volume", 1.0f);
      assertEquals(-5.0f, value.getFromString("-5"));
      assertEquals(0.0f, value.getFromString("0"));
      // Too large for a float parses as infinity and is clamped to the default limit
      assertEquals(Float.MAX_VALUE, value.getFromString("1e39"));
      assertEquals(-Float.MAX_VALUE, value.getFromString("-1e39"));
   }

   @Test
   void clampsToLimits(){
      FloatConfigValue value = limited(0.0f, 1.0f);
      assertEquals(0.0f, value.getFromString("-0.5"));
      assertEquals(1.0f, value.getFromString("1.5"));
      assertEquals(0.5f, value.getFromString("0.5"));
      assertEquals(1.0f, value.getFromString("Infinity"));
   }

   @Test
   void nanIsNotClamped(){
      // Pins current behaviour: NaN passes through the clamp, so a config file can bypass the limits
      assertTrue(Float.isNaN(limited(0.0f, 1.0f).getFromString("NaN")));
   }

   @Test
   void minOnlyLimitsClampBelowOnly(){
      FloatConfigValue value = new FloatConfigValue("volume", 1.0f, new FloatConfigValue.FloatLimits(1.0f));
      assertEquals(1.0f, value.getFromString("0.5"));
      assertEquals(1e30f, value.getFromString("1e30"));
   }

   @Test
   void equalMinAndMaxPinTheValue() throws CommandSyntaxException{
      FloatConfigValue value = limited(0.25f, 0.25f);
      assertEquals(0.25f, value.getFromString("-1"));
      assertEquals(0.25f, value.getFromString("1"));
      assertEquals(0.25f, parseArgument(value, "0.25"));
      assertThrows(CommandSyntaxException.class, () -> parseArgument(value, "0.3"));
      assertThrows(CommandSyntaxException.class, () -> parseArgument(value, "0.2"));
   }

   @Test
   void rejectsTextThatIsNotANumber(){
      FloatConfigValue value = limited(0.0f, 1.0f);
      assertThrows(NumberFormatException.class, () -> value.getFromString("loud"));
      assertThrows(NumberFormatException.class, () -> value.getFromString(""));
   }

   @Test
   void argumentTypeEnforcesLimits() throws CommandSyntaxException{
      FloatConfigValue value = limited(0.0f, 1.0f);
      assertEquals(0.0f, parseArgument(value, "0"));
      assertEquals(0.5f, parseArgument(value, "0.5"));
      assertEquals(1.0f, parseArgument(value, "1"));
      assertThrows(CommandSyntaxException.class, () -> parseArgument(value, "-0.1"));
      assertThrows(CommandSyntaxException.class, () -> parseArgument(value, "1.1"));
   }

   @Test
   void argumentTypeWithDefaultLimitsAcceptsNegatives() throws CommandSyntaxException{
      assertEquals(-123.5f, parseArgument(new FloatConfigValue("volume", 1.0f), "-123.5"));
   }

   @Test
   void suggestsNothing(){
      assertTrue(limited(0.0f, 1.0f).getSuggestions(null, new SuggestionsBuilder("", 0)).join().isEmpty());
   }

   @Test
   void valueStringFallsBackToDefault(){
      FloatConfigValue value = new FloatConfigValue("volume", 0.5f);
      assertEquals("0.5", value.getValueString());
      value.setValue(0.75f);
      assertEquals("0.75", value.getValueString());
      assertEquals("0.5", value.getDefaultValueString());
   }

   @Test
   void valueStringRoundTrips(){
      FloatConfigValue value = new FloatConfigValue("volume", 0.5f);
      float[] samples = {-1.5f, 0.0f, 0.1f, 1.0f / 3.0f, 123456.79f};
      for(float sample : samples){
         value.setValue(sample);
         assertEquals(sample, value.getFromString(value.getValueString()));
      }
   }
}
