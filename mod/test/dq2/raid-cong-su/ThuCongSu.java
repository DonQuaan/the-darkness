package dq2raid;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.Kho2;
import dq2nen.Noi;
import dq2nen.loi.Json2;
import dq2raid.CongSu.Cai;
import dq2raid.CongSu.Kho;
import dq2raid.CongSu.Loai;
import dqchung.CongTac;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** Luật công sự và lõi thành với số thật trong dq2/raid, dq2/coche, chạy qua Tran giả (không có thế giới). */
public class ThuCongSu {
	static final class TranGia implements MoRaid.Tran {
		final UUID id = new UUID(7, 7);
		final Map<String, Object> nho = new HashMap<>();
		final List<String> bao = new ArrayList<>();
		final Map<UUID, MoRaid.Diem> diem = new HashMap<>();
		int tang = 1, dot = 1;
		String chienDich = "";

		@Override public UUID id() { return id; }
		@Override public ServerLevel w() { return null; }
		@Override public Noi.San san() {
			return new Noi.San() {
				@Override public ServerLevel w() { return null; }
				@Override public Vec3 tam() { return new Vec3(0, 64, 0); }
				@Override public String ma() { return "thu"; }
				@Override public boolean xong() { return true; }
				@Override public List<Vec3> cua() { return List.of(new Vec3(40, 64, 0), new Vec3(-40, 64, 0)); }
				@Override public List<Vec3> be() { return List.of(); }
				@Override public void tra() {}
			};
		}
		@Override public List<ServerPlayer> nguoi() { return List.of(); }
		@Override public Set<UUID> doi() { return new LinkedHashSet<>(); }
		@Override public int dot() { return dot; }
		@Override public int soDot() { return 5; }
		@Override public int tang() { return tang; }
		@Override public String chienDich() { return chienDich; }
		@Override public String he() { return "tro"; }
		@Override public List<String> khe() { return new ArrayList<>(); }
		@Override public int conSong() { return 0; }
		@Override public Mob tha(String maQuai, int cua) { return null; }
		@Override public void nhanHe(double mau, double satThuong) {}
		@Override public MoRaid.Diem diem(UUID ai) { return diem.computeIfAbsent(ai, k -> new MoRaid.Diem()); }
		@Override public void dung(MoRaid.KetQua kq, String lyDo) {}
		@Override public void bao(String chu) { bao.add(chu); }
		@Override public Map<String, Object> nho() { return nho; }
	}

	static Cai cai(Loai l, double x, double z) {
		Cai c = new Cai(l, new UUID(1, 1), new Vec3(x, 64, z), l.muc().getAsJsonObject("so"));
		c.o.add(BlockPos.containing(x, 64, z));
		return c;
	}

	public static void main(String[] args) {
		Kiem.moGame();
		Kiem.moKho();
		duLieu();
		diemVaDung();
		sua();
		hinh();
		loi();
		Kiem.xong();
	}

	static void duLieu() {
		Set<String> trongKho = Kho2.tatCa("raid").entrySet().stream().filter(e -> Json2.chu(e.getValue(), "kieu", "").equals("cong_su"))
			.map(Map.Entry::getKey).collect(Collectors.toSet());
		Set<String> trongMa = java.util.Arrays.stream(Loai.values()).map(l -> l.ma).collect(Collectors.toSet());
		Kiem.dung("sáu loại trong mã khớp sáu tệp kieu cong_su", trongKho.equals(trongMa) && trongMa.size() == 6, trongKho);
		for (Loai l : Loai.values()) {
			JsonObject o = l.muc();
			boolean du = o != null && Json2.nguyen(o.getAsJsonObject("so"), "gia", 0) > 0 && Json2.so(o.getAsJsonObject("so"), "mau", 0) > 0 && !Json2.dsChu(o, "khoi").isEmpty();
			Kiem.dung(l.ma + " có giá, máu, khối", du, l.ma);
			if (!du) continue;
			for (String id : Json2.dsChu(o, "khoi")) {
				Identifier ma = Identifier.withDefaultNamespace(id);
				var s = BuiltInRegistries.BLOCK.getValue(ma).defaultBlockState();
				// khối đổi trạng thái theo thời gian hay có dữ liệu riêng thì KhoiTam không trả lại được ô cũ
				Kiem.dung(l.ma + " khối " + id + " đặt tạm được", BuiltInRegistries.BLOCK.containsKey(ma) && !s.hasBlockEntity() && !s.isRandomlyTicking(), id);
			}
			Kiem.dung(l.ma + " biểu tượng là món thật", BuiltInRegistries.ITEM.containsKey(Identifier.parse(Json2.chu(o, "mon", "khong:co"))), Json2.chu(o, "mon", ""));
			Kiem.dung(l.ma + " gọi được bằng tên ngắn", Loai.cua(l.ngan) == l && Loai.cua(l.ma) == l, l.ngan);
		}
		Kiem.dung("tên lạ thì không ra loại nào", Loai.cua("phao") == null, "phao");
	}

