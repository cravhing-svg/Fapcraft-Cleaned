package com.trolmastercard.sexmod.entity;

import com.trolmastercard.sexmod.client.SexWorldClient;
import com.trolmastercard.sexmod.client.gui.BeeScreen;
import com.trolmastercard.sexmod.client.gui.HornyMeterHud;
import com.trolmastercard.sexmod.client.gui.EllieMegaMenuScreen;
import com.trolmastercard.sexmod.entity.api.IEllie;
import com.trolmastercard.sexmod.entity.api.IEllieStats;
import com.trolmastercard.sexmod.networking.PacketHandler;
import com.trolmastercard.sexmod.networking.SendCompanionHomePacket;
import com.trolmastercard.sexmod.networking.SetPlayerMovementPacket;
import com.trolmastercard.sexmod.potion.HornyPotion;
import com.trolmastercard.sexmod.util.SoundHandler;
import com.trolmastercard.sexmod.util.VectorMath;
import com.trolmastercard.sexmod.util.HandlePlayerMovement;
import com.trolmastercard.sexmod.util.LootTableHandler;
import java.util.UUID;
import net.minecraft.util.math.Vec3i;
import net.minecraft.item.ItemStack;
import net.minecraft.init.Items;
import net.minecraft.block.state.IBlockState;
import com.trolmastercard.sexmod.util.RotationHelper;
import com.trolmastercard.sexmod.util.Reference;
import com.trolmastercard.sexmod.util.IBeddableSexGirl;
import com.trolmastercard.sexmod.networking.SetPlayerForGirlPacket;
import com.trolmastercard.sexmod.networking.SendGirlToSexPacket;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import software.bernie.geckolib3.core.IAnimatable;
import software.bernie.geckolib3.core.PlayState;
import software.bernie.geckolib3.core.controller.AnimationController;
import software.bernie.geckolib3.core.event.predicate.AnimationEvent;
import software.bernie.geckolib3.core.manager.AnimationData;

/**
 * <b>Role.</b> The Ellie NPC (implements {@link IEllie}) — a tall girl with a
 * couch/bed sit-down state machine (sitdown/sitdownidle), a hug
 * (hug/hugselected/hugidle) dialogue phase and three scenes: cowgirl,
 * missionary (both on a bed) and the carried "Face fuck" (carry intro/slow/
 * fast/cum).
 * <p>
 * <b>Scene entry.</b> {@link #setDismounted()} (invoked by
 * {@link KoboldStatePacket.Handler#sendState} — see the packet) binds the
 * interaction player, faces her by {@code playerYaw - 180}, and starts
 * {@link Action#CARRY_INTRO} anchored. {@link #doAction(String, UUID)} is the
 * client-side scene chooser: it sets {@link Action#HUGSELECTED} and writes the
 * chosen scene into {@code GIRL_HAND_STATES} via
 * {@code changeDataParameterFromClient("animationFollowUp", ...)}; once the
 * hug dialogue finishes, the server-side {@link #startActionFromHandState()} dispatches on that value
 * ({@code "Missionary"} -&gt; {@link Action#MISSIONARY_START}, {@code "cowgirl"}
 * -&gt; {@link Action#COWGIRLSTART}) and positions the player.
 * <p>
 * <b>Bed flow.</b> After the scene, {@code handleSitUpTimer} walks her off the
 * bed to a random sit pose (see {@link #getRandomSitPose()}), anchors her and
 * enters {@link Action#SITDOWN}; {@code handleSitDownTimer} (110 ticks) leads
 * to {@link Action#SITDOWNIDLE} where {@link #handleSitIdle()} waits for a
 * nearby player. The horny potion route ({@link #handleHornyPotion()}) makes
 * her dash to the player and start the hug chain instead.
 * <p>
 * <b>Pitfalls.</b> {@link #setCurrentAction(Action)} refuses re-entry into
 * loop phases while the cum animation plays and arms the carry timer
 * ({@code carryIntroTicks} = 0) on {@link Action#CARRY_INTRO}. The sit-state
 * timers are plain counters: {@code yFlag} (hugidle, 150), {@code sitDownTicks}
 * (sitdown, 109), {@code sitUpTicks} (sit-up, 79) and {@code zFlag} (dash, 16)
 * — reset them all in {@link #resetSitState()}. {@link #startActionFromHandState()} must only run
 * after the hug dialogue; {@code GIRL_HAND_STATES} carries the scene choice
 * from the client packet.
 */
public class EllieEntity extends AbstractGirlNpcEntity implements IEllie, IEllieStats, IBeddableSexGirl {
   static final float ad = 10.0F;
   static final int ao = 16;
   static final int ap = 79;
   static final int ag = 109;
   static final int as = 150;
   static final int ar = 20;
   static final int ab = 110;
   static final int an = 4;
   int carryIntroTicks = -1;
   boolean aq = false;
   boolean hugDialogueDone = false;
   boolean firstSitCleanupDone = false;
   int standTicks = -1;
   int yFlag = -1;
   int sitDownTicks = -1;
   int sitUpTicks = -1;
   boolean sitUpActive = false;
   Object[] sitPose;
   int zFlag = -1;
   int carryVariant = 1;
   boolean alternateMoan = false;

   /**
    * Hitbox of the reworked Ellie model (the model stands ~2.26 blocks tall).
    * Height 2.0 keeps her able to pass 2-high doorways; raise it if you want the
    * box to match the full model. Width stays 0.6 (player-sized).
    */
   static final float HITBOX_WIDTH = 0.6F;
   static final float HITBOX_HEIGHT = 2.0F;

   /** PLACEHOLDER stats for the Stats tab - replace with your real backend. */
   int hunger = 0;
   int affection = 0;

   // ---- scene state merged in from the old Jenny entity ----
   /** SERVER: walking to the bed for the doggy scene. */
   boolean bedWalkActive = false;
   /** SERVER: lerping into the scene start position. */
   public boolean sceneEntryLerpActive = false;
   /** SERVER: waiting for the player to reach her bed spot (doggy). */
   public boolean snapInPending = false;
   int sceneEntryLerpTicks = 0;
   int bedWalkTicks = 0;
   boolean doggyHard = false;
   int fastMoanCount = 0;
   boolean paizuriCameraAligned = false;

   public EllieEntity(World world) {
      super(world);
      this.setSize(HITBOX_WIDTH, HITBOX_HEIGHT);
      this.slashSwordRot = -85;
      this.stabSwordRot = -175;
      this.holdBowRot = -85;
      this.swordOffsetStab = new Vec3d(-0.1, 0.05, 0.0);
   }

   @Override
   public void onArriveHome() {
      this.sendChatMessage("Okay, I will be residing here then..");
      this.playSoundAtVolume(SoundHandler.GIRLS_ELLIE_HUH[0], 6.0F);
   }

   @Override
   public String getDisplayNameText() {
      return "Ellie";
   }

   @Override
   protected ResourceLocation getLootTable() {
      return LootTableHandler.ELLIE_TABLE;
   }

   boolean isBedBlocked() {
      return this.isLocallyRegistered() ? false : this.world.getBlockState(this.getPosition().add(0, 2, 0)).getBlock() != Blocks.AIR;
   }

   public float getEyeHeight() {
      return this.isBedBlocked() ? 1.53F : 1.9F;
   }

   @Override
   public float getScaleFactor() {
      return 0.4F;
   }

   @Override
   public int getHunger() {
      return this.hunger;
   }

   @Override
   public int getAffection() {
      return this.affection;
   }

   /**
    * SERVER: the dismount/scene-entry hook called by {@link KoboldStatePacket}
    * when the player's carry request is accepted. Binds the interaction
    * player, faces her toward him (player yaw - 180) and starts the
    * {@link Action#CARRY_INTRO} scene anchored; falls back to
    * {@link #resetSitState()} when no player is bound.
    */
   @Override
   public void setDismounted() {
      if (isJennyScene((String)this.entityDataManager.get(GIRL_HAND_STATES))) {
         this.sceneEntryLerpActive = true;
         return;
      }
      UUID uuid = this.getInteractionPlayerUUID();
      if (uuid == null) {
         this.resetSitState();
      } else {
         EntityPlayer player = this.world.getPlayerEntityByUUID(uuid);
         if (player == null) {
            this.resetSitState();
         } else {
            float yaw = player.rotationYaw - 180.0F;
            this.setYawRotation(yaw);
            this.setCurrentAction(Action.CARRY_INTRO);
            this.setAnchored(true);
         }
      }
   }

   @Override
   public boolean shouldRenderNameTag() {
      return this.getCurrentAction() != Action.CARRY_INTRO;
   }

