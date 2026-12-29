package dqcuudao;

import com.mojang.authlib.GameProfile;
import dqchung.CongTac;
import dqchung.DungMay;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.TreoMay;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Tự kiểm lát Nền của Cửu Đạo, chỉ có trên server thử (cần Carpet): lệnh dq15-tukiem-cuudao-nen, kết quả ở log, dòng [Thu]. */
final class TuKiemCuuDaoNen {
	private static final Logger LOG = LoggerFactory.getLogger("dqcuudao");
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static final String TEN = "ThuDao1";
	private static final List<String> KHOA = List.of("cuudao", "cuudao.suc", "cuudao.kiep", "cuudao.chany");
	private static final Deque<Buoc> VIEC = new ArrayDeque<>();
	/** Các bước dọn: một bước hỏng thì bỏ phần còn lại và nhảy thẳng vào đây. */
	private static final List<Buoc> DON = new ArrayList<>();
	private static boolean dangDon;
	private static int dem, dat, hong;

	/** i là số tick từ lúc bước bắt đầu; true = xong bước. */
	private interface Buoc {
		boolean chay(int i) throws Exception;
	}

	private interface Viec {
		void chay() throws Exception;
	}

	private TuKiemCuuDaoNen() {}

	static void khoiDong() {
		if (!BAT) return;
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			while (!VIEC.isEmpty()) {
				Buoc b = VIEC.peek();
				try {
					if (!b.chay(dem++)) return;
					if (VIEC.peek() == b) VIEC.poll();
				} catch (Throwable e) {
					hong++;
					LOG.error("[Thu] HONG: nem loi {}", e.toString(), e);
					if (dangDon) VIEC.poll();
					else sangDon();
				}
				dem = 0;
			}
		});
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> d.register(Commands.literal("dq15-tukiem-cuudao-nen")
			.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS)).executes(c -> {
				if (c.getSource().getEntity() != null || !VIEC.isEmpty()) return 0;
				dat = 0;
				hong = 0;
				dem = 0;
				dangDon = false;
				DON.clear();
				hen(c.getSource().getServer());
				c.getSource().sendSuccess(() -> Component.literal("da hen, xem log [Thu]"), false);
				return 1;
			})));
	}

	private static void sangDon() {
		dangDon = true;
		VIEC.clear();
		VIEC.addAll(DON);
	}

	private static void kiem(String ten, boolean ok, Object thay) {
		if (ok) dat++;
		else hong++;
		LOG.info("[Thu] {} cuudao-nen: {} ({})", ok ? "DAT " : "HONG", ten, thay);
	}

	private static Buoc buoc(Viec v) {
		return i -> {
			v.chay();
			return true;
		};
	}

	private static void lam(Viec v) {
		VIEC.add(buoc(v));
	}

	private static void cho(int tick) {
		VIEC.add(i -> i >= tick);
	}

	private static Buoc doi(String ten, int toiDa, BooleanSupplier x) {
		return i -> {
			if (x.getAsBoolean()) return true;
			if (i < toiDa) return false;
			kiem("qua han " + toiDa + " tick: " + ten, false, i);
			if (!dangDon) sangDon();
			return true;
		};
	}

	private static void lenhMc(MinecraftServer s, String lenh) {
		s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), lenh);
	}

	private static Field truong(Class<?> lop, String ten) throws Exception {
		Field f = lop.getDeclaredField(ten);
		f.setAccessible(true);
		return f;
	}

	/** Đặt số phút chơi: trường "phut" ở gốc cây hồ sơ, không có hàm ghi công khai. */
	@SuppressWarnings("unchecked")
	private static void datPhut(ServerPlayer p, long phut) throws Exception {
		var loai = (net.fabricmc.fabric.api.attachment.v1.AttachmentType<net.minecraft.nbt.CompoundTag>) truong(HoSo.class, "LOAI").get(null);
		var target = (net.fabricmc.fabric.api.attachment.v1.AttachmentTarget) p;
		var cu = target.getAttached(loai);
		var cay = cu == null ? new net.minecraft.nbt.CompoundTag() : cu.copy();
		cay.putLong("phut", phut);
		target.setAttached(loai, cay);
	}

	/** Bù giờ đọc thống kê cũ: xoá để lần chạy sau trên cùng thế giới vẫn đo như lần đầu. */
	@SuppressWarnings("unchecked")
	static void xoaThongKe(ServerPlayer p) throws Exception {
		((Map<Object, Object>) truong(net.minecraft.stats.StatsCounter.class, "stats").get(p.getStats())).clear();
	}

	/** Cây hồ sơ dạng chữ, đọc mà không tạo gì. */
	private static String hoSo(ServerPlayer p) throws Exception {
		Object c = ((AttachmentTarget) p).getAttached((AttachmentType<?>) truong(HoSo.class, "LOAI").get(null));
		return c == null ? "" : c.toString();
	}

	private static boolean gan(double a, double b) {
		return Math.abs(a - b) <= 0.5;
	}

	private static void daoDa(ServerPlayer p) {
		for (int i = 0; i < 50; i++) p.awardStat(Stats.BLOCK_MINED.get(Blocks.STONE), 1);
	}

	/** Đặt lại mọi trạng thái RAM và biến tráo trước một câu kiểm điểm. */
	private static void sach(ServerPlayer p) {
		TuVi.xa(p);
		DoTuoi.xoaHet();
		TuVi.docLaiBatKip(p.getUUID());
		TuVi.batKipThu = 1.0;
		TuVi.nhanThu = 1.0;
		CauHinh.tranPhutDao = 1_000_000;
		CauHinh.tranPhutTong = 1_000_000;
	}

	private static double cong(ServerPlayer p, Dao d, String loai, double goc) {
		return TuVi.cong(p, d, loai, goc, false);
	}

	private static void hen(MinecraftServer s) {
		ServerLevel w = s.overworld();
		BlockPos sinh = w.getRespawnData().pos();
		BlockPos san = new BlockPos(sinh.getX() + 24, 200, sinh.getZ() + 8);
		Supplier<ServerPlayer> ai = () -> s.getPlayerList().getPlayerByName(TEN);
		boolean[] cu = new boolean[4];
		UUID[] id = new UUID[1];
		double[] luu = new double[1];
		var spawn = "player " + TEN + " spawn at " + (san.getX() + 0.5) + " " + (san.getY() + 1) + " " + (san.getZ() + 0.5) + " facing 0 0 in minecraft:overworld in survival";

		DON.add(buoc(() -> {
			TuVi.batKipThu = null;
			TuVi.nhanThu = null;
			DoTuoi.nhipThu = null;
			DoTuoi.xoaHet();
			CauHinh.doc(DqCuuDao.tepCauHinh());
			DungMay.dat(Set.of(), Set.of());
			CongTac.dat("cuudao", true); // khoá con chỉ ghi đúng nghĩa khi khoá cha bật
			for (int i = 1; i < 4; i++) CongTac.dat(KHOA.get(i), cu[i]);
			CongTac.dat("cuudao", cu[0]);
			ServerPlayer p = ai.get();
			if (p == null) return;
			id[0] = p.getUUID();
			TreoMay.ep(id[0], null);
			Guc.ep(p, false);
			TuVi.quen(id[0]);
			((AttachmentTarget) p).removeAttached((AttachmentType<?>) truong(HoSo.class, "LOAI").get(null));
			xoaThongKe(p);
			lenhMc(s, "player " + TEN + " kill");
		}));
		DON.add(doi("nguoi gia ra", 200, () -> ai.get() == null));
		DON.add(buoc(() -> {
			if (id[0] != null) {
				((Map<?, ?>) truong(HoSo.class, "BANG").get(null)).remove(id[0]);
				Files.deleteIfExists(s.getWorldPath(LevelResource.ROOT).resolve("quantri/ho-so/ban-sao/" + id[0] + ".json"));
			}
			for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) w.setBlock(san.offset(x, 0, z), Blocks.AIR.defaultBlockState(), 18);
			LOG.info("[Thu] TONG: {} dat, {} hong", dat, hong);
		}));

		lam(() -> {
			cu[0] = CongTac.bat("cuudao");
			CongTac.dat("cuudao", true);
			for (int i = 1; i < 4; i++) cu[i] = CongTac.bat(KHOA.get(i));

			Method macDinh = CongTac.class.getDeclaredMethod("macDinh", String.class);
			macDinh.setAccessible(true);
			boolean tat = true;
			for (String k : KHOA) tat &= !(boolean) macDinh.invoke(null, k);
			kiem("bon khoa tat san", tat && ((List<?>) truong(CongTac.class, "KHOA").get(null)).containsAll(KHOA), KHOA);
			for (String k : KHOA) CongTac.dat(k, true);
			boolean truoc = KHOA.stream().allMatch(CongTac::bat);
			CongTac.dat("cuudao", false);
			boolean sau = KHOA.stream().noneMatch(CongTac::bat);
			kiem("tat cha thi ba khoa con tat theo", truoc && sau, truoc + " " + sau);

			for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) w.setBlock(san.offset(x, 0, z), Blocks.STONE.defaultBlockState(), 18);
			lenhMc(s, spawn);
		});
		VIEC.add(doi("nguoi gia vao", 400, () -> ai.get() != null));
		cho(20);
		lam(() -> {
			ServerPlayer p = ai.get();
			id[0] = p.getUUID();
			TreoMay.ep(id[0], false);
			p.setGameMode(GameType.SURVIVAL);
			daoDa(p);
		});
		cho(60);
		lam(() -> {
			ServerPlayer p = ai.get();
			kiem("he tat: khong co khoa cuudao trong ho so", !hoSo(p).contains("cuudao"), hoSo(p));
			CongTac.dat("cuudao", true);
		});
		cho(40);
		lam(() -> {
			ServerPlayer p = ai.get();
			daoDa(p);
			double v = cong(p, Dao.KHAISON, "thu", 5);
			kiem("chua khai mo: cong ra 0", v == 0 && !TuVi.daMo(p), v);
		});
		cho(60);
		lam(() -> {
			ServerPlayer p = ai.get();
			kiem("he bat, chua khai mo: khong co khoa cuudao", !hoSo(p).contains("cuudao"), hoSo(p));
			kiem("chua du 30 phut: chua moi khai mo", !DqCuuDao.DA_MOI.contains(id[0]), HoSo.phut(p));
			luu[0] = DqCuuDao.soMoi;
			datPhut(p, 30);
		});
		cho(40);
		lam(() -> {
			ServerPlayer p = ai.get();
			kiem("du 30 phut: gui dung mot dong moi, khong ghi khoa cuudao", DqCuuDao.DA_MOI.contains(id[0]) && DqCuuDao.soMoi == luu[0] + 1 && !hoSo(p).contains("cuudao"),
				(DqCuuDao.soMoi - luu[0]) + " " + hoSo(p));

			xoaThongKe(p);
			boolean mot = TuVi.khaiMo(p);
			long mo = HoSo.docSo(p, TuVi.KHOA_MO);
			double diem = TuVi.tong(p);
			boolean hai = TuVi.khaiMo(p);
			kiem("khai mo mot lan", mot && mo >= 1 && !hai && TuVi.tong(p) == diem && HoSo.docSo(p, TuVi.KHOA_MO) == mo, mot + " " + mo + " " + hai);

			double[][] ca = {{249.9, 4}, {250, 5}, {999, 9}, {1000, 10}, {4000, 20}, {9000, 30}, {50_000, 30}};
			boolean dung = true;
			for (double[] c : ca) dung &= Dao.cap(c[0]) == (int) c[1];
			kiem("cap tu diem", dung, dung);

			sach(p);
			double tong = 0;
			for (int i = 0; i < 600; i++) tong += cong(p, Dao.DIENVIEN, "tuoi", 1);
			kiem("do tuoi 250 du, 250 nua, 100 con 20 %", gan(tong, 395), tong);

			sach(p);
			cong(p, Dao.DIENVIEN, "nghi", 200);
			for (int i = 0; i < 10; i++) {
				cong(p, Dao.DIENVIEN, "lam", 1);
				DoTuoi.phut(p, false, CauHinh.hoiLua);
			}
			double nghi = DoTuoi.doMet(id[0], Dao.DIENVIEN, "nghi"), lamViec = DoTuoi.doMet(id[0], Dao.DIENVIEN, "lam");
			// phút đầu "nghi" vừa được làm nên chưa hồi
			DoTuoi.phut(p, false, CauHinh.hoiLua);
			cong(p, Dao.DIENVIEN, "lam", 1);
			double truocHoi = DoTuoi.doMet(id[0], Dao.DIENVIEN, "nghi");
			for (int i = 0; i < 10; i++) {
				DoTuoi.phut(p, false, CauHinh.hoiLua);
				cong(p, Dao.DIENVIEN, "lam", 1);
			}
			double giam = truocHoi - DoTuoi.doMet(id[0], Dao.DIENVIEN, "nghi");
			kiem("hoi: 10 phut giam 100, loai dang lam khong giam", giam == 100 && lamViec == 10 && DoTuoi.doMet(id[0], Dao.DIENVIEN, "lam") == 21,
				nghi + " " + giam + " " + lamViec);

			sach(p);
			CauHinh.tranPhutDao = 40;
			CauHinh.tranPhutTong = 60;
			long[] nhip = {0};
			DoTuoi.nhipThu = () -> nhip[0];
			double a = 0, b = 0;
			for (int i = 0; i < 100; i++) a += cong(p, Dao.KHAISON, "tran", 1);
			for (int i = 0; i < 100; i++) b += cong(p, Dao.SATPHAT, "tran", 1);
			double mien = TuVi.cong(p, Dao.KHAISON, "tran", 10, true);
			nhip[0] = 1200;
			double c = cong(p, Dao.KHAISON, "tran", 1);
			DoTuoi.nhipThu = null;
			kiem("tran phut: 40 moi Dao, 60 tong, mien tran qua, phut sau cong lai", a == 40 && b == 20 && mien == 10 && c == 1, a + " " + b + " " + mien + " " + c);

			sach(p);
			TreoMay.ep(id[0], true);
			double treo = cong(p, Dao.KHAISON, "chan", 5);
			TreoMay.ep(id[0], false);
			p.setGameMode(GameType.CREATIVE);
			double sangTao = cong(p, Dao.KHAISON, "chan", 5);
			p.setGameMode(GameType.SPECTATOR);
			double khanGia = cong(p, Dao.KHAISON, "chan", 5);
			p.setGameMode(GameType.SURVIVAL);
			kiem("treo may, sang tao, khan gia cong 0", treo == 0 && sangTao == 0 && khanGia == 0, treo + " " + sangTao + " " + khanGia);
			if (Guc.ep(p, true)) {
				double guc = cong(p, Dao.KHAISON, "chan", 5);
				kiem("dang guc cong 0", guc == 0 && Guc.ep(p, false), guc);
			} else LOG.info("[Thu] bo qua cuudao-nen: khong danh guc duoc (thieu mod)");

			sach(p);
			DungMay.dat(Set.of(p), Set.of());
			double mayIt = cong(p, Dao.KHAISON, "may", 10), long_ = TuVi.congQuai(p, "may", 10, true);
			DungMay.dat(Set.of(), Set.of());
			kiem("dung may 10 con 2; them quai long van 2", mayIt == 2 && long_ == 2, mayIt + " " + long_);

			DauViTri.Cho c1 = new DauViTri.Cho("thu", 1), c2 = new DauViTri.Cho("thu", 2), c3 = new DauViTri.Cho("thu", 3);
			DauViTri.xoaNho();
			boolean lan1 = DauViTri.dat(c1), lan2 = DauViTri.dat(c1);
			DauViTri.pha(c2);
			boolean sauPha = DauViTri.dat(c2);
			kiem("dau o: o moi tinh, o da dat hay da pha thi khong", lan1 && !lan2 && !sauPha && DauViTri.daDat(c1) && !DauViTri.daDat(c3),
				lan1 + " " + lan2 + " " + sauPha);
			int tran = DauViTri.tranBen;
			kiem("so vi tri da doc luc server khoi dong", DauViTri.daDoc(), DauViTri.soBen());
			DauViTri.ghi();
			DauViTri.xoaHet(); // chưa đọc tệp nên ghi() không đụng sổ thật
			DauViTri.tranBen = 2;
			DauViTri.datBen(c1);
			DauViTri.datBen(c2);
			boolean day = !DauViTri.sach(c3);
			DauViTri.datBen(c3);
			kiem("so ben day: ngung cho diem, khong quen dau cu", day && DauViTri.ben(c1) && DauViTri.ben(c2) && !DauViTri.ben(c3), day);
			DauViTri.tranBen = tran;
			DauViTri.napLai(p.level());

			sach(p);
			TuVi.batKipThu = 2.0;
			TuVi.nhanThu = 1.25;
			double tich = cong(p, Dao.PHUKHI, "tich", 4);
			kiem("tich he so kep 2", tich == 8, tich);

			sach(p);
			long dauMo = HoSo.docSo(p, TuVi.KHOA_MO);
			double truocXa = HoSo.docThuc(p, TuVi.KHOA_DIEM + Dao.NGUAN.ma);
			cong(p, Dao.NGUAN, "dem", 3);
			HoSo.ghiSo(p, TuVi.KHOA_MO, 0); // như vừa bị nhập đè, chưa tới nhịp giây
			TuVi.xa(p);
			double sau = HoSo.docThuc(p, TuVi.KHOA_DIEM + Dao.NGUAN.ma);
			HoSo.ghiSo(p, TuVi.KHOA_MO, dauMo);
			kiem("xa vao ho so chua khai mo: khong ghi", sau == truocXa, truocXa + " " + sau);

			sach(p);
			cong(p, Dao.NGUAN, "dem", 7);
			luu[0] = TuVi.diem(p, Dao.NGUAN);
			lenhMc(s, "player " + TEN + " kill");
		});
		VIEC.add(doi("nguoi gia ra giua bai", 200, () -> ai.get() == null));
		cho(20);
		lam(() -> lenhMc(s, spawn));
		VIEC.add(doi("nguoi gia vao lai", 400, () -> ai.get() != null));
		cho(40);
		lam(() -> {
			ServerPlayer p = ai.get();
			TreoMay.ep(id[0], false);
			kiem("thoat ngay sau khi cong: vao lai diem con nguyen", luu[0] >= 7 && TuVi.diem(p, Dao.NGUAN) == luu[0], luu[0] + " " + TuVi.diem(p, Dao.NGUAN));

			cauHinhHong();

			Map<String, Boolean> moc = DqCuuDao.daAp();
			kiem("lop dich cua moi moc deu nhan phuong thuc (moc chay that do o bai nguon va chan y)", moc.size() >= 9 && !moc.containsValue(false), moc);

			// saveAll ghi tệp người chơi: điểm đang đệm phải vào hồ sơ trước đó
			cong(p, Dao.NGUAN, "luu", 3);
			double dem = TuVi.diem(p, Dao.NGUAN), truocLuu = HoSo.docThuc(p, TuVi.KHOA_DIEM + Dao.NGUAN.ma);
			s.getPlayerList().saveAll();
			double sauLuu = HoSo.docThuc(p, TuVi.KHOA_DIEM + Dao.NGUAN.ma);
			kiem("luu nguoi choi: diem dang dem da vao ho so", truocLuu < dem && sauLuu == dem && NgheViec.DA_CHAY.contains("luu"), truocLuu + " " + dem + " " + sauLuu);
		});
		lam(() -> {
			ServerPlayer p = ai.get();
			long batNs = Long.MAX_VALUE, tatNs = Long.MAX_VALUE;
			boolean cuBat = NgheStat.dangBat;
			var thu = Stats.CUSTOM.get(Stats.PLAY_TIME);
			for (int lan = 0; lan < 6; lan++) {
				NgheStat.dangBat = lan % 2 == 0;
				long t = System.nanoTime();
				for (int i = 0; i < 200_000; i++) p.awardStat(thu, 1);
				t = System.nanoTime() - t;
				if (lan % 2 == 0) batNs = Math.min(batNs, t);
				else tatNs = Math.min(tatNs, t);
			}
			NgheStat.dangBat = cuBat;
			double chenh = (batNs - tatNs) / 1e6;
			kiem("200000 awardStat bat so voi tat chenh duoi 40 ms", chenh < 40, "bat " + batNs / 1e6 + " ms, tat " + tatNs / 1e6 + " ms");
		});
		lam(TuKiemCuuDaoNen::sangDon);
	}

	private static void cauHinhHong() throws IOException {
		Path tam = Files.createTempDirectory("dq-cuudao");
		Path tep = tam.resolve("dq-cuudao.json");
		try {
			Files.writeString(tep, "{\"tranPhutDao\":\"nhieu\",\"tranPhutTong\":-5,\"heSoMay\":0.5,\"diem\":{\"khaison\":{\"than\":-1,\"sat\":7}},\"canhGioi\":[]}");
			CauHinh.doc(tep);
			boolean rieng = CauHinh.tranPhutDao == 40 && CauHinh.tranPhutTong == 60 && CauHinh.heSoMay == 0.5 && CauHinh.diem(Dao.KHAISON, "than") == 1
				&& CauHinh.diem(Dao.KHAISON, "sat") == 7 && CauHinh.canhGioi.size() == 3;
			Files.writeString(tep, "{\"tuoi\":{\"nguong\":");
			CauHinh.doc(tep);
			boolean cut = CauHinh.nguong == 250 && CauHinh.heSoMay == 0.2 && CauHinh.quangThem.size() == 15;
			kiem("cau hinh hong ra mac dinh", rieng && cut, rieng + " " + cut);
		} finally {
			Files.deleteIfExists(tep);
			Files.delete(tam);
			CauHinh.doc(DqCuuDao.tepCauHinh());
		}
	}
}
