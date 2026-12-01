package com.trolmastercard.sexmod.client.gui;

import com.trolmastercard.sexmod.entity.BaseGirlEntity;
import com.trolmastercard.sexmod.entity.api.IEllieStats;
import com.trolmastercard.sexmod.networking.PacketHandler;
import com.trolmastercard.sexmod.networking.RemoveItemsPacket;
import com.trolmastercard.sexmod.reskin.ReskinEntry;
import com.trolmastercard.sexmod.reskin.ReskinManager;
import com.trolmastercard.sexmod.util.SoundHandler;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.TextComponentString;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.input.Mouse;

/**
 * <b>Role.</b> Tabbed "mega menu" for Ellie: Interactions / Outfits / Stats.
 * <ul>
 *   <li><b>Interactions</b> — scrollable button list: the static entries
 *       (follow / stop following, go home, set new home, equipment) plus the
 *       girl's dynamic action buttons. Every click goes through the same funnel
 *       as the old menu: {@code girl.doAction(name, playerUUID)}, with the same
 *       item-cost check / {@link RemoveItemsPacket}.</li>
 *   <li><b>Outfits</b> — the archives found in the local reskin folder (via
 *       {@link ReskinManager}) with an Apply / Revert button each.</li>
 *   <li><b>Stats</b> — Hunger / Affection read from {@link IEllieStats}.</li>
 * </ul>
 * <b>Pitfall.</b> {@link #onGuiClosed()} must keep calling
 * {@code girl.onInteractionMenuClosed()} or the girl stays locked in
 * interaction mode. CLIENT-side only; fully offline.
 */
@SideOnly(Side.CLIENT)
public class EllieMegaMenuScreen extends GuiScreen {
   private static final int TAB_INTERACTIONS = 0;
   private static final int TAB_OUTFITS = 1;
   private static final int TAB_STATS = 2;
   private static final String[] TAB_NAMES = {"Interactions", "Outfits", "Stats"};

   private static final int PANEL_W = 240;
   private static final int PANEL_H = 200;
   private static final int TAB_H = 20;
   private static final int ROW_H = 22;
   private static final int PAD = 8;

   private static final String[] STATIC_LABELS = {
      "action.names.followme", "action.names.stopfollowme", "action.names.gohome", "action.names.setnewhome", "action.names.equipment"
   };

   private final BaseGirlEntity girl;
   private final EntityPlayer player;
   private final String[] actionNames;
   @Nullable
   private final ItemStack[] actionCosts;

   private int tab = TAB_INTERACTIONS;
   private int scroll = 0;
   private String status = "";
   private List<ReskinEntry> outfits = new ArrayList<>();

   public EllieMegaMenuScreen(BaseGirlEntity girl, EntityPlayer player, String[] actionNames, @Nullable ItemStack[] actionCosts) {
      this.girl = girl;
      this.player = player;
      this.actionNames = actionNames == null ? new String[0] : actionNames;
      this.actionCosts = actionCosts;
   }

   @Override
   public boolean doesGuiPauseGame() {
      return false;
   }

   @Override
   public void onGuiClosed() {
      super.onGuiClosed();
      this.girl.onInteractionMenuClosed();
   }

   // ------------------------------------------------------------------
   // geometry
   // ------------------------------------------------------------------

   private int panelX() {
      return (this.width - PANEL_W) / 2;
   }

   private int panelY() {
      return (this.height - PANEL_H) / 2;
   }

   private int listTop() {
      return this.panelY() + TAB_H + PAD;
   }

   private int listBottom() {
      return this.panelY() + PANEL_H - 22;
   }

   private int visibleRows() {
      return Math.max(1, (this.listBottom() - this.listTop()) / ROW_H);
   }

   // ------------------------------------------------------------------
   // data
   // ------------------------------------------------------------------