	static void diemVaDung() {
		TranGia t = new TranGia();
		CongSu luat = new CongSu();
		Kho k = CongSu.kho(t);
		for (int i = 0; i < 7; i++) luat.quaiHa(t, null, null);
		Kiem.dung("hạ 7 quái được 7 điểm", k.diem == 7, k.diem);
		Vec3 cho = new Vec3(0, 64, 0);
		Kiem.dung("thiếu điểm thì không dựng", CongSu.vuong(k, 16, cho, 12) != null, CongSu.vuong(k, 16, cho, 12));
		Kiem.dung("đủ điểm thì dựng được", CongSu.vuong(k, 6, cho, 12) == null, "6/7");
		Cai tuong = cai(Loai.TUONG, 0, 0);
		CongSu.mua(k, tuong);
		Kiem.dung("dựng tường trừ đúng giá", k.diem == 7 - tuong.gia && k.cai.size() == 1, k.diem);
		k.diem = 1000;
		Kiem.dung("sát công sự khác thì không dựng", CongSu.vuong(k, 6, new Vec3(1.5, 64, 0), 12) != null, "cách 1,5");
		Kiem.dung("cách ra thì dựng được", CongSu.vuong(k, 6, new Vec3(3, 64, 0), 12) == null, "cách 3");
		for (int i = 1; i < 12; i++) CongSu.mua(k, cai(Loai.DEN, i * 4, 0));
		Kiem.dung("đủ 12 cái thì thôi", k.cai.size() == 12 && CongSu.vuong(k, 1, new Vec3(0, 64, 30), (int) CongSu.coche("toi_da", 12)) != null, k.cai.size());
		Kiem.dung("đánh chưa hết máu thì còn đứng", !CongSu.hong(k, tuong, tuong.toiDa - 1) && k.cai.contains(tuong), tuong.mau);
		Kiem.dung("hết máu thì vỡ và ra khỏi sổ", CongSu.hong(k, tuong, 5) && !k.cai.contains(tuong) && k.cai.size() == 11, k.cai.size());
		Kiem.dung("cái đã vỡ không vỡ lần hai", !CongSu.hong(k, tuong, 5), "lần hai");
		int truoc = k.diem;
		luat.het(t, MoRaid.KetQua.THANG);
		luat.quaiHa(t, null, null);
		Kiem.dung("trận xong thì không cộng điểm, không dựng", k.diem == truoc && CongSu.vuong(k, 1, new Vec3(0, 64, 30), 99) != null, k.diem);
		luat.don(t);
		Kiem.dung("dọn trận thì điểm và công sự mất hết", CongSu.kho(t).diem == 0 && CongSu.kho(t).cai.isEmpty(), CongSu.kho(t).diem);
	}

	static void sua() {
		TranGia t = new TranGia();
		CongSu luat = new CongSu();
		Kho k = CongSu.kho(t);
		Cai no = cai(Loai.NO, 0, 0);
		k.diem = no.gia;
		CongSu.mua(k, no);
		Kiem.dung("còn nguyên thì giá sửa 0", CongSu.giaSua(no.gia, no.mau, no.toiDa) == 0, no.mau);
		CongSu.hong(k, no, no.toiDa / 2);
		Kiem.dung("mất nửa máu tốn một phần tư giá", CongSu.giaSua(16, 25, 50) == 4, CongSu.giaSua(16, 25, 50));
		Kiem.dung("xước nhẹ vẫn tốn ít nhất 1", CongSu.giaSua(6, 119, 120) == 1, CongSu.giaSua(6, 119, 120));
		k.diem = 100;
		luat.moDot(t, 2);
		Kiem.dung("đang đánh thì không sửa", CongSu.sua(k, no.ma) != null && no.mau < no.toiDa, no.mau);
		luat.nghi(t, 2);
		k.diem = 0;
		Kiem.dung("hết điểm thì không sửa", CongSu.sua(k, no.ma) != null && no.mau < no.toiDa, k.diem);
		k.diem = 100;
		Kiem.dung("lúc nghỉ sửa đầy máu", CongSu.sua(k, no.ma) == null && no.mau == no.toiDa && k.diem < 100, k.diem);
		Kiem.dung("mã công sự lạ thì từ chối", CongSu.sua(k, 999) != null, 999);
	}

