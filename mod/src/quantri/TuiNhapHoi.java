package quantri;

import com.google.gson.JsonParser;
import dqchung.CongTac;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelResource;

/**
 * Túi nhập hội (G8): người chơi dưới 1 giờ nhận một lần, khi nhóm đã xong chương 1 hoặc bản này chạy đủ 3 tuần thật.
 * Công tắc "g8.tui". Dấu "đã nhận" là thẻ trên người chơi: Minecraft lưu cùng túi đồ nên không lệch nhau khi server sập.
 */
final class TuiNhapHoi {
	static final String THE = "quantri.tui";
	static final long BA_TUAN_MS = 21L * 24 * 3600 * 1000;
	/** 1 giờ chơi tính bằng tick. */
	static final int MOT_GIO = 72_000;
	private static final List<String> MON = List.of("minecraft:iron_helmet", "minecraft:iron_chestplate", "minecraft:iron_leggings", "minecraft:iron_boots",
		"minecraft:iron_sword", "minecraft:iron_pickaxe", "minecraft:iron_axe", "minecraft:iron_shovel", "travelersbackpack:standard",
		"minecraft:cooked_beef", "waystones:warp_stone");

	private static Path duAn;
	/** Lúc bản này chạy lần đầu trên thế giới, lưu ở world/quantri/tui.json. */
	static long tu;
	private static volatile boolean xongChuong1;
	private static long xemLuc;

	private TuiNhapHoi() {}

	static void mo(MinecraftServer s) {
		Path quantri = s.getWorldPath(LevelResource.ROOT).resolve("quantri");
		Path tep = quantri.resolve("tui.json");
		duAn = quantri.resolve("duan.json");
		tu = System.currentTimeMillis();
		xongChuong1 = false;
		xemLuc = 0;
		try {
			if (Files.exists(tep)) tu = JsonParser.parseString(Files.readString(tep)).getAsJsonObject().get("tu").getAsLong();
			else DaToi.ghiAnToan(tep, "{\"tu\":" + tu + "}"); // một lần duy nhất, lúc mở thế giới
		} catch (Exception e) {
			Bridge.LOG.error("[TuiNhapHoi] {} hong, tinh 3 tuan lai tu bay gio", tep, e);
			DaToi.ghiAnToan(tep, "{\"tu\":" + tu + "}");
		}
	}

	/** Chương 1 đã xong chưa, đọc từ sổ dự án chung (world/quantri/duan.json) của mod dqduan. */
	static boolean daQuaChuong1(String json) {
		var chuong = JsonParser.parseString(json).getAsJsonObject().get("chuong"); // 1 là chương đầu, chỉ tăng khi đầy bảng
		return chuong != null && chuong.getAsInt() >= 2;
	}

	static boolean daToiLuc(long bayGio) {
		if (bayGio - tu >= BA_TUAN_MS || xongChuong1) return true;
		if (bayGio - xemLuc >= 60_000) { // đọc đĩa ở luồng riêng, game không phải chờ; lượt sau mới dùng kết quả
			xemLuc = bayGio;
			Path tep = duAn;
			Thread.ofVirtual().name("quantri-tui").start(() -> {
				try {
					if (Files.exists(tep) && daQuaChuong1(Files.readString(tep))) xongChuong1 = true;
				} catch (Exception e) {
					Bridge.LOG.warn("[TuiNhapHoi] khong doc duoc {}: {}", tep, e.toString());
				}
			});
		}
		return false;
	}

	static void moiGiay(MinecraftServer s) {
		if (!CongTac.bat("g8.tui")) return;
		for (ServerPlayer p : s.getPlayerList().getPlayers()) {
			if (canPhat(p) && daToiLuc(System.currentTimeMillis())) phat(p);
		}
	}

	static boolean canPhat(ServerPlayer p) {
		return !p.entityTags().contains(THE) && p.isAlive() && !p.isSpectator()
			&& p.getStats().getValue(Stats.CUSTOM.get(Stats.PLAY_TIME)) < MOT_GIO;
	}

	static void phat(ServerPlayer p) {
		p.addTag(THE);
		for (String ma : MON) {
			var mon = BuiltInRegistries.ITEM.getOptional(Identifier.parse(ma));
			if (mon.isEmpty()) {
				Bridge.LOG.warn("[TuiNhapHoi] khong co mon {}", ma);
				continue;
			}
			ItemStack s = new ItemStack(mon.get(), ma.equals("minecraft:cooked_beef") ? 32 : 1);
			p.getInventory().add(s);
			if (s.isEmpty()) continue;
			// túi đầy: để dưới chân, chỉ người này nhặt được và không tự biến mất
			ItemEntity e = new ItemEntity(p.level(), p.getX(), p.getY(), p.getZ(), s, 0, 0, 0);
			e.setTarget(p.getUUID());
			e.setUnlimitedLifetime();
			p.level().addFreshEntity(e);
		}
		p.sendSystemMessage(DoKho.hien("✦ Quà nhập hội: giáp sắt, đồ nghề sắt, balo, 32 thịt nướng, 1 Warp Stone. Đồ không vừa túi nằm dưới chân bạn.", ChatFormatting.GREEN));
		Bridge.LOG.info("[TuiNhapHoi] phat cho {}", p.getGameProfile().name());
	}
}
