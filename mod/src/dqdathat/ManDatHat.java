package dqdathat;

import dqchung.CongTac;
import dqchung.Guc;
import dqchung.Khoi;
import dqchung.LenhChoi;
import dqchung.Man;
import dqchung.ManHinh;
import dqchung.Nut;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/** Bốn màn "dathat", "dathatsoan", "dathatbai", "dathatkho" và lệnh /dathat. Không màn nào in nốt nhóm chưa nghe. */
final class ManDatHat {
	private static final int NUT_NHIEU = 32, O_NHO_HIEN = 12, TEN_DAI = 24;

	/** Cho bài thử: màn dựng gần nhất và lời nói gần nhất. */
	static String jsonCuoi = "";
	static String loiCuoi = "";

	/** Người -> "số:mã" của bài đang chờ bấm xoá lần hai. */
	private static final Map<UUID, String> CHO_XOA = new LinkedHashMap<>();

	private ManDatHat() {}

	static void dangKy() {
		LenhChoi.dang("dathat", ManDatHat::lenh, () -> CongTac.bat("dathat"));
		ManHinh.dangKy("dathat", ManDatHat::bamChinh, ManDatHat::chinh);
		ManHinh.dangKy("dathatsoan", ManDatHat::bamSoan, ManDatHat::soan);
		ManHinh.dangKy("dathatbai", ManDatHat::bamBai, ManDatHat::bai);
		ManHinh.dangKy("dathatkho", (p, n) -> ManHinh.mo(p, "dathat"), ManDatHat::kho);
	}

	static void xoaHet() {
		CHO_XOA.clear();
	}

	private static void noi(ServerPlayer p, String chu) {
		loiCuoi = chu;
		DqDatHat.bao(p, chu);
	}

	private static boolean chay() {
		return DqDatHat.may != null && CongTac.bat("dathat") && DqDatHat.dangBat && !SoHat.so.ngung;
	}

	/** Lý do người này không được đổi sổ; null = được. */
	private static @Nullable String chanSua(ServerPlayer p) {
		if (Guc.dangGuc(p)) return Guc.CHUA_DUNG;
		if (!p.isAlive() || p.isCreative() || p.isSpectator()) return "Chế độ này chưa đổi được sổ của đất.";
		return null;
	}

	// ---------- Lệnh ----------
	private static void lenh(ServerPlayer p, String[] a) {
		if (!chay()) {
			noi(p, "Đất Biết Hát đang tắt.");
			return;
		}
		if (a.length == 0) ManHinh.mo(p, "dathat");
		else if (a.length == 1 && a[0].equals("nghe")) nghe(p);
		else if (a.length == 1 && (a[0].equals("tat") || a[0].equals("mo"))) tieng(p, a[0].equals("tat"));
		else if (a.length >= 3 && a[0].equals("ten")) datTen(p, a[1], String.join(" ", Arrays.copyOfRange(a, 2, a.length)));
		else noi(p, "Dùng: /dathat, /dathat nghe, /dathat ten <số> <chữ>, /dathat tat, /dathat mo.");
	}

	private static void nghe(ServerPlayer p) {
		String loi = Nghe.batDau(p);
		if (loi != null) {
			noi(p, loi);
			return;
		}
		String vi = Nghe.viSao(p.getUUID());
		noi(p, vi == null ? "Đứng yên " + CauHinh.ngheGiay + " giây để nghe." : "Lượt này chỉ nghe lại. " + vi);
	}

	private static void tieng(ServerPlayer p, boolean tat) {
		String loi = chanSua(p);
		if (loi != null) {
			noi(p, loi);
			return;
		}
		if (tat) SoHat.so.cam.add(p.getUUID());
		else SoHat.so.cam.remove(p.getUUID());
		SoHat.luu();
		noi(p, tat ? "Đã tắt tiếng của đất." : "Đã mở tiếng của đất.");
	}

	private static void datTen(ServerPlayer p, String so, String chu) {
		String loi = chanSua(p);
		if (loi != null) {
			noi(p, loi);
			return;
		}
		List<SoHat.Bai> ds = Soan.baiCua(p.getUUID());
		int k = so.matches("[1-9][0-9]?") ? Integer.parseInt(so) - 1 : -1;
		StringBuilder b = new StringBuilder();
		chu.codePoints().filter(c -> c != '§' && !Character.isISOControl(c)).forEach(b::appendCodePoint);
		String ten = b.toString().strip();
		if (ten.codePointCount(0, ten.length()) > TEN_DAI) ten = ten.substring(0, ten.offsetByCodePoints(0, TEN_DAI)).strip();
		if (k < 0 || k >= ds.size() || ten.isEmpty()) {
			noi(p, "Không đặt tên được: kiểm lại số bài và tên.");
			return;
		}
		Soan.doiTen(p.getUUID(), ds.get(k), ten);
		SoHat.luu();
		noi(p, "Bài " + (k + 1) + " giờ là «" + ten + "».");
	}

