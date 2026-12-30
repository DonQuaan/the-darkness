package dq2coche;

import com.google.gson.*;
import dq2nen.*;
import dq2nen.loi.Json2;
import dqchung.*;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.CampfireBlock;

/** Yến mừng chiến thắng: hạ boss hay thắng raid rồi bày tiệc bằng đặc sản vùng ấy bên lửa trại, cả nhóm được phước và lưu kỷ niệm. */
public final class CcYenMungChienThang implements CoChe {
	@Override
	public void mo(KhungCoChe k) {
		k.bossHa((s, ma, duCong, lanDau, trongRaid) -> {
			String vung = Kho2.mot("boss", ma) instanceof JsonObject b ? Json2.chu(b, "vung", "") : "";
			for (UUID id : duCong) if (s.getPlayerList().getPlayer(id) instanceof ServerPlayer p) cho(k, p, vungTiec(vung, Vung.cua(p.level(), p.blockPosition())));
		});
		// trùm raid ngã đã hẹn yến theo vùng của trùm ngay trước đó: tin thắng raid không ghi đè, không nhắn lần nữa
		k.raidThang((s, ai) -> {
			for (UUID id : ai) if (s.getPlayerList().getPlayer(id) instanceof ServerPlayer p && !dangCho(HoSo.docChu(p, k.khoa("cho")))) cho(k, p, Vung.cua(p.level(), p.blockPosition()));
		});
		k.trang("minecraft:cake", (p, man) -> ve(k, p, man), (p, nut) -> {
			if (nut.equals("bay")) BanYen.bay(k, p);
			k.moTrang(p);
		});
	}

	private static void cho(KhungCoChe k, ServerPlayer p, String vung) {
		HoSo.ghiChu(p, k.khoa("cho"), vung);
		Chu.chat(p, "Chiến thắng đáng mừng: bày yến " + Vung.ten(vung) + " cạnh lửa trại, xem trang " + k.ten() + " trong Sổ.", ChatFormatting.GOLD);
	}

	private static void ve(KhungCoChe k, ServerPlayer p, Man man) {
		man.them(Khoi.dong("Sau một trận boss hay raid, đứng cạnh lửa trại đang cháy và bày tiệc bằng đặc sản của vùng chiến thắng. Ai ở gần cũng được phước. Chỉ lấy đồ thường, đồ có tên riêng hay đồ đặc biệt được giữ lại."));
		long da = Vung.TAT.stream().filter(v -> HoSo.docSo(p, k.khoa("da." + v)) > 0).count();
		man.them(Khoi.thanh("Đã mở yến ở " + da + "/" + Vung.TAT.size() + " vùng", (double) da / Vung.TAT.size()).mau("gold"));
		String vung = HoSo.docChu(p, k.khoa("cho"));
		if (dangCho(vung)) {
			man.them(Khoi.the("Đang chờ yến " + Vung.ten(vung)));
			BanYen.can(k, vung).forEach((mon, so) -> man.them(Khoi.muc(BanYen.tenMon(k, mon) + ": " + Math.min(so, BanYen.co(p, mon)) + "/" + so).mon("minecraft:" + mon)));
			man.nut("bay", "Bày yến");
		} else man.them(Khoi.dong("Chưa có chiến thắng nào chờ mừng."));
		JsonArray nho = k.soTheGioi().getAsJsonArray("ky_niem");
		if (nho != null) for (int i = nho.size() - 1; i >= 0 && i >= nho.size() - 5; i--) man.them(Khoi.muc(nho.get(i).getAsString()));
	}

	/** Sổ đang giữ một yến chưa bày. */
	static boolean dangCho(String vung) { return Vung.TAT.contains(vung); }

	/** Vùng của yến: vùng ghi trong boss, không có thì vùng người chơi đang đứng. */
	static String vungTiec(String vungBoss, String vungCho) { return Vung.TAT.contains(vungBoss) ? vungBoss : vungCho; }

	static Map<String, Integer> thieu(Map<String, Integer> can, Map<String, Integer> co) {
		Map<String, Integer> ra = new LinkedHashMap<>();
		can.forEach((mon, so) -> { if (co.getOrDefault(mon, 0) < so) ra.put(mon, so - co.getOrDefault(mon, 0)); });
		return ra;
	}

	static void ghiNho(JsonArray ds, String dong, int toiDa) {
		ds.add(dong);
		while (ds.size() > Math.max(1, toiDa)) ds.remove(0);
	}
}

