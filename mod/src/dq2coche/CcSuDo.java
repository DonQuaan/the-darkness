package dq2coche;

import dq2nen.CoChe;
import dq2nen.KhungCoChe;
import dq2nen.Noi;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.Khoi;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;

/** Sư đồ: người dày dạn đi cạnh người mới, hạ quái thì người mới được thêm kinh nghiệm, người dẫn đường được điểm hội. */
public final class CcSuDo implements CoChe {
	/** Người mới: bậc trang bị còn thấp và giờ chơi còn ít. */
	static boolean nguoiMoi(int bac, int gio, int bacMoi, int gioMoi) {
		return bac < bacMoi && gio < gioMoi;
	}

	/** Dẫn đường được: bản thân không còn mới, và hơn học trò hẳn một khoảng về bậc hoặc về giờ chơi. */
	static boolean lamThay(boolean thayMoi, int honBac, int honGio, int chenhBac, int chenhGio) {
		return !thayMoi && (honBac >= chenhBac || honGio >= chenhGio);
	}

	/** Kinh nghiệm cộng thêm: một phần kinh nghiệm của con quái, từ 1 tới toiDa; quái không cho kinh nghiệm thì không cộng. */
	static int xpThem(int xpQuai, double he, int toiDa) {
		return xpQuai <= 0 ? 0 : Math.clamp(Math.round(xpQuai * he), 1, Math.max(1, toiDa));
	}

	private static int gio(ServerPlayer p) {
		return p.getStats().getValue(Stats.CUSTOM.get(Stats.PLAY_TIME)) / 72000;
	}

	private static boolean moi(KhungCoChe k, ServerPlayer p) {
		return nguoiMoi(Noi.bac.bac(p), gio(p), k.nguyen("bac_moi", 4), k.nguyen("gio_moi", 20));
	}

	private static boolean dan(KhungCoChe k, ServerPlayer thay, ServerPlayer tro) {
		return moi(k, tro) && lamThay(moi(k, thay), Noi.bac.bac(thay) - Noi.bac.bac(tro), gio(thay) - gio(tro), k.nguyen("chenh_bac", 3), k.nguyen("chenh_gio", 15));
	}

	/** Người đi cùng gần nhất hợp cặp với p (p là trò thì tìm thầy, ngược lại tìm trò), hoặc null. */
	private static ServerPlayer banCung(KhungCoChe k, ServerPlayer p) {
		boolean laTro = moi(k, p);
		double tam = k.so("tam", 16);
		ServerPlayer gan = null;
		for (ServerPlayer q : p.level().players()) {
			if (q == p || !q.isAlive() || q.isSpectator() || q.isCreative() || Guc.dangGuc(q) || q.distanceTo(p) > tam) continue;
			if ((laTro ? dan(k, q, p) : dan(k, p, q)) && (gan == null || q.distanceToSqr(p) < gan.distanceToSqr(p))) gan = q;
		}
		return gan;
	}

	@Override
	public void mo(KhungCoChe k) {
		int moc = Math.max(1, k.nguyen("moc_diem", 25));
		k.haQuai((p, e, nguon) -> {
			if (!CcXuongGiaCongTheoGio.laDich(e) || !p.isAlive() || p.isCreative() || Guc.dangGuc(p)) return;
			ServerPlayer q = banCung(k, p);
			if (q == null) return;
			ServerPlayer tro = moi(k, p) ? p : q, thay = tro == p ? q : p;
			int x = xpThem(e.getExperienceReward(p.level(), p), k.so("he_xp", 0.5), k.nguyen("xp_toi_da", 20));
			if (x > 0 && k.tranGio(tro, "xp", 1, k.nguyen("tran_gio_tro", 60)) > 0) {
				tro.giveExperiencePoints(x);
				k.nhanh(tro, "Đi cùng " + thay.getScoreboardName() + ": thêm " + x + " kinh nghiệm.", ChatFormatting.GREEN);
			}
			if (k.tranGio(thay, "diem", 1, k.nguyen("tran_gio_thay", 30)) <= 0) return;
			long diem = HoSo.congSo(thay, k.khoa("diem"), 1);
			if (diem % moc == 0) k.qua(thay, "nl:tro_canh", k.nguyen("qua", 3));
			k.nhanh(thay, "Dẫn đường cho " + tro.getScoreboardName() + ": điểm hội " + diem + ".", ChatFormatting.AQUA);
		});
		k.trang("minecraft:lantern", (p, man) -> {
			man.them(Khoi.dong("Người mới là người trang bị dưới bậc " + k.nguyen("bac_moi", 4) + " và chơi chưa tới " + k.nguyen("gio_moi", 20) + " giờ. Người dẫn đường phải hơn " + k.nguyen("chenh_bac", 3) + " bậc hoặc " + k.nguyen("chenh_gio", 15) + " giờ chơi."));
			man.them(Khoi.dong("Đứng cách nhau không quá " + k.nguyen("tam", 16) + " khối rồi hạ quái dữ: người mới được thêm kinh nghiệm, người dẫn đường được điểm hội. Quái từ lồng sinh không tính."));
			ServerPlayer q = banCung(k, p);
			man.them(Khoi.dong((moi(k, p) ? "Bạn đang là người mới. " : "Bạn không còn là người mới. ") + (q == null ? "Chưa có ai hợp cặp đứng gần." : "Đang đi cùng " + q.getScoreboardName() + ".")).mau("gold"));
			long diem = HoSo.docSo(p, k.khoa("diem"));
			man.them(Khoi.thanh("Điểm hội Sư đồ: " + diem + ", còn " + (moc - diem % moc) + " điểm tới phần quà " + k.nguyen("qua", 3) + " Tro Canh", (double) (diem % moc) / moc).mau("green"));
		}, (p, nut) -> {});
	}
}
