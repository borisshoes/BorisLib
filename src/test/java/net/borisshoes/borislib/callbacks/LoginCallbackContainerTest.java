package net.borisshoes.borislib.callbacks;

import net.borisshoes.borislib.BorisLib;
import net.minecraft.SharedConstants;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueInput;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class LoginCallbackContainerTest {
   private static final UUID OWNER = UUID.fromString("0f1e2d3c-4b5a-4968-8776-5a4b3c2d1e0f");
   private static final String PLAYER = OWNER.toString();
   private static final String OTHER_PLAYER = "11111111-2222-4333-8444-555555555555";

   private static class TallyCallback extends LoginCallback {
      static final Identifier ID = Identifier.fromNamespaceAndPath("borislib_test", "container_test_tally");
      static final Identifier OTHER_ID = Identifier.fromNamespaceAndPath("borislib_test", "container_test_other");
      int count;
      boolean combinable = true;
      boolean combineSucceeds = true;

      TallyCallback(){
         this(ID);
      }

      TallyCallback(Identifier id){
         super(id);
      }

      TallyCallback(Identifier id, String player, int count){
         super(id);
         this.playerUUID = player;
         this.count = count;
      }

      @Override
      public void onLogin(ServerGamePacketListenerImpl netHandler, MinecraftServer server){
      }

      @Override
      public void setData(CompoundTag data){
         this.data = data;
         this.count = data.getIntOr("count", 0);
      }

      @Override
      public CompoundTag getData(){
         CompoundTag tag = new CompoundTag();
         tag.putInt("count", count);
         this.data = tag;
         return tag;
      }

      @Override
      public boolean canCombine(LoginCallback callback){
         return combinable;
      }

      @Override
      public boolean combineCallbacks(LoginCallback callback){
         if(!combineSucceeds) return false;
         count += ((TallyCallback) callback).count;
         return true;
      }

      @Override
      public LoginCallback makeNew(){
         return new TallyCallback(id);
      }
   }

   @BeforeAll
   static void bootstrap(){
      SharedConstants.tryDetectVersion();
      Bootstrap.bootStrap();
      // Test-only ids; registered once per JVM since the registry is global
      if(!BorisLib.LOGIN_CALLBACKS.containsKey(TallyCallback.ID)){
         BorisLib.registerCallback(new TallyCallback(TallyCallback.ID));
      }
      if(!BorisLib.LOGIN_CALLBACKS.containsKey(TallyCallback.OTHER_ID)){
         BorisLib.registerCallback(new TallyCallback(TallyCallback.OTHER_ID));
      }
   }

   private static TallyCallback tally(int count){
      return new TallyCallback(TallyCallback.ID, PLAYER, count);
   }

   private static LoginCallbackContainer reload(CompoundTag tag){
      LoginCallbackContainer container = new LoginCallbackContainer(OWNER);
      container.read(TagValueInput.create(ProblemReporter.DISCARDING, RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY), tag));
      return container;
   }

   @Test
   void startsEmpty(){
      LoginCallbackContainer container = new LoginCallbackContainer(OWNER);
      assertEquals(OWNER, container.playerID);
      assertTrue(container.getCallbacks().isEmpty());
      assertSame(container.callbacks, container.getCallbacks());
   }

   @Test
   void addsDistinctCallbacksInOrder(){
      LoginCallbackContainer container = new LoginCallbackContainer(OWNER);
      TallyCallback first = tally(1);
      TallyCallback other = new TallyCallback(TallyCallback.OTHER_ID, PLAYER, 2);
      assertTrue(container.addCallback(first));
      assertTrue(container.addCallback(other));
      assertEquals(List.of(first, other), container.getCallbacks());
   }

   @Test
   void addingTheSameInstanceTwiceIsRejected(){
      LoginCallbackContainer container = new LoginCallbackContainer(OWNER);
      TallyCallback callback = tally(1);
      assertTrue(container.addCallback(callback));
      assertFalse(container.addCallback(callback));
      assertEquals(1, container.getCallbacks().size());
      assertEquals(1, callback.count);
   }

   @Test
   void combinesWithAMatchingCallback(){
      LoginCallbackContainer container = new LoginCallbackContainer(OWNER);
      TallyCallback first = tally(1);
      container.addCallback(first);
      assertTrue(container.addCallback(tally(4)));
      assertEquals(List.of(first), container.getCallbacks());
      assertEquals(5, first.count);
   }

   @Test
   void doesNotCombineAcrossPlayersOrIds(){
      LoginCallbackContainer container = new LoginCallbackContainer(OWNER);
      container.addCallback(tally(1));
      assertTrue(container.addCallback(new TallyCallback(TallyCallback.ID, OTHER_PLAYER, 2)));
      assertTrue(container.addCallback(new TallyCallback(TallyCallback.OTHER_ID, PLAYER, 3)));
      assertEquals(3, container.getCallbacks().size());
      assertEquals(1, ((TallyCallback) container.getCallbacks().getFirst()).count);
   }

   @Test
   void appendsWhenTheExistingCallbackDeclines(){
      LoginCallbackContainer container = new LoginCallbackContainer(OWNER);
      TallyCallback refuses = tally(1);
      refuses.combinable = false;
      container.addCallback(refuses);
      assertTrue(container.addCallback(tally(2)));
      assertEquals(2, container.getCallbacks().size());

      LoginCallbackContainer failing = new LoginCallbackContainer(OWNER);
      TallyCallback fails = tally(1);
      fails.combineSucceeds = false;
      failing.addCallback(fails);
      assertTrue(failing.addCallback(tally(2)));
      assertEquals(2, failing.getCallbacks().size());
      assertEquals(1, fails.count);
   }

   @Test
   void combinesIntoTheFirstThatAccepts(){
      LoginCallbackContainer container = new LoginCallbackContainer(OWNER);
      TallyCallback refuses = tally(1);
      refuses.combinable = false;
      TallyCallback accepts = tally(10);
      container.getCallbacks().add(refuses);
      container.getCallbacks().add(accepts);
      assertTrue(container.addCallback(tally(5)));
      assertEquals(1, refuses.count);
      assertEquals(15, accepts.count);
      assertEquals(2, container.getCallbacks().size());
   }

   @Test
   void removeCallbackRemovesOnlyPresentInstances(){
      LoginCallbackContainer container = new LoginCallbackContainer(OWNER);
      TallyCallback callback = tally(1);
      container.addCallback(callback);
      assertFalse(container.removeCallback(tally(1)));
      assertTrue(container.removeCallback(callback));
      assertFalse(container.removeCallback(callback));
      assertTrue(container.getCallbacks().isEmpty());
   }

   @Test
   void writesOwnerAndEncodedCallbacks(){
      LoginCallbackContainer container = new LoginCallbackContainer(OWNER);
      container.addCallback(tally(3));
      container.addCallback(new TallyCallback(TallyCallback.OTHER_ID, OTHER_PLAYER, 7));
      CompoundTag tag = new CompoundTag();
      container.writeNbt(tag);
      assertEquals(PLAYER, tag.getStringOr("uuid", null));
      ListTag list = tag.getListOrEmpty("callbacks");
      assertEquals(2, list.size());
      CompoundTag first = list.getCompoundOrEmpty(0);
      assertEquals(TallyCallback.ID.toString(), first.getStringOr("id", null));
      assertEquals(PLAYER, first.getStringOr("uuid", null));
      assertEquals(3, first.getCompoundOrEmpty("data").getIntOr("count", 0));
      assertEquals(OTHER_PLAYER, list.getCompoundOrEmpty(1).getStringOr("uuid", null));
   }

   @Test
   void roundTripsThroughNbt(){
      LoginCallbackContainer container = new LoginCallbackContainer(OWNER);
      container.addCallback(tally(3));
      container.addCallback(new TallyCallback(TallyCallback.OTHER_ID, OTHER_PLAYER, 7));
      CompoundTag tag = new CompoundTag();
      container.writeNbt(tag);

      List<LoginCallback> loaded = reload(tag).getCallbacks();
      assertEquals(2, loaded.size());
      TallyCallback first = assertInstanceOf(TallyCallback.class, loaded.get(0));
      TallyCallback second = assertInstanceOf(TallyCallback.class, loaded.get(1));
      assertEquals(TallyCallback.ID, first.getId());
      assertEquals(PLAYER, first.getPlayer());
      assertEquals(3, first.count);
      assertEquals(TallyCallback.OTHER_ID, second.getId());
      assertEquals(OTHER_PLAYER, second.getPlayer());
      assertEquals(7, second.count);
   }

   @Test
   void readReplacesExistingCallbacks(){
      LoginCallbackContainer saved = new LoginCallbackContainer(OWNER);
      saved.addCallback(tally(9));
      CompoundTag tag = new CompoundTag();
      saved.writeNbt(tag);

      LoginCallbackContainer container = new LoginCallbackContainer(OWNER);
      container.addCallback(tally(1));
      container.addCallback(new TallyCallback(TallyCallback.OTHER_ID, PLAYER, 2));
      container.read(TagValueInput.create(ProblemReporter.DISCARDING, RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY), tag));
      assertEquals(1, container.getCallbacks().size());
      assertEquals(9, ((TallyCallback) container.getCallbacks().getFirst()).count);
   }

   @Test
   void unreadableEntriesAreSkipped(){
      LoginCallbackContainer saved = new LoginCallbackContainer(OWNER);
      saved.addCallback(tally(1));
      saved.addCallback(new TallyCallback(TallyCallback.OTHER_ID, PLAYER, 2));
      CompoundTag tag = new CompoundTag();
      saved.writeNbt(tag);
      ListTag list = tag.getListOrEmpty("callbacks");
      list.getCompoundOrEmpty(0).putString("id", "borislib_test:removed_mod_callback");

      List<LoginCallback> loaded = reload(tag).getCallbacks();
      assertEquals(1, loaded.size());
      assertEquals(TallyCallback.OTHER_ID, loaded.getFirst().getId());
   }

   @Test
   void missingListReadsAsEmpty(){
      assertTrue(reload(new CompoundTag()).getCallbacks().isEmpty());
      CompoundTag wrongType = new CompoundTag();
      wrongType.putString("callbacks", "nope");
      assertTrue(reload(wrongType).getCallbacks().isEmpty());
   }

   @Test
   void emptyContainerWritesAnEmptyList(){
      CompoundTag tag = new CompoundTag();
      new LoginCallbackContainer(OWNER).writeNbt(tag);
      assertEquals(Tag.TAG_LIST, tag.get("callbacks").getId());
      assertTrue(tag.getListOrEmpty("callbacks").isEmpty());
   }
}
