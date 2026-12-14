package net.borisshoes.borislib.conditions;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.borisshoes.borislib.BorisLib;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.effect.MobEffectCategory;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ConditionsTest {
   private static final String[] LANG_FILES = {
         "assets/borislib/lang/en_us.json", "assets/borislib/lang/es_es.json", "assets/borislib/lang/ru_ru.json",
         "data/borislib/lang/en_us.json", "data/borislib/lang/es_es.json", "data/borislib/lang/ru_ru.json"};

   @BeforeAll
   static void bootstrap(){
      // Built-in conditions are registered with particles and attributes from the vanilla registries
      SharedConstants.tryDetectVersion();
      Bootstrap.bootStrap();
   }

   private record BuiltIn(Holder<Condition> holder, String path, Class<? extends Condition> type, MobEffectCategory category, boolean infinite, ConditionMath.Scale scale) {
   }

   private static List<BuiltIn> builtIns(){
      return List.of(
            new BuiltIn(Conditions.CELERITY, "celerity", CelerityCondition.class, MobEffectCategory.BENEFICIAL, false, ConditionMath.Scale.AMPLIFY),
            new BuiltIn(Conditions.DECAY, "decay", DecayCondition.class, MobEffectCategory.HARMFUL, false, ConditionMath.Scale.LINEAR),
            new BuiltIn(Conditions.FEEBLE, "feeble", FeebleCondition.class, MobEffectCategory.HARMFUL, true, ConditionMath.Scale.ATTENUATE),
            new BuiltIn(Conditions.FORTITUDE, "fortitude", FortitudeCondition.class, MobEffectCategory.BENEFICIAL, true, ConditionMath.Scale.ATTENUATE),
            new BuiltIn(Conditions.MIGHT, "might", MightCondition.class, MobEffectCategory.BENEFICIAL, false, ConditionMath.Scale.AMPLIFY),
            new BuiltIn(Conditions.REJUVENATION, "rejuvenation", RejuvenationCondition.class, MobEffectCategory.BENEFICIAL, true, ConditionMath.Scale.LINEAR),
            new BuiltIn(Conditions.NEARSIGHT, "nearsight", NearsightCondition.class, MobEffectCategory.HARMFUL, true, ConditionMath.Scale.ATTENUATE),
            new BuiltIn(Conditions.TORPOR, "torpor", TorporCondition.class, MobEffectCategory.HARMFUL, true, ConditionMath.Scale.ATTENUATE),
            new BuiltIn(Conditions.VULNERABILITY, "vulnerability", VulnerabilityCondition.class, MobEffectCategory.HARMFUL, false, ConditionMath.Scale.AMPLIFY),
            new BuiltIn(Conditions.ALACRITY, "alacrity", SimpleAttributeCondition.class, MobEffectCategory.BENEFICIAL, false, ConditionMath.Scale.AMPLIFY),
            new BuiltIn(Conditions.LETHARGY, "lethargy", SimpleAttributeCondition.class, MobEffectCategory.HARMFUL, true, ConditionMath.Scale.ATTENUATE),
            new BuiltIn(Conditions.FERVOR, "fervor", SimpleAttributeCondition.class, MobEffectCategory.BENEFICIAL, false, ConditionMath.Scale.AMPLIFY),
            new BuiltIn(Conditions.LASSITUDE, "lassitude", SimpleAttributeCondition.class, MobEffectCategory.HARMFUL, false, ConditionMath.Scale.ATTENUATE),
            new BuiltIn(Conditions.LEVITY, "levity", SimpleAttributeCondition.class, MobEffectCategory.NEUTRAL, false, ConditionMath.Scale.LINEAR),
            new BuiltIn(Conditions.GRAVITAS, "gravitas", SimpleAttributeCondition.class, MobEffectCategory.HARMFUL, false, ConditionMath.Scale.AMPLIFY),
            new BuiltIn(Conditions.SPAN, "span", SimpleAttributeCondition.class, MobEffectCategory.BENEFICIAL, false, ConditionMath.Scale.AMPLIFY),
            new BuiltIn(Conditions.BOUND, "bound", SimpleAttributeCondition.class, MobEffectCategory.HARMFUL, true, ConditionMath.Scale.ATTENUATE),
            new BuiltIn(Conditions.LUNGE, "lunge", SimpleAttributeCondition.class, MobEffectCategory.BENEFICIAL, false, ConditionMath.Scale.AMPLIFY),
            new BuiltIn(Conditions.RESTRAINT, "restraint", SimpleAttributeCondition.class, MobEffectCategory.HARMFUL, true, ConditionMath.Scale.ATTENUATE),
            new BuiltIn(Conditions.BULWARK, "bulwark", SimpleAttributeCondition.class, MobEffectCategory.BENEFICIAL, false, ConditionMath.Scale.AMPLIFY),
            new BuiltIn(Conditions.SUNDER, "sunder", SimpleAttributeCondition.class, MobEffectCategory.HARMFUL, true, ConditionMath.Scale.ATTENUATE),
            new BuiltIn(Conditions.TEMPER, "temper", SimpleAttributeCondition.class, MobEffectCategory.BENEFICIAL, false, ConditionMath.Scale.AMPLIFY),
            new BuiltIn(Conditions.FRACTURE, "fracture", SimpleAttributeCondition.class, MobEffectCategory.HARMFUL, true, ConditionMath.Scale.ATTENUATE),
            new BuiltIn(Conditions.POISE, "poise", SimpleAttributeCondition.class, MobEffectCategory.BENEFICIAL, true, ConditionMath.Scale.ATTENUATE),
            new BuiltIn(Conditions.FALTER, "falter", PassiveCondition.class, MobEffectCategory.HARMFUL, false, ConditionMath.Scale.AMPLIFY),
            new BuiltIn(Conditions.DAMPING, "damping", SimpleAttributeCondition.class, MobEffectCategory.BENEFICIAL, true, ConditionMath.Scale.ATTENUATE),
            new BuiltIn(Conditions.RUPTURE, "rupture", PassiveCondition.class, MobEffectCategory.HARMFUL, false, ConditionMath.Scale.AMPLIFY),
            new BuiltIn(Conditions.VITALITY, "vitality", PassiveCondition.class, MobEffectCategory.BENEFICIAL, false, ConditionMath.Scale.AMPLIFY),
            new BuiltIn(Conditions.BLIGHT, "blight", PassiveCondition.class, MobEffectCategory.HARMFUL, true, ConditionMath.Scale.ATTENUATE),
            new BuiltIn(Conditions.OBSCURITY, "obscurity", PassiveCondition.class, MobEffectCategory.BENEFICIAL, true, ConditionMath.Scale.ATTENUATE),
            new BuiltIn(Conditions.EXPOSURE, "exposure", PassiveCondition.class, MobEffectCategory.HARMFUL, false, ConditionMath.Scale.AMPLIFY));
   }

   private static List<Condition> registeredBuiltIns(){
      List<Condition> conditions = new ArrayList<>();
      for(Condition condition : BorisLib.CONDITIONS){
         if(condition.getId().getNamespace().equals(BorisLib.MOD_ID)) conditions.add(condition);
      }
      return conditions;
   }

   private static JsonObject readLang(String path){
      InputStream stream = ConditionsTest.class.getClassLoader().getResourceAsStream(path);
      assertNotNull(stream, path);
      try(InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)){
         return JsonParser.parseReader(reader).getAsJsonObject();
      }catch(Exception e){
         return fail("Could not read " + path, e);
      }
   }

   @Test
   void builtInDefinitions(){
      for(BuiltIn builtIn : builtIns()){
         Condition condition = builtIn.holder().value();
         assertEquals(Identifier.fromNamespaceAndPath(BorisLib.MOD_ID, builtIn.path()), condition.getId(), builtIn.path());
         assertEquals(builtIn.type(), condition.getClass(), builtIn.path());
         assertEquals(builtIn.category(), condition.getCategory(), builtIn.path());
         assertEquals(builtIn.infinite() ? Float.POSITIVE_INFINITY : Float.MAX_VALUE, condition.getCap(), builtIn.path());
         assertEquals(builtIn.scale(), condition.getScale(), builtIn.path());
         assertFalse(condition.getDefaultParticles().isNone(), builtIn.path());
      }
   }

   @Test
   void everyBuiltInIsListed(){
      // A new built-in condition should be added to the table above
      assertEquals(builtIns().size(), registeredBuiltIns().size());
   }

   @Test
   void holdersAreTheCanonicalRegistryEntries(){
      for(BuiltIn builtIn : builtIns()){
         Holder<Condition> registered = BorisLib.CONDITIONS.get(builtIn.holder().value().getId()).orElseThrow();
         assertSame(builtIn.holder(), registered, builtIn.path());
         assertSame(builtIn.holder().value(), BorisLib.CONDITIONS.getValue(builtIn.holder().value().getId()), builtIn.path());
      }
   }

   @Test
   void everyBuiltInHasAnIconAndTexture(){
      for(Condition condition : registeredBuiltIns()){
         assertNotNull(condition.getIcon(), condition.getId().toString());
         assertNotNull(BorisLib.GRAPHIC_ITEM_REGISTRY.getValue(condition.getId()), condition.getId().toString());
         String texture = "assets/borislib/textures/item/gui/" + condition.getId().getPath() + ".png";
         assertNotNull(ConditionsTest.class.getClassLoader().getResource(texture), texture);
      }
   }

   @Test
   void everyBuiltInIsTranslatedInEveryLangFile(){
      for(String path : LANG_FILES){
         JsonObject lang = readLang(path);
         for(Condition condition : registeredBuiltIns()){
            assertTrue(lang.has(condition.getTranslationKey()), path + " " + condition.getTranslationKey());
            assertTrue(lang.has(condition.getTranslationKey() + "_value"), path + " " + condition.getTranslationKey() + "_value");
         }
      }
   }

   @Test
   void displayKeysExistInEnglish(){
      for(String path : new String[]{"assets/borislib/lang/en_us.json", "data/borislib/lang/en_us.json"}){
         JsonObject lang = readLang(path);
         assertTrue(lang.has("text.borislib.condition_value.multiplied_base"), path);
         assertTrue(lang.has("text.borislib.condition_value.multiplied_total"), path);
         assertTrue(lang.has("command.borislib.conditions.list.entry"), path);
         assertTrue(lang.has("text.borislib.conditions.bar_title"), path);
      }
   }

   @Test
   void englishLangFilesMatch(){
      assertEquals(readLang("assets/borislib/lang/en_us.json"), readLang("data/borislib/lang/en_us.json"));
   }

   @Test
   void unknownEntitiesHaveNoConditions(){
      // Without a server nothing is stored, and a random entity has no record either way
      UUID nobody = UUID.randomUUID();
      assertEquals(0.0f, Conditions.getConditionValue(nobody, Conditions.FORTITUDE));
      assertNull(Conditions.getConditionInstance(nobody, Conditions.FORTITUDE, Identifier.fromNamespaceAndPath("test", "source")));
      assertTrue(Conditions.getConditionInstances(nobody).isEmpty());
      assertTrue(Conditions.getConditionInstancesOf(nobody, Conditions.FORTITUDE).isEmpty());
   }

   @Test
   void addResults(){
      assertArrayEquals(new Conditions.AddResult[]{Conditions.AddResult.ADDED, Conditions.AddResult.REPLACED, Conditions.AddResult.REJECTED}, Conditions.AddResult.values());
   }
}
