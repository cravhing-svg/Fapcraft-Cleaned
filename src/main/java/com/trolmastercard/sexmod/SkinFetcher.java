package com.trolmastercard.sexmod;

import com.trolmastercard.sexmod.util.PlayerSkinOverride;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Offline skin source for custom NPC/player-girl textures.
 * <p>
 * Returns the local override from {@code sexmod/player_skin/} when one exists
 * for the player ({@link PlayerSkinOverride}); otherwise the bundled
 * {@code steve.png}. No network access is performed. Every image is fitted to
 * the 64x64 model layout with {@link PlayerSkinOverride#normalize(BufferedImage)}.
 * Returns {@code null} only if even the bundled texture cannot be read, so
 * callers must null-check.
 */
public class SkinFetcher {

   @SideOnly(Side.CLIENT)
   public static BufferedImage fetchSkin(UUID uuid) {
      BufferedImage localSkin = PlayerSkinOverride.copyFor(uuid);
      if (localSkin != null) {
         return localSkin;
      }

      try (java.io.InputStream stream = Minecraft.getMinecraft()
         .getResourceManager()
         .getResource(new ResourceLocation("sexmod", "textures/player/steve.png"))
         .getInputStream()) {
         return PlayerSkinOverride.normalize(ImageIO.read(stream));
      } catch (java.io.IOException ioe) {
         return null;
      }
   }

}
