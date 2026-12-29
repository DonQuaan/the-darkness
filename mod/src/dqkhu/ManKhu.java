package dqkhu;

import dqchung.CongTac;
import dqchung.HoSo;
import dqchung.Khoi;
import dqchung.LenhChoi;
import dqchung.Man;
import dqchung.ManHinh;
import dqchung.Nut;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/** Màn "khu" và "khure", lệnh /khu, dòng chỉ hướng Rễ. */
final class ManKhu {
	/** Bấm nút trên màn Rễ thì phải đứng trong khoảng này (tính theo mặt bằng). */
	private static final int GAN_RE = 8;
	private static final int CAP_CHI_HUONG = 3;
	private static final String[] HUONG = {"bắc", "đông bắc", "đông", "đông nam", "nam", "tây nam", "tây", "tây bắc"};

	/** Rễ mà người chơi vừa mở màn. */
	private record Chon(BanCo.O o, BanCo.OSo os, int i) {
		String ma() {
			return o.i() + "_" + o.j() + "_" + i;
		}
	}

	private static final Map<UUID, Chon> CHON = new HashMap<>();
	/** Cho bài thử: màn dựng gần nhất, số lần dựng màn khu, lời từ chối và dòng chỉ hướng gần nhất. */
	static String jsonCuoi = "";
	static int lanKhu;
	static String loiCuoi = "";
	static String huongCuoi = "";

	private ManKhu() {}