   /** Interaction rows: static buttons first (follow toggles by master state), then dynamic actions. */
   private List<String> interactionLabels() {
      List<String> rows = new ArrayList<>();
      rows.add(this.girl.hasMaster() ? STATIC_LABELS[1] : STATIC_LABELS[0]);
      rows.add(STATIC_LABELS[2]);
      rows.add(STATIC_LABELS[3]);
      rows.add(STATIC_LABELS[4]);
      for (String name : this.actionNames) {
         rows.add(name);
      }
      return rows;
   }

   private void refreshOutfits() {
      this.outfits = new ArrayList<>();
      try {
         List<ReskinEntry> all = ReskinManager.INSTANCE.scan();
         if (all != null) {
            for (ReskinEntry entry : all) {
               if (entry.isUsable() && (entry.girls.isEmpty() || entry.girls.contains("ellie"))) {
                  this.outfits.add(entry);
               }
            }
         }
      } catch (Throwable t) {
         this.status = "Could not read the reskin folder.";
      }
   }

   private int rowCount() {
      switch (this.tab) {
         case TAB_INTERACTIONS:
            return this.interactionLabels().size();
         case TAB_OUTFITS:
            return this.outfits.size();
         default:
            return 0;
      }
   }

   private void clampScroll() {
      int max = Math.max(0, this.rowCount() - this.visibleRows());
      this.scroll = Math.max(0, Math.min(max, this.scroll));
   }

   @Override
   public void initGui() {
      super.initGui();
      this.refreshOutfits();
   }

   private void setTab(int newTab) {
      this.tab = newTab;
      this.scroll = 0;
      this.status = "";
      if (newTab == TAB_OUTFITS) {
         ReskinManager.INSTANCE.rescan();
         this.refreshOutfits();
      }
   }

   // ------------------------------------------------------------------
   // input
   // ------------------------------------------------------------------

   @Override
   public void handleMouseInput() throws java.io.IOException {
      super.handleMouseInput();
      int wheel = Mouse.getEventDWheel();
      if (wheel != 0) {
         this.scroll += wheel > 0 ? -1 : 1;
         this.clampScroll();
      }
   }

   @Override
   protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws java.io.IOException {
      super.mouseClicked(mouseX, mouseY, mouseButton);
      if (mouseButton != 0) {
         return;
      }

      // tabs
      int tabW = PANEL_W / TAB_NAMES.length;
      for (int i = 0; i < TAB_NAMES.length; i++) {
         int x0 = this.panelX() + i * tabW;
         if (inside(mouseX, mouseY, x0, this.panelY(), tabW, TAB_H)) {
            this.setTab(i);
            return;
         }
      }

      if (this.tab == TAB_STATS) {
         return;
      }

      // rows
      int first = this.scroll;
      int last = Math.min(this.rowCount(), first + this.visibleRows());
      int rowW = PANEL_W - 2 * PAD;
      for (int i = first; i < last; i++) {
         int y = this.listTop() + (i - first) * ROW_H;
         int x = this.panelX() + PAD;
         if (this.tab == TAB_INTERACTIONS) {
            if (inside(mouseX, mouseY, x, y, rowW, ROW_H - 2)) {
               this.onInteractionClicked(i);
               return;
            }
         } else if (this.tab == TAB_OUTFITS) {
            int btnW = 52;
            if (inside(mouseX, mouseY, x + rowW - btnW, y, btnW, ROW_H - 2)) {
               this.onOutfitClicked(this.outfits.get(i));
               return;
            }
         }
      }
   }

   private static boolean inside(int mx, int my, int x, int y, int w, int h) {
      return mx >= x && mx <= x + w && my >= y && my <= y + h;
   }

