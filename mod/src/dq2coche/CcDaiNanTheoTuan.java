package dq2coche;

import com.google.gson.JsonObject;
import dq2nen.*;
import dqchung.HoSo;
import dqchung.Khoi;
import net.minecraft.ChatFormatting;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.level.block.CropBlock;

/**
 * Đại nạn theo tuần: cả server chung một mục tiêu trong bảy ngày có người chơi; đạt thì tuần sau đổi một luật thế giới.
 * Không đạt thì sang mục tiêu khác, không mất gì. Sổ thế giới: ngay, tuan, tienDo, dat, luat.
 */
public final class CcDaiNanTheoTuan implements CoChe {
	private static final String[] MUC = {"Đẩy đoàn tro: hạ quái thù địch vào ban đêm", "Dọn lòng đất: hạ quái ở dưới y 40 không thấy trời", "Tích lương: gặt cây ruộng đã chín"};
	private static final String[] LUAT = {"Đêm yên: quái đánh bạn nhẹ đi", "Tay vững: bạn đánh quái đau hơn", "Mùa no: hạ quái đôi khi nhặt được Tro canh"};
	private KhungCoChe k;
	private int can, ngayTuan;

	static int loai(long tuan) { return (int) Math.floorMod(tuan, (long) MUC.length); }
	static int so(JsonObject so, String ten) { return so.has(ten) ? so.get(ten).getAsInt() : ten.equals("luat") ? -1 : 0; }

	/** Qua một ngày có người chơi; đủ ngayTuan thì sang tuần mới (luật = mục tiêu vừa đạt, -1 nếu trượt). Trả true khi sang tuần. */
	static boolean sangNgay(JsonObject so, int ngayTuan) {
		int ngay = so(so, "ngay") + 1;
		so.addProperty("ngay", ngay);
		if (ngay % Math.max(1, ngayTuan) != 0) return false;
		so.addProperty("luat", so(so, "dat") == 1 ? loai(so(so, "tuan")) : -1);
		so.addProperty("tuan", so(so, "tuan") + 1);
		so.addProperty("tienDo", 0);
		so.remove("dat");
		return true;
	}

	/** Cộng công vào mục tiêu tuần; trả true đúng một lần, lúc vừa đủ. */
	static boolean gop(JsonObject so, int them, int can) {
		if (so(so, "dat") == 1) return false;
		int moi = Math.min(can, so(so, "tienDo") + Math.max(0, them));
		so.addProperty("tienDo", moi);
		if (moi >= can) so.addProperty("dat", 1);
		return moi >= can;
	}

	/** Hệ số sát thương của luật đang có: nguoiDanh là người chơi đang gây đòn. */
	static double he(int luat, boolean nguoiDanh, double gay, double chiu) { return luat == 0 && !nguoiDanh ? chiu : luat == 1 && nguoiDanh ? gay : 1; }