	static void dangKy() {
		ManHinh.dangKy("khu", ManKhu::bamKhu, p -> {
			Man m = khu(p);
			lanKhu++;
			jsonCuoi = m.json();
			return m;
		});
		ManHinh.dangKy("khure", ManKhu::bamKhure, p -> {
			Man m = khure(p);
			jsonCuoi = m.json();
			return m;
		});
		LenhChoi.dang("khu", (p, a) -> ManHinh.mo(p, "khu"), () -> CongTac.bat("khu"));
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> CHON.clear());
		// bọc móc đang có (cống, củi): tay không, hoặc bấm ổ Thủ Khu, thì mở màn
		Re.Bam sau = Re.bam;
		Re.bam = (p, o, i) -> {
			BanCo.OSo os = BanCo.oSo(o);
			if (os != null && (p.getMainHandItem().isEmpty() || Re.oThuKhu(os, i))) {
				CHON.put(p.getUUID(), new Chon(o, os, i));
				ManHinh.mo(p, "khure");
			} else {
				sau.bam(p, o, i);
			}
		};
		TuKiemKhu.khoiDong();
	}

	// ---------- Màn khu ----------
	static Man khu(ServerPlayer p) {
		Man m = new Man("khu", "Màn Đêm");
		if (CongTac.bat("khu") && BanCo.so.ngung) return m.them(Khoi.dong("Sổ Màn Đêm đang hỏng, báo quản trị."));
		if (!CongTac.bat("khu") || !BanCo.sanSang()) return m.them(Khoi.dong("Bản đồ đêm chưa sẵn sàng, thử lại sau."));
		for (int j = -2; j <= 2; j++) {
			StringBuilder dong = new StringBuilder();
			for (int i = -2; i <= 2; i++) {
				BanCo.OSo os = BanCo.oSo(new BanCo.O(i, j));
				dong.append(i == 0 && j == 0 ? "■" : os == null ? "·" : os.sang.isEmpty() ? "□" : "■").append(i < 2 ? " " : "");
			}
			m.them(Khoi.dong(dong.toString()));
		}
		int sang = BanCo.soSang(), tong = BanCo.so.o.size();
		m.them(Khoi.thanh("Ô đã sáng " + sang + "/" + tong, tong == 0 ? 0 : (double) sang / tong));
		for (var e : BanCo.so.o.entrySet()) {
			if (BanCo.moDuoc(e.getKey())) m.them(Khoi.muc(dongO(e.getKey(), e.getValue())));
		}
		if (BanCo.so.o.values().stream().noneMatch(os -> os.re.stream().anyMatch(r -> r.xong))) {
			return m.them(Khoi.dong("Tìm Rễ: vào ô trong danh sách, tới góc đã ghi, tìm cột tím."))
				.them(Khoi.dong("Chiến: chuột phải tay không vào Rễ rồi giữ vòng."))
				.them(Khoi.dong("Cống: cầm hàng rồi chuột phải vào Rễ."))
				.them(Khoi.dong("Tĩnh: đốt lửa trại cạnh Rễ rồi ngồi chờ."));
		}
		BanCo.O o = oDangDung(p);
		BanCo.OSo os = o == null ? null : BanCo.oSo(o);
		if (os != null && os.thu && os.sang.isEmpty()) {
			m.them(Khoi.the("Ô này đã qua Thủ Khu.").nut("dat:" + o.i() + "_" + o.j(), "Dựng Hải Đăng ở đây"));
		}
		m.them(Khoi.dong("Hải Đăng: hạ Thủ Khu, đặt đèn trên cột đặc cao 10 khối, nộp hàng vào đèn thì ô sáng."));
		den(m, p);
		if (CongTac.bat("khu.phuc")) {
			m.them(Khoi.dong("Phúc theo số ô sáng:"));
			CauHinh.phuc.forEach((n, ph) -> m.them(Khoi.muc(n + " ô: +" + so(ph.satThuong() * 100) + " % sát thương lên quái"
				+ (ph.mau() > 0 ? ", +" + so(ph.mau() / 2.0) + " tim" : "")).mau(sang >= n ? "green" : "gray")));
		}
		return m;
	}

	private static void den(Man m, ServerPlayer p) {
		int cap = Den.cap(p), toiDa = CauHinh.denToiDa, moi = cap + 1;
		m.them(Khoi.dong("Đèn Lồng: mỗi cấp thêm sát thương và sức chịu trong ô tối. Cấp 3 chỉ hướng Rễ, cấp 5 nới vòng giữ."));
		String gia = cap >= toiDa ? "đã tối đa"
			: "cấp kế cần " + (long) CauHinh.denXp * moi * moi + " điểm kinh nghiệm và " + (long) CauHinh.denTt * moi + " Tàn Tinh";
		m.them(Khoi.the("Đèn Lồng cấp " + cap + "/" + toiDa + ", " + gia + ".").nut(new Nut("nang", "Nâng", cap >= toiDa)));
	}

	private static String dongO(BanCo.O o, BanCo.OSo os) {
		StringBuilder t = new StringBuilder("Ô");
		if (o.i() != 0) t.append(o.i() > 0 ? " đông " : " tây ").append(Math.abs(o.i()));
		if (o.j() != 0) t.append(o.j() > 0 ? " nam " : " bắc ").append(Math.abs(o.j()));
		if (os.thu) {
			t.append(": đã hạ Thủ Khu, chờ Hải Đăng");
			if (os.den != null) t.append(" (").append(os.den.diem / 10).append('/').append(CauHinh.haiDangDiem * os.sau).append(" điểm hàng)");
		} else if (os.re.stream().allMatch(r -> r.xong) && os.cuoi >= 0) {
			t.append(": ổ Thủ Khu ở góc ").append(goc(o, os.re.get(os.cuoi)));
		} else {
			for (int k = 0; k < os.re.size(); k++) {
				BanCo.ReSo r = os.re.get(k);
				t.append(k == 0 ? ": " : "; ").append("Rễ góc ").append(goc(o, r)).append(", ");
				if (r.xong) t.append("đã dọn");
				else if (os.cong == k) t.append("đang cống ").append(r.diem / 10).append('/').append(CauHinh.congDiem * os.sau);
				else t.append("chưa dọn");
			}
		}
		return t.toString();
	}

	/** Góc phần tư của ô mà Rễ nằm trong đó. */
	private static String goc(BanCo.O o, BanCo.ReSo r) {
		String dong = r.x >= BanCo.gocX(o.i()) + BanCo.canhO() / 2 ? "đông" : "tây";
		return dong + (r.z < BanCo.gocZ(o.j()) + BanCo.canhO() / 2 ? " bắc" : " nam");
	}

	private static void bamKhu(ServerPlayer p, String nut) {
		if (!CongTac.bat("khu") || !BanCo.sanSang()) {
			bao(p, "Nút này cũ rồi, mở lại màn hình nhé.");
			return;
		}
		if (nut.equals("nang")) {
			if (Den.cap(p) >= CauHinh.denToiDa) bao(p, "Đèn Lồng đã tối đa.");
			else if (!Den.nang(p)) bao(p, "Chưa đủ kinh nghiệm hoặc Tàn Tinh.");
			else bao(p, "Đèn Lồng lên cấp " + Den.cap(p) + ".");
			ManHinh.mo(p, "khu");
		} else if (nut.startsWith("dat:")) {
			BanCo.O o = oDangDung(p);
			if (o == null || !nut.equals("dat:" + o.i() + "_" + o.j())) bao(p, "Hãy đứng trong đúng ô rồi mở lại màn hình.");
			else if (p.isCreative() || p.isSpectator()) bao(p, "Chế độ này không dựng được.");
			else if (!BanCo.oSo(o).sang.isEmpty()) bao(p, "Ô này đã sáng.");
			else HaiDang.dat(p, o); // lý do từ chối còn lại hàm này tự báo
		}
	}

	private static BanCo.O oDangDung(ServerPlayer p) {
		if (p.level().dimension() != Level.OVERWORLD) return null;
		BanCo.O o = BanCo.oCua(p.blockPosition().getX(), p.blockPosition().getZ());
		return o == null || BanCo.oSo(o) == null ? null : o;
	}

	// ---------- Màn Rễ ----------
	static Man khure(ServerPlayer p) {
		Man m = new Man("khure", "Rễ");
		Chon c = CHON.get(p.getUUID());
		if (!CongTac.bat("khu") || c == null || c.os() != BanCo.oSo(c.o()) || !c.os().sang.isEmpty()) {
			return m.them(Khoi.dong("Chuột phải vào Rễ để mở lại."));
		}
		BanCo.OSo os = c.os();
		if (!BanCo.moDuoc(c.o())) m.them(Khoi.dong("Ô này chưa mở được: cần chung cạnh với ô đã sáng.").mau("gray"));
		if (Re.oThuKhu(os, c.i())) {
			return m.them(Khoi.the("Rễ đã dọn hết. Tụ đủ người rồi gọi Thủ Khu.").nut("thu:" + c.ma(), "Gọi Thủ Khu"));
		}
		BanCo.ReSo r = os.re.get(c.i());
		if (r.xong) return m.them(Khoi.dong("Rễ này đã xong."));
		m.them(Khoi.the("Chiến: giữ vòng " + CauHinh.chienGiay[Math.clamp(os.sau, 1, 2) - 1] + " giây.").nut("chien:" + c.ma(), "Chiến"));
		m.them(Khoi.the("Tĩnh: lửa trại cháy cách Rễ không quá 5 khối, ngồi trong " + CauHinh.tinhBanKinh + " khối, thêm củi hai lần.")
			.nut("tinh:" + c.ma(), "Tĩnh"));
		m.them(Khoi.dong(GopHang.congO(os) != -1 && GopHang.congO(os) != c.i() ? "Cống: ô này đã cống ở Rễ khác."
			: "Cống: cầm hàng rồi chuột phải vào Rễ, còn thiếu " + Math.ceilDiv(CauHinh.congDiem * 10 * os.sau - GopHang.diemCo(os, c.i()), 10) + " điểm hàng."));
		return m;
	}

	private static void bamKhure(ServerPlayer p, String nut) {
		Chon c = CHON.get(p.getUUID());
		int hai = nut.indexOf(':');
		String viec = hai < 0 ? "" : nut.substring(0, hai);
		boolean thu = viec.equals("thu");
		if (!CongTac.bat("khu") || !BanCo.sanSang() || c == null || !nut.substring(hai + 1).equals(c.ma()) || c.os() != BanCo.oSo(c.o()) || !c.os().sang.isEmpty()
			|| (thu ? !Re.oThuKhu(c.os(), c.i()) : c.os().re.get(c.i()).xong)) {
			bao(p, "Nút này cũ rồi, chuột phải vào Rễ để mở lại.");
			return;
		}
		if (!ganRe(p, c)) {
			bao(p, "Lại gần Rễ hơn (trong " + GAN_RE + " khối).");
			return;
		}
		switch (viec) {
			case "chien" -> TranKhu.moChien(p, c.o(), c.i()); // tự soát chỗ và tự báo lý do
			case "tinh" -> {
				if (!BanCo.moDuoc(c.o())) bao(p, "Ô này chưa mở được.");
				else Tinh.mo(p, c.o(), c.i());
			}
			case "thu" -> {
				if (Re.soatCho(p.level(), c.o(), c.i())) TranKhu.moThuKhu(p, c.o());
				else bao(p, "Chỗ này sát nhà hoặc công trình nên ổ đã dời, tìm lại cột tím.");
			}
			default -> {}
		}
	}

	private static boolean ganRe(ServerPlayer p, Chon c) {
		if (p.level().dimension() != Level.OVERWORLD) return false;
		BlockPos re = Re.datCho(p.level(), c.o(), c.i());
		if (re == null) return false;
		double dx = p.getX() - re.getX() - 0.5, dz = p.getZ() - re.getZ() - 0.5;
		return dx * dx + dz * dz <= GAN_RE * GAN_RE;
	}

	// ---------- Đèn cấp 3 ----------
	/** Gọi mỗi giây: trong ô chìm, ngoài trận và không đang Tĩnh thì chỉ hướng Rễ gần nhất chưa xong. */
	static void chiHuong(ServerPlayer p) {
		if (!CongTac.bat("khu") || !BanCo.chim(p) || Den.cap(p) < CAP_CHI_HUONG || TranKhu.dangTrong(p) || Tinh.dangTinh(p)) return;
		double gan = Double.MAX_VALUE, gx = 0, gz = 0;
		for (var e : BanCo.so.o.entrySet()) {
			if (!BanCo.moDuoc(e.getKey())) continue; // ô chưa mở được thì tới nơi cũng không làm gì được
			BanCo.OSo os = e.getValue();
			for (int i = 0; i < os.re.size(); i++) {
				BanCo.ReSo r = os.re.get(i);
				if (r.xong && !Re.oThuKhu(os, i)) continue;
				double dx = r.x + 0.5 - p.getX(), dz = r.z + 0.5 - p.getZ(), d = dx * dx + dz * dz;
				if (d < gan) {
					gan = d;
					gx = dx;
					gz = dz;
				}
			}
		}
		if (gan == Double.MAX_VALUE) return;
		// bắc là -Z, đông là +X
		String huong = HUONG[Math.floorMod(Math.round(Math.toDegrees(Math.atan2(gx, -gz)) / 45), 8)];
		huongCuoi = "Rễ: " + huong + ", " + Math.round(Math.sqrt(gan)) + " khối";
		p.sendOverlayMessage(Component.literal(huongCuoi));
	}

	private static String so(double v) {
		double t = Math.round(v * 10) / 10.0;
		return t == Math.rint(t) ? Long.toString((long) t) : Double.toString(t).replace('.', ',');
	}

	private static void bao(ServerPlayer p, String t) {
		loiCuoi = t;
		p.sendSystemMessage(Component.literal(t).withStyle(x -> x.withInsertion("qt:hien")));
	}
}
