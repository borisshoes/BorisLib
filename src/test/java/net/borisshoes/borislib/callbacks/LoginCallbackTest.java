package net.borisshoes.borislib.callbacks;

import com.mojang.serialization.DataResult;
import net.borisshoes.borislib.BorisLib;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LoginCallbackTest {
   private static final String PLAYER = "2b6a1f0e-5c4d-4e3f-9a8b-7c6d5e4f3a2b";

   private static class NoteCallback extends LoginCallback {
      static final Identifier ID = Identifier.fromNamespaceAndPath("borislib_test", "login_callback_test_note");
      String note = "";
      boolean throwOnGetData;

      NoteCallback(){
         super(ID);
      }

      NoteCallback(String player, String note){
         this();
         this.playerUUID = player;
         this.note = note;
      }

      @Override
      public void onLogin(ServerGamePacketListenerImpl netHandler, MinecraftServer server){
      }

      @Override
      public void setData(CompoundTag data){
         this.data = data;
         this.note = data.getStringOr("note", "");
      }

      @Override
      public CompoundTag getData(){
         if(throwOnGetData) throw new IllegalStateException("cannot encode");
         CompoundTag tag = new CompoundTag();
         tag.putString("note", note);
         this.data = tag;
         return tag;
      }

      @Override
      public boolean canCombine(LoginCallback callback){
         return false;
      }

      @Override
      public boolean combineCallbacks(LoginCallback callback){
         return false;
      }

      @Override
      public LoginCallback makeNew(){
         return new NoteCallback();
      }
   }

   @BeforeAll
   static void bootstrap(){
      SharedConstants.tryDetectVersion();
      Bootstrap.bootStrap();
      // A test-only id; registered once per JVM since the registry is global
      if(!BorisLib.LOGIN_CALLBACKS.containsKey(NoteCallback.ID)){
         BorisLib.registerCallback(new NoteCallback());
      }
   }

   private static CompoundTag encode(LoginCallback callback){
      return (CompoundTag) LoginCallback.LOGIN_CALLBACK_CODEC.encodeStart(NbtOps.INSTANCE, callback).getOrThrow();
   }

   private static DataResult<LoginCallback> decode(Tag tag){
      return LoginCallback.LOGIN_CALLBACK_CODEC.parse(NbtOps.INSTANCE, tag);
   }

   @Test
   void encodesIdPlayerAndData(){
      CompoundTag tag = encode(new NoteCallback(PLAYER, "hello"));
      assertEquals(NoteCallback.ID.toString(), tag.getStringOr("id", null));
      assertEquals(PLAYER, tag.getStringOr("uuid", null));
      assertEquals("hello", tag.getCompoundOrEmpty("data").getStringOr("note", null));
   }

   @Test
   void missingPlayerEncodesAsEmptyString(){
      assertEquals("", encode(new NoteCallback(null, "x")).getStringOr("uuid", null));
   }

   @Test
   void roundTripsThroughTheRegisteredFactory(){
      NoteCallback original = new NoteCallback(PLAYER, "remember me");
      LoginCallback decoded = decode(encode(original)).getOrThrow();
      NoteCallback note = assertInstanceOf(NoteCallback.class, decoded);
      assertNotSame(original, note);
      assertEquals(NoteCallback.ID, note.getId());
      assertEquals(PLAYER, note.getPlayer());
      assertEquals("remember me", note.note);
   }

   @Test
   void throwingPayloadKeepsItsLastSavedData(){
      NoteCallback callback = new NoteCallback(PLAYER, "");
      CompoundTag saved = new CompoundTag();
      saved.putString("note", "last saved");
      callback.setData(saved);
      callback.note = "unsaved change";
      callback.throwOnGetData = true;
      CompoundTag tag = assertDoesNotThrow(() -> encode(callback));
      assertEquals("last saved", tag.getCompoundOrEmpty("data").getStringOr("note", null));
   }

   @Test
   void throwingPayloadWithNothingSavedEncodesEmptyData(){
      NoteCallback callback = new NoteCallback(PLAYER, "never saved");
      callback.throwOnGetData = true;
      CompoundTag tag = encode(callback);
      assertTrue(tag.getCompoundOrEmpty("data").isEmpty());
      assertEquals(NoteCallback.ID.toString(), tag.getStringOr("id", null));
   }

   @Test
   void missingUuidDecodesAsEmptyPlayer(){
      CompoundTag tag = encode(new NoteCallback(PLAYER, "x"));
      tag.remove("uuid");
      assertEquals("", decode(tag).getOrThrow().getPlayer());
   }

   @Test
   void missingIdOrDataIsAnError(){
      CompoundTag noId = encode(new NoteCallback(PLAYER, "x"));
      noId.remove("id");
      assertTrue(decode(noId).isError());
      CompoundTag noData = encode(new NoteCallback(PLAYER, "x"));
      noData.remove("data");
      assertTrue(decode(noData).isError());
   }

   @Test
   void badOrUnregisteredIdIsAnError(){
      CompoundTag badId = encode(new NoteCallback(PLAYER, "x"));
      badId.putString("id", "Not A Valid Id!");
      assertTrue(decode(badId).isError());
      CompoundTag unknown = encode(new NoteCallback(PLAYER, "x"));
      unknown.putString("id", "borislib_test:never_registered");
      DataResult<LoginCallback> result = decode(unknown);
      assertTrue(result.isError());
      assertTrue(result.error().orElseThrow().message().contains("borislib_test:never_registered"));
   }

   @Test
   void nonCompoundInputIsAnError(){
      assertTrue(decode(NbtOps.INSTANCE.createString("not a map")).isError());
   }

   @Test
   void createCallbackMakesAFreshInstance(){
      LoginCallback first = BorisLib.createCallback(NoteCallback.ID);
      LoginCallback second = BorisLib.createCallback(NoteCallback.ID);
      assertInstanceOf(NoteCallback.class, first);
      assertNotSame(first, second);
      assertNull(BorisLib.createCallback(Identifier.fromNamespaceAndPath("borislib_test", "never_registered")));
   }

   @Test
   void itemReturnCallbackIsRegisteredUnderItsId(){
      assertEquals(Identifier.fromNamespaceAndPath(BorisLib.MOD_ID, "item_return"), BorisLib.ITEM_RETURN_LOGIN_CALLBACK.getId());
      assertInstanceOf(ItemReturnLoginCallback.class, BorisLib.createCallback(Identifier.fromNamespaceAndPath(BorisLib.MOD_ID, "item_return")));
   }

   @Test
   void setPlayerReplacesThePlayer(){
      NoteCallback callback = new NoteCallback(PLAYER, "x");
      callback.setPlayer("other");
      assertEquals("other", callback.getPlayer());
   }
}
