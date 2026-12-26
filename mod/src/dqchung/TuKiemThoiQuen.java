package dqchung;

import static dqchung.ThoiQuen.DANH_DAU;
import static dqchung.ThoiQuen.DOI_HINH;
import static dqchung.ThoiQuen.GUC_DAU;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Tự kiểm ThoiQuen, chỉ có trên server thử: lệnh dq15-tukiem-thoiquen, kết quả ở log, dòng [Thu]. */
final class TuKiemThoiQuen {
	private static final Logger LOG = LoggerFactory.getLogger("dqchung");
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static int dat;
	private static int hong;

	private TuKiemThoiQuen() {}

	static void khoiDong() {
		if (!BAT) return;
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> d.register(Commands.literal("dq15-tukiem-thoiquen")
			.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS)).executes(c -> {
				if (c.getSource().getEntity() != null) return 0;
				chay();
				c.getSource().sendSuccess(() -> Component.literal("xong, xem log [Thu]"), false);
				return 1;
			})));
	}

	private static void kiem(String ten, boolean ok, Object thay) {
		if (ok) dat++;
		else hong++;
		LOG.info("[Thu] {} thoiquen: {} ({})", ok ? "DAT " : "HONG", ten, thay);
	}

	private static void chay() {
		dat = 0;
		hong = 0;
		boolean cu = CongTac.bat("thoiquen");
		Runnable traLai = ThoiQuen.thuBatDau();
		try {
			CongTac.dat("thoiquen", true);
			nguong();
			xacSuat();
			quen();
			theoTran();
			dia();
			khoaVaTran();
		} catch (Exception e) {
			hong++;
			LOG.error("[Thu] HONG: nem loi", e);
		} finally {
			traLai.run();
			CongTac.dat("thoiquen", cu);
		}
		LOG.info("[Thu] TONG: {} dat, {} hong", dat, hong);
	}

	private static UUID mau(int trai, int phai) {
		UUID u = UUID.randomUUID();
		for (int i = 0; i < trai; i++) ThoiQuen.ghi(u, "huong_ne", "trai");
		for (int i = 0; i < phai; i++) ThoiQuen.ghi(u, "huong_ne", "phai");
		return u;
	}

	private static boolean thuoc(UUID u) {
		return ThoiQuen.thuoc(u, "huong_ne").isPresent();
	}

	private static void nguong() {
		UUID a = mau(11, 0), b = mau(12, 0), c = mau(59, 41), d = mau(60, 40);
		kiem("11 mau chua thuoc, 12 mau thi thuoc", !thuoc(a) && thuoc(b), ThoiQuen.soMau(a, "huong_ne") + " / " + ThoiQuen.soMau(b, "huong_ne"));
		kiem("59 % chua thuoc, 60 % thi thuoc", !thuoc(c) && thuoc(d), thuoc(c) + " / " + thuoc(d));
	}

	private static void xacSuat() {
		int[] so = {12, 13, 30, 60};
		double[][] mong = {{0.4, 0.4}, {0.41, 0.41}, {0.58, 0.58}, {0.6, 0.7}};
		for (int i = 0; i < so.length; i++) {
			UUID u = mau(so[i], 0);
			double p6 = ThoiQuen.xacSuat(u, "huong_ne", 0.6), p9 = ThoiQuen.xacSuat(u, "huong_ne", 0.9);
			kiem("xac suat o " + so[i] + " mau, tran 0.6 va tran chung 0.7", Math.abs(p6 - mong[i][0]) < 1e-9 && Math.abs(p9 - mong[i][1]) < 1e-9, p6 + " / " + p9);
		}
		UUID u = mau(30, 0);
		RandomSource r = RandomSource.create(12345);
		int trung = 0;
		for (int i = 0; i < 10_000; i++) if (ThoiQuen.doan(r, u, "huong_ne", 0.7).isPresent()) trung++;
		kiem("doan 10000 luot lech khong qua 2 diem so voi 58 %", Math.abs(trung / 10_000.0 - 0.58) <= 0.02, trung);
	}

	/** Một trận trống cho u: chỉ để tăng tuổi. */
	private static void tran(UUID u, int n) {
		for (int i = 0; i < n; i++) ThoiQuen.ghiTran(List.of(u), null, null);
	}

	private static void quen() {
		UUID u = mau(12, 0);
		tran(u, 2);
		double hai = ThoiQuen.soMau(u, "huong_ne");
		tran(u, 1);
		double ba = ThoiQuen.soMau(u, "huong_ne");
		tran(u, 8);
		double muoiMot = ThoiQuen.soMau(u, "huong_ne");
		tran(u, 1);
		double muoiHai = ThoiQuen.soMau(u, "huong_ne");
		kiem("quen: sau 3 tran con nua, sau 12 tran mat", hai == 12 && ba == 6 && muoiMot == 1.5 && muoiHai == 0, hai + " " + ba + " " + muoiMot + " " + muoiHai);
	}

	private static void theoTran() {
		UUID u = UUID.randomUUID();
		ThoiQuen.ghiTran(List.of(u), u, u);
		ThoiQuen.ghiTran(List.of(u), u, null);
		boolean hai = ThoiQuen.thuoc(u, GUC_DAU).isEmpty();
		ThoiQuen.ghiTran(List.of(u), null, null);
		kiem("theo tran: duoi 3 tran chua thuoc, 2/3 thi thuoc", hai && ThoiQuen.thuoc(u, GUC_DAU).isPresent() && ThoiQuen.thuoc(u, DANH_DAU).isEmpty(), ThoiQuen.soMau(u, GUC_DAU));
		kiem("theo tran: 40 % o tran thu 3", Math.abs(ThoiQuen.xacSuat(u, GUC_DAU, 0.7) - 0.4) < 1e-9, ThoiQuen.xacSuat(u, GUC_DAU, 0.7));
	}

	private static void dia() throws Exception {
		Path goc = Files.createTempDirectory("dq-thoiquen");
		Path f = goc.resolve("thuocbai.json"), hongTep = goc.resolve("thuocbai.json.hong");
		try {
			ThoiQuen.mo(f);
			UUID u = UUID.randomUUID();
			CongTac.dat("thoiquen", false);
			ThoiQuen.ghi(u, "huong_ne", "trai");
			ThoiQuen.ghiNhom(DOI_HINH, "chum");
			ThoiQuen.ghiTran(List.of(u), u, u);
			ThoiQuen.luu();
			choDia();
			kiem("cong tac tat: khong ghi, khong co tep", ThoiQuen.soNguoi() == 0 && ThoiQuen.soMau(u, DOI_HINH) == 0 && !Files.exists(f), ThoiQuen.soNguoi());
			CongTac.dat("thoiquen", true);
			for (int i = 0; i < 12; i++) {
				ThoiQuen.ghi(u, "huong_ne", "trai");
				ThoiQuen.ghiNhom(DOI_HINH, "tan");
			}
			ThoiQuen.ghiTran(List.of(u), u, null);
			choDia();
			ThoiQuen.mo(f);
			kiem("ghi xuong dia roi doc lai con du", thuoc(u) && ThoiQuen.thuoc(u, DOI_HINH).orElse("").equals("tan") && ThoiQuen.soMau(u, GUC_DAU) == 1, ThoiQuen.soMau(u, "huong_ne"));
			CongTac.dat("thoiquen", false);
			kiem("cong tac tat: doan tra khong biet", !thuoc(u) && ThoiQuen.xacSuat(u, "huong_ne", 0.7) == 0 && ThoiQuen.doan(RandomSource.create(1), u, "huong_ne", 0.7).isEmpty(), "");
			CongTac.dat("thoiquen", true);
			Files.writeString(f, "{hong");
			ThoiQuen.mo(f);
			kiem("tep hong: cat sang .hong, bat dau trong", ThoiQuen.soNguoi() == 0 && Files.exists(hongTep) && !Files.exists(f), ThoiQuen.soNguoi());
		} finally {
			choDia();
			ThoiQuen.tep = null;
			Files.deleteIfExists(f);
			Files.deleteIfExists(hongTep);
			Files.delete(goc);
		}
	}

	private static void choDia() throws IOException {
		CountDownLatch l = new CountDownLatch(1);
		Dia.sau(l::countDown);
		try {
			if (!l.await(10, TimeUnit.SECONDS)) throw new IOException("luong dia ket");
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IOException(e);
		}
	}

	private static boolean tuChoi(Runnable r) {
		try {
			r.run();
			return false;
		} catch (IllegalArgumentException e) {
			return true;
		}
	}

	private static void khoaVaTran() {
		UUID u = UUID.randomUUID();
		kiem("khoa sai bi tu choi", tuChoi(() -> ThoiQuen.ghi(u, "Huong", "trai")) && tuChoi(() -> ThoiQuen.ghi(u, "huong_ne", "a b"))
			&& tuChoi(() -> ThoiQuen.ghi(u, "huong_ne", "x".repeat(25))) && tuChoi(() -> ThoiQuen.ghi(u, GUC_DAU, "co"))
			&& tuChoi(() -> ThoiQuen.ghi(u, DOI_HINH, "chum")) && tuChoi(() -> ThoiQuen.ghiNhom("huong_ne", "trai")), "");
		UUID dau = mau(1, 0);
		for (int i = 0; i < ThoiQuen.TOI_DA_NGUOI; i++) mau(1, 0);
		kiem("tran 200 nguoi, bo nguoi lau nhat khong gap", ThoiQuen.soNguoi() == ThoiQuen.TOI_DA_NGUOI && !ThoiQuen.coNguoi(dau), ThoiQuen.soNguoi());
	}
}