   /**
    * CLIENT: opens the tabbed mega menu with every scene Ellie offers (kept in
    * its own client-only method so the dedicated server never loads the GUI
    * class). Item costs (emerald/pearl/diamond) are waived in creative.
    */
   @SideOnly(Side.CLIENT)
   private static void openMegaMenu(EllieEntity ellie, EntityPlayer player) {
      boolean nude = (Integer)ellie.entityDataManager.get(OUTFIT_INDEX) == 0;
      String[] options;
      ItemStack[] costs;
      if (nude) {
         options = new String[]{"action.names.blowjob", "action.names.boobjob", "action.names.doggy", "action.names.dressup"};
         costs = new ItemStack[]{new ItemStack(Items.EMERALD, 3), new ItemStack(Items.ENDER_PEARL, 2), new ItemStack(Items.DIAMOND, 2), null};
      } else {
         options = new String[]{"action.names.blowjob", "action.names.boobjob", "action.names.doggy", "Face fuck", "action.names.strip"};
         costs = new ItemStack[]{new ItemStack(Items.EMERALD, 3), new ItemStack(Items.ENDER_PEARL, 2), new ItemStack(Items.DIAMOND, 2), null, null};
      }
      Minecraft.getMinecraft().displayGuiScreen(new EllieMegaMenuScreen(ellie, player, options, costs));
   }

   /**
    * CLIENT: the interaction-menu gate. With the sex flag ({@code dressUp})
    * offers cowgirl/missionary; otherwise opens the dress-up strip menu when
    * already nude, or the "Face fuck" dialogue when dressed.
    */
   public boolean canJoinPlayer(EntityPlayer player, boolean dressUp) {
      if (dressUp) {
         openInventoryGui(player, this, new String[]{"action.names.cowgirl", "action.names.missionary"}, false);
         return true;
      } else {
         openMegaMenu(this, player);
         return true;
      }
   }

   @Override
   public void goHome() {
      super.goHome();
      this.sendChatMessage("stay safe darling~");
      this.playSoundAtVolume(SoundHandler.GIRLS_ELLIE_SIGH[1], 6.0F);
   }

   /**
    * CLIENT: scene chooser. Delegates to the NPC defaults (follow/equipment/
    * home), then for the scene actions sets {@link Action#HUGSELECTED} and
    * writes the follow-up choice into {@code GIRL_HAND_STATES} via the
    * {@code animationFollowUp} data-parameter packet; {@code Face fuck}
    * instead triggers the carry sync through {@link #triggerActionSync(boolean, boolean, UUID)}.
    * {@link #startActionFromHandState()} reads the stored choice server-side.
    */
   @Override
   public void doAction(String action, UUID uuid) {
      super.doAction(action, uuid);
      this.aq = true;
      switch (action) {
         case "action.names.missionary":
            this.setCurrentAction(Action.HUGSELECTED);
            this.changeDataParameterFromClient("animationFollowUp", "Missionary");
            break;
         case "action.names.cowgirl":
            this.setCurrentAction(Action.HUGSELECTED);
            this.changeDataParameterFromClient("animationFollowUp", "cowgirl");
            break;
         case "action.names.dressup":
         case "action.names.strip":
            this.setCurrentAction(Action.STRIP);
            this.changeDataParameterFromClient("animationFollowUp", "");
            break;
         case "action.names.blowjob":
            this.changeDataParameterFromClient("animationFollowUp", "blowjob");
            this.triggerActionSync(true, true, uuid);
            HandlePlayerMovement.setMovementLock(false);
            break;
         case "action.names.boobjob":
            this.changeDataParameterFromClient("animationFollowUp", "boobjob");
            this.triggerActionSync(true, true, uuid);
            HandlePlayerMovement.setMovementLock(false);
            break;
         case "action.names.doggy":
            this.changeDataParameterFromClient("animationFollowUp", "doggy");
            this.triggerActionSync(true, true, uuid);
            HandlePlayerMovement.setMovementLock(false);
            break;
         case "Face fuck":
            this.triggerActionSync(true, true, uuid);
            HandlePlayerMovement.setMovementLock(false);
      }
   }

   @Override
   protected void alignPlayerToGirl(EntityPlayerMP playerMP, boolean force) {
   }

   /**
    * Guards the state machine: refuses re-entry into loop phases while the
    * corresponding cum animation plays, arms the carry timer
    * ({@code carryIntroTicks} = 0) on {@link Action#CARRY_INTRO}, and records
    * the sit-up delay ({@code sitUpTicks} = 79) when
    * {@link Action#HUGSELECTED} is set SERVER-side.
    */
   @Override
   public void setCurrentAction(Action action) {
      Action currentAction = this.getCurrentAction();
      if (action == Action.HUGSELECTED && !this.world.isRemote) {
         this.sitUpTicks = 79;
      }

      // never rewind out of a finished (cum) animation back into its loop
      if (currentAction == Action.MISSIONARY_CUM && (action == Action.MISSIONARY_FAST || action == Action.MISSIONARY_SLOW)) return;
      if (currentAction == Action.COWGIRLCUM && (action == Action.COWGIRLSLOW || action == Action.COWGIRLFAST)) return;
      if (currentAction == Action.CARRY_CUM && (action == Action.CARRY_SLOW || action == Action.CARRY_FAST)) return;
      if (currentAction == Action.DOGGYCUM && (action == Action.DOGGYSLOW || action == Action.DOGGYFAST)) return;
      if (currentAction == Action.CUMBLOWJOB && (action == Action.THRUSTBLOWJOB || action == Action.SUCKBLOWJOB)) return;
      if (currentAction == Action.PAIZURI_CUM && (action == Action.PAIZURI_SLOW || action == Action.PAIZURI_FAST)) return;

      if (action == Action.CARRY_INTRO) {
         this.carryIntroTicks = 0;
      }

      super.setCurrentAction(action);
      if (currentAction == Action.STARTBLOWJOB || currentAction == Action.PAIZURI_START) {
         UUID uuid = this.getInteractionPlayerUUID();
         if (uuid != null) {
            EntityPlayer player = this.world.getPlayerEntityByUUID(uuid);
            if (player != null) {
               Vec3d offset = VectorMath.rotateByYaw(new Vec3d(0.0, 0.0, 0.2), this.getYawRotation() + 180.0F);
               player.setPositionAndUpdate(player.posX + offset.x, player.posY, player.posZ + offset.z);
            }
         }
      }
   }

   /**
    * CLIENT: per-tick scene UI hooks — reopens the sex menu when the
    * {@code hugDialogueDone} one-shot flag is set (hug dialogue done) and shows the horny
    * meter during the carry loop.
    */
   @SideOnly(Side.CLIENT)
   @Override
   public void onUpdate() {
      super.onUpdate();
      if (this.hugDialogueDone) {
         this.canJoinPlayer(Minecraft.getMinecraft().player, true);
         this.hugDialogueDone = false;
      }

      this.handleSitIdle();
      this.showHornyMeter();
   }

   void showHornyMeter() {
      if (!HornyMeterHud.isHornyMeterVisible()) {
         if (this.getCurrentAction() == Action.CARRY_SLOW) {
            HornyMeterHud.showHornyMeter();
         }
      }
   }

   /**
    * Ticks the carry-intro timer ({@code carryIntroTicks}, 110 ticks): when it
    * expires, repositions the interacting player in front of Ellie so the
    * carry scene can start.
    */
   void handleSitTimer() {
      if (this.carryIntroTicks != -1) {
         if (++this.carryIntroTicks >= 110) {
            this.carryIntroTicks = -1;
            if (this.getCurrentAction() == Action.CARRY_INTRO) {
               UUID uuid = this.getInteractionPlayerUUID();
               if (uuid != null) {
                  EntityPlayer player = this.world.getPlayerEntityByUUID(uuid);
                  if (player != null) {
                     float yaw = this.getYawRotation();
                     Vec3d pos = this.getTargetPosition().add(VectorMath.rotateByYaw(new Vec3d(0.0, 2.5625F - player.getEyeHeight(), -0.3125), 180.0F + yaw));
                     player.setPositionAndUpdate(pos.x, pos.y, pos.z);
                  }
               }
            }
         }
      }
   }

   void handleSitIdle() {
      if (this.getCurrentAction() == Action.SITDOWNIDLE) {
         EntityPlayer player = this.world.getClosestPlayerToEntity(this, 10.0);
         if (player != null) {
            if (!(this.getDistance(player) > 1.5F)) {
               if (player.getPersistentID().equals(Minecraft.getMinecraft().player.getPersistentID())) {
                  BeeScreen.enableInteraction();
               }
            }
         }
      }
   }

   @Override
   public void updateAITasks() {
      super.updateAITasks();
      this.handleBedAndSceneEntry();
      this.setFirstSit();
      this.handleHornyPotion();
      this.handleSitUpFinish();
      this.handleSitUpTimer();
      this.handleSitDownTimer();
      this.handleHugTimer();
      this.handleSitTransition();
      this.handleStandTimer();
   }

   void setFirstSit() {
      if (!this.firstSitCleanupDone) {
         this.firstSitCleanupDone = true;
         this.noClip = false;
         this.setNoGravity(false);
      }
   }

