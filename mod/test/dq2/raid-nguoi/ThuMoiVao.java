package dq2raid;

import chung.Kiem;
import dq2nen.Goi2;
import dq2nen.Khoi2;
import dq2nen.Kho2;
import dq2nen.Noi;
import dq2nen.loi.Json2;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** Mời, vào, về: hạn lời mời, ai được đi, lúc nào còn vào muộn, chọn bệ, lúc nào tự đưa về. */
public class ThuMoiVao {
	/** Trận giả: chỉ có đợt và số đợt. */
	private static final class TranGia implements MoRaid.Tran {
		private final int dot, soDot;

		TranGia(int dot, int soDot) {
			this.dot = dot;
			this.soDot = soDot;
		}

		@Override public UUID id() { return new UUID(0, 1); }
		@Override public ServerLevel w() { return null; }
		@Override public Noi.San san() { return null; }
		@Override public List<ServerPlayer> nguoi() { return List.of(); }
		@Override public Set<UUID> doi() { return new LinkedHashSet<>(); }
		@Override public int dot() { return dot; }
		@Override public int soDot() { return soDot; }
		@Override public int tang() { return 1; }
		@Override public String chienDich() { return ""; }
		@Override public String he() { return "tro"; }
		@Override public List<String> khe() { return new ArrayList<>(); }
		@Override public int conSong() { return 0; }
		@Override public Mob tha(String maQuai, int cua) { return null; }
		@Override public void nhanHe(double mau, double satThuong) {}
		@Override public MoRaid.Diem diem(UUID ai) { return new MoRaid.Diem(); }
		@Override public void dung(MoRaid.KetQua kq, String lyDo) {}
		@Override public void bao(String chu) {}
		@Override public Map<String, Object> nho() { return new HashMap<>(); }
	}

	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		Kiem.moKho();
		tang();
		ban();
		loiMoi();
		vaoTre();
		sanDau();
		chuyenDangDoi();
		dangKy();
		Kiem.xong();
	}

	private static void tang() {
		Kiem.dung("chua thang tran nao thi goi duoc tang 1", MoiVao.tangToiDa(0, true) == 1, MoiVao.tangToiDa(0, true));
		Kiem.dung("thang tang 4 thi mo tang 5", MoiVao.tangToiDa(4, true) == 5, MoiVao.tangToiDa(4, true));
		Kiem.dung("tat tang sau thi chi co tang 1", MoiVao.tangToiDa(9, false) == 1, MoiVao.tangToiDa(9, false));
		Kiem.dung("so lieu hong khong lam tang vuot tran", MoiVao.tangToiDa(-7, true) == 1 && MoiVao.tangToiDa(Long.MAX_VALUE / 2, true) == MoiVao.TANG_TRAN, MoiVao.TANG_TRAN);
		Kiem.dung("tang chon bi ep vao [1; toi da]", MoiVao.epTang(0, 3) == 1 && MoiVao.epTang(9, 3) == 3 && MoiVao.epTang(2, 3) == 2, "0, 9, 2 voi toi da 3");
		Kiem.dung("lenh chi nhan so tang", MoiVao.soTang("12") == 12 && MoiVao.soTang("di") == -1 && MoiVao.soTang("-3") == -1 && MoiVao.soTang("99999999999") == -1 && MoiVao.soTang("") == -1, MoiVao.soTang("12"));
		Kiem.dung("tang sau tren 100 van goi duoc", MoiVao.tangToiDa(149, true) == 150 && MoiVao.soTang("1000") == 1000, MoiVao.tangToiDa(149, true));
		Kiem.dung("so tang lon nhat cua kieu long khong tran thanh so am", MoiVao.tangToiDa(Long.MAX_VALUE, true) == MoiVao.TANG_TRAN, MoiVao.tangToiDa(Long.MAX_VALUE, true));
	}

	private static void ban() {
		Kiem.dung("ranh thi khong co ly do ban", MoiVao.lyDoBan(false, false, false, false, false) == null, "");
		String[] ly = {
			MoiVao.lyDoBan(true, false, false, false, false), MoiVao.lyDoBan(false, true, false, false, false), MoiVao.lyDoBan(false, false, true, false, false),
			MoiVao.lyDoBan(false, false, false, true, false), MoiVao.lyDoBan(false, false, false, false, true)};
		Kiem.dung("trong san, danh boss, guc, cuoi, roi deu la ban va noi ro", java.util.Arrays.stream(ly).allMatch(x -> x != null) && Set.of(ly).size() == 5, String.join(", ", ly));
		Kiem.dung("roi tu cao thi ban, nhay thuong va dung dat thi khong",
			MoiVao.dangRoi(false, 6, false, false) && !MoiVao.dangRoi(false, 1.2, false, false) && !MoiVao.dangRoi(true, 6, false, false), "6, 1.2 khoi");
		Kiem.dung("luon canh la ban, bay sang tao thi khong", MoiVao.dangRoi(false, 0, false, true) && !MoiVao.dangRoi(false, 30, true, false), "");
	}

	private static void loiMoi() {
		UUID an = new UUID(0, 1), binh = new UUID(0, 2), cuc = new UUID(0, 3);
		MoiVao.LoiMoi l = new MoiVao.LoiMoi(100);
		Kiem.dung("han la 60 giay", l.han - 100 == 60 * 20, l.han);
		l.tra(an, true);
		l.hoi(binh);
		Kiem.dung("con nguoi chua tra loi thi chua chot", !l.chot(101), l.daHoi.size());
		Kiem.dung("het han thi chot, khong tra loi la khong di", l.chot(l.han) && l.dongY.equals(Set.of(an)), l.dongY.size());
		l.tra(binh, false);
		Kiem.dung("ai cung tra loi thi chot som", l.chot(102), l.tuChoi.size());
		l.tra(binh, true);
		Kiem.dung("doi y thi chi con o mot ben", l.dongY.contains(binh) && !l.tuChoi.contains(binh), l.dongY.size());
		l.tra(an, false);
		Kiem.dung("de sau sau khi da dong y thi khong di", !l.dongY.contains(an) && l.tuChoi.contains(an), l.dongY.size());
		l.choHoi.add(cuc);
		Kiem.dung("con nguoi ban chua duoc hoi thi doi toi han", !l.chot(103) && l.chot(l.han), l.choHoi.size());
		l.hoi(cuc);
		Kiem.dung("ranh roi duoc hoi: het cho, doi cau tra loi", l.choHoi.isEmpty() && !l.chot(104), l.daHoi.size());
		l.quen(cuc);
		Kiem.dung("thoat game thi khong phai doi nua", l.chot(105) && !l.daHoi.contains(cuc), l.daHoi.size());
		Kiem.dung("khong con ai online thi chot ngay, danh sach rong", new MoiVao.LoiMoi(0).chot(1) && new MoiVao.LoiMoi(0).dongY.isEmpty(), "");
	}

	private static void vaoTre() {
		Kiem.dung("chua mo dot nao thi vao duoc", MoiVao.duocVaoTre(new TranGia(0, 5)) && MoiVao.duocVaoTre(new TranGia(1, 5)), "");
		for (int soDot : new int[] {5, 6, 7}) {
			int cuoi = 0;
			for (int dot = 1; dot <= soDot; dot++) if (MoiVao.duocVaoTre(new TranGia(dot, soDot))) cuoi = dot;
			// đợt cuối còn nhận người: số đợt đã qua (cuoi - 1) dưới nửa, đợt kế thì không
			Kiem.dung(soDot + " dot: nhan toi khi so dot da qua chua toi nua", (cuoi - 1) * 2 < soDot && cuoi * 2 >= soDot, "toi dot " + cuoi);
		}
	}

	private static void sanDau() {
		List<Vec3> be = List.of(new Vec3(10, 64, 0), new Vec3(0, 64, 10), new Vec3(-10, 64, 0), new Vec3(0, 64, -10));
		List<Vec3> dung = new ArrayList<>();
		Set<Integer> da = new LinkedHashSet<>();
		for (int i = 0; i < 4; i++) {
			int chon = MoiVao.chonBe(be, dung);
			da.add(chon);
			dung.add(be.get(chon));
		}
		Kiem.dung("bon nguoi vao lan luot dung bon be khac nhau", da.size() == 4, da);
		dung.add(be.get(0));
		Kiem.dung("nguoi thu sau toi be vang hon be dau", MoiVao.chonBe(be, dung) == 1, MoiVao.chonBe(be, dung));
		Kiem.gan("nhin ve phia nam la 0 do", MoiVao.huong(0, 5), 0, 1e-4);
		Kiem.gan("nhin ve phia dong la -90 do", MoiVao.huong(5, 0), -90, 1e-4);
		Kiem.gan("nhin ve phia tay la 90 do", MoiVao.huong(-5, 0), 90, 1e-4);
		Kiem.dung("dang o san thi khong ghi de cho cu", !MoiVao.nenGhi(true) && MoiVao.nenGhi(false), "");
		Kiem.dung("con dau, dang o san, khong co tran: tu ve", MoiVao.nenTuVe(true, true, false, false), "");
		Kiem.dung("khong tu ve khi: khong dau, da ra khoi san, dang trong tran, dang cho vao",
			!MoiVao.nenTuVe(false, true, false, false) && !MoiVao.nenTuVe(true, false, false, false) && !MoiVao.nenTuVe(true, true, true, false) && !MoiVao.nenTuVe(true, true, false, true), "");
	}

	private static void chuyenDangDoi() {
		MoiVao m = new MoiVao();
		TranGia cu = new TranGia(1, 5), khac = new TranGia(1, 5);
		UUID an = new UUID(0, 1), binh = new UUID(0, 2), cuc = new UUID(0, 3), dung = new UUID(0, 4);
		m.choVao.put(an, cu);
		m.choVao.put(binh, khac);
		m.dangDi.put(cuc, new MoiVao.Di(new Object(), 0, cu, Vec3.ZERO));
		m.dangDi.put(dung, new MoiVao.Di(new Object(), 0, null, Vec3.ZERO));
		m.het(cu, MoRaid.KetQua.THANG);
		Kiem.dung("tran nga ngu: khong dua them ai vao, ke ca nguoi dang doi nap chunk", !m.choVao.containsKey(an) && !m.dangDi.containsKey(cuc), m.dangDi.keySet());
		Kiem.dung("chuyen ve va nguoi cua tran khac van con", m.choVao.containsKey(binh) && m.dangDi.containsKey(dung), m.choVao.keySet());
		m.don(khac);
		Kiem.dung("don tran thi bo nguoi dang doi vao tran do, chuyen ve van di", m.choVao.isEmpty() && m.dangDi.containsKey(dung), m.choVao.keySet());
	}

	private static void dangKy() throws Exception {
		var khai = Kho2.mot("dangky", "raid-nguoi");
		List<String> lop = khai == null ? List.of() : Json2.dsChu(khai, "lop");
		Object o = lop.size() == 1 ? Khoi2.dung(lop.getFirst()) : null;
		Kiem.dung("tep dang ky dung duoc lop va lop cam vao raid", o instanceof Goi2 && o instanceof MoRaid.VaoRa && o instanceof MoRaid.Nghe, lop);
		((Goi2) o).dangKy();
		dqchung.CongTac.khai(List.of("raid2"));
		boolean tat = !dqchung.LenhChoi.co("raid") && !dqchung.LenhChoi.co("goiraid");
		dqchung.CongTac.dat("raid2", true);
		Kiem.dung("bat raid2 thi ai cung go duoc raid va goiraid, tat thi khong", tat && dqchung.LenhChoi.co("/raid 3") && dqchung.LenhChoi.co("/goiraid di"), dqchung.LenhChoi.goiY());
	}
}