	static void hinh() {
		int[][] huong = {{0, 0, 2}, {90, -2, 0}, {180, 0, -2}, {270, 2, 0}, {-90, 2, 0}};
		for (int[] h : huong) {
			int[] o = CongSu.oDat(Loai.NO, h[0], 1).getFirst();
			Kiem.dung("nhìn " + h[0] + " độ thì tháp mọc trước mặt 2 bước", o[0] == h[1] && o[1] == h[2], o[0] + "," + o[1]);
		}
		List<int[]> nam = CongSu.oDat(Loai.TUONG, 0, 5), dong = CongSu.oDat(Loai.TUONG, -90, 5);
		Kiem.dung("tường chắn ngang khi nhìn nam", nam.size() == 5 && nam.stream().allMatch(o -> o[1] == 2) && nam.stream().mapToInt(o -> o[0]).distinct().count() == 5, nam.size());
		Kiem.dung("tường chắn ngang khi nhìn đông", dong.size() == 5 && dong.stream().allMatch(o -> o[0] == 2) && dong.stream().mapToInt(o -> o[1]).distinct().count() == 5, dong.size());
		List<int[]> gai = CongSu.oDat(Loai.GAI, 0, 5);
		Kiem.dung("bẫy gai 3x3 không trùm lên người dựng", gai.size() == 9 && gai.stream().allMatch(o -> o[1] >= 1), gai.size());
		Cai c = cai(Loai.TUONG, 0, 0);
		Kiem.dung("quái đứng sát thì đập được", CongSu.ke(c, new Vec3(1.8, 64, 0.5)), "1,3 khối");
		Kiem.dung("quái ở xa thì không", !CongSu.ke(c, new Vec3(4, 64, 0.5)) && !CongSu.ke(c, new Vec3(0.5, 70, 0.5)), "3,5 khối");
		List<Vec3> ds = List.of(new Vec3(9, 64, 0), new Vec3(3, 64, 0), new Vec3(20, 64, 0));
		List<Integer> gan = CongSu.theoGan(new Vec3(0, 64, 0), ds, 12);
		Kiem.dung("tháp thử con gần trước, con xa sau, bỏ con ngoài tầm", gan.equals(List.of(1, 0)), gan);
		Kiem.dung("không con nào trong tầm", CongSu.theoGan(new Vec3(0, 64, 0), ds, 2).isEmpty() && CongSu.theoGan(Vec3.ZERO, List.of(), 12).isEmpty(), "rỗng");
		List<Vec3> moc = List.of(new Vec3(40.5, 64, 0.5));
		Kiem.dung("sát cửa hay bệ thì không mọc khối đặc", CongSu.satMoc(moc, 40, 0) && CongSu.satMoc(moc, 38, 0) && CongSu.satMoc(moc, 41, 1), "0 tới 2 khối");
		Kiem.dung("cách từ 3 khối thì mọc được", !CongSu.satMoc(moc, 37, 0) && !CongSu.satMoc(moc, 40, 3) && !CongSu.satMoc(List.of(), 40, 0), "3 khối, không mốc");
	}

