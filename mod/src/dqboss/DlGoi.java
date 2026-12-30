package dqboss;

import com.google.gson.JsonObject;
import dq2nen.Bat;
import dq2nen.Chu;
import dq2nen.Goi2;
import dq2nen.Kho2;
import dq2nen.Khoi2;
import dq2nen.Lenh2;
import dq2nen.Nhip2;
import dq2nen.Noi;
import dq2nen.loi.Json2;
import dq2raid.MoRaid;
import dq2vai.VaiThuongKy;
import dqchung.Guc;
import dqchung.SuatTai;
import dqchung.TreoMay;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Cửa gọi boss dữ liệu (Noi.boss). Trận chạy bằng Tran như boss cũ, gọi theo lối không quà; lớp này chỉ giữ sổ: còn đánh không,
 * ai có mặt, kết thúc thì báo người gọi đúng một lần và (khi boss bị hạ) giao phần thưởng cho DlThuong.
 */
final class DlGoi implements Goi2 {
	static final String THE = "dq2.boss";
	/** Mỗi chừng này tick xem lại các trận một lượt. */
	private static final int NHIP = 10;
	/** Gây từ phần này của máu tối đa trở lên là đủ công. */
	private static final double PHAN_CONG = 0.05;
	/** Người ở quá bán kính sân chừng này khối vẫn coi là chưa bỏ trận. */
	private static final int DEM_NGOAI = 24;

	private static final class Phien {
		final String ma;
		final ServerLevel w;
		final Vec3 cho;
		final @Nullable UUID raid;
		final Noi.KhiXong khi;
		final RaidApi.Boss boss;
		final int banKinh;
		final CoMat coMat = new CoMat();
		int vang;
		float mauToiDa;
		boolean xong;

		Phien(String ma, ServerLevel w, Vec3 cho, @Nullable UUID raid, Noi.KhiXong khi, RaidApi.Boss boss, int banKinh) {
			this.ma = ma;
			this.w = w;
			this.cho = cho;
			this.raid = raid;
			this.khi = khi;
			this.boss = boss;
			this.banKinh = banKinh;
			this.mauToiDa = boss.mauToiDa();
		}
	}

	/** Số lượt xem mà từng người có mặt trong sân, và tổng số lượt có người trong sân. */
	static final class CoMat {
		final Map<UUID, Integer> lan = new HashMap<>();
		int luot;
		private double gopTruoc;

		/** tongGop tụt xuống nghĩa là boss đã hồi đầy máu và xoá sổ góp sức: trận mới, có mặt cũng đếm lại. */
		void them(Collection<UUID> trongSan, double tongGop) {
			if (tongGop < gopTruoc) {
				lan.clear();
				luot = 0;
			}
			gopTruoc = tongGop;
			if (trongSan.isEmpty()) return;
			luot++;
			for (UUID u : trongSan) lan.merge(u, 1, Integer::sum);
		}
	}

	private static final List<Phien> DANG = new ArrayList<>();
	/** Mã trận raid đang chạy, null khi không có. Bên khác gọi boss cũng đưa một mã riêng, chỉ mã này mới là trùm của raid. */
	private static @Nullable UUID raidDang;

	/** Nghe raid mở và dọn trận để biết mã của nó. */
	static final class NgheRaid implements MoRaid.Nghe {
		@Override
		public void batDau(MoRaid.Tran t) {
			raidDang = t.id();
		}

		@Override
		public void don(MoRaid.Tran t) {
			if (t.id().equals(raidDang)) raidDang = null;
		}
	}