   /**
    * Row index -> action name; static rows (the first four) never carry a cost,
    * dynamic rows map to {@code actionCosts[index - 4]}. Same cost rules as the
    * old {@code GirlInventoryScreen}: non-creative players must own the stack.
    */
   private void onInteractionClicked(int rowIndex) {
      List<String> labels = this.interactionLabels();
      String actionName = labels.get(rowIndex);
      int dynamicIndex = rowIndex - 4;
      ItemStack cost = null;
      if (dynamicIndex >= 0 && this.actionCosts != null && dynamicIndex < this.actionCosts.length) {
         cost = this.actionCosts[dynamicIndex];
      }

      if (cost != null && cost.getCount() > 0 && !this.player.capabilities.isCreativeMode) {
         boolean paid = false;
         for (ItemStack stack : this.player.inventory.mainInventory) {
            if (stack.getItem().equals(cost.getItem()) && stack.getCount() >= cost.getCount() && stack.getMetadata() == cost.getMetadata()) {
               PacketHandler.networkWrapper.sendToServer(new RemoveItemsPacket(this.player.getPersistentID(), cost));
               paid = true;
               break;
            }
         }

         if (!paid) {
            this.player.sendMessage(new TextComponentString("<" + this.girl.getName() + "> you cannot afford that..."));
            this.girl.playSound(SoundHandler.GIRLS_ELLIE_SADOH[1]);
            return;
         }
      }

      this.girl.doAction(actionName, this.player.getPersistentID());
      Minecraft.getMinecraft().player.closeScreen();
   }

   private void onOutfitClicked(ReskinEntry entry) {
      try {
         if (ReskinManager.INSTANCE.isApplied(entry)) {
            this.status = ReskinManager.INSTANCE.revert(entry);
         } else {
            this.status = ReskinManager.INSTANCE.apply(entry);
         }
      } catch (Throwable t) {
         this.status = "Failed: " + t.getClass().getSimpleName();
      }
   }

   // ------------------------------------------------------------------
   // drawing
   // ------------------------------------------------------------------

   private String fit(String text, int maxWidth) {
      if (this.fontRenderer.getStringWidth(text) <= maxWidth) {
         return text;
      }
      return this.fontRenderer.trimStringToWidth(text, maxWidth - this.fontRenderer.getStringWidth("...")) + "...";
   }

   @Override
   public void drawScreen(int mouseX, int mouseY, float partialTicks) {
      this.drawDefaultBackground();
      int px = this.panelX();
      int py = this.panelY();
      drawRect(px, py, px + PANEL_W, py + PANEL_H, 0xE0101018);

      // tabs
      int tabW = PANEL_W / TAB_NAMES.length;
      for (int i = 0; i < TAB_NAMES.length; i++) {
         int x0 = px + i * tabW;
         boolean selected = i == this.tab;
         boolean hover = inside(mouseX, mouseY, x0, py, tabW, TAB_H);
         int color = selected ? 0xFF33557F : (hover ? 0xFF2A2A3A : 0xFF1A1A24);
         drawRect(x0, py, x0 + tabW - 1, py + TAB_H, color);
         this.drawCenteredString(this.fontRenderer, TAB_NAMES[i], x0 + tabW / 2, py + 6, selected ? 0xFFFFFF : 0xAAAAAA);
      }

      this.clampScroll();
      switch (this.tab) {
         case TAB_INTERACTIONS:
            this.drawInteractions(mouseX, mouseY);
            break;
         case TAB_OUTFITS:
            this.drawOutfits(mouseX, mouseY);
            break;
         default:
            this.drawStats();
            break;
      }

      if (this.status != null && !this.status.isEmpty()) {
         this.drawCenteredString(this.fontRenderer, this.fit(this.status, PANEL_W - 2 * PAD), px + PANEL_W / 2, py + PANEL_H - 14, 0xFFFF55);
      }

      super.drawScreen(mouseX, mouseY, partialTicks);
   }

   private void drawScrollBar() {
      int total = this.rowCount();
      int visible = this.visibleRows();
      if (total <= visible) {
         return;
      }
      int trackX = this.panelX() + PANEL_W - 5;
      int top = this.listTop();
      int bottom = this.listBottom();
      drawRect(trackX, top, trackX + 3, bottom, 0xFF202030);
      int trackH = bottom - top;
      int thumbH = Math.max(12, trackH * visible / total);
      int thumbY = top + (trackH - thumbH) * this.scroll / Math.max(1, total - visible);
      drawRect(trackX, thumbY, trackX + 3, thumbY + thumbH, 0xFF6688CC);
   }