	// ---------- Dùng chung ----------
	/** Hệ tắt, sổ hỏng: một dòng. */
	private static boolean dongLai(Man m) {
		if (chay()) return false;
		m.them(Khoi.dong(SoHat.so.ngung ? "Sổ Đất Biết Hát đang hỏng, báo quản trị." : "Đất Biết Hát đang tắt."));
		return true;
	}

	private static Man xong(Man m) {
		jsonCuoi = m.json();
		return m;
	}

	private static boolean trenDat(ServerPlayer p) {
		return p.level().dimension() == Level.OVERWORLD;
	}

	private static boolean beDuoc() {
		return CongTac.bat("dathat.behai") && Ngam.bac() >= 3;
	}

	private static Viec4 viec(String ma) {
		for (Viec4 v : Viec4.values()) if (v.ma.equals(ma)) return v;
		throw new IllegalArgumentException("viec la: " + ma);
	}

	private static HoDat ho(String ma) {
		for (HoDat h : HoDat.values()) if (h.ma.equals(ma)) return h;
		throw new IllegalArgumentException("ho dat la: " + ma);
	}

	private static String thanh(List<int[]> cau) {
		return cau.stream().map(Cau::thanh).collect(Collectors.joining(" "));
	}

	// ---------- Màn chính ----------
	private static Man chinh(ServerPlayer p) {
		Man m = new Man("dathat", "Đất Biết Hát");
		if (dongLai(m)) return xong(m);
		if (trenDat(p)) oDat(p, m);
		else m.them(Khoi.dong("Đất chỉ hát ở Thế Giới Thường."));
		int bac = Ngam.bac();
		long cau = SoHat.so.o.values().stream().filter(o -> o.soNot >= VungDat.NOT_DAT).count();
		long viec = SoHat.so.viec.values().stream().filter(n -> n >= VungDat.NOT_VIEC).count();
		m.them(Khoi.dong("Bậc Tai " + bac + " · " + cau + " câu đất, " + viec + " câu việc.").mau("gold"));
		if (bac < 4) m.them(Khoi.dong("Mốc kế: " + CauHinh.bacCau[bac] + " câu đất và " + CauHinh.bacViec[bac] + " câu việc.").mau("gray"));
		m.nut("nghe", "Ngồi nghe");
		m.nut(new Nut("soan", "Bàn Soạn", bac < 1)).nut("bai", "Bài của tôi").nut("kho", "Kho câu");
		if (trenDat(p) && beDuoc() && Dien.coBuoiGan(p)) m.nut("hoa", "Hoà giọng");
		m.nut("tieng", SoHat.so.cam.contains(p.getUUID()) ? "Mở tiếng" : "Tắt tiếng");
		return xong(m);
	}

	private static void oDat(ServerPlayer p, Man m) {
		int canh = SoHat.canhO(), i = Math.floorDiv(p.getBlockX(), canh), j = Math.floorDiv(p.getBlockZ(), canh);
		SoHat.O o = SoHat.so.o.get(i + "," + j);
		int soNot = o == null ? 0 : o.soNot;
		m.them(Khoi.the("Đất này: " + Chu.ho(VungDat.hoO(p.level(), i, j))).mau("green"));
		m.them(Khoi.thanh("Câu đất " + soNot + "/" + VungDat.NOT_DAT + (soNot > 0 ? " " + Cau.thanh(Arrays.copyOf(o.cau, soNot)) : ""), (double) soNot / VungDat.NOT_DAT));
		if (o == null) return;
		for (var e : o.nho.entrySet()) m.them(Khoi.muc("Đất này nhớ: " + Chu.viec(viec(e.getKey())).ten() + ".").mau("aqua"));
		if (!CongTac.bat("dathat.ngam")) return;
		for (var e : o.ngam.entrySet()) {
			Viec4 v = viec(e.getKey());
			SoHat.Ngam1 n = e.getValue();
			m.them(Khoi.muc("Ngấm " + Chu.viec(v).ten() + " " + n.soBai + "/" + CauHinh.baiCanDu + " · đệm đã dùng: "
				+ n.dem.stream().map(x -> Chu.ho(ho(x))).collect(Collectors.joining(", "))));
			if (n.soBai < CauHinh.baiCanDu) continue;
			m.them(Khoi.dong("Đóng dấu thì đất nhớ mãi việc " + Chu.viec(v).ten() + " trong bán kính " + Ngam.banKinhDien(Ngam.bac()) / 2 + " khối quanh chỗ diễn bài thứ ba.").mau("yellow"));
			m.nut("dau:" + i + "|" + j + ":" + v.ma, "Đóng dấu " + Chu.viec(v).ten() + " (" + CauHinh.phiDau + " TT)");
		}
	}

