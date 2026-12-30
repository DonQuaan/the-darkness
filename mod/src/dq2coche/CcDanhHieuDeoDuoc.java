package dq2coche;

import dq2nen.Chu;
import dq2nen.CoChe;
import dq2nen.KhungCoChe;
import dq2nen.Nhip2;
import dqchung.HoSo;
import dqchung.Khoi;
import dqchung.Man;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

/**
 * Danh hiệu đeo được: đạt mốc thì mở danh hiệu, đeo đúng một cái cạnh tên (qua đội của bảng điểm), mỗi cái có một lợi nhỏ đúng tình huống.
 * Hồ sơ: "deo" là mã đang đeo, mỗi mã là số đã đếm. Người đang ở đội khác thì giữ đội ấy, chỉ không hiện chữ cạnh tên.
 */
public final class CcDanhHieuDeoDuoc implements CoChe {
	private static final String DOI = "dq2dh.";
	private KhungCoChe k;

	@Override
	public void mo(KhungCoChe khung) {
		k = khung;
		int tran = k.nguyen("tran_gio", 200);
		k.haQuai((p, e, s) -> {
			if (!CcXuongGiaCongTheoGio.laDich(e)) return; // gà, bò, quái lồng không tính
			dem(p, "tho_san", tran);
			if (p.level().isDarkOutside()) dem(p, "dem", tran);
			if (p.getHealth() < p.getMaxHealth() / 3) dem(p, "gan", tran);
		});
		k.phaKhoi((p, o, cu) -> { if (o.getY() < 0) dem(p, "long_dat", tran); });
		k.bossHa((s, ma, cong, dau, raid) -> {
			for (UUID u : cong) if (s.getPlayerList().getPlayer(u) instanceof ServerPlayer p) dem(p, "san_chua", tran);
		});
		k.lopDon(d -> {
			LuatDanhHieu.DanhHieu h = LuatDanhHieu.tim(HoSo.docChu(d.nguoi(), k.khoa("deo")));
			return h == null ? 1 : LuatDanhHieu.heSo(h.ma(), k.so("manh_" + h.ma(), h.manh()), d.nguoiDanh(),
				d.doi().getHealth() / d.doi().getMaxHealth(), d.doi().getMaxHealth(), d.nguoi().getY(), d.nguoi().level().isDarkOutside(),
				d.nguoi().getHealth() / d.nguoi().getMaxHealth());
		});
		k.moiNguoi(200, p -> {
			for (LuatDanhHieu.DanhHieu h : LuatDanhHieu.DS) if (dat(p, h) && HoSo.docSo(p, k.khoa("bao." + h.ma())) == 0) {
				HoSo.ghiSo(p, k.khoa("bao." + h.ma()), 1);
				Chu.chat(p, "Mở được danh hiệu " + h.ten() + ". Vào Sổ Thắp Đêm để đeo.", ChatFormatting.GOLD);
			}
			gan(p, HoSo.docChu(p, k.khoa("deo")));
		});
		// tắt công tắc giữa chừng thì gỡ chữ cạnh tên; hồ sơ giữ nguyên, bật lại là gắn lại
		Nhip2.moiNguoi(200, p -> { if (!k.bat()) gan(p, ""); });
		k.trang("minecraft:name_tag", this::ve, (p, nut) -> {
			LuatDanhHieu.DanhHieu h = nut.startsWith("deo:") ? LuatDanhHieu.tim(nut.substring(4)) : null;
			if (nut.equals("coi") || h != null && dat(p, h)) {
				HoSo.ghiChu(p, k.khoa("deo"), h == null ? "" : h.ma());
				gan(p, h == null ? "" : h.ma());
			}
			k.moTrang(p);
		});
	}

	private void ve(ServerPlayer p, Man man) {
		String deo = HoSo.docChu(p, k.khoa("deo"));
		PlayerTeam doi = p.level().getScoreboard().getPlayersTeam(p.getScoreboardName());
		man.them(Khoi.the("Mỗi lúc chỉ đeo một danh hiệu. Chữ hiện cạnh tên, lợi chỉ có khi đúng tình huống.").mau("gold"));
		if (doi != null && !doi.getName().startsWith(DOI)) man.them(Khoi.dong("Bạn đang ở một đội khác nên chữ không gắn cạnh tên, lợi vẫn tính.").mau("gray"));
		for (LuatDanhHieu.DanhHieu h : LuatDanhHieu.DS) {
			int can = k.nguyen("can_" + h.ma(), h.can());
			Khoi muc = Khoi.muc(h.ten() + ": " + h.loi() + " " + Math.round(k.so("manh_" + h.ma(), h.manh()) * 100) + "%").mon(h.mon());
			if (h.ma().equals(deo)) muc.nut("coi", "Cởi");
			else if (dat(p, h)) muc.nut("deo:" + h.ma(), "Đeo");
			man.them(muc);
			man.them(Khoi.thanh(h.moc() + " " + Math.min(can, tienDo(p, h)) + "/" + can, (double) tienDo(p, h) / can));
		}
	}

