package dq2coche;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dq2coche.CcDaiVinhDanhBoss.LuatDai;
import dq2nen.Bat;
import dq2nen.Chu;
import dq2nen.CoChe;
import dq2nen.KhungCoChe;
import dq2nen.Kho2;
import dq2nen.LopDon;
import dq2nen.NguyenLieu;
import dq2nen.loi.Json2;
import dqboss.BossApi;
import dqchung.HoSo;
import dqchung.Khoi;
import dqchung.Man;
import dqchung.Ngay;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;

/**
 * Lịch tuần truy nã: mỗi tuần trong game (bảy ngày) treo thưởng ba boss và một luật lạ chỉ chạy khi đánh đúng ba con ấy.
 * Ai đang làm dở tờ nào thì giữ tờ ấy tới khi xong hoặc tự đổi, nên vắng mặt không mất gì. Hồ sơ: tuan (số tuần + 1), mat (ba bit đã hạ).
 */
public final class CcLichTuanTruyNa implements CoChe {
	@Override
	public void mo(KhungCoChe k) {
		double loi = k.so("loi", 0.2), hai = k.so("hai", 0.08);
		k.lopDon(d -> {
			for (String t : d.doi().entityTags()) if (t.startsWith("dqboss.") && ba(k, giu(k, d.nguoi())).contains(t.substring(7))) {
				LuatTruyNa.Luat l = LuatTruyNa.luat(giu(k, d.nguoi()));
				return LuatTruyNa.heSo(l.danh(), d.nguoiDanh(), l.khi().test(d), loi, hai);
			}
			return 1;
		});
		k.vao(p -> k.sau(200, () -> bao(k, p)));
		k.ngayMoi((s, ngay) -> {
			if (ngay % 7 == 0) for (ServerPlayer p : s.getPlayerList().getPlayers()) bao(k, p);
		});
		k.bossHa((s, ma, cong, dau, raid) -> {
			if (!raid) for (UUID u : cong) if (s.getPlayerList().getPlayer(u) instanceof ServerPlayer p) ha(k, p, ma);
		});
		k.trang("minecraft:filled_map", (p, m) -> ve(k, p, m), (p, nut) -> {
			if (nut.equals("doi") && giu(k, p) != nay(p)) {
				HoSo.ghiSo(p, k.khoa("tuan"), nay(p) + 1);
				HoSo.ghiSo(p, k.khoa("mat"), 0);
			}
			k.moTrang(p);
		});
	}

	private void ha(KhungCoChe k, ServerPlayer p, String ma) {
		long tuan = giu(k, p), mat = matNa(k, p);
		int i = ba(k, tuan).indexOf(ma);
		if (i < 0 || (mat >> i & 1) == 1) return;
		if (k.tranGio(p, "thuong", 1, k.nguyen("tran_gio", 4)) == 0) {
			Chu.chat(p, "Giờ chơi này bạn đã nhận đủ thưởng truy nã. " + LuatDai.ten(ma) + " vẫn còn trên tờ, hạ lại sau nhé.", ChatFormatting.YELLOW);
			return;
		}
		mat |= 1L << i;
		HoSo.ghiSo(p, k.khoa("tuan"), tuan + 1);
		HoSo.ghiSo(p, k.khoa("mat"), mat);
		LuatTruyNa.thuong(ma).forEach((nl, so) -> k.qua(p, "nl:" + nl, (int) NguyenLieu.lamTron(so * k.so("he", 1) * NguyenLieu.heSo(p), p.getRandom().nextDouble())));
		if (mat == 7) k.qua(p, "nl:manh_thien_dang", k.nguyen("du_ba", 4));
		k.nhanh(p, mat == 7 ? "Đủ ba tên truy nã. Tuần game sau có tờ mới." : "Đã hạ một tên truy nã, còn " + (3 - Long.bitCount(mat)) + " tên.", ChatFormatting.GOLD);
	}

	private void ve(KhungCoChe k, ServerPlayer p, Man m) {
		long tuan = giu(k, p), mat = matNa(k, p);
		m.them(Khoi.the("Luật lạ khi đánh ba tên này. " + LuatTruyNa.luat(tuan).y() + ".").mon("minecraft:filled_map").mau("gold"));
		m.them(Khoi.thanh("Đã hạ " + Long.bitCount(mat) + "/3, đủ ba thêm " + k.nguyen("du_ba", 4) + " Mảnh Thiên Đăng", Long.bitCount(mat) / 3.0));
		List<String> ds = ba(k, tuan);
		for (int i = 0; i < ds.size(); i++) {
			boolean xong = (mat >> i & 1) == 1;
			JsonObject b = Kho2.mot("boss", ds.get(i));
			var t = b == null ? BossApi.thongTin(ds.get(i)) : null;
			StringBuilder qua = new StringBuilder();
			LuatTruyNa.thuong(ds.get(i)).forEach((nl, so) -> qua.append(qua.isEmpty() ? "" : ", ").append(Math.round(so * k.so("he", 1))).append(" ").append(NguyenLieu.ten(nl)));
			m.them(Khoi.muc(LuatDai.ten(ds.get(i)) + (xong ? ": đã hạ" : ": thưởng thêm " + qua + ". Tìm ở: " + (b != null ? Json2.chu(b, "noi_gap", "Miền Thắp Đêm") : t != null ? t.noiGoi() : "chưa rõ"))).mon(xong ? "minecraft:lime_dye" : "minecraft:paper").mau(xong ? "green" : "white"));
		}
		if (tuan != nay(p)) m.them(Khoi.dong("Đây là tờ cũ bạn đang làm dở, để bao lâu cũng được. Đổi sang tờ mới thì bỏ phần dở này.")).nut("doi", "Đổi sang tờ mới");
		m.them(Khoi.dong("Bảy ngày trong game ra một tờ mới. Mỗi tên chỉ thưởng một lần trên một tờ, hạ trong raid không tính.").mau("gray"));
	}