	@Override
	public void mo(KhungCoChe khung) {
		k = khung;
		can = Math.max(1, k.nguyen("can", 100));
		ngayTuan = Math.max(1, k.nguyen("ngay_tuan", 7));
		int congBoss = k.nguyen("cong_boss", 10), tranThuong = k.nguyen("tran_thuong", 20);
		double gay = k.so("gay", 1.08), chiu = k.so("chiu", 0.9), tiLe = k.so("ti_le_tro", 0.1);
		k.haQuai((p, e, nguon) -> {
			if (!CcXuongGiaCongTheoGio.laDich(e)) return;
			ServerLevel w = (ServerLevel) p.level();
			int muc = loai(so(k.soTheGioi(), "tuan"));
			if (muc == 0 && w.isDarkOutside() || muc == 1 && e.getY() < 40 && !w.canSeeSky(e.blockPosition())) cong(p, 1);
			if (so(k.soTheGioi(), "luat") == 2 && p.getRandom().nextDouble() < tiLe && k.tranGio(p, "tro", 1, tranThuong) > 0) k.qua(p, "nl:tro_canh", 1);
		});
		k.phaKhoi((p, o, cu) -> {
			if (loai(so(k.soTheGioi(), "tuan")) == 2 && cu.getBlock() instanceof CropBlock c && c.isMaxAge(cu)) cong(p, 1);
		});
		// công của boss tính một lần: người đầu tiên còn phần trong giờ này nhận hộ cả nhóm
		k.bossHa((s, ma, duCong, lanDau, trongRaid) -> duCong.stream().map(s.getPlayerList()::getPlayer).filter(p -> p != null).anyMatch(p -> cong(p, congBoss)));
		String khoaKhe = k.chu("khoa_khe", "cc.khe_nut_bong_toi.dong"); // số khe người này đã đóng; chưa bật khe nứt thì luôn 0
		int congKhe = k.nguyen("cong_khe", 10);
		k.moiNguoi(40, p -> {
			long khe = HoSo.docSo(p, khoaKhe);
			long[] cu = k.nho(p, "khe", () -> new long[] {khe});
			if (khe > cu[0]) cong(p, congKhe);
			cu[0] = khe;
		});
		k.lopDon(d -> he(so(k.soTheGioi(), "luat"), d.nguoiDanh(), gay, chiu));
		k.ngayMoi((s, ngay) -> {
			if (s.getPlayerList().getPlayers().isEmpty()) return;
			JsonObject so = k.soTheGioi();
			if (sangNgay(so, ngayTuan)) baoTatCa(s, "Đại nạn mới. " + MUC[loai(so(so, "tuan"))] + ". " + luatTuan(so));
			k.ghi();
		});
		k.vao(p -> k.nhanh(p, "Đại nạn tuần này: " + MUC[loai(so(k.soTheGioi(), "tuan"))], ChatFormatting.GOLD));
		k.trang("minecraft:bell", (p, man) -> {
			JsonObject so = k.soTheGioi();
			int muc = loai(so(so, "tuan")), tienDo = so(so, "tienDo");
			man.them(Khoi.the(MUC[muc]).mau("gold"));
			man.them(Khoi.thanh("Cả server: " + tienDo + "/" + can, (double) tienDo / can));
			man.them(Khoi.dong("Còn " + (ngayTuan - so(so, "ngay") % ngayTuan) + " ngày có người chơi. Hạ boss được cộng " + congBoss + " công, đóng khe nứt được " + congKhe + " công."));
			man.them(Khoi.dong((so(so, "dat") == 1 ? "Đã đạt. Tuần sau: " : "Đạt thì tuần sau: ") + LUAT[muc]));
			man.them(Khoi.dong(luatTuan(so)).mau("green"));
		}, (p, nut) -> {});
	}

	/** Trả false khi người này không góp thêm được (đã đạt, hoặc đủ trần giờ chơi). */
	private boolean cong(ServerPlayer p, int them) {
		JsonObject so = k.soTheGioi();
		if (so(so, "dat") == 1) return false;
		int duoc = k.tranGio(p, "gop", them, k.nguyen("tran_gio", 60));
		if (duoc == 0) {
			k.nhanh(p, "Bạn đã góp đủ phần đại nạn trong giờ chơi này", ChatFormatting.GRAY);
			return false;
		}
		if (gop(so, duoc, can)) baoTatCa(p.level().getServer(), "Cả server đã vượt đại nạn! Từ tuần sau: " + LUAT[loai(so(so, "tuan"))] + ".");
		else k.nhanh(p, "Đại nạn: " + so(so, "tienDo") + "/" + can, ChatFormatting.GRAY);
		k.ghi();
		return true;
	}

	private static String luatTuan(JsonObject so) { return so(so, "luat") < 0 ? "Tuần này chưa có luật mới." : "Luật tuần này. " + LUAT[so(so, "luat")] + "."; }

	private static void baoTatCa(MinecraftServer s, String chu) {
		for (ServerPlayer p : s.getPlayerList().getPlayers()) Chu.chat(p, chu, ChatFormatting.GOLD);
	}
}
