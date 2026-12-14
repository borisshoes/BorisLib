package net.borisshoes.borislib.config.values;

import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.borisshoes.borislib.config.ConfigValue;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.FloatArgument;
import net.minecraft.commands.suggestions.SuggestionContext;
import org.jetbrains.annotations.NotNull;

import java.util.concurrent.CompletableFuture;

public class FloatConfigValue extends ConfigValue<Float> {
   protected final float defaultValue;
   private final FloatLimits limits;
   
   public FloatConfigValue(@NotNull String name, Float defaultValue, FloatLimits limits){
      super(name, defaultValue);
      this.defaultValue = defaultValue;
      this.limits = limits;
   }
   
   public FloatConfigValue(@NotNull String name, Float defaultValue){
      this(name, defaultValue, new FloatLimits());
   }
   
   @Override
   public Float getFromString(String value){
      float parsed = Float.parseFloat(value);
      if(Float.isNaN(parsed)) return null;
      return Math.clamp(parsed, limits.min, limits.max);
   }
   
   @Override
   public ArgumentType<Float> getArgumentType(){
      return FloatArgument.floatArg(limits.min, limits.max);
   }
   
   @Override
   public Float parseArgumentValue(CommandContext<CommandSourceStack> ctx){
      return FloatArgument.getFloat(ctx, name);
   }
   
   public CompletableFuture<Suggestions> getSuggestions(CommandContext<? extends SuggestionContext> context, SuggestionsBuilder builder){
      return builder.buildFuture();
   }
   
   @Override
   public String getValueString(){
      return String.valueOf(this.value != null ? this.value : this.defaultValue);
   }
   
   public static class FloatLimits {
      float min = -Float.MAX_VALUE, max = Float.MAX_VALUE;
      
      public FloatLimits(){
      }
      
      public FloatLimits(float min){
         this.min = min;
      }
      
      public FloatLimits(float min, float max){
         this.min = min;
         this.max = max;
      }
   }
}

