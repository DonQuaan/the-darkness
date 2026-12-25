package dqruong;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

/** Cao 222 như rương đôi, rộng theo số cột; nền là ảnh 512x256 do ve.py vẽ. */
final class RuongScreen extends AbstractContainerScreen<RuongMenu> {
	private final Identifier nen;

	RuongScreen(RuongMenu m, Inventory tui, Component tieuDe) {
		super(m, tui, tieuDe, m.bac.rong(), 114 + Bac.HANG * 18);
		nen = DqRuong.ma("textures/gui/" + m.bac.id + ".png");
		inventoryLabelX = m.bac.tuiX();
		inventoryLabelY = imageHeight - 94;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g) {
		super.extractBackground(g);
		g.blit(GuiPipeline.TEXTURED, nen, leftPos, topPos, 0, 0, imageWidth, imageHeight, 512, 256);
	}
}