	private static void bamChinh(ServerPlayer p, String nut) {
		if (!chay()) {
			ManHinh.mo(p, "dathat");
			return;
		}
		switch (nut) {
			case "nghe" -> nghe(p);
			case "soan" -> ManHinh.mo(p, "dathatsoan");
			case "bai", "hoa" -> ManHinh.mo(p, "dathatbai");
			case "kho" -> ManHinh.mo(p, "dathatkho");
			case "tieng" -> {
				tieng(p, !SoHat.so.cam.contains(p.getUUID()));
				ManHinh.mo(p, "dathat");
			}
			default -> {
				String[] a = nut.split(":");
				String loi = Ngam.dongDau(p, a[1].replace('|', ','), viec(a[2]));
				noi(p, loi == null ? "Đất sẽ nhớ điều này." : loi);
				ManHinh.mo(p, "dathat");
			}
		}
	}

	// ---------- Bàn Soạn ----------
	private static String tenCau(int[] c, NguPhap.Kho kho, boolean cuoi, int notDau) {
		if (kho.dat() != null && NguPhap.cungMau(c, kho.dat())) return "Câu Đất";
		for (var e : kho.viec().entrySet()) {
			if (NguPhap.cungMau(c, e.getValue())) return "Việc " + Chu.viec(e.getKey()).ten();
			if (NguPhap.cungMau(c, Cau.lat(e.getValue()))) return "Việc " + Chu.viec(e.getKey()).ten() + " (lật)";
		}
		for (var e : kho.dem().entrySet()) if (NguPhap.cungMau(c, e.getValue())) return "Đệm " + Chu.ho(e.getKey());
		if (cuoi && c.length == 1) return c[0] == notDau ? "Kết về" : "Nốt cuối";
		return "Câu lạ";
	}

	private static String datHieu(NguPhap.Doc d) {
		if (d.loi() != null) return "Đất sẽ không đáp: " + Chu.loiBai(d.loi());
		Chu.ViecChu v = Chu.viec(d.viec());
		if (d.lat()) return "Đất sẽ thôi việc " + v.ten() + ".";
		return "Đất sẽ làm: " + v.ten() + ". " + v.tacDung() + (d.lap() > 1 ? " Lâu gấp đôi." : "")
			+ (d.ketVe() ? " Đứng yên tại chỗ diễn." : " Từ bậc 2 thì đi theo người diễn.");
	}

