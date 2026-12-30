package dq2coche;

import com.google.gson.*;
import dq2nen.*;
import dq2nen.loi.Json2;
import dqchung.*;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;

/** Xưởng gia công theo giờ: lò lớn chạy theo giờ thật (kể cả khi vắng), quay lại lấy vật liệu phẩm; mẻ xong không hỏng. Kèm vài hàm đổi đồ dùng chung trong gói. */
public final class CcXuongGiaCongTheoGio implements CoChe {
	@Override
	public void mo(KhungCoChe k) {
		int lo = Math.max(1, Math.min(6, k.nguyen("lo", 3))), tran = k.nguyen("tran_me", 6);
		List<JsonObject> me = Json2.ds(k.o, "me");
		k.moiNguoi(600, p -> { // báo một lần cho mỗi mẻ vừa xong
			Set<Long> da = k.nho(p, "bao", HashSet::new);
			for (int i = 0; i < lo; i++) {
				long xong = doc(k, p, "xong" + i);
				if (xong > 0 && conLai(xong, bayGio()) == 0 && da.add(xong * 10 + i)) { k.nhanh(p, "Xưởng: lò " + (i + 1) + " đã ra mẻ. Mở Sổ Thắp Đêm để lấy.", ChatFormatting.GOLD); break; } // lò sau báo ở lượt kế, không bị nuốt
			}
		});
		k.trang("minecraft:blast_furnace", (p, man) -> {
			man.them(Khoi.dong("Lò chạy theo giờ thật, thoát game vẫn chạy. Mẻ xong nằm chờ, không hỏng. Mỗi giờ chơi nhóm tối đa " + tran + " mẻ."));
			for (int i = 0; i < lo; i++) {
				long xong = doc(k, p, "xong" + i), con = conLai(xong, bayGio()); String ten = "Lò " + (i + 1) + ": " + doc(k, p, "so" + i) + " " + tenMon(HoSo.docChu(p, k.khoa("do" + i)), "");
				if (xong == 0) man.them(Khoi.muc("Lò " + (i + 1) + ": đang trống"));
				else man.them(con == 0 ? Khoi.the(ten + ", đã xong").nut("lay:" + i, "Lấy") : Khoi.muc(ten + ", còn " + thoiGian(con)));
			}
			for (JsonObject m : me) man.them(Khoi.the(Json2.chu(m, "ten", "") + ": " + chu(m.getAsJsonArray("gia")) + ", ra " + mot(m.getAsJsonObject("duoc")) + " sau "
				+ thoiGian(Json2.nguyen(m, "phut", 30) * 60L)).nut("me:" + Json2.chu(m, "ma", ""), "Nhóm lò"));
		}, (p, nut) -> {
			for (int i = 0; i < lo; i++) {
				long xong = doc(k, p, "xong" + i);
				if (!nut.equals("lay:" + i) || xong == 0 || conLai(xong, bayGio()) > 0) continue;
				ghi(k, p, "xong" + i, 0); k.qua(p, HoSo.docChu(p, k.khoa("do" + i)), (int) doc(k, p, "so" + i));
			}
			for (JsonObject m : me) if (nut.equals("me:" + Json2.chu(m, "ma", ""))) nhom(k, p, m, lo, tran);
			k.moTrang(p); });
	}
	private static void nhom(KhungCoChe k, ServerPlayer p, JsonObject m, int lo, int tran) {
		JsonArray gia = m.getAsJsonArray("gia");
		int i = 0; while (i < lo && doc(k, p, "xong" + i) != 0) i++;
		if (i >= lo) Chu.nhanh(p, "Các lò đều đang bận.", ChatFormatting.YELLOW);
		else if (!du(p, gia)) Chu.nhanh(p, "Chưa đủ: cần " + chu(gia) + ".", ChatFormatting.RED);
		else if (k.tranGio(p, "me", 1, tran) == 0) Chu.nhanh(p, "Giờ chơi này thợ lò đã nhóm đủ mẻ.", ChatFormatting.YELLOW);
		else if (lay(p, gia)) {
			JsonObject duoc = m.getAsJsonObject("duoc");
			HoSo.ghiChu(p, k.khoa("do" + i), Json2.chu(duoc, "mon", ""));
			ghi(k, p, "so" + i, Json2.nguyen(duoc, "so", 1));
			ghi(k, p, "xong" + i, bayGio() + Json2.nguyen(m, "phut", 30) * 60L);
		}
	}
	/** Đủ cả danh sách chưa. "nl:" đọc hồ sơ; món của game chỉ đếm món trơn, đồ có tên, phù phép hay đồ 2.0 không bị lấy. */
	static boolean du(ServerPlayer p, JsonArray gia) { return gia.asList().stream().map(JsonElement::getAsJsonObject).allMatch(g -> dem(p, Json2.chu(g, "mon", ""), 0) >= Json2.nguyen(g, "so", 1)); }
	/** Trừ đủ cả danh sách, thiếu một thứ thì không trừ gì. */
	static boolean lay(ServerPlayer p, JsonArray gia) {
		boolean co = du(p, gia); if (co) gia.forEach(e -> dem(p, Json2.chu(e.getAsJsonObject(), "mon", ""), Json2.nguyen(e.getAsJsonObject(), "so", 1))); return co;
	}
	private static long dem(ServerPlayer p, String mon, int tru) {
		if (mon.startsWith("nl:")) {
			long co = NguyenLieu.co(p, mon.substring(3)); if (tru > 0) NguyenLieu.tru(p, Map.of(mon.substring(3), (long) tru)); return co;
		}
		var m = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse(mon));
		long co = 0;
		for (int i = 0; i < 36; i++) {
			var s = p.getInventory().getItem(i);
			if (s.isEmpty() || s.getItem() != m || !s.getComponentsPatch().isEmpty()) continue;
			int bot = Math.min(s.getCount(), tru);
			co += s.getCount();
			s.shrink(bot);
			tru -= bot; // tru = 0 thì chỉ đếm
		}
		return co;
	}
	static String tenMon(String mon, String ten) { return mon.startsWith("nl:") ? NguyenLieu.ten(mon.substring(3)) : ten; }
	static String mot(JsonObject g) { return Json2.nguyen(g, "so", 1) + " " + tenMon(Json2.chu(g, "mon", ""), Json2.chu(g, "ten", "")); }
	static String chu(JsonArray gia) { return String.join(", ", gia.asList().stream().map(e -> mot(e.getAsJsonObject())).toList()); }
	static long doc(KhungCoChe k, ServerPlayer p, String duoi) { return HoSo.docSo(p, k.khoa(duoi)); }
	static void ghi(KhungCoChe k, ServerPlayer p, String duoi, long so) { HoSo.ghiSo(p, k.khoa(duoi), so); }
	/** Đào quặng được tính việc: Lụa Chạm lấy lại nguyên khối, đặt rồi đập mãi nên không tính. */
	static boolean daoQuang(ServerPlayer p, net.minecraft.world.level.block.state.BlockState s) { return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath().endsWith("_ore") && p.getMainHandItem().getEnchantments().keySet().stream().noneMatch(h -> h.is(net.minecraft.world.item.enchantment.Enchantments.SILK_TOUCH)); }
	/** Con hạ được thì tính việc, tính thưởng: theo luật chung của nền (bỏ thú, con có chủ, lồng sinh quái, máy farm), bỏ thêm con ra mãi của cơ chế. Mọi cơ chế đếm quái hỏi qua đây. */
	static boolean laDich(net.minecraft.world.entity.LivingEntity e) { return Nhip2.duocTinh(e) && !theCay(e.entityTags()) && !CcKyUcTranDanh.laBongTap(e); }
	/** Con của tổ quái đẻ mãi tới khi tổ bị phá: hạ bao nhiêu cũng không tính. Không xét thẻ dqboss.khongqua vì boss dữ liệu nào cũng mang nó, kể cả trận thật. */
	static boolean theCay(Collection<String> the) { return the.contains(CcToQuaiLanRong.CON); }
	private static long bayGio() { return System.currentTimeMillis() / 1000; }
	static long conLai(long xong, long nay) { return Math.max(0, xong - nay); }
	static String thoiGian(long giay) { long t = (Math.max(0, giay) + 59) / 60;
		return t < 60 ? t + " phút" : t / 60 + " giờ" + (t % 60 == 0 ? "" : " " + t % 60 + " phút"); }
}