/** Bày yến: kiểm lửa trại và đặc sản trong túi, lấy món, ban phước cho người ở gần, ghi kỷ niệm. */
final class BanYen {
	static void bay(KhungCoChe k, ServerPlayer p) {
		String vung = HoSo.docChu(p, k.khoa("cho"));
		if (!Vung.TAT.contains(vung) || !p.isAlive() || p.isSpectator() || Guc.dangGuc(p)) return;
		if (!k.hoi(p, "bay", 100)) {
			Chu.nhanh(p, "Chờ vài giây rồi bấm Bày yến lại.", ChatFormatting.YELLOW);
			return;
		}
		if (BlockPos.betweenClosedStream(p.blockPosition().offset(-4, -2, -4), p.blockPosition().offset(4, 2, 4))
			.noneMatch(o -> p.level().getBlockState(o).is(BlockTags.CAMPFIRES) && p.level().getBlockState(o).getValue(CampfireBlock.LIT))) {
			Chu.nhanh(p, "Cần một lửa trại đang cháy cách bạn không quá 4 khối.", ChatFormatting.YELLOW);
			return;
		}
		Map<String, Integer> can = can(k, vung), tui = new HashMap<>();
		can.keySet().forEach(mon -> tui.put(mon, co(p, mon)));
		if (can.isEmpty() || !CcYenMungChienThang.thieu(can, tui).isEmpty()) {
			Chu.nhanh(p, "Chưa đủ đặc sản cho yến này, xem số còn thiếu trong trang.", ChatFormatting.YELLOW);
			return;
		}
		can.forEach((mon, so) -> lay(p.getInventory(), item(mon), so));
		int ban = k.nguyen("ban_kinh", 16);
		List<ServerPlayer> khach = p.level().players().stream().filter(q -> q.isAlive() && !q.isSpectator() && !Guc.dangGuc(q) && q.distanceToSqr(p) <= (double) ban * ban).toList();
		for (ServerPlayer q : khach) {
			if (k.tranGio(q, "yen", 1, k.nguyen("tran_gio", 2)) > 0) {
				q.getFoodData().eat(8, 0.8f);
				q.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 20 * k.nguyen("hoi_mau_giay", 30), 0));
				q.addEffect(new MobEffectInstance(MobEffects.LUCK, 20 * k.nguyen("may_man_giay", 600), 0));
				Chu.chat(q, p.getScoreboardName() + " bày yến " + Vung.ten(vung) + " mừng chiến thắng, " + khach.size() + " người dự. Bạn được no bụng, hồi máu và may mắn.", ChatFormatting.GOLD);
			} else Chu.chat(q, p.getScoreboardName() + " bày yến " + Vung.ten(vung) + " mừng chiến thắng. Giờ chơi này bạn đã nhận đủ phước, lần dự này chỉ ghi kỷ niệm.", ChatFormatting.GRAY);
			HoSo.ghiSo(q, k.khoa("da." + vung), 1);
			if (vung.equals(HoSo.docChu(q, k.khoa("cho")))) HoSo.ghiChu(q, k.khoa("cho"), "");
		}
		JsonObject so = k.soTheGioi();
		if (!so.has("ky_niem")) so.add("ky_niem", new JsonArray());
		long ngay = Math.floorDiv(p.level().getServer().overworld().getOverworldClockTime(), 24000L);
		CcYenMungChienThang.ghiNho(so.getAsJsonArray("ky_niem"), "Ngày " + ngay + ": yến " + Vung.ten(vung) + " do " + p.getScoreboardName() + " bày, " + khach.size() + " người dự.", k.nguyen("nho", 20));
		k.ghi();
	}

	static Map<String, Integer> can(KhungCoChe k, String vung) {
		Map<String, Integer> ra = new LinkedHashMap<>();
		JsonObject mon = k.o.getAsJsonObject("so").getAsJsonObject("mon").getAsJsonObject(vung);
		if (mon != null) mon.entrySet().forEach(e -> ra.put(e.getKey(), e.getValue().getAsInt()));
		return ra;
	}

	private static Item item(String ma) { return BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(ma)); }

	/** Máy chủ chỉ có tên tiếng Anh, nên tên món nằm trong "ten_mon" của tệp. */
	static String tenMon(KhungCoChe k, String ma) { return Json2.chu(k.o.getAsJsonObject("so").getAsJsonObject("ten_mon"), ma, ma); }

	/** Đồ đặt tên riêng hay đồ mang dấu riêng không tính là nguyên liệu, để yến không ăn mất. */
	private static boolean dung(ItemStack s, Item mon) { return s.is(mon) && !s.has(DataComponents.CUSTOM_DATA) && !s.has(DataComponents.CUSTOM_NAME); }

	static int co(ServerPlayer p, String mon) {
		int n = 0;
		for (int i = 0; i < 36; i++) if (dung(p.getInventory().getItem(i), item(mon))) n += p.getInventory().getItem(i).getCount();
		return n;
	}

	private static void lay(Inventory tui, Item mon, int so) {
		for (int i = 0; i < 36 && so > 0; i++) if (dung(tui.getItem(i), mon)) {
			int n = Math.min(so, tui.getItem(i).getCount());
			tui.getItem(i).shrink(n);
			so -= n;
		}
	}
}
