package dq2nen;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;

/** Chữ gửi cho người chơi. Dòng chat phải mang dấu "qt:hien", không có dấu thì bộ lọc chat của mod giấu đi. */
public final class Chu {
	private Chu() {}

	public static MutableComponent hien(String chu, ChatFormatting mau) {
		return Component.literal(chu).withStyle(x -> x.withColor(mau).withInsertion("qt:hien"));
	}

	public static MutableComponent hien(String chu, int rgb) {
		return Component.literal(chu).withStyle(x -> x.withColor(rgb).withInsertion("qt:hien"));
	}

	/** Một dòng trong khung chat. */
	public static void chat(ServerPlayer p, String chu, ChatFormatting mau) {
		p.sendSystemMessage(hien(chu, mau));
	}

	/** Dòng ngắn trên thanh đồ, tự tắt. */
	public static void nhanh(ServerPlayer p, String chu, ChatFormatting mau) {
		p.sendOverlayMessage(hien(chu, mau));
	}
}