	static void loi() {
		TranGia t = new TranGia();
		Kiem.dung("chưa có lõi thì còn 0", LoiThanh.con(t) == 0, LoiThanh.con(t));
		LoiThanh.dung(t, new Vec3(0, 64, 0), 100);
		Kiem.dung("dựng lõi đủ máu", LoiThanh.con(t) == 100, LoiThanh.con(t));
		LoiThanh.dung(t, new Vec3(5, 64, 0), 80);
		LoiThanh.dung(t, new Vec3(5, 64, 0), -1);
		LoiThanh.dung(t, new Vec3(5, 64, 0), Double.NaN);
		Kiem.dung("dựng lại thì thay, máu sai thì bỏ qua", LoiThanh.con(t) == 80, LoiThanh.con(t));
		LoiThanh.Loi l = LoiThanh.loi(t);
		Kiem.dung("đập chưa vỡ", !LoiThanh.trung(l, 30) && LoiThanh.con(t) == 50, LoiThanh.con(t));
		Kiem.dung("vỡ báo đúng một lần, máu không âm", LoiThanh.trung(l, 999) && !LoiThanh.trung(l, 1) && LoiThanh.con(t) == 0, LoiThanh.con(t));

		Kiem.dung("lõi phụ từ tầng 3", !LoiThanh.tuDung(2, "", 3) && LoiThanh.tuDung(3, "", 3), "2 và 3");
		Kiem.dung("chiến dịch giữ thành không thêm lõi", !LoiThanh.tuDung(9, "cd_giu_thanh", 3) && Kho2.mot("raid", "cd_giu_thanh") != null, "cd_giu_thanh");
		Kiem.dung("đông người thì lõi dày hơn", LoiThanh.mauLoi(0, 160, 50) == 160 && LoiThanh.mauLoi(1, 160, 50) == 160 && LoiThanh.mauLoi(4, 160, 50) == 310, LoiThanh.mauLoi(4, 160, 50));
		Vec3 loi = new Vec3(0.5, 64, 0.5);
		Kiem.dung("quái kề lõi thì đập được", LoiThanh.dapToi(new Vec3(2.5, 64, 0.5), loi) && LoiThanh.dapToi(new Vec3(0.5, 66, 0.5), loi), "2 khối");
		Kiem.dung("quái ở xa hay ở tầng khác thì không", !LoiThanh.dapToi(new Vec3(3.5, 64, 0.5), loi) && !LoiThanh.dapToi(new Vec3(0.5, 68, 0.5), loi), "3 khối, cao 4");
		Vec3 cho = LoiThanh.choPhu(new Vec3(0, 64, 0), List.of(new Vec3(40, 64, 0), new Vec3(-40, 64, 0)), -3);
		Kiem.dung("lõi phụ lệch khỏi tâm về một cửa", Math.abs(Math.abs(cho.x) - 14) < 1e-6 && cho.z == 0, cho);

		LoiThanh.Loi phu = new LoiThanh.Loi(Vec3.ZERO, 100, true);
		Kiem.dung("thắng, lõi còn quá nửa thì có quà", LoiThanh.duocThuong(phu, MoRaid.KetQua.THANG, 5), phu.mau);
		Kiem.dung("rút muộn vẫn có quà", LoiThanh.duocThuong(phu, MoRaid.KetQua.RUT, 3), "đợt 3");
		Kiem.dung("rút ngay đầu trận hay thua thì không", !LoiThanh.duocThuong(phu, MoRaid.KetQua.RUT, 1) && !LoiThanh.duocThuong(phu, MoRaid.KetQua.THUA, 5), "đợt 1, thua");
		LoiThanh.trung(phu, 50);
		Kiem.dung("còn đúng nửa máu thì không", !LoiThanh.duocThuong(phu, MoRaid.KetQua.THANG, 5), phu.mau);
		Kiem.dung("lõi do gói khác dựng không tự trao quà", !LoiThanh.duocThuong(new LoiThanh.Loi(Vec3.ZERO, 100, false), MoRaid.KetQua.THANG, 5), "không phụ");

		boolean[] thay = {false, false};
		boolean ra = CongSu.mayDanh(() -> {
			CongSu.mayDanh(() -> false);
			thay[0] = CongSu.dangMayDanh();
			return true;
		});
		try {
			CongSu.mayDanh(() -> {
				throw new IllegalStateException("thử");
			});
		} catch (IllegalStateException e) {
			thay[1] = true;
		}
		Kiem.dung("đòn của tháp, bẫy có cờ riêng, xong hay lỗi đều hạ cờ", ra && thay[0] && thay[1] && !CongSu.dangMayDanh(), "");
		LoiThanh goi = new LoiThanh();
		TranGia tat = new TranGia();
		tat.tang = 5;
		goi.batDau(tat);
		Kiem.dung("công tắc chưa bật thì không tự dựng", LoiThanh.con(tat) == 0, LoiThanh.con(tat));
		CongTac.khai(List.of("raid2"));
		CongTac.dat("raid2", true);
		TranGia thap = new TranGia(), sau = new TranGia();
		thap.tang = 2;
		sau.tang = 3;
		goi.batDau(thap);
		goi.batDau(sau);
		Kiem.dung("bật raid2: tầng 2 không có, tầng 3 có lõi phụ", LoiThanh.con(thap) == 0 && LoiThanh.con(sau) == LoiThanh.so("mau", 0) && LoiThanh.con(sau) > 0, LoiThanh.con(sau));
		goi.nhip(sau, 20);
		goi.het(sau, MoRaid.KetQua.THANG);
		goi.don(sau);
		Kiem.dung("dọn trận thì lõi mất", LoiThanh.con(sau) == 0 && !sau.nho.containsValue(null), LoiThanh.con(sau));
	}
}