   /**
    * SERVER: the scene dispatcher — reads the scene choice the client stored
    * in {@code GIRL_HAND_STATES} (the {@code animationFollowUp} packet) and
    * starts {@link Action#MISSIONARY_START} or {@link Action#COWGIRLSTART},
    * stripping her and locking the interacting player into position.
    */
   @Override
   protected void startActionFromHandState() {
      String handStateNow = (String)this.entityDataManager.get(GIRL_HAND_STATES);
      if (isJennyScene(handStateNow)) {
         this.startJennySceneFromHandState(handStateNow);
      } else {
         this.startEllieSceneFromHandState();
      }
   }

   /** The original Ellie scenes (missionary / cowgirl). */
   void startEllieSceneFromHandState() {
      String handState = (String)this.entityDataManager.get(GIRL_HAND_STATES);
      if ("Missionary".equals(handState)) {
         this.entityDataManager.set(OUTFIT_INDEX, 0);
         this.setCurrentAction(Action.MISSIONARY_START);
         UUID uuid = this.getInteractionPlayerUUID();
         if (uuid == null) {
            return;
         }

         EntityPlayer player = this.world.getPlayerEntityByUUID(uuid);
         if (player == null) {
            this.resetCameraAndPhysics();
            return;
         }

         player.setNoGravity(true);
         player.noClip = true;
         Vec3d pos = this.getTargetPosition();
         player.rotationYaw = this.getYawRotation();
         Vec3d offset = VectorMath.rotateByYaw(new Vec3d(0.0, 0.0, 0.1), player.rotationYaw);
         pos = pos.add(offset);
         player.setPositionAndUpdate(pos.x, pos.y, pos.z);
         PacketHandler.networkWrapper.sendTo(new SetPlayerMovementPacket(false), (EntityPlayerMP)player);
      }

      if ("cowgirl".equals(handState)) {
         this.entityDataManager.set(OUTFIT_INDEX, 0);
         this.setCurrentAction(Action.COWGIRLSTART);
         UUID uuid = this.getInteractionPlayerUUID();
         if (uuid == null) {
            return;
         }

         EntityPlayer player = this.world.getPlayerEntityByUUID(uuid);
         if (player == null) {
            this.resetCameraAndPhysics();
            return;
         }

         player.setNoGravity(true);
         player.noClip = true;
         Vec3d pos = this.getTargetPosition();
         player.rotationYaw = this.getYawRotation() + 180.0F;
         Vec3d offset = VectorMath.rotateByYaw(new Vec3d(0.0, 1.0 - player.eyeHeight, -1.8125), player.rotationYaw);
         pos = pos.add(offset);
         player.setPositionAndUpdate(pos.x, pos.y, pos.z);
         PacketHandler.networkWrapper.sendTo(new SetPlayerMovementPacket(false), (EntityPlayerMP)player);
      }
   }

   void handleStandTimer() {
      if (--this.standTicks == 0) {
         this.startActionFromHandState();
      }
   }

   void handleSitTransition() {
      if (this.getCurrentAction() == Action.SITDOWNIDLE && this.standTicks < 0) {
         EntityPlayer player = this.world.getClosestPlayerToEntity(this, 10.0);
         if (player != null) {
            if (!(this.getDistance(player) > 1.5F)) {
               this.standTicks = 20;
               this.setInteractionPlayerUUID(player.getPersistentID());
            }
         }
      }
   }

   void handleHugTimer() {
      if (--this.yFlag == 0) {
         this.setCurrentAction(Action.HUGIDLE);
      }
   }

   void handleSitDownTimer() {
      if (--this.sitDownTicks == 0) {
         this.setCurrentAction(Action.SITDOWNIDLE);
      }
   }

   /**
    * SERVER: the sit-up state machine. Runs when the sit-up delay
    * ({@code sitUpTicks}, 79 ticks) expires: latches {@code sitUpActive},
    * un-anchors Ellie, walks her to a random bed sit pose
    * ({@link #getRandomSitPose()}), then anchors her and starts
    * {@link Action#SITDOWN} (110 ticks via {@code sitDownTicks}) which flows
    * into {@link Action#SITDOWNIDLE}.
    */
   void handleSitUpTimer() {
      if (--this.sitUpTicks == 0 || this.sitUpActive) {
         this.sitUpActive = true;
         this.entityDataManager.set(IS_ANCHORED, false);
         this.setCurrentAction(Action.NULL);
         this.noClip = false;
         this.setNoGravity(false);
         if (this.sitPose == null) {
            this.sitPose = this.getRandomSitPose();
         }

         if (this.sitPose == null) {
            this.sendGirlChatMessage("no bed in sight...");
            this.world.playSound(null, this.getPosition(), SoundHandler.GIRLS_ELLIE_SIGH[0], SoundCategory.NEUTRAL, 6.0F, 1.0F);
            this.resetGirlState();
            this.resetSitState();
         } else {
            EntityPlayer player = this.world.getPlayerEntityByUUID(this.getInteractionPlayerUUID());
            if (player != null) {
               player.setNoGravity(false);
               player.noClip = false;
            }

            Vec3d sitPos = (Vec3d)this.sitPose[0];
            int yaw = (Integer)this.sitPose[1];
            if (sitPos.distanceTo(this.getPositionVector()) > 1.0) {
               this.getNavigator().tryMoveToXYZ(sitPos.x, sitPos.y, sitPos.z, 0.35F);
               this.tickPathVelocity();
            } else {
               this.setTargetPosition(sitPos);
               this.setYawRotation(yaw);
               this.setCurrentAction(Action.SITDOWN);
               this.entityDataManager.set(IS_ANCHORED, true);
               this.sitDownTicks = 109;
               this.noClip = true;
               this.setNoGravity(true);
               this.sitUpActive = false;
               this.sitPose = null;
            }
         }
      }
   }

   @Override
   public void reinitTasks() {
      super.reinitTasks();
      this.resetWanderGoals();
      this.yFlag = -1;
   }

   /**
    * SERVER: scans the beds around Ellie (expanding radius) and picks the
    * nearest bed side with free space to sit on. Returns a
    * {@code {position, yaw}} pair or null when no usable bed exists within
    * range.
    */
   Object[] getRandomSitPose() {
      int bestIndex = -1;
      int attempts = 0;
      Vec3d[][] offsets = new Vec3d[][]{
         {new Vec3d(0.5, 0.0, -0.18), new Vec3d(0.0, 0.0, -1.0), new Vec3d(0.0, 0.0, 1.0)},
         {new Vec3d(0.5, 0.0, 1.18), new Vec3d(0.0, 0.0, 1.0), new Vec3d(0.0, 0.0, -1.0)},
         {new Vec3d(-0.18, 0.0, 0.5), new Vec3d(-1.0, 0.0, 0.0), new Vec3d(1.0, 0.0, 0.0)},
         {new Vec3d(1.18, 0.0, 0.5), new Vec3d(1.0, 0.0, 0.0), new Vec3d(-1.0, 0.0, 0.0)}
      };
      int[] yaws = new int[]{0, 180, -90, 90};

      Vec3d bedVec;
      do {
         BlockPos bedPos = this.findNearestBed(this.getPosition(), ++attempts);
         if (bedPos == null) {
            return null;
         }

         bedVec = new Vec3d(bedPos.getX(), bedPos.getY(), bedPos.getZ());

         for (int i = 0; i < offsets.length; i++) {
            Vec3d offsetVec = bedVec.add(offsets[i][1]);
            Block block = this.world.getBlockState(new BlockPos(offsetVec.x, offsetVec.y, offsetVec.z)).getBlock();
            Vec3d headVec = bedVec.add(offsets[i][2]);
            Block headBlock = this.world.getBlockState(new BlockPos(headVec.x, headVec.y, headVec.z)).getBlock();
            if (block == Blocks.AIR && headBlock == Blocks.BED) {
               if (bestIndex == -1) {
                  bestIndex = i;
               } else {
                  double bestDist = this.getPosition()
                     .distanceSq(
                        bedVec.add(offsets[bestIndex][0]).x,
                        bedVec.add(offsets[bestIndex][0]).y,
                        bedVec.add(offsets[bestIndex][0]).z
                     );
                  double dist = this.getPosition()
                     .distanceSq(
                        bedVec.add(offsets[i][0]).x,
                        bedVec.add(offsets[i][0]).y,
                        bedVec.add(offsets[i][0]).z
                     );
                  if (dist < bestDist) {
                     bestIndex = i;
                  }
               }
            }
         }
      } while (bestIndex == -1);

      Vec3d sitOffset = bedVec.add(offsets[bestIndex][0]);
      return new Object[]{sitOffset, yaws[bestIndex]};
   }