   private void drawInteractions(int mouseX, int mouseY) {
      List<String> labels = this.interactionLabels();
      int first = this.scroll;
      int last = Math.min(labels.size(), first + this.visibleRows());
      int rowW = PANEL_W - 2 * PAD - 6;
      for (int i = first; i < last; i++) {
         int y = this.listTop() + (i - first) * ROW_H;
         int x = this.panelX() + PAD;
         boolean hover = inside(mouseX, mouseY, x, y, rowW, ROW_H - 2);
         drawRect(x, y, x + rowW, y + ROW_H - 2, hover ? 0xFF3A5A8A : 0xFF24242F);
         this.drawCenteredString(this.fontRenderer, this.fit(I18n.format(labels.get(i)), rowW - 8), x + rowW / 2, y + 7, 0xFFFFFF);

         int dynamicIndex = i - 4;
         if (dynamicIndex >= 0 && this.actionCosts != null && dynamicIndex < this.actionCosts.length) {
            ItemStack cost = this.actionCosts[dynamicIndex];
            if (cost != null && cost.getCount() > 0) {
               this.fontRenderer.drawStringWithShadow(cost.getCount() + "x " + cost.getDisplayName(), x + 4, y + 7, 0xDDDD77);
            }
         }
      }
      this.drawScrollBar();
   }

   private void drawOutfits(int mouseX, int mouseY) {
      if (this.outfits.isEmpty()) {
         this.drawCenteredString(this.fontRenderer, "No outfit packs found.", this.panelX() + PANEL_W / 2, this.listTop() + 10, 0xAAAAAA);
         this.drawCenteredString(this.fontRenderer, "Drop .zip packs into:", this.panelX() + PANEL_W / 2, this.listTop() + 26, 0x888888);
         this.drawCenteredString(
            this.fontRenderer,
            this.fit(com.trolmastercard.sexmod.util.ServerWhitelistManager.getGlobalModelOverride(), PANEL_W - 2 * PAD),
            this.panelX() + PANEL_W / 2,
            this.listTop() + 38,
            0x88CCFF
         );
         return;
      }

      int first = this.scroll;
      int last = Math.min(this.outfits.size(), first + this.visibleRows());
      int rowW = PANEL_W - 2 * PAD - 6;
      int btnW = 52;
      for (int i = first; i < last; i++) {
         ReskinEntry entry = this.outfits.get(i);
         int y = this.listTop() + (i - first) * ROW_H;
         int x = this.panelX() + PAD;
         drawRect(x, y, x + rowW, y + ROW_H - 2, 0xFF24242F);
         this.fontRenderer.drawStringWithShadow(this.fit(entry.displayName, rowW - btnW - 10), x + 4, y + 7, 0xFFFFFF);

         boolean applied = ReskinManager.INSTANCE.isApplied(entry);
         boolean hover = inside(mouseX, mouseY, x + rowW - btnW, y, btnW, ROW_H - 2);
         int base = applied ? 0xFF8A3A3A : 0xFF3A8A4A;
         drawRect(x + rowW - btnW, y, x + rowW, y + ROW_H - 2, hover ? base + 0x00202020 : base);
         this.drawCenteredString(this.fontRenderer, applied ? "Revert" : "Apply", x + rowW - btnW / 2, y + 7, 0xFFFFFF);
      }
      this.drawScrollBar();
   }

   private void drawStats() {
      int x = this.panelX() + PAD + 6;
      int y = this.listTop() + 8;
      int hunger = 0;
      int affection = 0;
      boolean known = this.girl instanceof IEllieStats;
      if (known) {
         hunger = ((IEllieStats)this.girl).getHunger();
         affection = ((IEllieStats)this.girl).getAffection();
      }

      this.drawString(this.fontRenderer, "Ellie", x, y, 0x88CCFF);
      this.drawString(this.fontRenderer, "Hunger: " + (known ? String.valueOf(hunger) : "N/A"), x, y + 20, 0xFFFFFF);
      this.drawString(this.fontRenderer, "Affection: " + (known ? String.valueOf(affection) : "N/A"), x, y + 36, 0xFFFFFF);
   }
}
