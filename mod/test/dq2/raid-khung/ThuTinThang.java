package dq2raid;

import chung.Kiem;
import dq2nen.Nhip2;
import dq2nen.Noi;
import dq2raid.MoRaid.Diem;
import dq2raid.MoRaid.KetQua;
import dqchung.SuKien;
import java.lang.reflect.Field;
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

/** Tin thắng raid phát ra cho các hệ khác, và điểm đỡ dậy về đúng người đỡ. */
public class ThuTinThang {
	static final class Gia implements MoRaid.Tran, MayTrang.Khung {
		final Set<UUID> doi = new LinkedHashSet<>(), trong = new LinkedHashSet<>();
		final Map<UUID, Diem> diem = new HashMap<>();
		final List<UUID> daBao = new ArrayList<>();

		public UUID id() { return new UUID(3, 3); }
		public ServerLevel w() { return null; }
		public Noi.San san() { return null; }
		public List<ServerPlayer> nguoi() { return List.of(); }
		public Set<UUID> doi() { return doi; }
		public int dot() { return 1; }
		public int soDot() { return 5; }
		public int tang() { return 1; }
		public String chienDich() { return ""; }
		public String he() { return "tro"; }
		public List<String> khe() { return List.of(); }
		public int conSong() { return 0; }
		public Mob tha(String ma, int cua) { return null; }
		public void nhanHe(double mau, double st) {}
		public Diem diem(UUID ai) { return diem.computeIfAbsent(ai, k -> new Diem()); }
		public void dung(KetQua kq, String lyDo) {}
		public void bao(String chu) {}
		public Map<String, Object> nho() { return Map.of(); }
		public boolean conTrongSan(UUID ai) { return trong.contains(ai); }
		public void tuDay(UUID ai) { daBao.add(ai); }
	}

	static void tin() {
		List<Set<UUID>> nghe = new ArrayList<>();
		SuKien.ngheRaidThang(nghe::add);
		UUID o = UUID.randomUUID(), gop = UUID.randomUUID(), bo = UUID.randomUUID();
		Gia t = new Gia();
		t.doi.addAll(List.of(o, gop, bo));
		t.trong.add(o);
		t.diem(o).gay = 100;
		t.diem(gop).gay = 100;
		TranRaid.baoThang(t, KetQua.THUA);
		TranRaid.baoThang(t, KetQua.RUT);
		Kiem.dung("thua và rút thì không phát tin thắng", nghe.isEmpty(), nghe.size());
		TranRaid.baoThang(t, KetQua.THANG);
		Kiem.dung("thắng phát một tin, đúng những người có phần", nghe.equals(List.of(Set.of(o, gop))), nghe);
		TranRaid.baoThang(new Gia(), KetQua.THANG);
		Kiem.dung("không ai có phần thì không phát tin rỗng", nghe.size() == 1, nghe.size());
	}

	static void doDay() {
		UUID xa = UUID.randomUUID(), guc = UUID.randomUUID(), la = UUID.randomUUID();
		Gia t = new Gia();
		t.doi.addAll(List.of(xa, guc));
		t.trong.add(guc);
		boolean doNgoai = MayTrang.congDo(t, xa, guc);
		t.trong.clear();
		t.trong.add(xa);
		boolean dayNgoai = MayTrang.congDo(t, xa, guc);
		Kiem.dung("có tên trong đội mà một người đang ở ngoài sân thì không tính", !doNgoai && !dayNgoai && t.diem(xa).tro == 0 && t.daBao.isEmpty(), t.diem(xa).tro);
		t.trong.add(guc);
		t.trong.add(la);
		Kiem.dung("báo ai đỡ thì điểm về đúng người ấy", MayTrang.congDo(t, xa, guc) && t.diem(xa).tro == MayTrang.TRO_DO_DAY && t.diem(guc).tro == 0, t.diem(xa).tro);
		Kiem.dung("đã báo thì trận thôi đoán theo người đứng gần", t.daBao.equals(List.of(guc)), t.daBao.size());
		Kiem.dung("người ngoài trận hay tự đỡ mình thì không có điểm", !MayTrang.congDo(t, la, guc) && !MayTrang.congDo(t, xa, la) && !MayTrang.congDo(t, guc, guc)
			&& t.diem(la).tro == 0 && t.diem(guc).tro == 0 && t.diem(xa).tro == MayTrang.TRO_DO_DAY && t.daBao.size() == 1, t.daBao.size());
	}

	/** Cho mọi việc đã hẹn chạy một lượt, như đã tới giờ. */
	private static int toiGio() throws Exception {
		Field f = Nhip2.class.getDeclaredField("HEN");
		f.setAccessible(true);
		List<?> hen = (List<?>) f.get(null), ds = List.copyOf(hen);
		hen.clear();
		for (Object h : ds) {
			Field v = h.getClass().getDeclaredField("viec");
			v.setAccessible(true);
			((Runnable) v.get(h)).run();
		}
		return ds.size();
	}

	/** Người còn ở màn hình chết thì ô sân vẫn bận; hồi sinh hay thoát thì trả đúng một lần. */
	static void traSan() throws Exception {
		int[] tra = {0};
		TranRaid.traKhiVang(() -> false, () -> tra[0]++);
		Kiem.dung("không còn ai trong sân thì trả ngay", tra[0] == 1 && toiGio() == 0, tra[0]);
		boolean[] chet = {true};
		tra[0] = 0;
		TranRaid.traKhiVang(() -> chet[0], () -> tra[0]++);
		int hoi = 0;
		for (int i = 0; i < 100; i++) hoi += toiGio();
		Kiem.dung("còn người ở màn hình chết thì giữ ô, mỗi giây hỏi một lần", tra[0] == 0 && hoi == 100, tra[0] + ", hỏi " + hoi);
		chet[0] = false;
		toiGio();
		toiGio();
		Kiem.dung("người ấy hồi sinh thì trả đúng một lần", tra[0] == 1, tra[0]);
	}

	public static void main(String[] a) throws Exception {
		tin();
		doDay();
		traSan();
		Kiem.xong();
	}
}
