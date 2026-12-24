package dqruong;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.player.Inventory;

public final class RuongClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		// Fabric hoãn khoá sổ đăng ký phía client tới sau bước này, nên ghi thẳng được
		// và không nhận hai mục cùng một đối tượng: RuongScreen::new trong vòng lặp là một đối tượng dùng chung nên client sập, phải tạo mới từng bậc
		for (Bac b : Bac.values())
			Registry.register(BuiltInClientRegistries.MENU_SCREEN, ResourceKey.create(ClientRegistries.MENU_SCREEN, DqRuong.ma(b.id)),
				new MenuScreens.ScreenConstructor<RuongMenu, RuongScreen>() {
					@Override
					public RuongScreen create(RuongMenu m, Inventory tui, Component ten) {
						return new RuongScreen(m, tui, ten);
					}
				});
		ItemTooltipCallback.EVENT.register((mon, c, kieu, dong) -> {
			if (mon.getItem() instanceof RuongItem) dong.add(Math.min(1, dong.size()), Component.translatable("dqruong.meo").withStyle(ChatFormatting.GRAY));
		});
	}
}