   /**
    * SERVER: the horny-potion route — when Ellie is dosed she locks onto the
    * nearest player, anchors herself, starts the dash ({@link Action#DASH},
    * {@code zFlag} = 16) and removes her wander/watch AI so nothing
    * interrupts the approach.
    */
   void handleHornyPotion() {
      if (this.getActivePotionEffect(HornyPotion.HORNY_POTION) != null) {
         EntityPlayer player = this.world.getClosestPlayerToEntity(this, 10.0);
         if (player != null) {
            this.removeActivePotionEffect(HornyPotion.HORNY_POTION);
            this.setInteractionPlayerUUID(player.getPersistentID());
            float yaw = (float)(Math.atan2(this.posZ - player.posZ, this.posX - player.posX) * (180.0 / Math.PI));
            this.setYawRotation(yaw);
            this.setTargetPosition(this.getPositionVector());
            this.entityDataManager.set(IS_ANCHORED, true);
            this.setCurrentAction(Action.DASH);
            this.zFlag = 16;
            this.setNoGravity(true);
            this.noClip = true;
            PacketHandler.networkWrapper.sendTo(new SetPlayerMovementPacket(false), (EntityPlayerMP)player);
            this.tasks.removeTask(this.wanderGoal);
            this.tasks.removeTask(this.watchClosestGirlGoal);
         }
      }
   }

   /**
    * SERVER: completes the dash ({@code zFlag} countdown, 16 ticks) by
    * anchoring Ellie in front of the interacting player and starting the hug
    * ({@link Action#HUG}, {@code yFlag} = 150).
    */
   void handleSitUpFinish() {
      if (--this.zFlag == 0) {
         UUID uuid = this.getInteractionPlayerUUID();
         if (uuid == null) {
            this.resetSitState();
         } else {
            EntityPlayer player = this.world.getPlayerEntityByUUID(uuid);
            if (player == null) {
               this.resetSitState();
            } else {
               player.setNoGravity(true);
               player.noClip = true;
               Vec3d backVec = VectorMath.rotateByYaw(new Vec3d(0.0, 0.0, -0.5), player.rotationYaw);
               Vec3d sitPos = backVec.add(player.getPositionVector());
               this.setTargetPosition(sitPos);
               this.setYawRotation(player.rotationYaw);
               this.setCurrentAction(Action.HUG);
               this.yFlag = 150;
            }
         }
      }
   }

   /**
    * SERVER: full sit-state teardown — un-anchors, resets the action to
    * {@link Action#NULL}, unbinds the interaction player and re-enables
    * physics. Resets every sit timer ({@code sitUpActive}, {@code yFlag},
    * {@code zFlag}, {@code sitUpTicks}, {@code sitPose}).
    */
   void resetSitState() {
      this.entityDataManager.set(IS_ANCHORED, false);
      this.setCurrentAction(Action.NULL);
      this.setInteractionPlayerUUID(null);
      this.noClip = false;
      this.setNoGravity(false);
      this.sitUpActive = false;
      this.yFlag = -1;
      this.zFlag = -1;
      this.sitUpTicks = -1;
      this.sitPose = null;
   }

   /**
    * CLIENT: interaction gate — refuses interaction while Ellie is already in
    * a scene (bound to a player or the caller is in one), otherwise opens
    * {@link #canJoinPlayer(EntityPlayer, boolean)}.
    */
   protected boolean processInteract(EntityPlayer player, EnumHand hand) {
      if (getActiveSceneInfo(player) != null) {
         return false;
      }

      if (this.getInteractionPlayerUUID() != null) {
         return false;
      }

      if (this.world.isRemote) {
         this.canJoinPlayer(player, false);
      }

      return true;
   }

   @Override
   protected Action getCumAction(Action action) {
      if (action == Action.COWGIRLFAST || action == Action.COWGIRLSLOW) {
         return Action.COWGIRLCUM;
      } else if (action == Action.MISSIONARY_FAST || action == Action.MISSIONARY_SLOW) {
         return Action.MISSIONARY_CUM;
      } else if (action == Action.CARRY_SLOW || action == Action.CARRY_FAST) {
         return Action.CARRY_CUM;
      } else if (action == Action.SUCKBLOWJOB || action == Action.THRUSTBLOWJOB) {
         this.positionPlayerRelative(0.0, 0.0, 0.0, 0.0F, 70.0F);
         return Action.CUMBLOWJOB;
      } else if (action == Action.DOGGYSLOW || action == Action.DOGGYFAST) {
         return Action.DOGGYCUM;
      } else {
         return action != Action.PAIZURI_FAST && action != Action.PAIZURI_SLOW ? null : Action.PAIZURI_CUM;
      }
   }

   @Override
   protected Action getNextAction(Action action) {
      if (action == Action.COWGIRLSLOW) {
         return Action.COWGIRLFAST;
      } else if (action == Action.MISSIONARY_SLOW) {
         return Action.MISSIONARY_FAST;
      } else if (action == Action.CARRY_SLOW) {
         return Action.CARRY_FAST;
      } else if (action == Action.SUCKBLOWJOB) {
         return Action.THRUSTBLOWJOB;
      } else if (action == Action.DOGGYSLOW) {
         return Action.DOGGYFAST;
      } else if (action == Action.PAIZURI_SLOW) {
         if (this.paizuriCameraAligned) {
            this.paizuriCameraAligned = false;
            this.positionPlayerRelative(0.0, 0.0, 0.2F, 0.0F, 70.0F);
         }
         return Action.PAIZURI_FAST;
      } else {
         return null;
      }
   }

   @Override
   protected <E extends IAnimatable> PlayState animationPredicate(AnimationEvent<E> event) {
      if (this.world instanceof SexWorldClient) {
         return null;
      }

      switch (event.getController().getName()) {
         case "eyes":
            if (this.getCurrentAction() == Action.NULL && this.getCurrentAction().autoBlink) {
               this.createAnimation("animation.ellie.eyes", true, event);
            } else {
               this.createAnimation("animation.ellie.null", true, event);
            }
            break;
         case "movement":
            if (this.getCurrentAction() != Action.NULL) {
               this.createAnimation("animation.ellie.null", true, event);
            } else {
               double moved = Math.abs(this.prevPosX - this.posX) + Math.abs(this.prevPosZ - this.posZ);
               if (moved == 0.0) {
                  this.createAnimation(this.isBedBlocked() ? "animation.ellie.crouchidle" : "animation.ellie.idle", true, event);
               } else if (this.isBedBlocked()) {
                  this.createAnimation("animation.ellie.crouchwalk", true, event);
               } else {
                  switch (this.getWalkType()) {
                     case RUN:
                        this.createAnimation("animation.ellie.run", true, event);
                        return PlayState.CONTINUE;
                     case FAST_WALK:
                        this.createAnimation("animation.ellie.fastwalk", true, event);
                        return PlayState.CONTINUE;
                     case WALK:
                        this.createAnimation("animation.ellie.walk", true, event);
                  }
               }
            }
            break;
         case "action":
            switch (this.getCurrentAction()) {
               case NULL:
                  this.createAnimation("animation.ellie.null", true, event);
                  break;
               case STRIP:
                  this.createAnimation("animation.ellie.strip", false, event);
                  break;
               case DASH:
                  this.createAnimation("animation.ellie.dash", false, event);
                  break;
               case HUG:
                  this.createAnimation("animation.ellie.hug", false, event);
                  break;
               case HUGIDLE:
                  this.createAnimation("animation.ellie.hugidle", true, event);
                  break;
               case HUGSELECTED:
                  this.createAnimation("animation.ellie.hugselected", false, event);
                  break;
               case SITDOWN:
                  this.createAnimation("animation.ellie.sitdown", false, event);
                  break;
               case SITDOWNIDLE:
                  this.createAnimation("animation.ellie.sitdownidle", true, event);
                  break;
               case COWGIRLSTART:
                  this.createAnimation("animation.ellie.cowgirlstart", false, event);
                  break;
               case COWGIRLSLOW:
                  this.createAnimation("animation.ellie.cowgirlslow2", true, event);
                  break;
               case COWGIRLFAST:
                  this.createAnimation("animation.ellie.cowgirlfast", true, event);
                  break;
               case COWGIRLCUM:
                  this.createAnimation("animation.ellie.cowgirlcum", true, event);
                  break;
               case ATTACK:
                  this.createAnimation("animation.ellie.attack" + this.nextAttack, false, event);
                  break;
               case BOW:
                  this.createAnimation("animation.ellie.bowcharge", false, event);
                  break;
               case RIDE:
                  this.createAnimation("animation.ellie.ride", true, event);
                  break;
               case SIT:
                  this.createAnimation("animation.ellie.sit", true, event);
                  break;
               case THROW_PEARL:
                  this.createAnimation("animation.ellie.throwpearl", false, event);
                  break;
               case DOWNED:
                  this.createAnimation("animation.ellie.downed", true, event);
                  break;
               case MISSIONARY_START:
                  this.createAnimation("animation.ellie.missionary_start", false, event);
                  break;
               case MISSIONARY_SLOW:
                  this.createAnimation("animation.ellie.missionary_slow", true, event);
                  break;
               case MISSIONARY_FAST:
                  this.createAnimation("animation.ellie.missionary_fast", true, event);
                  break;
               case MISSIONARY_CUM:
                  this.createAnimation("animation.ellie.missionary_cum", false, event);
                  break;
               case CARRY_INTRO:
                  this.createAnimation("animation.ellie.carry_intro", false, event);
                  break;
               case CARRY_SLOW:
                  this.createAnimation("animation.ellie.carry_slow" + this.carryVariant, true, event);
                  break;
               case CARRY_FAST:
                  this.createAnimation("animation.ellie.carry_fast", true, event);
                  break;
               case CARRY_CUM:
                  this.createAnimation("animation.ellie.carry_cum", true, event);
                  break;
               case PAYMENT:
                  this.createAnimation("animation.ellie.payment", false, event);
                  break;
               case WAVE:
                  this.createAnimation("animation.ellie.wave", true, event);
                  break;
               case WAVE_IDLE:
                  this.createAnimation("animation.ellie.wave_idle", true, event);
                  break;
               case STARTBLOWJOB:
                  this.createAnimation("animation.ellie.blowjobintro", false, event);
                  break;
               case SUCKBLOWJOB:
                  this.createAnimation("animation.ellie.blowjobsuck", true, event);
                  break;
               case THRUSTBLOWJOB:
                  this.createAnimation("animation.ellie.blowjobthrust", true, event);
                  break;
               case CUMBLOWJOB:
                  this.createAnimation("animation.ellie.blowjobcum", false, event);
                  break;
               case STARTDOGGY:
                  this.createAnimation("animation.ellie.doggygoonbed", false, event);
                  break;
               case WAITDOGGY:
                  this.createAnimation("animation.ellie.doggywait", true, event);
                  break;
               case DOGGYSTART:
                  this.createAnimation("animation.ellie.doggystart", false, event);
                  break;
               case DOGGYSLOW:
                  this.createAnimation("animation.ellie.doggyslow", true, event);
                  break;
               case DOGGYFAST:
                  this.createAnimation("animation.ellie.doggyfast_" + (this.doggyHard ? "hard" : "soft"), true, event);
                  break;
               case DOGGYCUM:
                  this.createAnimation("animation.ellie.doggycum", false, event);
                  break;
               case PAIZURI_START:
                  this.createAnimation("animation.ellie.paizuri_start", false, event);
                  break;
               case PAIZURI_SLOW:
                  this.createAnimation("animation.ellie.paizuri_slow", true, event);
                  break;
               case PAIZURI_FAST:
                  this.createAnimation("animation.ellie.paizuri_fast", true, event);
                  break;
               case PAIZURI_CUM:
                  this.createAnimation("animation.ellie.paizuri_cum", false, event);
            }
      }

      return PlayState.CONTINUE;
   }