	private long tienDo(ServerPlayer p, LuatDanhHieu.DanhHieu h) {
		return HoSo.docSo(p, k.khoa(h.ma()));
	}

	private boolean dat(ServerPlayer p, LuatDanhHieu.DanhHieu h) { return tienDo(p, h) >= k.nguyen("can_" + h.ma(), h.can()); }

	private void dem(ServerPlayer p, String ma, int tran) { if (k.tranGio(p, ma, 1, tran) > 0) HoSo.congSo(p, k.khoa(ma), 1); }

	/** Đưa người vào đội mang chữ của danh hiệu ma; ma lạ hoặc rỗng thì rời đội của mình. Đội của hệ khác không đụng. */
	private static void gan(ServerPlayer p, String ma) {
		Scoreboard sb = p.level().getScoreboard();
		String ten = p.getScoreboardName();
		PlayerTeam cu = sb.getPlayersTeam(ten);
		if (cu != null && !cu.getName().startsWith(DOI)) return;
		LuatDanhHieu.DanhHieu h = LuatDanhHieu.tim(ma);
		if (h == null) {
			if (cu != null) sb.removePlayerFromTeam(ten, cu);
			return;
		}
		PlayerTeam doi = sb.getPlayerTeam(DOI + ma);
		if (doi == null) {
			doi = sb.addPlayerTeam(DOI + ma);
			doi.setPlayerSuffix(Component.literal(" [" + h.ten() + "]").withStyle(ChatFormatting.GOLD));
		}
		if (cu != doi) sb.addPlayerToTeam(ten, doi);
	}
}

/** Bảng danh hiệu và luật lợi theo tình huống. */
final class LuatDanhHieu {
	record DanhHieu(String ma, String ten, String moc, int can, double manh, String loi, String mon) {}

	static final List<DanhHieu> DS = List.of(
		new DanhHieu("tho_san", "Thợ Săn", "Quái đã hạ:", 500, 0.06, "đánh kẻ còn dưới nửa máu đau hơn", "minecraft:iron_sword"),
		new DanhHieu("long_dat", "Người Lòng Đất", "Khối đã phá dưới độ cao 0:", 500, 0.06, "ở dưới độ cao 0 chịu đòn nhẹ hơn", "minecraft:deepslate"),
		new DanhHieu("dem", "Kẻ Canh Đêm", "Quái đã hạ lúc trời tối:", 150, 0.05, "trời tối thì đánh đau hơn", "minecraft:lantern"),
		new DanhHieu("gan", "Người Gan Lì", "Quái đã hạ khi máu dưới một phần ba:", 50, 0.08, "máu dưới một phần ba chịu đòn nhẹ hơn", "minecraft:shield"),
		new DanhHieu("san_chua", "Kẻ Hạ Trùm", "Lần góp công hạ boss:", 5, 0.05, "đánh kẻ có từ 100 máu trở lên đau hơn", "minecraft:golden_helmet"));

	static DanhHieu tim(String ma) {
		for (DanhHieu h : DS) if (h.ma().equals(ma)) return h;
		return null;
	}

	/** Hệ số nhân một đòn khi đeo danh hiệu ma với sức manh; mauDoi, mauMinh là tỉ lệ máu còn lại. */
	static double heSo(String ma, double manh, boolean nguoiDanh, double mauDoi, double mauDoiToiDa, double y, boolean toi, double mauMinh) {
		return switch (ma) {
			case "tho_san" -> nguoiDanh && mauDoi < 0.5 ? 1 + manh : 1;
			case "long_dat" -> !nguoiDanh && y < 0 ? 1 - manh : 1;
			case "dem" -> nguoiDanh && toi ? 1 + manh : 1;
			case "gan" -> !nguoiDanh && mauMinh < 1.0 / 3 ? 1 - manh : 1;
			case "san_chua" -> nguoiDanh && mauDoiToiDa >= 100 ? 1 + manh : 1;
			default -> 1;
		};
	}
}
