package dqcuudao;

import dqchung.CongTac;
import dqchung.HoSo;
import dqchung.Khoi;
import dqchung.Man;
import dqchung.ManHinh;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;

/**
 * Mọi màn của /tuvi. Chỉ một mã màn "tuvi": bấm nút thì dựng trang mới rồi gửi đè, không nhớ trang theo người.
 * Mọi nút đều kiểm lại điều kiện ở server; chuỗi lạ thì bỏ qua.
 */
final class ManTuVi {
	static final String MA = "tuvi";
	private static final int NGUOI_HIEN = 40;
	/** Mốc cấp mở huyệt. */
	private static final int[] MOC = {5, 10, 20};

	private static final String[][] HUYET = {
		{"Đào khối nhanh hơn 4 %", "Đào dưới nước nhanh hơn", "Đào khối nhanh hơn 4 %"},
		{"Đỡ bị đẩy lùi", "Sát thương +1 %", "Sát thương +1 %"},
		{"Rơi thêm 2 khối không đau", "Đi nhanh hơn 3 %", "Bước lên bậc cao hơn"},
		{"Với xa thêm nửa khối", "Khom đi nhanh hơn", "Với xa thêm nửa khối"},
		{"Làm vườn lâu mệt hơn", "Đi qua đất khó nhanh hơn", "May mắn +0,5"},
		{"Nấu ăn lâu mệt hơn", "Lửa trại giúp hết mệt nhanh hơn", "Hết cháy sớm hơn"},
		{"Nín thở lâu hơn", "Lội nước nhẹ hơn", "May mắn +1"},
		{"Thú cưỡi chạy nhanh hơn", "Thú cưỡi nhảy cao, rơi đỡ đau", "Nuôi thú lâu mệt hơn"},
		{"Rèn và phù phép lâu mệt hơn", "May mắn +0,5", "Điểm Phù Khí nhiều hơn 25 %"}};

	private static final String[] CHAN_Y = {
		"Địa Nhãn: cầm cuốc, khom đứng yên 3 giây để thấy quặng quanh mình. Nghỉ 90 giây.",
		"Đoạt Thế: hạ quái tinh nhuệ hoặc hung thần thì mạnh và nhanh hơn trong 8 giây.",
		"Vạn Lý: chạy liền 10 giây ngoài trận thì nhanh hơn 15 %.",
		"Thợ Cả: xây cạnh bạn thì cả hai được thêm điểm Kiến Tạo.",
		"Đất Lành: khom đứng yên 3 giây trên ruộng để cây quanh mình lớn thêm. Nghỉ 5 phút.",
		"Đãi Khách: bạn ăn xong thì người ở gần cũng được no một nửa.",
		"Lưới Trời: cứ 20 mẻ câu còn khoẻ thì có thêm một món quý.",
		"Đồng Tâm: thú đang cưỡi được thêm máu.",
		"Tiết Linh: dùng đe từ 3 cấp trở lên thì được hoàn một phần."};

	private static final String[] CACH = {
		"Khai Sơn: cầm cuốc đào quặng và đá (Silk Touch không tính).",
		"Sát Phạt: hạ quái, boss, thắng raid.",
		"Viễn Du: tới vùng đất mới, mở rương công trình lần đầu.",
		"Kiến Tạo: đặt khối để xây.",
		"Điền Viên: gặt cây chín, bí, dưa, mía, chặt gỗ.",
		"Hoả Thực: nấu, nướng, múc món ăn.",
		"Ngư Ẩn: câu cá, bơi tới vùng nước mới.",
		"Ngự Thú: cho thú sinh sản, thuần hoá, cưỡi thú đi xa.",
		"Phù Khí: phù phép ở bàn, rèn ở đe."};

	/** Cho bài thử: màn dựng gần nhất. */
	static String jsonCuoi = "";

	private ManTuVi() {}

	static void dangKy() {
		ManHinh.dangKy(MA, ManTuVi::bam, p -> {
			TuVi.xa(p);
			return man(p, "chinh", "");
		});
		TuVi.khiLenCap = ManTuVi::lenCap;
	}

	static void lenh(ServerPlayer p, String[] tu) {
		ManHinh.mo(p, MA);
	}