   /**
    * CLIENT: registers the controllers plus the sound listener that advances
    * the hug dialogue, carry, cowgirl and missionary scenes. Key transitions:
    * {@code hugDone} reopens the scene menu, {@code stripDone} exits the
    * strip, {@code cowgirlStartDone}/{@code missionary_startDone} -&gt; slow
    * loops, jump on the fast-done keyframes keeps the fast loop,
    * {@code carry_slowDone} re-rolls the variant suffix ({@code aa}), and
    * {@code missionary_cumDone}/{@code cowgirlcumDone}/{@code carry_cumDone}
    * -&gt; {@code resetCameraAndPhysics()}.
    */
   @SideOnly(Side.CLIENT)
   @Override
   public void registerControllers(AnimationData data) {
      AnimationController.ISoundListener soundListener = sound -> {
         switch (sound.sound) {
            case "becomeNude":
               if (this.isLocalPlayerNearby()) {
                  this.changeDataParameterFromClient("currentModel", this.entityDataManager.get(OUTFIT_INDEX) == 1 ? "0" : "1");
               }
               break;
            case "stripDone":
               if (isJennyScene((String)this.entityDataManager.get(GIRL_HAND_STATES))) {
                  if (!"boobjob".equals(this.entityDataManager.get(GIRL_HAND_STATES))) {
                     this.resetCameraAndPhysics();
                  }
                  this.startActionFromHandState();
               } else {
                  this.setCurrentAction((Action)null);
                  this.resetCameraAndPhysics();
                  this.startActionFromHandState();
               }
               break;
            case "hugMSG2":
               this.sendGirlChatMessage("Hmm...");
               this.playSoundAtVolume(SoundHandler.GIRLS_ELLIE_HMPH[3], 6.0F);
               break;
            case "hugMSG3":
               this.sendGirlChatMessage("Hey!");
               this.playSoundAtVolume(SoundHandler.GIRLS_ELLIE_HUH[1], 1.0F);
               break;
            case "hugMSG4":
               this.sendGirlChatMessage(I18n.format("ellie.dialogue.mommyhorny", new Object[0]));
               this.playRandomSoundAtVolume(SoundHandler.GIRLS_ELLIE_MOMMYHORNY, 0.5F);
               break;
            case "hugMSG5":
               this.sendGirlChatMessage(I18n.format("ellie.dialogue.whattodo", new Object[0]));
               this.playSoundAtVolume(SoundHandler.GIRLS_ELLIE_HUH[1], 6.0F);
               break;
            case "hugDone":
               if (this.isControlledByLocalPlayer()) {
                  this.canJoinPlayer(Minecraft.getMinecraft().player, true);
               }
               break;
            case "hugselectedMSG1":
               this.sendGirlChatMessage(I18n.format("ellie.dialogue.iknow", new Object[0]));
               this.playSoundAtVolume(SoundHandler.GIRLS_ELLIE_HMPH[3], 6.0F);
               break;
            case "hugselectedMSG2":
               this.sendGirlChatMessage(I18n.format("ellie.dialogue.followmedarling", new Object[0]));
               this.playSoundAtVolume(SoundHandler.GIRLS_ELLIE_GIGGLE[3], 6.0F);
               if (this.isControlledByLocalPlayer()) {
                  HandlePlayerMovement.setMovementLock(true);
               }
               break;
            case "sitdownMSG1":
               this.playRandomSoundAtVolume(SoundHandler.GIRLS_ELLIE_COMETOMOMMY, 0.5F);
               if (this.isLocalPlayerNearby()) {
                  this.sendGirlChatMessage(I18n.format("ellie.dialogue.cometomommy", new Object[0]));
               }
               break;
            case "cowgirlStartMSG0":
               this.playSoundAtVolume(SoundHandler.GIRLS_ELLIE_GIGGLE[4], 6.0F);
               break;
            case "cowgirlStartMSG1":
               if (this.isLocalPlayerNearby()) {
                  this.sendChatMessage(I18n.format("ellie.dialogue.like", new Object[0]));
                  HornyMeterHud.resetHornyMeter();
               }
               break;
            case "cowgirlStartMSG2":
               this.playSoundAtVolume(SoundHandler.randomSound(SoundHandler.GIRLS_ELLIE_AHH), 6.0F);
               this.playSoundAtVolume(SoundHandler.randomSound(SoundHandler.MISC_POUNDING), 0.75F);
               this.addToHornyMeterIfControlled(0.02);
               break;
            case "cowgirlStartDone":
               if (this.isControlledByLocalPlayer()) {
                  this.setCurrentAction(Action.COWGIRLSLOW);
                  HornyMeterHud.showHornyMeter();
               }
               break;
            case "cowgirlfastMSG1":
               if (this.alternateMoan) {
                  this.alternateMoan = false;
               } else {
                  this.playSoundAtVolume(SoundHandler.randomSound(SoundHandler.GIRLS_ELLIE_AHH), 6.0F);
               }

               this.playSoundAtVolume(SoundHandler.randomSound(SoundHandler.MISC_POUNDING), 0.75F);
               this.addToHornyMeterIfControlled(0.04);
               break;
            case "cowgirlfastDone":
               if (this.isControlledByLocalPlayer() && !HandlePlayerMovement.isJumping) {
                  this.setCurrentAction(Action.COWGIRLSLOW);
               }
               break;
            case "cowgirlfastdomMSG1":
               this.playSoundAtVolume(SoundHandler.randomSound(SoundHandler.MISC_POUNDING), 0.75F);
               this.addToHornyMeterIfControlled(0.2);
               break;
            case "cowgirlcumMSG1":
               this.playSoundAtVolume(SoundHandler.randomSound(SoundHandler.GIRLS_ELLIE_AHH), 6.0F);
               this.playSoundAtVolume(SoundHandler.randomSound(SoundHandler.MISC_POUNDING), 0.75F);
               break;
            case "cowgirlcumMSG2":
               this.playSoundAtVolume(SoundHandler.GIRLS_ELLIE_MOAN[5], 3.0F);
               this.playSoundAtVolume(SoundHandler.randomSound(SoundHandler.MISC_POUNDING), 0.75F);
               break;
            case "cowgirlcumMSG3":
               this.playSoundAtVolume(SoundHandler.randomSound(SoundHandler.MISC_POUNDING), 0.75F);
               break;
            case "cowgirlcumMSG4":
               if (this.isControlledByLocalPlayer()) {
                  HornyMeterHud.hideHornyMeter();
               }
               break;
            case "cowgirlcumMSG5":
            case "missionary_cumMSG2":
               this.playRandomSoundAtVolume(SoundHandler.GIRLS_ELLIE_GOODBOY, 0.5F);
               if (this.isControlledByLocalPlayer()) {
                  this.sendChatMessage(I18n.format("ellie.dialogue.goodboy", new Object[0]));
               }
               break;
            case "cowgirlcumMSG6":
            case "blackScreen":
               if (this.isControlledByLocalPlayer()) {
                  BeeScreen.enableInteraction();
               }
               break;
            case "missionary_cumDone":
            case "cowgirlcumDone":
            case "carry_cumDone":
               if (this.isControlledByLocalPlayer()) {
                  HornyMeterHud.resetHornyMeter();
                  this.resetCameraAndPhysics();
               }
               break;
            case "stripMSG1":
               this.sendGirlChatMessage(I18n.format("jenny.dialogue.hihi", new Object[0]));
               this.playSound(SoundHandler.randomSound(SoundHandler.GIRLS_ELLIE_GIGGLE));
               break;
            case "paymentMSG1":
               this.sendGirlChatMessage(I18n.format("jenny.dialogue.huh", new Object[0]));
               this.playSound(SoundHandler.GIRLS_ELLIE_HUH[1]);
               break;
            case "paymentMSG2":
               this.playSoundAtVolume(SoundHandler.MISC_PLOB[0], 0.5F);
               String prefix = "<" + Minecraft.getMinecraft().player.getName() + "> ";
               switch ((String)this.entityDataManager.get(BaseGirlEntity.GIRL_HAND_STATES)) {
                  case "strip":
                     this.broadcastChatAround(prefix + I18n.format("jenny.dialogue.showBobsandveganapls", new Object[0]), true);
                     return;
                  case "blowjob":
                     this.broadcastChatAround(prefix + I18n.format("jenny.dialogue.giveblowjob", new Object[0]), true);
                     return;
                  case "doggy":
                     this.broadcastChatAround(prefix + I18n.format("jenny.dialogue.givesex", new Object[0]), true);
                     return;
                  case "boobjob":
                     this.broadcastChatAround(prefix + I18n.format("jenny.dialogue.givebooba", new Object[0]), true);
                     return;
                  default:
                     this.broadcastChatAround(prefix + "sex pls", true);
                     return;
               }
            case "paymentMSG3":
               this.sendGirlChatMessage(I18n.format("jenny.dialogue.hehe", new Object[0]));
               this.playSound(SoundHandler.randomSound(SoundHandler.GIRLS_ELLIE_GIGGLE));
               break;
            case "sexUiOn":
               if (this.isControlledByLocalPlayer()) {
                  HornyMeterHud.showHornyMeter();
               }
               break;
            case "paymentMSG4":
               this.playSoundAtVolume(SoundHandler.MISC_PLOB[0], 0.25F);
               break;
            case "paymentDone":
               this.startActionFromHandState();
               break;
            case "bjiMSG1":
               this.sendGirlChatMessage(I18n.format("jenny.dialogue.blowjobtext1", new Object[0]));
               this.playSound(SoundHandler.GIRLS_ELLIE_MMM[8]);
               this.cameraYaw = this.rotationYaw + 180.0F;
               if (this.isControlledByLocalPlayer()) {
                  HornyMeterHud.resetHornyMeter();
               }
               break;
            case "bjiMSG2":
               this.sendGirlChatMessage(I18n.format("jenny.dialogue.blowjobtext2", new Object[0]));
               this.playSound(SoundHandler.GIRLS_ELLIE_LIGHTBREATHING[6]);
               break;
            case "bjiMSG3":
               this.sendGirlChatMessage(I18n.format("jenny.dialogue.blowjobtext3", new Object[0]));
               this.playSound(SoundHandler.GIRLS_ELLIE_AFTERSESSIONMOAN[0]);
               break;
            case "bjiMSG4":
               this.playSound(SoundHandler.MISC_BELLJINGLE[0]);
               break;
            case "bjiMSG5":
               this.sendGirlChatMessage(I18n.format("jenny.dialogue.blowjobtext4", new Object[0]));
               this.playSoundAtVolume(SoundHandler.GIRLS_ELLIE_HMPH[1], 0.5F);
               if (this.isControlledByLocalPlayer()) {
                  HornyMeterHud.resetHornyMeter();
               }
               break;
            case "bjiMSG6":
               this.sendGirlChatMessage(I18n.format("jenny.dialogue.blowjobtext5", new Object[0]));
               this.playSound(SoundHandler.GIRLS_ELLIE_LIGHTBREATHING[6]);
               break;
            case "bjiMSG7":
               this.sendGirlChatMessage(I18n.format("jenny.dialogue.blowjobtext6", new Object[0]));
               this.playSound(SoundHandler.GIRLS_ELLIE_GIGGLE[4]);
               break;
            case "bjiMSG8":
               this.broadcastChatAround(
                  "<" + Minecraft.getMinecraft().player.getName() + "> " + I18n.format("jenny.dialogue.blowjobtext7", new Object[0]), true
               );
               this.playSoundAtVolume(SoundHandler.MISC_PLOB[0], 0.5F);
               break;
            case "bjiMSG9":
               this.sendGirlChatMessage(I18n.format("jenny.dialogue.blowjobtext8", new Object[0]));
               this.playSound(SoundHandler.GIRLS_ELLIE_GIGGLE[2]);
               break;
            case "bjiMSG10":
               if (this.isControlledByLocalPlayer()) {
                  this.positionPlayerRelative(-0.65, -0.8, -0.25, 60.0F, -3.0F);
               }
               break;
            case "bjiMSG11":
               if (this.isControlledByLocalPlayer() && HandlePlayerMovement.isJumping) {
                  this.resetAnimationControllerOffset();
               }

               this.playSound(SoundHandler.randomSound(SoundHandler.GIRLS_ELLIE_LIPSOUND));
               this.addToHornyMeterIfControlled(0.02);
               break;
            case "bjiMSG12":
               if (Reference.RANDOM.nextInt(5) == 0) {
                  this.playSound(SoundHandler.randomSound(SoundHandler.GIRLS_ELLIE_BJMOAN));
               }

               this.playSound(SoundHandler.randomSound(SoundHandler.GIRLS_ELLIE_LIPSOUND));
               this.addToHornyMeterIfControlled(0.02);
               break;
            case "bjtMSG1":
               this.playSound(SoundHandler.randomSound(SoundHandler.GIRLS_ELLIE_MMM));
               this.playSound(SoundHandler.randomSound(SoundHandler.GIRLS_ELLIE_LIPSOUND));
               this.addToHornyMeterIfControlled(0.04);
               break;
            case "bjiDone":
               this.setCurrentAction(Action.SUCKBLOWJOB);
               if (this.isControlledByLocalPlayer()) {
                  HornyMeterHud.showHornyMeter();
               }
               break;
            case "bjtDone":
               this.setCurrentAction(Action.SUCKBLOWJOB);
               break;
            case "doggyfastReady":
               if (this.isControlledByLocalPlayer() && HandlePlayerMovement.isJumping) {
                  this.resetAnimationControllerOffset();
                  this.doggyHard = true;
               }
               break;
            case "bjtReady":
            case "paizuriReady":
               if (this.isControlledByLocalPlayer() && HandlePlayerMovement.isJumping) {
                  this.resetAnimationControllerOffset();
               }
               break;
            case "bjcMSG1":
               this.playSound(SoundHandler.GIRLS_ELLIE_BJMOAN[1]);
               break;
            case "bjcMSG2":
               this.playSound(SoundHandler.GIRLS_ELLIE_BJMOAN[7]);
               if (this.isControlledByLocalPlayer()) {
                  HornyMeterHud.hideHornyMeter();
               }
               break;
            case "bjcMSG3":
               this.playSound(SoundHandler.GIRLS_ELLIE_AFTERSESSIONMOAN[1]);
               break;
            case "bjcMSG4":
               this.playSound(SoundHandler.GIRLS_ELLIE_LIGHTBREATHING[0]);
               break;
            case "bjcMSG5":
               this.playSound(SoundHandler.GIRLS_ELLIE_LIGHTBREATHING[1]);
               break;
            case "bjcMSG6":
               this.playSound(SoundHandler.GIRLS_ELLIE_LIGHTBREATHING[2]);
               break;
            case "bjcMSG7":
               this.playSound(SoundHandler.GIRLS_ELLIE_LIGHTBREATHING[3]);
               break;
            case "bjcBlackScreen":
               if (this.isControlledByLocalPlayer()) {
                  BeeScreen.enableInteraction();
               }
               break;
            case "bjcDone":
            case "paizuri_cumDone":
            case "doggyCumDone":
               if (this.isControlledByLocalPlayer()) {
                  HornyMeterHud.resetHornyMeter();
                  this.resetCameraAndPhysics();
               }
               break;
            case "doggyGoOnBedMSG1":
               this.playSound(SoundHandler.MISC_BEDRUSTLE[0]);
               this.cameraYaw = this.rotationYaw;
               break;
            case "doggyGoOnBedMSG2":
               this.sendChatMessage(I18n.format("jenny.dialogue.doggytext1", new Object[0]));
               this.playSound(SoundHandler.GIRLS_ELLIE_LIGHTBREATHING[7]);
               break;
            case "doggyGoOnBedMSG3":
               this.sendChatMessage(I18n.format("jenny.dialogue.doggytext2", new Object[0]));
               this.playSound(SoundHandler.GIRLS_ELLIE_GIGGLE[0]);
               break;
            case "doggyGoOnBedMSG4":
               this.playSoundAtVolume(SoundHandler.MISC_SLAP[0], 0.75F);
               break;
            case "doggyGoOnBedDone":
               PacketHandler.networkWrapper.sendToServer(new SetPlayerForGirlPacket(this.getGirlId(), Minecraft.getMinecraft().player.getPersistentID()));
               this.setCurrentAction(Action.WAITDOGGY);
               break;
            case "doggystartMSG1":
               this.playSound(SoundHandler.MISC_TOUCH[0]);
               break;
            case "doggystartMSG2":
               this.playSound(SoundHandler.MISC_TOUCH[1]);
               break;
            case "doggystartMSG3":
               this.playSoundAtVolume(SoundHandler.MISC_BEDRUSTLE[1], 0.5F);
               break;
            case "doggystartMSG4":
               this.playSound(SoundHandler.randomSound(SoundHandler.MISC_SMALLINSERTS));
               this.playSound(SoundHandler.GIRLS_ELLIE_MMM[1]);
               if (this.isControlledByLocalPlayer()) {
                  HornyMeterHud.resetHornyMeter();
               }
               break;
            case "doggystartMSG5":
               this.playSoundAtVolume(SoundHandler.randomSound(SoundHandler.MISC_POUNDING), 0.33F);
               this.playSound(SoundHandler.randomSound(SoundHandler.GIRLS_ELLIE_MOAN));
               break;
            case "doggystartDone":
               this.setCurrentAction(Action.DOGGYSLOW);
               if (this.isControlledByLocalPlayer()) {
                  HornyMeterHud.showHornyMeter();
               }
               break;
            case "doggyslowMSG1":
               this.doggyHard = false;
               this.playSoundAtVolume(SoundHandler.randomSound(SoundHandler.MISC_POUNDING), 0.33F);
               int choice = Reference.RANDOM.nextInt(4);
               if (choice == 0) {
                  choice = Reference.RANDOM.nextInt(2);
                  if (choice == 0) {
                     this.playSound(SoundHandler.randomSound(SoundHandler.GIRLS_ELLIE_MMM));
                  } else {
                     this.playSound(SoundHandler.randomSound(SoundHandler.GIRLS_ELLIE_MOAN));
                  }
               } else {
                  this.playSound(SoundHandler.randomSound(SoundHandler.GIRLS_ELLIE_HEAVYBREATHING));
               }

               this.addToHornyMeterIfControlled(0.00666);
               break;
            case "doggyslowMSG2":
               this.playSoundAtVolume(SoundHandler.randomSound(SoundHandler.GIRLS_ELLIE_LIGHTBREATHING), 0.5F);
               break;
            case "doggyfastMSG1":
               this.playSoundAtVolume(SoundHandler.randomSound(SoundHandler.MISC_POUNDING), 0.75F);
               this.addToHornyMeterIfControlled(0.02);

               this.fastMoanCount++;
               if (this.fastMoanCount % 2 == 0) {
                  int choice2 = Reference.RANDOM.nextInt(2);
                  if (choice2 == 0) {
                     this.playSound(SoundHandler.randomSound(SoundHandler.GIRLS_ELLIE_MOAN));
                  } else {
                     this.playSound(SoundHandler.randomSound(SoundHandler.GIRLS_ELLIE_HEAVYBREATHING));
                  }
               } else {
                  this.playSound(SoundHandler.randomSound(SoundHandler.GIRLS_ELLIE_AHH));
               }
               break;
            case "doggyfastDone":
               this.doggyHard = false;
               this.setCurrentAction(Action.DOGGYSLOW);
               break;
            case "doggycumMSG1":
               this.playSoundAtVolume(SoundHandler.MISC_CUMINFLATION[0], 2.0F);
               this.playSoundAtVolume(SoundHandler.randomSound(SoundHandler.MISC_POUNDING), 2.0F);
               this.playSound(SoundHandler.randomSound(SoundHandler.GIRLS_ELLIE_MOAN));
               break;
            case "doggycumMSG2":
               this.playSound(SoundHandler.GIRLS_ELLIE_HEAVYBREATHING[4]);
               break;
            case "doggycumMSG3":
               this.playSound(SoundHandler.GIRLS_ELLIE_HEAVYBREATHING[5]);
               break;
            case "doggycumMSG4":
               this.playSound(SoundHandler.GIRLS_ELLIE_HEAVYBREATHING[6]);
               break;
            case "doggycumMSG5":
               this.playSound(SoundHandler.GIRLS_ELLIE_HEAVYBREATHING[7]);
               break;
            case "boobjob_camera":
               UUID uuid = Minecraft.getMinecraft().player.getPersistentID();
               if (uuid.equals(this.world.getClosestPlayerToEntity(this.getSelf(), 2.0).getPersistentID())) {
                  this.cameraYaw = this.world.getPlayerEntityByUUID(uuid).rotationYaw;
                  this.setInteractionPlayerUUID(uuid);
                  if (!this.paizuriCameraAligned) {
                     this.paizuriCameraAligned = true;
                     this.positionPlayerRelative(-0.7, -0.6, 0.2, 60.0F, -3.0F);
                  }
               }
               break;
            case "paizuri_startDone":
               if (this.isControlledByLocalPlayer()) {
                  this.setCurrentAction(Action.PAIZURI_SLOW);
                  HornyMeterHud.resetHornyMeter();
                  HornyMeterHud.showHornyMeter();
               }
               break;
            case "paizuriFastMSG1":
               this.playSound(SoundHandler.randomSound(SoundHandler.MISC_POUNDING));
               if (this.getRNG().nextBoolean()) {
                  this.playSound(SoundHandler.randomSound(SoundHandler.GIRLS_ELLIE_MMM));
               } else {
                  this.playSound(SoundHandler.randomSound(SoundHandler.GIRLS_ELLIE_AHH));
               }

               this.addToHornyMeterIfControlled(0.04);
               break;
            case "paizuriSlowMSG1":
            case "paizuriStartMSG1":
               this.playSound(SoundHandler.randomSound(SoundHandler.MISC_POUNDING));
               this.addToHornyMeterIfControlled(0.02);
               break;
            case "paizuri_fastDone":
               this.setCurrentAction(Action.PAIZURI_SLOW);
               if (this.isControlledByLocalPlayer() && !this.paizuriCameraAligned) {
                  this.paizuriCameraAligned = true;
                  this.positionPlayerRelative(-0.7, -0.6, 0.2, 60.0F, -3.0F);
               }
               break;
            case "paizuri_startStep":
               IBlockState state = this.world.getBlockState(this.getPosition().subtract(new Vec3i(0, 1, 0)));
               this.playSound(state.getBlock().getSoundType(state, this.world, this.getPosition(), this).getStepSound());
               break;
            case "paizuri_cumStart":
               if (this.isControlledByLocalPlayer() && !this.paizuriCameraAligned) {
                  this.positionPlayerRelative(-0.7, -0.6, 0.2, 60.0F, -3.0F);
               }
            case "attackSound":
               this.playSound(SoundEvents.ENTITY_PLAYER_ATTACK_STRONG);
               break;
            case "attackDone":
               this.setCurrentAction(Action.NULL);
               if (++this.nextAttack == 3) {
                  this.nextAttack = 0;
               }
               break;
            case "pearl":
               PacketHandler.networkWrapper.sendToServer(new SendCompanionHomePacket(this.getGirlId()));
               break;
            case "openSexUi":
               if (this.isLocalPlayerNearby()) {
                  HornyMeterHud.showHornyMeter();
               }
               break;
            case "missionary_slowMSG1":
               this.playSound(SoundHandler.randomSound(SoundHandler.MISC_POUNDING));
               if (this.getRNG().nextBoolean() && this.getRNG().nextBoolean()) {
                  this.playSoundAtVolume(SoundHandler.randomSound(SoundHandler.GIRLS_ELLIE_MOAN), 6.0F);
               } else {
                  this.playSoundAtVolume(SoundHandler.randomSound(SoundHandler.GIRLS_ELLIE_AHH), 6.0F);
               }

               this.addToHornyMeterIfControlled(0.02);
               break;
            case "missionary_fastMSG1":
               this.playSound(SoundHandler.randomSound(SoundHandler.MISC_POUNDING));
               if (!this.getRNG().nextBoolean() && !this.getRNG().nextBoolean()) {
                  this.playSoundAtVolume(SoundHandler.randomSound(SoundHandler.GIRLS_ELLIE_AHH), 6.0F);
               } else {
                  this.playSoundAtVolume(SoundHandler.randomSound(SoundHandler.GIRLS_ELLIE_MOAN), 6.0F);
               }

               this.addToHornyMeterIfControlled(0.05);
               break;
            case "missionary_startDone":
               if (this.isControlledByLocalPlayer()) {
                  this.setCurrentAction(Action.MISSIONARY_SLOW);
                  HornyMeterHud.showHornyMeter();
               }
               break;
            case "missionary_fastDone":
               if (this.isControlledByLocalPlayer() && !HandlePlayerMovement.isJumping) {
                  this.setCurrentAction(Action.MISSIONARY_SLOW);
               }
               break;
            case "bedRustle":
               this.playSound(SoundHandler.randomSound(SoundHandler.MISC_POUNDING));
               this.playSound(SoundHandler.MISC_BEDRUSTLE[0]);
               break;
            case "bedRustle1":
               this.playSound(SoundHandler.MISC_BEDRUSTLE[1]);
               break;
            case "missionary_cumMSG1":
               this.playSoundAtVolume(SoundHandler.randomSound(SoundHandler.GIRLS_ELLIE_AHH), 6.0F);
               break;
            case "carry_introMSG1":
               this.sendChatMessage("I'm hungry..");
               this.playRandomSoundAtVolume(SoundHandler.GIRLS_ELLIE_HMPH, 6.0F);
               break;
            case "carry_introMSG2":
               this.sendChatMessage("heh~");
               this.playSoundAtVolume(SoundHandler.GIRLS_ELLIE_GIGGLE[3], 6.0F);
               break;
            case "lipsound":
               this.playRandomSound(SoundHandler.GIRLS_ALLIE_LIPSOUND);
               this.addToHornyMeterIfControlled(0.02);
               break;
            case "cum":
               this.playRandomSoundAtVolume(SoundHandler.MISC_INSERTS, 6.0F);
               this.playRandomSound(SoundHandler.MISC_POUNDING);
               break;
            case "pound":
               this.playRandomSound(SoundHandler.MISC_POUNDING);
               this.addToHornyMeterIfControlled(0.04);
               break;
            case "carry_slowDone":
               int oldState = this.carryVariant;

               do {
                  this.carryVariant = this.getRNG().nextInt(4) + 1;
               } while (this.carryVariant == oldState);

               return;
            case "carry_fastDone":
               if (this.isControlledByLocalPlayer() && !HandlePlayerMovement.isJumping) {
                  this.setCurrentAction(Action.CARRY_SLOW);
               }
         }
      };
      this.registerControllers(data, soundListener);
   }