	private void bao(KhungCoChe k, ServerPlayer p) {
		if (!p.hasDisconnected() && matNa(k, p) != 7) k.nhanh(p, "Truy nã: " + String.join(", ", ba(k, giu(k, p)).stream().map(LuatDai::ten).toList()) + ". Luật lạ ghi trong Sổ.", ChatFormatting.GOLD);
	}

	/** Ba tên của một tuần; bốc một lần rồi ghi vào sổ thế giới, để thêm boss mới không làm đổi tờ đang treo. */
	private static List<String> ba(KhungCoChe k, long tuan) {
		if (!k.soTheGioi().has("t" + tuan)) {
			List<String> kho = new ArrayList<>(BossApi.danhSach().stream().map(BossApi.ThongTin::ma).toList());
			if (Bat.co("nd.boss")) Kho2.tatCa("boss").forEach((ma, o) -> {
				if (!Json2.co(o, "nhap", false) && !kho.contains(ma)) kho.add(ma);
			});
			JsonArray a = new JsonArray();
			LuatTruyNa.bocBa(kho, tuan).forEach(a::add);
			k.soTheGioi().add("t" + tuan, a);
			k.ghi();
		}
		return Json2.dsChu(k.soTheGioi(), "t" + tuan);
	}

	private static long nay(ServerPlayer p) {
		return Math.floorDiv(Ngay.homNay(p.level().getServer()), 7L);
	}

	private static long giu(KhungCoChe k, ServerPlayer p) {
		return LuatTruyNa.tuanGiu(HoSo.docSo(p, k.khoa("tuan")), HoSo.docSo(p, k.khoa("mat")), nay(p));
	}

	private static long matNa(KhungCoChe k, ServerPlayer p) {
		return HoSo.docSo(p, k.khoa("tuan")) == giu(k, p) + 1 ? HoSo.docSo(p, k.khoa("mat")) : 0;
	}

	/** Luật của lịch truy nã: luật lạ xoay vòng, tờ đang cầm, bốc ba tên, mức thưởng. */
	static final class LuatTruyNa {
		/** danh: luật ăn vào đòn mình đánh (không thì vào đòn mình chịu); khi: làm đúng thế thì lợi, sai thì hơi thiệt. */
		record Luat(String y, boolean danh, Predicate<LopDon.Don> khi) {}

		static final List<Luat> LUAT = List.of(
			new Luat("Áp sát: đánh trong bốn khối thì đau hơn, đánh từ xa thì nhẹ đi", true, d -> d.nguoi().distanceTo(d.doi()) <= 4),
			new Luat("Cúi mình: cúi người thì chịu đòn nhẹ, đứng thẳng thì ăn đòn nặng hơn", false, d -> d.nguoi().isCrouching()),
			new Luat("Trên không: đánh lúc chân rời đất thì đau hơn, đứng dưới đất thì nhẹ đi", true, d -> !d.nguoi().onGround()),
			new Luat("Giữ xa: đánh từ tám khối trở ra thì đau hơn, đứng gần thì nhẹ đi", true, d -> d.nguoi().distanceTo(d.doi()) >= 8),
			new Luat("Luôn chạy: đang chạy nước rút thì chịu đòn nhẹ, đứng lại thì ăn đòn nặng hơn", false, d -> d.nguoi().isSprinting()),
			new Luat("Liều mạng: máu dưới một nửa thì đánh đau hơn, còn nhiều máu thì nhẹ đi", true, d -> d.nguoi().getHealth() < d.nguoi().getMaxHealth() * 0.5));

		/** Phần thưởng thêm: bằng thưởng gốc trong tệp boss; boss đời đầu tính theo nhóm sức 1 tới 4. */
		static Map<String, Integer> thuong(String ma) {
			Map<String, Integer> ra = new TreeMap<>();
			JsonObject b = Kho2.mot("boss", ma);
			if (b != null && b.has("thuong")) b.getAsJsonObject("thuong").entrySet().forEach(e -> ra.put(e.getKey(), e.getValue().getAsInt()));
			else if (BossApi.thongTin(ma) instanceof BossApi.ThongTin t) ra.putAll(Map.of("tro_canh", 15 * t.nhom(), "than_hon", 2 * t.nhom()));
			return ra;
		}

		static Luat luat(long tuan) {
			return LUAT.get((int) Math.floorMod(tuan, (long) LUAT.size()));
		}

		/** Tuần của tờ đang cầm: làm dở (đã hạ một hoặc hai tên) thì giữ tờ cũ, còn lại theo tuần này. luu là số tuần cộng 1, 0 là chưa có. */
		static long tuanGiu(long luu, long mat, long nay) {
			return luu == 0 || mat == 0 || mat == 7 ? nay : luu - 1;
		}

		/** Bốc ba tên, không gặp lại ai cho tới khi cả kho đã lên tờ một lượt. */
		static List<String> bocBa(List<String> kho, long tuan) {
			List<String> ds = new ArrayList<>(kho);
			int so = Math.max(1, ds.size() / 3), i = (int) Math.floorMod(tuan, (long) so) * 3;
			Collections.shuffle(ds, new Random(Math.floorDiv(tuan, (long) so) * 7919 + 17));
			return List.copyOf(ds.subList(Math.min(i, ds.size()), Math.min(ds.size(), i + 3)));
		}

		static double heSo(boolean luatDanh, boolean nguoiDanh, boolean dung, double loi, double hai) {
			return luatDanh != nguoiDanh ? 1 : nguoiDanh ? dung ? 1 + loi : 1 - hai : dung ? 1 - loi : 1 + hai;
		}
	}
}
