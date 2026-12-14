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

class DoubleConfigValueTest {

   @BeforeAll
   static void bootstrap(){
      SharedConstants.tryDetectVersion();
      Bootstrap.bootStrap();
   }

   private static DoubleConfigValue limited(double min, double max){
      return new DoubleConfigValue("factor", min, new DoubleConfigValue.DoubleLimits(min, max));
   }

   private static Object parseArgument(ConfigValue<?> value, String input) throws CommandSyntaxException{
      return value.getArgumentType().parse(new StringReader(input));
   }

   @Test
   void parsesDecimalsAndExponents(){
      DoubleConfigValue value = limited(-1000.0, 1000.0);
      assertEquals(2.5, value.getFromString("2.5"));
      assertEquals(-0.125, value.getFromString("-0.125"));
      assertEquals(150.0, value.getFromString("1.5e2"));
      assertEquals(3.0, value.getFromString("3"));
      // Double.parseDouble trims and accepts Java's type suffixes
      assertEquals(2.5, value.getFromString(" 2.5 "));
      assertEquals(2.5, value.getFromString("2.5d"));
   }

   @Test
   void clampsToLimits(){
      DoubleConfigValue value = limited(-10.0, 10.0);
      assertEquals(-10.0, value.getFromString("-12.5"));
      assertEquals(10.0, value.getFromString("10.0001"));
      assertEquals(10.0, value.getFromString("1e300"));
      assertEquals(10.0, value.getFromString("Infinity"));
      assertEquals(-10.0, value.getFromString("-Infinity"));
      assertEquals(3.25, value.getFromString("3.25"));
   }

   @Test
   void negativeZeroClampsToZero(){
      // Compared with a delta so the test holds whether the clamp keeps the sign of zero or not
      assertEquals(0.0, limited(0.0, 1.0).getFromString("-0.0"), 0.0);
   }

   @Test
   void nanIsNotClamped(){
      // Pins current behaviour: NaN passes through the clamp, so a config file can bypass the limits
      assertTrue(Double.isNaN(limited(0.0, 1.0).getFromString("NaN")));
   }

   @Test
   void minOnlyLimitsClampBelowOnly(){
      DoubleConfigValue value = new DoubleConfigValue("factor", 0.0, new DoubleConfigValue.DoubleLimits(0.0));
      assertEquals(0.0, value.getFromString("-1"));
      assertEquals(1e308, value.getFromString("1e308"));
   }

   @Test
   void defaultLimitsRejectZeroAndNegatives() throws CommandSyntaxException{
      // Pins current behaviour: DoubleLimits defaults min to Double.MIN_VALUE, the smallest positive double, so
      // zero and negatives are clamped up to it (FloatLimits uses -Float.MAX_VALUE instead)
      DoubleConfigValue value = new DoubleConfigValue("factor", 1.0);
      assertEquals(Double.MIN_VALUE, value.getFromString("0"));
      assertEquals(Double.MIN_VALUE, value.getFromString("-5"));
      assertEquals(Double.MAX_VALUE, value.getFromString(String.valueOf(Double.MAX_VALUE)));
      assertThrows(CommandSyntaxException.class, () -> parseArgument(value, "0"));
      assertThrows(CommandSyntaxException.class, () -> parseArgument(value, "-5"));
      assertEquals(5.0, parseArgument(value, "5"));
   }

   @Test
   void equalMinAndMaxPinTheValue() throws CommandSyntaxException{
      DoubleConfigValue value = limited(2.5, 2.5);
      assertEquals(2.5, value.getFromString("0"));
      assertEquals(2.5, value.getFromString("99"));
      assertEquals(2.5, parseArgument(value, "2.5"));
      assertThrows(CommandSyntaxException.class, () -> parseArgument(value, "2.6"));
      assertThrows(CommandSyntaxException.class, () -> parseArgument(value, "2.4"));
   }

   @Test
   void rejectsTextThatIsNotANumber(){
      DoubleConfigValue value = limited(0.0, 1.0);
      assertThrows(NumberFormatException.class, () -> value.getFromString("abc"));
      assertThrows(NumberFormatException.class, () -> value.getFromString(""));
      assertThrows(NumberFormatException.class, () -> value.getFromString("1,5"));
   }

   @Test
   void argumentTypeEnforcesLimits() throws CommandSyntaxException{
      DoubleConfigValue value = limited(0.5, 2.0);
      assertEquals(0.5, parseArgument(value, "0.5"));
      assertEquals(1.25, parseArgument(value, "1.25"));
      assertEquals(2.0, parseArgument(value, "2"));
      assertThrows(CommandSyntaxException.class, () -> parseArgument(value, "0.4"));
      assertThrows(CommandSyntaxException.class, () -> parseArgument(value, "2.01"));
      assertThrows(CommandSyntaxException.class, () -> parseArgument(value, "NaN"));
   }

   @Test
   void suggestsNothing(){
      assertTrue(limited(0.0, 1.0).getSuggestions(null, new SuggestionsBuilder("", 0)).join().isEmpty());
   }

   @Test
   void valueStringFallsBackToDefault(){
      DoubleConfigValue value = new DoubleConfigValue("factor", 1.5);
      assertEquals("1.5", value.getValueString());
      value.setValue(0.25);
      assertEquals("0.25", value.getValueString());
      assertEquals("1.5", value.getDefaultValueString());
   }

   @Test
   void valueStringRoundTrips(){
      DoubleConfigValue value = limited(-100.0, 100.0);
      double[] samples = {-100.0, -0.1, 0.0, 1.0 / 3.0, 42.42, 100.0};
      for(double sample : samples){
         value.setValue(sample);
         assertEquals(sample, value.getFromString(value.getValueString()));
      }
   }
}