   // ================================================================
   // Scenes merged in from the old Jenny entity
   // ================================================================

   /** Scene choices that use the Jenny-style payment / bed flow. */
   static boolean isJennyScene(String handState) {
      return "blowjob".equals(handState) || "boobjob".equals(handState) || "doggy".equals(handState);
   }

   /** SERVER tick: doggy snap-in, walk-to-bed, and the scene-entry lerp. */
   void handleBedAndSceneEntry() {
      EntityPlayer player = this.world.getClosestPlayerToEntity(this, 15.0);
      if (this.snapInPending && player != null && player.getPositionVector().distanceTo(this.getPositionVector()) < 0.5) {
         this.snapInPending = false;
         EntityPlayerMP playerMP = this.getServer().getPlayerList().getPlayerByUUID(player.getPersistentID());
         if (playerMP == null) {
            return;
         }

         this.entityDataManager.set(BaseGirlEntity.INTERACTION_PARTNER_UUID, playerMP.getPersistentID().toString());
         playerMP.setPositionAndUpdate(this.getPositionVector().x, this.getPositionVector().y, this.getPositionVector().z);
         super.alignPlayerToGirl(playerMP, false);
         playerMP.moveRelative(0.0F, 0.0F, 0.0F, 0.0F);
         this.positionPlayerRelative(0.0, 0.0, 0.4, 0.0F, 60.0F);
         this.cameraOriginPos = null;
         this.setCurrentAction(Action.DOGGYSTART);
         PacketHandler.networkWrapper.sendTo(new SetPlayerMovementPacket(false), playerMP);
      }

      if (this.bedWalkActive) {
         if (!(this.getPositionVector().distanceTo(this.getTargetPosition()) < 0.6) && this.bedWalkTicks <= 200) {
            this.bedWalkTicks++;
            if (this.bedWalkTicks == 60 || this.bedWalkTicks == 120) {
               this.getNavigator().clearPath();
               this.getNavigator().tryMoveToXYZ(this.getTargetPosition().x, this.getTargetPosition().y, this.getTargetPosition().z, 0.35);
            }
         } else {
            this.bedWalkActive = false;
            this.entityDataManager.set(BaseGirlEntity.IS_ANCHORED, true);
            this.bedWalkTicks = 0;
            this.noClip = true;
            this.setNoGravity(true);
            this.motionX = 0.0;
            this.motionY = 0.0;
            this.motionZ = 0.0;
            this.setCurrentAction(Action.STARTDOGGY);
         }
      }

      if (this.sceneEntryLerpActive) {
         this.sceneEntryLerpTicks++;
         if (!this.getPositionVector().equals(BaseGirlEntity.TARGET_POS) && this.sceneEntryLerpTicks <= 40) {
            this.rotationYaw = this.getYawRotation();
            this.setTargetPosition(this.getFrontOffsetVector());
            this.setNoGravity(false);
            Vec3d pos = RotationHelper.lerpVec3d(this.getPositionVector(), this.getTargetPosition(), 40 - this.sceneEntryLerpTicks);
            this.setPosition(pos.x, pos.y, pos.z);
         } else {
            this.sceneEntryLerpActive = false;
            this.sceneEntryLerpTicks = 0;
            EntityPlayer lerpPlayer = this.world.getMinecraftServer().getPlayerList().getPlayerByUUID(this.getInteractionPlayerUUID());
            if (lerpPlayer != null) {
               this.setYawRotation(lerpPlayer.rotationYaw + 180.0F);
            }

            this.entityDataManager.set(BaseGirlEntity.IS_ANCHORED, true);
            this.getNavigator().clearPath();
            this.setCurrentAction(Action.PAYMENT);
         }
      }
   }