	@Override
	public void dangKy() {
		Noi.boss = new Noi.GoiBoss() {
			@Override
			public boolean goi(String ma, ServerLevel w, Vec3 cho, double heMau, double heSatThuong, @Nullable UUID raid, Noi.KhiXong khi) {
				return thuGoi(ma, w, cho, heMau, heSatThuong, raid, khi).isEmpty();
			}

			@Override
			public void tan(UUID raid) {
				tanRaid(raid);
			}
		};
		VaiThuongKy.NGAT = (p, boss) -> ngat(boss);
		Nhip2.moi(NHIP, DlGoi::nhip);
		Lenh2.dang("boss", DlGoi::lenh);
		DlThuong.dangKy();
		MoRaid.NGHE.add(new NgheRaid());
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			DANG.clear();
			raidDang = null;
		});
	}

	/** Cắt chiêu đang ra của con boss này, trả true khi đã cắt. Không phải boss của một trận đang chạy thì không có gì để cắt. */
	static boolean ngat(LivingEntity boss) {
		for (Tran t : SoTran.dang.values()) if (t.boss == boss) return t.ngatChieu();
		return false;
	}

	// ---------- Gọi ----------
	/** Mã này là của trận raid đang chạy, không phải mã riêng của thử lửa hay một cơ chế. */
	static boolean cuaRaid(@Nullable UUID ma) {
		return ma != null && ma.equals(raidDang);
	}

	/** Mở trận; trả chuỗi rỗng khi được, không thì câu giải thích vì sao. */
	private static String thuGoi(String ma, ServerLevel w, Vec3 cho, double heMau, double heSt, @Nullable UUID raid, Noi.KhiXong khi) {
		if (ma == null || w == null || cho == null || khi == null) return "Thiếu thông tin để gọi boss.";
		if (!Bat.co("nd.boss")) return "Công tắc nd.boss đang tắt.";
		try {
			JsonObject tep = Kho2.mot("boss", ma);
			LoaiBoss loai = LoaiBoss.theoMa(ma);
			if (tep == null || loai == null || !RaidApi.maDuLieu().contains(ma)) return "Không có boss dữ liệu nào đang bật mang mã " + ma + ".";
			if (RaidApi.coTranGan(w, cho)) return "Gần đây đang có trận boss khác.";
			// trùm của raid đang chạy đi theo suất của raid; còn lại phải xin được suất. Trả ngay vì trận tự giữ thẻ của nó khi vào sổ.
			boolean trum = cuaRaid(raid);
			if (!trum) {
				// lối RaidApi không tự giới hạn số trận, công tắc suattai tắt thì SuatTai cũng không chặn
				long rieng = DANG.stream().filter(t -> !cuaRaid(t.raid)).count();
				if (rieng >= CauHinh.toiDaTran) return "Đang có " + rieng + " trận boss rồi, hạ bớt một trận đã.";
				SuatTai.The the = SuatTai.xin(SuatTai.Loai.TRAN_BOSS, THE + " " + ma, () -> true);
				if (the == null) return "Máy chủ đang bận việc nặng khác, đợi một lát rồi gọi lại.";
				SuatTai.tra(the);
			}
			RaidApi.Boss boss = RaidApi.goiKhongQua(ma, w, cho, he(heMau), he(heSt), 1, THE);
			if (boss == null) return "Boss không hiện ra được ở chỗ này (kiểm tra độ khó có đang Yên bình không).";
			// đang có raid thì SoTran ghi mọi trận gọi qua RaidApi là trong raid, trận riêng phải tự chiếm suất của mình
			Mob than = boss.than();
			Tran tran = than == null ? null : SoTran.cua(than.getUUID());
			if (tran != null) {
				if (!trum) tran.suatRieng();
				tran.khongRoi = raid != null;
			}
			DANG.add(new Phien(ma, w, cho, raid, khi, boss, CauHinh.cua(loai).banKinhSan()));
			return "";
		} catch (RuntimeException | LinkageError e) {
			Khoi2.LOG.error("[2.0] goi boss {} bi loi", ma, e);
			return "Gọi boss bị lỗi, xem nhật ký máy chủ.";
		}
	}

	/** Hệ số người gọi đưa vào: số hỏng hoặc không dương thì coi là 1. */
	static double he(double v) {
		return v > 0 && Double.isFinite(v) ? v : 1;
	}

	private static void tanRaid(UUID raid) {
		if (raid == null) return;
		for (Phien t : List.copyOf(DANG)) if (raid.equals(t.raid)) huy(t);
	}

	/** Cho boss biến mất rồi khép sổ. Boss đã bị hạ ngay trước đó thì vẫn tính là hạ được. */
	private static void huy(Phien t) {
		try {
			t.boss.tan();
		} catch (RuntimeException | LinkageError e) {
			Khoi2.LOG.error("[2.0] tan boss {} bi loi", t.ma, e);
		}
		ket(t, t.boss.biHa());
	}

	// ---------- Theo dõi ----------
	private static void nhip(MinecraftServer s) {
		if (DANG.isEmpty()) return;
		for (Phien t : List.copyOf(DANG)) {
			if (t.xong) continue;
			try {
				xem(t);
			} catch (RuntimeException | LinkageError e) {
				Khoi2.LOG.error("[2.0] theo doi boss {} bi loi, dong tran", t.ma, e);
				huy(t);
			}
		}
	}

	private static void xem(Phien t) {
		if (!t.boss.conDau()) {
			ket(t, t.boss.biHa());
			return;
		}
		if (!Bat.co("nd.boss")) {
			bao(t, t.boss.ten() + " rút lui, trận đấu dừng ở đây.");
			huy(t);
			return;
		}
		Mob than = t.boss.than();
		if (than != null) t.mauToiDa = than.getMaxHealth();
		boolean conNguoi = false;
		List<UUID> trongSan = new ArrayList<>();
		for (ServerPlayer p : t.w.players()) {
			if (!p.isAlive() || p.isSpectator()) continue;
			double xa = p.position().distanceTo(t.cho);
			if (xa < t.banKinh + DEM_NGOAI) conNguoi = true;
			// đứng treo máy không tính là có mặt, như boss cũ
			if (xa < t.banKinh && !p.isCreative() && !Guc.dangGuc(p) && !TreoMay.dangTreo(p)) trongSan.add(p.getUUID());
		}
		if (than != null) t.coMat.them(trongSan, t.boss.gop().values().stream().mapToDouble(Float::doubleValue).sum());
		// boss gọi theo lối này không tự bỏ đi, nên vắng người quá lâu thì cho tan để không treo mãi và giữ suất
		t.vang = vang(t.vang, conNguoi, NHIP);
		if (t.vang >= CauHinh.bienMatSauGiay * 20) {
			bao(t, t.boss.ten() + " đã bỏ đi vì sân vắng quá lâu.");
			huy(t);
		}
	}

	/** Những người đã đánh hoặc đã đứng trong sân của trận này. */
	private static Set<UUID> dinhLiu(Phien t) {
		Set<UUID> ra = new LinkedHashSet<>(t.coMat.lan.keySet());
		ra.addAll(t.boss.gop().keySet());
		return ra;
	}

	/** Báo cho người dính líu đang chơi; trận của raid thì raid tự nói. */
	private static void bao(Phien t, String chu) {
		if (t.raid != null) return;
		for (UUID u : dinhLiu(t)) {
			ServerPlayer p = t.w.getServer().getPlayerList().getPlayer(u);
			if (p != null) Chu.chat(p, chu, ChatFormatting.GRAY);
		}
	}

	/** Số tick sân đã vắng liên tục. */
	static int vang(int truoc, boolean conNguoi, int them) {
		return conNguoi ? 0 : truoc + them;
	}

	/** Đủ công: gây từ 5 % máu tối đa trở lên, hoặc có mặt trong sân từ nửa số lượt đếm. */
	static Set<UUID> duCong(Map<UUID, Float> gop, double mauToiDa, Map<UUID, Integer> coMat, int luot) {
		Set<UUID> ra = new LinkedHashSet<>();
		// bớt một chút khi so: máu cộng dồn bằng số float, đúng 5 % có thể hụt vài phần nghìn
		if (mauToiDa > 0) gop.forEach((u, st) -> {
			if (st >= mauToiDa * PHAN_CONG - 0.001) ra.add(u);
		});
		if (luot > 0) coMat.forEach((u, n) -> {
			if (n * 2L >= luot) ra.add(u);
		});
		return ra;
	}

	/** Khép một trận: trao thưởng và báo người gọi, đúng một lần. */
	private static void ket(Phien t, boolean ha) {
		if (t.xong) return;
		t.xong = true;
		DANG.remove(t);
		Set<UUID> cong = Set.of();
		if (ha) {
			try {
				Mob than = t.boss.than();
				cong = duCong(t.boss.gop(), than != null ? than.getMaxHealth() : t.mauToiDa, t.coMat.lan, t.coMat.luot);
				DlThuong.baoHa(t.ma, cong, t.raid != null, t.w, than != null ? than.position() : t.cho);
				if (t.raid == null) baoHutCong(t, cong);
			} catch (RuntimeException | LinkageError e) {
				Khoi2.LOG.error("[2.0] trao thuong boss {} bi loi", t.ma, e);
			}
		}
		try {
			t.khi.xong(ha, cong);
		} catch (RuntimeException | LinkageError e) {
			Khoi2.LOG.error("[2.0] bao ket qua boss {} bi loi", t.ma, e);
		}
	}

	/** Người có đánh hoặc có đứng trong sân mà không được thưởng thì được biết vì sao. */
	private static void baoHutCong(Phien t, Set<UUID> cong) {
		for (UUID u : dinhLiu(t)) {
			ServerPlayer p = cong.contains(u) ? null : t.w.getServer().getPlayerList().getPlayer(u);
			if (p != null) Chu.chat(p, "Chưa đủ công nhận thưởng " + t.boss.ten() + ": cần gây ít nhất 5 % máu của nó, hoặc ở trong sân từ nửa trận.", ChatFormatting.YELLOW);
		}
	}

	// ---------- Lệnh quản trị ----------
	/** /dq20 boss &lt;mã&gt;: gọi ngay chỗ người gõ; thiếu mã thì liệt kê. */
	private static void lenh(CommandSourceStack n, String[] a) {
		if (a.length == 0) {
			List<String> ds = RaidApi.maDuLieu();
			Lenh2.tra(n, ds.isEmpty() ? "Chưa có boss dữ liệu nào." : "Gõ /dq20 boss <mã>. Có " + ds.size() + " boss: " + String.join(", ", ds));
			return;
		}
		String ma = a[0];
		String ly = thuGoi(ma, n.getLevel(), n.getPosition(), 1, 1, null, (ha, duCong) -> {});
		JsonObject tep = Kho2.mot("boss", ma);
		Lenh2.tra(n, ly.isEmpty() && tep != null ? "Đã gọi " + Json2.chu(tep, "ten", ma) + "." : ly);
	}
}
