package dq2coche;

import com.google.gson.JsonObject;
import dq2nen.Chu;
import dq2nen.CoChe;
import dq2nen.Kho2;
import dq2nen.KhungCoChe;
import dq2coche.LuatThuThach.Luot;
import dq2nen.Nhip2;
import dq2nen.loi.Json2;
import dqboss.BossApi;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.Khoi;
import dqchung.Man;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

/**
 * Thử thách tự đặt luật: người chơi tự bật, rồi hạ boss khi không mặc giáp, không hồi máu (từ đòn đầu tiên máu chỉ có giảm)
 * và một mình. Được ấn trang trí, mỗi boss một lần. Phá luật hay ngã thì chỉ mất lượt, bật lại bao nhiêu lần cũng được.
 */
public final class CcThuThachTuDatLuat implements CoChe {
	private KhungCoChe k;

	@Override
	public void mo(KhungCoChe khung) {
		k = khung;
		int toiThieu = k.nguyen("toi_thieu", 600), han = k.nguyen("han", 36000), gan = k.nguyen("gan", 32);
		Nhip2.Don boss = (p, e, s, st) -> { if (e.entityTags().contains("dqboss")) bossCuoi(p)[0] = Nhip2.tick(); };
		k.danhTrung(boss);
		k.biDanh(boss);
		k.moiNguoi(10, p -> {
			Luot l = luot(p)[0];
			if (l == null) return;
			int qua = Nhip2.tick() - l.luc, danh = Nhip2.tuGiaoChien(p);
			String sai = LuatThuThach.phaLuat(LuatThuThach.coGiap(p), Guc.dangGuc(p), danh < 200 && LuatThuThach.coBan(p, gan), qua >= han);
			if (sai != null) {
				hong(p, sai);
				return;
			}
			LuatThuThach.epMau(p, l);
		});
		k.chet(p -> { if (luot(p)[0] != null) hong(p, "bạn đã ngã"); });
		// tắt công tắc giữa chừng thì bỏ lượt đang dở
		Nhip2.moiNguoi(40, p -> { if (!k.bat()) k.quen(p, "luot"); });
		k.bossHa((s, ma, cong, dau, raid) -> {
			for (UUID u : cong) if (s.getPlayerList().getPlayer(u) instanceof ServerPlayer p) {
				k.quen(p, "boss");
				if (luot(p)[0] == null) continue;
				String sai = LuatThuThach.chuaTinh(cong.size(), Nhip2.tick() - luot(p)[0].luc, toiThieu, LuatThuThach.coGiap(p), Guc.dangGuc(p));
				luot(p)[0] = null;
				if (sai != null) Chu.chat(p, "Đã hạ " + LuatThuThach.ten(ma) + " nhưng chưa được ấn: " + sai + ".", ChatFormatting.YELLOW);
				else LuatThuThach.trao(k, p, ma);
			}
		});
		k.trang("minecraft:iron_bars", this::ve, (p, nut) -> {
			if (nut.equals("huy")) luot(p)[0] = null;
			else if (nut.equals("bat") && luot(p)[0] == null) bat(p);
			k.moTrang(p);
		});
	}

	private void bat(ServerPlayer p) {
		if (Guc.dangGuc(p) || LuatThuThach.coGiap(p) || Nhip2.tuGiaoChien(p) < 600) {
			Chu.chat(p, "Muốn bật thử thách: cởi hết giáp, đứng dậy và nghỉ đánh 30 giây.", ChatFormatting.YELLOW);
			return;
		}
		// trận boss đang dở chỉ tan sau 5 phút vắng người, nên phải chờ đủ: không cho đánh sẵn bằng giáp rồi mới bật
		int nghi = k.nguyen("nghi_boss", 6000);
		if (LuatThuThach.vuaDanhBoss(bossCuoi(p)[0], Nhip2.tick(), nghi)) {
			Chu.chat(p, "Bạn vừa đánh boss. Chờ đủ " + nghi / 1200 + " phút kể từ đòn cuối rồi hãy bật.", ChatFormatting.YELLOW);
			return;
		}
		Luot l = new Luot();
		l.luc = Nhip2.tick();
		l.tran = p.getHealth();
		l.hut = p.getAbsorptionAmount();
		luot(p)[0] = l;
		giu(p.level().getServer(), p.getUUID(), l);
		Chu.chat(p, "Thử thách đã bật. Từ đòn đầu tiên máu không hồi lại nữa. Đi một mình tới gặp boss.", ChatFormatting.GOLD);
	}

	/** Ép máu mỗi tick khi lượt còn: ép thưa hơn thì phần vừa hồi vẫn kịp đỡ đòn kế tiếp. */
	private void giu(MinecraftServer s, UUID id, Luot l) {
		k.sau(1, () -> {
			ServerPlayer p = s.getPlayerList().getPlayer(id);
			if (p == null || luot(p)[0] != l) return;
			if (p.isAlive()) LuatThuThach.epMau(p, l);
			giu(s, id, l);
		});
	}