   /** Starts blowjob / boobjob / doggy once the payment animation is done (or after stripping). */
   void startJennySceneFromHandState(String handState) {
      switch (handState) {
         case "blowjob":
            this.setCurrentAction(Action.STARTBLOWJOB);
            break;
         case "boobjob":
            if ((Integer)this.entityDataManager.get(BaseGirlEntity.OUTFIT_INDEX) != 0) {
               this.setCurrentAction(Action.STRIP);
               return;
            }
            this.setCurrentAction(Action.PAIZURI_START);
            break;
         case "doggy":
            if ((Integer)this.entityDataManager.get(BaseGirlEntity.OUTFIT_INDEX) != 0) {
               this.setCurrentAction(Action.STRIP);
               this.resetGirlState();
               return;
            }
            this.resetCameraAndPhysics();
            if (this.world.isRemote) {
               PacketHandler.networkWrapper.sendToServer(new SendGirlToSexPacket(this.getGirlId()));
            } else {
               this.resetGirlState();
               this.goToSexBed();
            }
            break;
         default:
            break;
      }

      if (this.world.isRemote) {
         this.changeDataParameterFromClient("animationFollowUp", "");
      } else {
         this.entityDataManager.set(BaseGirlEntity.GIRL_HAND_STATES, "");
      }
   }