	/** Một Đạo vừa lên cấp: một dòng ở thanh hành động và tiếng nhỏ, chỉ người đó. */
	private static void lenCap(ServerPlayer p, Dao d) {
		int cap = TuVi.cap(p, d);
		String them = cap == MOC[0] || cap == MOC[1] || cap == MOC[2] ? " Mở được huyệt mới." : "";
		p.sendOverlayMessage(Component.literal(d.ten + " lên cấp " + cap + "." + them));
		p.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.EXPERIENCE_ORB_PICKUP),
			SoundSource.PLAYERS, p.getX(), p.getY(), p.getZ(), 0.4f, 1.2f, 0));
	}

	static void bam(ServerPlayer p, String nut) {
		if (!CongTac.bat("cuudao")) return;
		if (!TuVi.daMo(p)) {
			if (nut.equals("khaimo") && TuVi.khaiMo(p)) gui(p, "chinh", "Đã khai mở. Những việc bạn làm trước đây được tính một phần.");
			return;
		}
		TuVi.xa(p);
		if (nut.startsWith("mo:")) {
			String trang = nut.substring(3);
			if (List.of("chinh", "kiep", "vo", "huyet0", "huyet1", "huyet2", "chinhdao", "nhom", "cach").contains(trang)) gui(p, trang, "");
		} else if (nut.equals("dotpha")) {
			String vi = CanhGioi.dotPha(p);
			if (vi == null) SucDao.soat(p);
			gui(p, "chinh", vi == null ? "Đột phá thành công." : vi);
		} else if (nut.equals("van")) {
			String vi = VanKiep.nop(p);
			gui(p, "kiep", vi == null ? "Bạn đã qua độ kiếp. Giờ có thể đột phá." : vi);
		} else if (nut.equals("vo:di")) {
			String vi = VoKiep.mo(p);
			gui(p, "vo", vi == null ? "Boss đã tới. Đánh đi!" : vi);
		} else if (nut.matches("h:[0-8]:[1-3]")) {
			int i = nut.charAt(2) - '0';
			String vi = Huyet.bam(p, Dao.values()[i], nut.charAt(4) - '0');
			gui(p, "huyet" + i / 3, vi == null ? "" : vi);
		} else if (nut.startsWith("chinh:")) {
			Dao d = Dao.cua(nut.substring(6));
			if (d == null) return;
			String vi = ChanY.chon(p, d);
			gui(p, "chinhdao", vi == null ? "Chính đạo của bạn là " + d.ten + "." : vi);
		}
	}

	private static void gui(ServerPlayer p, String trang, String loi) {
		ManHinh.gui(p, man(p, trang, loi));
	}

	private static Man man(ServerPlayer p, String trang, String loi) {
		Man m = new Man(MA, "Tu Vi");
		if (!loi.isEmpty()) m.them(Khoi.the(loi).mau("yellow"));
		if (!TuVi.daMo(p)) {
			m.them(Khoi.dong("Cửu Đạo là chín nghề: việc bạn vốn làm (đào, đánh, đi, xây, trồng, nấu, câu, nuôi, rèn) cho điểm."));
			m.them(Khoi.dong("Đủ điểm thì lên cảnh giới (bậc sức mạnh). Bấm Khai mở để bắt đầu."));
			m.nut("khaimo", "Khai mở");
		} else {
			switch (trang) {
				case "kiep" -> trangKiep(p, m);
				case "vo" -> trangVo(p, m);
				case "huyet0", "huyet1", "huyet2" -> trangHuyet(p, m, trang.charAt(5) - '0');
				case "chinhdao" -> trangChinhDao(p, m);
				case "nhom" -> trangNhom(p, m);
				case "cach" -> {
					m.them(Khoi.dong("Làm mãi một việc thì mệt, điểm giảm. Đổi việc hoặc ngồi bên lửa trại để hồi.").mau("gray"));
					for (String c : CACH) m.them(Khoi.muc(c));
				}
				default -> trangChinh(p, m);
			}
			if (!trang.equals("chinh")) m.nut("mo:chinh", "Về màn chính");
		}
		jsonCuoi = m.json();
		return m;
	}

	/** Đủ tu vi, cấp Đạo và (nếu cần) đã qua kiếp. */
	private static boolean dotPhaDuoc(ServerPlayer p, int moi) {
		return moi <= 3 && CanhGioi.thieu(p, moi).isEmpty()
			&& (!CanhGioi.canKiep(moi) || CongTac.bat("cuudao.kiep") && HoSo.docSo(p, CanhGioi.KHOA_QUA) == moi);
	}

	private static String phi(int moi) {
		CauHinh.Canh gia = CauHinh.canhGioi.get(moi - 1);
		String t = gia.xp() + " XP";
		if (gia.ngoc() > 0) t += ", " + gia.ngoc() + " ngọc lục bảo";
		if (gia.thoi() > 0) t += ", " + gia.thoi() + " thỏi netherite";
		return t;
	}

	private static void trangChinh(ServerPlayer p, Man m) {
		int canh = CanhGioi.cua(p), moi = canh + 1;
		m.them(Khoi.the("Cảnh giới: " + CanhGioi.ten(canh)).mau("gold"));
		double tong = TuVi.tong(p);
		if (moi <= 3) {
			int can = CauHinh.canhGioi.get(moi - 1).tuVi();
			m.them(Khoi.thanh("Tu vi (tổng điểm) " + (long) tong + "/" + can, tong / can));
		} else m.them(Khoi.dong("Tu vi (tổng điểm) " + (long) tong));
		for (Dao d : Dao.values()) {
			double diem = TuVi.diem(p, d);
			int cap = Dao.cap(diem);
			double ty = cap >= Dao.CAP_TOI_DA ? 1 : (diem - Dao.diemCap(cap)) / (Dao.diemCap(cap + 1) - Dao.diemCap(cap));
			m.them(Khoi.thanh(d.ten + " cấp " + cap + (DoTuoi.dangMet(p.getUUID(), d) ? " · đang mệt" : ""), ty));
		}
		m.them(Khoi.the("Việc kế tiếp: " + viecKeTiep(p)).mau("green"));
		if (dotPhaDuoc(p, moi)) m.nut("dotpha", "Đột phá (" + phi(moi) + ")");
		else if (CanhGioi.canKiep(moi)) m.nut("mo:kiep", "Độ kiếp");
		m.nut("mo:huyet0", "Huyệt");
		if (canh >= 3) m.nut("mo:chinhdao", "Chính đạo");
		m.nut("mo:nhom", "Nhóm").nut("mo:cach", "Cách lên điểm");
	}

	private static String viecKeTiep(ServerPlayer p) {
		int moi = CanhGioi.cua(p) + 1;
		if (dotPhaDuoc(p, moi)) return "đột phá lên " + CanhGioi.ten(moi) + ".";
		if (CanhGioi.canKiep(moi) && CongTac.bat("cuudao.kiep") && CanhGioi.thieu(p, moi).isEmpty()) return "độ kiếp (bài thử trước khi lên cảnh giới).";
		long mat = HoSo.docSo(p, Huyet.KHOA);
		if (CongTac.bat("cuudao.suc") && Long.bitCount(mat) < Huyet.o(p)) {
			for (Dao d : Dao.values()) for (int thu = 1; thu <= 3; thu++) {
				if ((mat & 1L << d.ordinal() * 3 + thu - 1) == 0 && TuVi.cap(p, d) >= Huyet.CAP_CAN[thu - 1]) return "mở thêm huyệt (điểm tăng sức).";
			}
		}
		Dao gan = null;
		int mocGan = 0;
		double con = Double.MAX_VALUE;
		boolean met = false;
		for (Dao d : Dao.values()) {
			if (DoTuoi.dangMet(p.getUUID(), d)) {
				met = true;
				continue;
			}
			double diem = TuVi.diem(p, d);
			for (int moc : MOC) {
				double thieu = Dao.diemCap(moc) - diem;
				if (thieu <= 0) continue;
				if (diem > 0 && thieu < con) {
					gan = d;
					mocGan = moc;
					con = thieu;
				}
				break;
			}
		}
		if (gan != null) return "thêm " + (long) Math.ceil(con) + " điểm để " + gan.ten + " lên cấp " + mocGan + ".";
		if (met) return "nghỉ một lát hoặc đổi sang việc khác.";
		return "làm việc bạn thích, điểm tự tăng.";
	}

	private static void trangKiep(ServerPlayer p, Man m) {
		int moi = CanhGioi.cua(p) + 1;
		m.them(Khoi.dong("Độ kiếp: bài thử trước khi lên cảnh giới."));
		if (!CanhGioi.canKiep(moi)) m.them(Khoi.dong("Lúc này bạn không cần độ kiếp."));
		else if (HoSo.docSo(p, CanhGioi.KHOA_QUA) == moi) m.them(Khoi.dong("Bạn đã qua độ kiếp, về màn chính để đột phá."));
		else if (!CongTac.bat("cuudao.kiep")) m.them(Khoi.dong(CanhGioi.KIEP_TAT));
		else {
			List<VanKiep.Mon> ds = VanKiep.danhSach(p, moi);
			if (ds.isEmpty()) {
				for (String t : CanhGioi.thieu(p, moi)) m.them(Khoi.muc(t));
				return;
			}
			m.them(Khoi.dong("Văn kiếp: nộp đủ chín món (món nguyên bản, chưa đặt tên)."));
			for (VanKiep.Mon mon : ds) {
				int co = 0;
				for (ItemStack s : p.getInventory().getNonEquipmentItems()) if (CanhGioi.khop(s, mon.mon())) co += s.getCount();
				m.them(Khoi.muc(new ItemStack(mon.mon()).getHoverName().getString() + " " + co + "/" + mon.so()).mau(co >= mon.so() ? "green" : "white"));
			}
			m.nut("van", "Nộp (văn kiếp)");
			if (p.level().getServer().isDedicatedServer()) m.nut("mo:vo", "Võ kiếp");
		}
	}

	private static void trangVo(ServerPlayer p, Man m) {
		if (!p.level().getServer().isDedicatedServer()) {
			m.them(Khoi.dong("Võ kiếp chỉ có trên server riêng."));
			return;
		}
		m.them(Khoi.dong("Võ kiếp: một mình đánh một boss trong " + CauHinh.hanGiay / 60 + " phút, ở chỗ đất trống, xa nhà."));
		m.them(Khoi.dong("Chết trong trận là chết thật, theo luật thường của server.").mau("red"));
		if (!VoKiep.dang(p)) m.nut("vo:di", "Bắt đầu võ kiếp");
	}

	private static void trangHuyet(ServerPlayer p, Man m, int trang) {
		long mat = HoSo.docSo(p, Huyet.KHOA);
		m.them(Khoi.dong("Huyệt là điểm tăng sức. Đang mở " + Long.bitCount(mat) + "/" + Huyet.o(p) + " ô."));
		if (!CongTac.bat("cuudao.suc")) m.them(Khoi.dong("Sức của huyệt đang tắt.").mau("gray"));
		for (int i = trang * 3; i < trang * 3 + 3; i++) {
			Dao d = Dao.values()[i];
			for (int thu = 1; thu <= 3; thu++) {
				boolean mo = (mat & 1L << i * 3 + thu - 1) != 0;
				m.them(Khoi.muc(d.ten + " cấp " + Huyet.CAP_CAN[thu - 1] + ": " + HUYET[i][thu - 1]).mau(mo ? "green" : "white")
					.nut("h:" + i + ":" + thu, mo ? "Đóng" : "Mở"));
			}
		}
		for (int i = 0; i < 3; i++) if (i != trang) m.nut("mo:huyet" + i, "Trang " + (i + 1));
	}

	private static void trangChinhDao(ServerPlayer p, Man m) {
		if (CanhGioi.cua(p) < 3) {
			m.them(Khoi.dong("Từ Kim Đan mới chọn được chính đạo (nghề chính, có khả năng riêng)."));
			return;
		}
		m.them(Khoi.dong("Chính đạo cần Đạo cấp 20. Đổi lại sau 10 giờ chơi, tốn 1000 XP."));
		if (!CongTac.bat("cuudao.chany")) m.them(Khoi.dong("Chân ý đang tắt.").mau("gray"));
		String chon = HoSo.docChu(p, "cuudao.chinh");
		for (Dao d : Dao.values()) {
			boolean dang = d.ma.equals(chon);
			Khoi k = Khoi.muc((dang ? "[Đang chọn] " : "") + CHAN_Y[d.ordinal()]).mau(dang ? "green" : "white");
			if (!dang && TuVi.cap(p, d) >= 20 && CongTac.bat("cuudao.chany")) k.nut("chinh:" + d.ma, "Chọn " + d.ten);
			m.them(k);
		}
	}

	private static void trangNhom(ServerPlayer p, Man m) {
		m.them(Khoi.dong("Người đang chơi:"));
		p.level().getServer().getPlayerList().getPlayers().stream().limit(NGUOI_HIEN).forEach(q -> {
			Dao d = ChanY.chinh(q);
			m.them(Khoi.muc(q.getGameProfile().name() + ": " + CanhGioi.ten(CanhGioi.cua(q)) + (d == null ? "" : ", " + d.ten)));
		});
	}
}
