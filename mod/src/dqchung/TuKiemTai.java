package dqchung;

import static dqchung.SuatTai.Loai.DO_KIEP;
import static dqchung.SuatTai.Loai.RAID;
import static dqchung.SuatTai.Loai.RE;
import static dqchung.SuatTai.Loai.TRAN_BOSS;
import static dqchung.SuatTai.Loai.VUC;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Util;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Tự kiểm SuatTai và DemMs, chỉ có trên server thử: lệnh dq15-tukiem-tai, kết quả ở log, dòng [Thu].
 * Phần số đo giả chạy trọn trong một lệnh nên không nhịp thật nào xen vào; hai câu cuối cần 105 nhịp thật.
 */
final class TuKiemTai {
	private static final Logger LOG = LoggerFactory.getLogger("dqchung");
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static int dat;
	private static int hong;

	private TuKiemTai() {}

	static void khoiDong() {
		if (!BAT) return;
		ServerTickEvents.END_SERVER_TICK.register(TuKiemTai::lamNang);
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> d.register(Commands.literal("dq15-tukiem-tai")
			.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS)).executes(c -> {
				if (c.getSource().getEntity() != null || nang > 0) return 0;
				chay(c.getSource().getServer());
				c.getSource().sendSuccess(() -> Component.literal("xong, xem log [Thu]"), false);
				return 1;
			})));
	}

	/** Còn chừng này nhịp thật bị làm nặng thêm 10 ms ở END_SERVER_TICK, đúng chỗ các hệ làm việc. */
	private static int nang;

	private static void lamNang(MinecraftServer s) {
		if (nang == 0) return;
		long han = System.nanoTime() + 10_000_000;
		while (System.nanoTime() < han) Thread.onSpinWait();
		if (--nang > 0) return;
		double them = (SuatTai.nhipNs(s) - s.getAverageTickTimeNanos()) / 1e6;
		kiem("viec that o cuoi nhip (10 ms) lam so do tai tang theo", them > 9 && them < 14, String.format("%.2f ms", them));
		long[] gan = SuatTai.nhipGanDay();
		kiem("nhip gan day tren trang quan tri cung tinh viec cuoi nhip", gan.length == 100 && gan[0] > 9_900_000, gan.length + " nhip, ngan nhat " + (gan.length == 0 ? 0 : gan[0] / 1e6));
		LOG.info("[Thu] TONG: {} dat, {} hong", dat, hong);
	}

	private static void kiem(String ten, boolean ok, Object thay) {
		if (ok) dat++;
		else hong++;
		LOG.info("[Thu] {} {} ({})", ok ? "DAT " : "HONG", ten, thay);
	}

	private static void chay(MinecraftServer s) {
		dat = 0;
		hong = 0;
		boolean tai = CongTac.bat("suattai"), sodo = CongTac.bat("sodo");
		boolean cho = SuatTai.conCho(Util.getMillis()); // chạy sớm quá thì cửa sổ thật phải còn trống
		kiem("nhip that cua server duoc do, tru 30 giay dau", cho ? SuatTai.trungBinhMs() == 0 : SuatTai.trungBinhMs() > 0, (cho ? "dang trong 30 giay dau, " : "") + SuatTai.thuTrangThai());
		Runnable traLai = SuatTai.thuBatDau();
		try {
			suat();
			nguong();
			soDo();
			catDuoi();
			cauHinh();
			boss(s);
			demMs();
			cuoiNhip(s);
		} catch (Exception e) {
			hong++;
			LOG.error("[Thu] HONG: nem loi", e);
		} finally {
			traLai.run();
			DemMs.thuBo("thu.");
			CongTac.dat("suattai", tai);
			CongTac.dat("sodo", sodo);
		}
		nang = 105;
	}

	private static SuatTai.The xin(SuatTai.Loai l, String ma) {
		return SuatTai.xin(l, ma, () -> true);
	}

	private static void nhip(double ms, int n) {
		for (int i = 0; i < n; i++) SuatTai.nhip((long) (ms * 1e6));
	}

	private static void suat() {
		CongTac.dat("suattai", false);
		var a = xin(VUC, "a");
		var b = xin(RE, "b");
		var c = xin(DO_KIEP, "c");
		SuatTai.thuDien(100);
		nhip(100, 1);
		kiem("cong tac tat: xin gi cung duoc, khong ai nhuong, van dem", a != null && b != null && c != null && a.duocChay() && b.duocChay() && c.duocChay() && SuatTai.soThe() == 3, SuatTai.soThe());
		SuatTai.tra(a);
		SuatTai.tra(b);
		SuatTai.tra(c);
		SuatTai.thuXoaDo();

		CongTac.dat("suattai", true);
		var r = xin(RAID, "r");
		var v = xin(VUC, "v");
		kiem("raid khong chiem suat: van xin duoc mot hoat dong nang", r != null && v != null, SuatTai.soThe());
		kiem("hoat dong nang thu hai bi tu choi", xin(RE, "x") == null && xin(TRAN_BOSS, "y") == null, SuatTai.soThe());
		var r2 = xin(RAID, "r2");
		kiem("raid luon duoc", r2 != null, SuatTai.soThe());
		SuatTai.tra(r2);
		SuatTai.tra(v);
		var w = xin(RE, "w");
		kiem("tra roi thi xin lai duoc", w != null, SuatTai.soThe());
		SuatTai.tra(v);
		SuatTai.tra(null);
		SuatTai.tra(new SuatTai.The(RE, "w", false, () -> true));
		kiem("tra hai lan, tra null, tra the la: so khong doi", SuatTai.soThe() == 2 && w != null && w.conGiu(), SuatTai.soThe());
		var dem = SuatTai.dem(DO_KIEP, "d", () -> true);
		kiem("he chi dem: bi tu choi van vao so", dem.conGiu() && SuatTai.soThe() == 3, SuatTai.soThe());
		SuatTai.tra(dem);
		SuatTai.tra(w);

		var theoRaid = SuatTai.demBoss("tr", true, () -> true);
		var v2 = xin(VUC, "v2");
		kiem("boss raid goi khong chiem suat ngoai raid", theoRaid.conGiu() && v2 != null, SuatTai.soThe());
		SuatTai.tra(v2);
		var rieng = SuatTai.demBoss("rieng", false, () -> true);
		kiem("boss khong goi qua api thi chiem suat du dang co raid", xin(VUC, "v3") == null, SuatTai.soThe());
		SuatTai.tra(rieng);
		SuatTai.tra(theoRaid);
		SuatTai.tra(r);
		var khongRaid = SuatTai.demBoss("api", true, () -> true);
		kiem("boss goi qua api khi khong co raid thi chiem suat", xin(VUC, "v4") == null, SuatTai.soThe());
		SuatTai.tra(khongRaid);

		boolean[] song = {true};
		var chet = SuatTai.xin(VUC, "chet", () -> song[0]);
		nhip(10, 20);
		boolean conLai = chet != null && chet.conGiu();
		song[0] = false;
		nhip(10, 20);
		var sau = xin(RE, "sau");
		kiem("the cua hoat dong da chet duoc don, the dang song thi giu", conLai && !chet.conGiu() && sau != null, SuatTai.soThe());
		SuatTai.tra(sau);
	}

	/** Số để bớt tải phải thấy việc làm ở cuối nhịp, thứ mà số của game không tính. */
	private static void cuoiNhip(MinecraftServer s) {
		for (int i = 0; i < 100; i++) SuatTai.cuoi(0);
		long khong = SuatTai.nhipNs(s) - s.getAverageTickTimeNanos();
		for (int i = 0; i < 50; i++) SuatTai.cuoi(20_000_000);
		long nua = SuatTai.nhipNs(s) - s.getAverageTickTimeNanos();
		for (int i = 0; i < 100; i++) SuatTai.cuoi(20_000_000);
		long du = SuatTai.nhipNs(s) - s.getAverageTickTimeNanos();
		for (int i = 0; i < 100; i++) SuatTai.cuoi(0);
		kiem("viec o cuoi nhip duoc cong vao so do tai", khong == 0 && nua == 10_000_000 && du == 20_000_000, khong + " / " + nua + " / " + du);
	}

	/** Thẻ của đủ năm loại, giữ từ lúc còn nhẹ tải. */
	private static void nguong() {
		SuatTai.thuXoaDo();
		CongTac.dat("suattai", false);
		var the = List.of(xin(RAID, "R"), xin(TRAN_BOSS, "B"), xin(VUC, "V"), xin(RE, "E"), xin(DO_KIEP, "K"));
		CongTac.dat("suattai", true);
		double[] ms = {39.9, 40, 40.5, 42, 42.5, 44, 44.5, 100};
		String[] mong = {"11111", "11111", "11100", "11100", "11000", "11000", "10000", "10000"};
		for (int i = 0; i < ms.length; i++) {
			SuatTai.thuXoaDo();
			SuatTai.thuDien(ms[i]);
			nhip(ms[i], 1);
			String thay = chayDuoc(the);
			kiem("trung binh " + ms[i] + " ms: RAID BOSS VUC RE KIEP = " + mong[i], thay.equals(mong[i]), thay);
		}
		CongTac.dat("suattai", false);
		kiem("tat cong tac giua luc qua tai: khong ai nhuong", chayDuoc(the).equals("11111"), chayDuoc(the));
		CongTac.dat("suattai", true);

		SuatTai.thuXoaDo();
		SuatTai.thuDien(41);
		nhip(41, 1);
		SuatTai.thuDien(38.5);
		nhip(38.5, 300);
		kiem("xuong duoi nguong chua du 2 ms thi van nhuong", chayDuoc(the).equals("11100"), chayDuoc(the));
		SuatTai.thuDien(37.9);
		nhip(37.9, 99);
		kiem("duoi nguong 99 nhip thi chua chay lai", chayDuoc(the).equals("11100"), chayDuoc(the));
		SuatTai.thuDien(38.5);
		nhip(38.5, 1);
		SuatTai.thuDien(37.9);
		nhip(37.9, 99);
		kiem("bi ngat quang thi dem lai tu dau", chayDuoc(the).equals("11100"), chayDuoc(the));
		nhip(37.9, 1);
		kiem("du 100 nhip lien tuc thi chay lai", chayDuoc(the).equals("11111"), chayDuoc(the));
		the.forEach(SuatTai::tra);
		SuatTai.thuXoaDo();
		SuatTai.thuDien(43);
		nhip(43, 1);
		var moi = xin(VUC, "moi");
		kiem("dang nhuong thi khong mo moi loai do", SuatTai.soThe() == 0 && moi == null, SuatTai.thuTrangThai());
		SuatTai.tra(moi);
		SuatTai.thuXoaDo();
	}

	private static String chayDuoc(List<SuatTai.The> the) {
		StringBuilder b = new StringBuilder();
		for (var t : the) b.append(t != null && t.duocChay() ? '1' : '0');
		return b.toString();
	}

	private static void soDo() {
		SuatTai.thuXoaDo();
		for (int i = 200; i >= 1; i--) nhip(i, 1);
		kiem("trung binh va p95 cua day 1..200", Math.abs(SuatTai.trungBinhMs() - 100.5) < 1e-9 && SuatTai.p95Ms() == 190, SuatTai.trungBinhMs() + " / " + SuatTai.p95Ms());
		nhip(5, 200);
		kiem("cua so chi giu 200 nhip gan nhat", SuatTai.trungBinhMs() == 5 && SuatTai.p95Ms() == 5, SuatTai.trungBinhMs() + " / " + SuatTai.p95Ms());
		SuatTai.thuXoaDo();
		CongTac.dat("suattai", true);
		nhip(100, 199);
		var t = xin(VUC, "som");
		kiem("cua so chua day thi chua ai nhuong", t != null && t.duocChay(), "trung binh " + SuatTai.trungBinhMs() + " ms, " + SuatTai.thuTrangThai());
		SuatTai.tra(t);
		SuatTai.thuXoaDo();
	}

	private static void catDuoi() {
		SuatTai.thuXoaDo();
		CongTac.dat("suattai", false);
		var the = List.of(xin(RAID, "R"), xin(TRAN_BOSS, "B"), xin(VUC, "V"), xin(RE, "E"), xin(DO_KIEP, "K"));
		CongTac.dat("suattai", true);
		nhip(20, 199);
		nhip(4000, 1);
		kiem("199 nhip 20 ms va 1 nhip 4000 ms: khong ai nhuong", chayDuoc(the).equals("11111") && SuatTai.trungBinhCatMs() == 20, chayDuoc(the) + ", cat " + SuatTai.trungBinhCatMs() + ", tho " + SuatTai.trungBinhMs());
		// một nhịp 4000 ms thì trung bình thô mới 39,9; mười nhịp (đúng 5 %) mới là chỗ phải cắt đuôi mới đứng được
		SuatTai.thuXoaDo();
		nhip(4000, 10);
		nhip(20, 190);
		kiem("10 nhip 4000 ms (dung 5 %) van khong ai nhuong", chayDuoc(the).equals("11111"), chayDuoc(the) + ", cat " + SuatTai.trungBinhCatMs() + ", tho " + SuatTai.trungBinhMs());
		SuatTai.thuXoaDo();
		nhip(41, 200);
		kiem("200 nhip deu 41 ms: bac dau van nhuong", chayDuoc(the).equals("11100"), chayDuoc(the));
		the.forEach(SuatTai::tra);

		SuatTai.thuXoaDo();
		SuatTai.sanSang(1_000_000);
		SuatTai.nhip(100_000_000, 1_029_999);
		double trong = SuatTai.trungBinhMs();
		SuatTai.nhip(50_000_000, 1_030_000);
		kiem("nhip trong 30 giay dau khong vao cua so", trong == 0 && SuatTai.trungBinhMs() == 50, trong + " / " + SuatTai.trungBinhMs());
		SuatTai.sanSang(-30_000); // bỏ mốc chờ giả cho các câu sau
		SuatTai.thuXoaDo();
	}

	private static void cauHinh() throws IOException {
		Path f = Files.createTempFile("dq-tai", ".json");
		try {
			Files.writeString(f, "{\"toiDaHoatDongNang\":2,\"nguongVucMs\":20}");
			SuatTai.doc(f);
			var a = xin(RE, "1");
			var b = xin(RE, "2");
			var c = xin(RE, "3");
			SuatTai.thuDien(30);
			nhip(30, 1);
			kiem("cau hinh: tran 2 suat co hieu luc", a != null && b != null && c == null && a.duocChay(), SuatTai.thuTrangThai());
			SuatTai.tra(a);
			SuatTai.tra(b);
			var vuc = xin(VUC, "4");
			var re = xin(RE, "5");
			kiem("cau hinh: nguong Vuc 20 ms co hieu luc", vuc == null && re != null, SuatTai.thuTrangThai());
			SuatTai.tra(vuc);
			SuatTai.tra(re);
		} finally {
			Files.delete(f);
			SuatTai.doc(f); // tệp không còn: về mặc định
			SuatTai.thuXoaDo();
		}
	}

	/** Boss thật gọi qua RaidApi: canh chỗ nối ở SoTran. */
	private static void boss(MinecraftServer s) {
		ServerLevel w = s.overworld();
		w.getChunk(3, 0);
		int truoc = SuatTai.soThe();
		var b = dqboss.RaidApi.goi("moc_tinh", w, new Vec3(56.5, 200, 8.5), 1, 1, 1, "dqchung.thu");
		kiem("mo tran boss thi xin mot the", b != null && SuatTai.soThe() == truoc + 1 && xin(VUC, "khi-co-boss") == null, SuatTai.soThe());
		if (b == null) return;
		b.tan();
		kiem("tran boss tan thi tra the", SuatTai.soThe() == truoc, SuatTai.soThe());
	}

	private static void demMs() throws Exception {
		DemMs.ghiPhut();
		DemMs.thuBo("thu.");
		CongTac.dat("sodo", true);
		try (var ngoai = DemMs.do_("thu.do")) {
			try (var trong = DemMs.do_("thu.do")) {
				quay(3);
			}
			quay(3);
		}
		DemMs.do_("thu.chay", () -> quay(3));
		DemMs.thuCong("thu.cong", 6_000_000);
		DemMs.thuCong("thu.cong", 6_000_000);
		for (int i = 0; i < 3; i++) DemMs.nhip();
		DemMs.ghiPhut();
		var m = DemMs.bang();
		// kỳ này đúng 3 nhịp, trừ khi nhip() tự chốt kỳ giữa chừng (một lần mỗi phút)
		kiem("DemMs cong dung: 12 ms qua 3 nhip = 4 ms", m.getOrDefault("thu.cong", 0.0) == 4, m);
		double doMs = m.getOrDefault("thu.do", 0.0) * 3, chayMs = m.getOrDefault("thu.chay", 0.0) * 3;
		kiem("DemMs do bang try va Runnable, long cung ten khong tinh hai lan", doMs >= 5.9 && doMs < 9 && chayMs >= 2.9, doMs + " / " + chayMs);
		Dia.sau(SoDo::xa);
		CountDownLatch l = new CountDownLatch(1);
		Dia.sau(l::countDown);
		if (!l.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("luong dia ket");
		kiem("su kien ms co trong so do", SoDo.tep != null && Files.readAllLines(SoDo.tep).stream().anyMatch(x -> x.contains("\"su\":\"ms\"") && x.contains("\"thu.cong\":4.0")), SoDo.tep);
	}

	private static void quay(int ms) {
		long het = System.nanoTime() + ms * 1_000_000L;
		while (System.nanoTime() < het) Thread.onSpinWait();
	}
}