	private void ve(ServerPlayer p, Man man) {
		boolean dang = luot(p)[0] != null;
		man.them(Khoi.the("Hạ boss khi không mặc giáp, không hồi máu, không ai giúp. Phần thưởng là ấn trang trí, mỗi boss một ấn.").mau("gold"));
		man.them(Khoi.dong(dang ? "Đang trong thử thách." : "Chưa bật. Cởi giáp, nghỉ đánh 30 giây rồi bấm Bật, ít nhất 30 giây trước khi hạ boss."));
		man.them(Khoi.dong("Lượt kéo dài tối đa 30 phút. Vừa đánh boss thì chờ 5 phút mới bật được."));
		man.nut(dang ? "huy" : "bat", dang ? "Bỏ lượt này" : "Bật thử thách");
		String ds = HoSo.docChu(p, k.khoa("ds"));
		for (String ma : ds.split(",")) if (!ma.isEmpty()) man.them(Khoi.muc("Đã có ấn: " + LuatThuThach.ten(ma)).mon("minecraft:paper"));
	}

	private void hong(ServerPlayer p, String sai) {
		luot(p)[0] = null;
		Chu.chat(p, "Mất lượt thử thách: " + sai + ". Bật lại trong Sổ Thắp Đêm.", ChatFormatting.YELLOW);
	}

	private Luot[] luot(ServerPlayer p) { return k.nho(p, "luot", () -> new Luot[1]); }

	private int[] bossCuoi(ServerPlayer p) { return k.nho(p, "boss", () -> new int[] {-1_000_000}); }
}

/** Luật của thử thách, ấn thưởng và vài câu hỏi về người chơi. */
final class LuatThuThach {
	static final class Luot {
		int luc;
		float tran, hut;
		boolean vaoTran;
	}

	/** Từ đòn đầu tiên sau khi bật, máu và tim vàng chỉ còn giảm. */
	static void epMau(ServerPlayer p, Luot l) {
		l.vaoTran |= Nhip2.tuGiaoChien(p) < Nhip2.tick() - l.luc;
		l.tran = giuMau(l.vaoTran, l.tran, p.getHealth());
		if (p.getHealth() > l.tran) p.setHealth(l.tran);
		l.hut = giuMau(l.vaoTran, l.hut, p.getAbsorptionAmount());
		if (p.getAbsorptionAmount() > l.hut) p.setAbsorptionAmount(l.hut);
	}

	static boolean vuaDanhBoss(int lucDanh, int nay, int nghi) { return (long) nay - lucDanh < nghi; }

	/** Lý do mất lượt giữa chừng, null khi còn đúng luật. */
	static String phaLuat(boolean coGiap, boolean guc, boolean coNguoiGiup, boolean quaHan) {
		if (guc) return "bạn đã gục";
		if (coGiap) return "bạn mặc giáp";
		if (coNguoiGiup) return "có người khác ở gần lúc bạn đang đánh";
		return quaHan ? "bật đã quá lâu" : null;
	}

	/** Trần máu mới: đã vào trận thì chỉ có giảm, chưa vào trận thì theo máu đang có. */
	static float giuMau(boolean vaoTran, float tran, float mau) { return vaoTran ? Math.min(tran, mau) : mau; }

	/** Lúc boss ngã: lý do chưa được ấn, null khi đạt. */
	static String chuaTinh(int soNguoiGopCong, int daBat, int toiThieu, boolean coGiap, boolean guc) {
		if (soNguoiGopCong > 1) return "có người cùng góp công";
		if (daBat < toiThieu) return "bật quá sát lúc hạ";
		return phaLuat(coGiap, guc, false, false);
	}

	/** Thêm mã vào danh sách ngăn bằng dấu phẩy; đã có thì giữ nguyên. */
	static String them(String ds, String ma) {
		if (ds.isEmpty()) return ma;
		return List.of(ds.split(",")).contains(ma) ? ds : ds + "," + ma;
	}

	static boolean coGiap(ServerPlayer p) {
		return Stream.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET).anyMatch(o -> !p.getItemBySlot(o).isEmpty());
	}

	static boolean coBan(ServerPlayer p, int gan) {
		return p.level().players().stream().anyMatch(q -> q != p && !q.isSpectator() && q.distanceToSqr(p) <= (double) gan * gan);
	}

	static String ten(String ma) {
		JsonObject b = Kho2.mot("boss", ma);
		if (b != null) return Json2.chu(b, "ten", ma);
		var t = BossApi.thongTin(ma);
		return t != null ? t.ten() : ma;
	}

	/** Ghi boss vào hồ sơ và đưa ấn; boss đã có ấn thì chỉ báo. */
	static void trao(KhungCoChe k, ServerPlayer p, String ma) {
		String ds = HoSo.docChu(p, k.khoa("ds")), moi = them(ds, ma);
		if (moi.equals(ds)) {
			Chu.chat(p, "Lại thắng " + ten(ma) + " đúng luật. Ấn của boss này bạn đã có.", ChatFormatting.GOLD);
			return;
		}
		HoSo.ghiChu(p, k.khoa("ds"), moi);
		ItemStack an = an(ten(ma), p.getScoreboardName());
		if (!p.getInventory().add(an)) p.spawnAtLocation(p.level(), an);
		Chu.chat(p, "Thắng thử thách. Bạn nhận ấn của " + ten(ma) + ".", ChatFormatting.GOLD);
	}

	/** Ấn trang trí: tờ giấy có tên, lời ghi và ánh sáng. */
	static ItemStack an(String boss, String nguoi) {
		ItemStack an = new ItemStack(Items.PAPER);
		an.set(DataComponents.CUSTOM_NAME, Component.literal("Ấn thử thách: " + boss).withStyle(x -> x.withItalic(false).withColor(ChatFormatting.GOLD)));
		an.set(DataComponents.LORE, new ItemLore(List.of(Component.literal(nguoi + " hạ một mình, không giáp, không hồi máu."))));
		an.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
		return an;
	}
}