	private static Man soan(ServerPlayer p) {
		Man m = new Man("dathatsoan", "Bàn Soạn");
		if (dongLai(m)) return xong(m);
		if (!trenDat(p)) return xong(m.them(Khoi.dong("Đất chỉ hát ở Thế Giới Thường.")).nut("dathat", "Quay về"));
		if (Ngam.bac() < 1) return xong(m.them(Khoi.dong(Soan.CHUA_MO)).nut("dathat", "Quay về"));
		NguPhap.Kho kho = VungDat.kho(p.level(), p.blockPosition());
		Soan.Nhap n = Soan.cua(p.getUUID());
		List<int[]> bai = n.toanBo();
		for (int k = 0; k < bai.size(); k++) {
			boolean dangGo = k >= n.cau.size();
			String ten = dangGo ? "Đang gõ" : tenCau(bai.get(k), kho, k == bai.size() - 1, bai.getFirst()[0]);
			m.them(Khoi.muc((k + 1) + ". " + ten + " " + Cau.thanh(bai.get(k))));
		}
		m.them(Khoi.dong(n.trong() ? "Bản nháp trống. Câu đầu là Câu Đất của nơi bạn diễn." : datHieu(NguPhap.doc(bai, kho))));
		String sua = Soan.dangSua(p.getUUID());
		if (sua != null) m.them(Khoi.dong("Đang sửa «" + sua + "».").mau("gold"));
		if (kho.dat() != null) m.nut("dat", "Câu Đất");
		for (Viec4 v : kho.viec().keySet()) m.nut("viec:" + v.ma, "Việc " + Chu.viec(v).ten());
		for (HoDat h : kho.dem().keySet()) m.nut("dem:" + h.ma, "Đệm " + Chu.ho(h));
		int so = (kho.dat() == null ? 0 : 1) + kho.viec().size() + kho.dem().size();
		for (int b = 0; b <= 10; b++) m.nut("n:" + b, "♪" + (b + 1));
		m.nut("giup", "Ghép giúp");
		so += 12;
		if (!n.trong()) {
			m.nut(new Nut("het", "Hết câu", n.roi.isEmpty()));
			m.nut(new Nut("lat", "Lật câu cuối", Ngam.bac() < 2)).nut("ket", "Kết về").nut("xoa", "Xoá cuối").nut("len", "Lên giọng").nut("xuong", "Xuống giọng")
				.nut("thu", "Nghe thử").nut("luu", "Lưu");
			so += 8;
		}
		// đủ 32 nút thì nhường chỗ cho nút soạn; mở lại bằng /dathat
		if (so < NUT_NHIEU) m.nut("dathat", "Quay về");
		return xong(m);
	}

	private static void bamSoan(ServerPlayer p, String nut) {
		if (nut.equals("dathat") || !chay() || !trenDat(p) || Ngam.bac() < 1) {
			ManHinh.mo(p, "dathat");
			return;
		}
		UUID u = p.getUUID();
		NguPhap.Kho kho = VungDat.kho(p.level(), p.blockPosition());
		Soan.Nhap n = Soan.cua(u);
		int i = nut.indexOf(':');
		String them = nut.substring(i + 1);
		String loi = switch (i < 0 ? nut : nut.substring(0, i)) {
			case "dat" -> kho.dat() == null ? Chu.loiBai(NguPhap.LOI_CHUA_DAT) : Soan.them(n, kho.dat());
			case "viec" -> themCau(n, kho.viec().get(viec(them)));
			case "dem" -> themCau(n, kho.dem().get(ho(them)));
			case "n" -> Soan.not(n, Integer.parseInt(them));
			case "het" -> {
				n.chot();
				yield null;
			}
			case "lat" -> Soan.lat(n);
			case "ket" -> Soan.ketVe(n);
			case "xoa" -> Soan.xoaCuoi(n);
			case "len" -> Soan.dich(n, 1);
			case "xuong" -> Soan.dich(n, -1);
			case "giup" -> Soan.ghepGiup(n, kho, VungDat.khoa(p.blockPosition()));
			case "thu" -> {
				ngheThu(p, n);
				yield null;
			}
			case "luu" -> {
				String chan = chanSua(p);
				if (chan != null) yield chan;
				String sai = Soan.luu(u);
				if (sai == null) noi(p, "Đã lưu bài.");
				yield sai;
			}
			default -> null;
		};
		if (loi != null) noi(p, loi);
		ManHinh.mo(p, "dathatsoan");
	}

	private static @Nullable String themCau(Soan.Nhap n, int @Nullable [] c) {
		return c == null ? "Câu này nhóm chưa nghe trọn." : Soan.them(n, c);
	}

	/** Chỉ mình người soạn nghe, không tác dụng; bấm lại thì bỏ bản đang đàn dở. */
	private static void ngheThu(ServerPlayer p, Soan.Nhap n) {
		int canh = SoHat.canhO();
		Tieng.huy(p.getUUID());
		Tieng.hen(List.of(p), p.position(), VungDat.hoO(p.level(), Math.floorDiv(p.getBlockX(), canh), Math.floorDiv(p.getBlockZ(), canh)), n.toanBo(), 1);
	}