   @Override
   public void goToSexBed() {
      BlockPos bedPos = this.getNearestBed(this.getPosition());
      if (bedPos == null) {
         this.playSound(SoundHandler.GIRLS_ELLIE_HMPH[2]);
         this.sendChatMessage(I18n.format("jenny.dialogue.nobedinsight", new Object[0]));
      } else {
         this.tasks.removeTask(this.wanderGoal);
         this.tasks.removeTask(this.watchClosestGirlGoal);
         Vec3d bedVec = new Vec3d(bedPos.getX(), bedPos.getY(), bedPos.getZ());
         int bestIndex = GirlBedPlacement.findFreeSide(this, bedVec, GirlBedPlacement.SIDE_OFFSETS);
         if (bestIndex == -1) {
            this.playSound(SoundHandler.GIRLS_ELLIE_HMPH[2]);
            this.sendChatMessage(I18n.format("jenny.dialogue.bedobscured", new Object[0]));
            return;
         }

         Vec3d bedOffset = bedVec.add(GirlBedPlacement.SIDE_OFFSETS[bestIndex][0]);
         this.setAnchored(false);
         this.setYawRotation(GirlBedPlacement.SIDE_YAWS[bestIndex]);
         this.setTargetPosition(new Vec3d(bedOffset.x, bedOffset.y, bedOffset.z));
         this.cameraYaw = this.getYawRotation();
         this.getNavigator().clearPath();
         this.getNavigator().tryMoveToXYZ(bedOffset.x, bedOffset.y, bedOffset.z, 0.35);
         this.bedWalkActive = true;
         this.bedWalkTicks = 0;
      }
   }
}