	// ---------- Bài của tôi ----------
	private static Man bai(ServerPlayer p) {
		Man m = new Man("dathatbai", "Bài của tôi");
		if (dongLai(m)) return xong(m);
		UUID u = p.getUUID();
		List<SoHat.Bai> ds = Soan.baiCua(u);
		if (ds.isEmpty()) m.them(Khoi.dong("Chưa có bài nào. Soạn ở Bàn Soạn."));
		boolean be = beDuoc() && p.level().players().stream().anyMatch(q -> q != p && Dien.oGan(q, p));
		int so = 0;
		for (int k = 0; k < ds.size(); k++) {
			SoHat.Bai b = ds.get(k);
			String ma = k + ":" + Soan.ma(b);
			Khoi khoi = Khoi.the((k + 1) + ". «" + b.ten + "» " + thanh(b.cau)).nut("choi:" + ma, "Chơi");
			if (be) khoi.nut("be:" + ma, "Hoà giọng");
			khoi.nut("sua:" + ma, "Sửa");
			if (ma.equals(CHO_XOA.get(u))) khoi.nut("xoax:" + ma, "Bấm lần nữa để xoá");
			else khoi.nut("xoa:" + ma, "Xoá");
			m.them(khoi);
			so += be ? 4 : 3;
		}
		if (so < NUT_NHIEU) m.nut("dathat", "Quay về");
		return xong(m);
	}

	private static void bamBai(ServerPlayer p, String nut) {
		if (nut.equals("dathat") || !chay()) {
			ManHinh.mo(p, "dathat");
			return;
		}
		UUID u = p.getUUID();
		String[] a = nut.split(":");
		List<SoHat.Bai> ds = Soan.baiCua(u);
		int k = Integer.parseInt(a[1]);
		SoHat.Bai b = k < ds.size() && Soan.ma(ds.get(k)).equals(a[2]) ? ds.get(k) : null;
		String cho = CHO_XOA.remove(u);
		if (b == null) {
			noi(p, "Bài này không còn nữa.");
		} else {
			switch (a[0]) {
				case "choi", "be" -> {
					String loi = a[0].equals("choi") ? Dien.batDau(p, b) : Dien.hoaGiong(p, b);
					noi(p, loi != null ? loi : "Đang đàn «" + b.ten + "». Đứng yên tới nốt cuối.");
				}
				case "sua" -> {
					Soan.sua(u, b);
					ManHinh.mo(p, "dathatsoan");
					return;
				}
				case "xoa" -> CHO_XOA.put(u, a[1] + ":" + a[2]);
				case "xoax" -> {
					String loi = chanSua(p);
					if (loi != null) noi(p, loi);
					else if ((a[1] + ":" + a[2]).equals(cho)) {
						ds.remove(k);
						SoHat.luu();
						noi(p, "Đã xoá «" + b.ten + "».");
					}
				}
				default -> {}
			}
		}
		ManHinh.mo(p, "dathatbai");
	}

	// ---------- Kho câu ----------
	private static Man kho(ServerPlayer p) {
		Man m = new Man("dathatkho", "Kho câu");
		if (dongLai(m)) return xong(m);
		long seed = DqDatHat.may.overworld().getSeed();
		m.them(Khoi.the("Câu việc"));
		for (Viec4 v : Viec4.values()) {
			int n = SoHat.so.viec.getOrDefault(v.ma, 0);
			Chu.ViecChu c = Chu.viec(v);
			String nghe = n > 0 ? " " + Cau.thanh(Arrays.copyOf(Cau.cauViec(seed, v), n)) : "";
			m.them(n >= VungDat.NOT_VIEC ? Khoi.muc(c.ten() + nghe + " · " + c.tacDung())
				: Khoi.muc("Chưa rõ (" + n + "/" + VungDat.NOT_VIEC + ")" + nghe + " · " + c.goiY()).mau("gray"));
		}
		m.them(Khoi.the("Khúc đệm"));
		for (HoDat h : HoDat.values()) {
			m.them(SoHat.so.dem.contains(h.ma) ? Khoi.muc(Chu.ho(h) + " " + Cau.thanh(Cau.cauDem(seed, h))) : Khoi.muc(Chu.ho(h) + ": chưa nghe").mau("gray"));
		}
		m.them(Khoi.the("Ô nhớ của cả nhóm"));
		List<String> nho = new ArrayList<>();
		for (SoHat.O o : SoHat.so.o.values()) {
			for (var e : o.nho.entrySet()) nho.add(Chu.viec(viec(e.getKey())).ten() + " · «" + e.getValue().bai.ten + "» · x " + e.getValue().x + ", z " + e.getValue().z);
		}
		if (nho.isEmpty()) m.them(Khoi.dong("Chưa có ô nhớ nào."));
		nho.stream().limit(O_NHO_HIEN).forEach(x -> m.them(Khoi.muc(x)));
		return xong(m.nut("dathat", "Quay về"));
	}
}
