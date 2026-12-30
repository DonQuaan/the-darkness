package dq2coche;

import dq2nen.CoChe;
import dq2nen.GayDon;
import dq2nen.Khoi2;
import dq2nen.KhungCoChe;
import dq2nen.Nhip2;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.Khoi;
import dqchung.Man;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Đỡ chuẩn: giơ khiên sát lúc đòn tới thì không mất máu, phản lại một phần lực, đẩy lùi và được một nấc Thế cho đòn đánh sau. */
public final class CcDoChuan implements CoChe {
	private static final int[] MOC = {30, 120, 300};

	/** Lần giơ khiên của một người. nay, truoc: tick giơ lần này và lần trước; phan: những con đã bị phản trong lần giơ này; the, het: nấc Thế và lúc hết. */
	private static final class Gio { final Set<UUID> phan = new HashSet<>(); int nay = -9999, truoc = -19999, the, het; }

	/** Chuẩn khi đòn tới trong cua tick kể từ lúc giơ, và lần giơ trước đã cách ít nhất nghi tick (bấm liên tục thì không tính). */
	static boolean chuan(int tuLucGio, int cua, int cachLanTruoc, int nghi) { return tuLucGio >= 0 && tuLucGio <= cua && cachLanTruoc >= nghi; }

	/** Đòn tới từ phía trước mặt, tính trên mặt đất. */
	static boolean truocMat(double nhinX, double nhinZ, double toiX, double toiZ) { return nhinX * toiX + nhinZ * toiZ > 0; }

	/** Lực phản: một phần sức đánh của kẻ địch, không quá tran lần sức đòn của mình. */
	static double phan(double danhCuaDich, double phan, double goc, double tran) { return Math.min(Math.max(0, danhCuaDich) * phan, goc * tran); }

	/** Nhát do chính tay người này tung ra: thú cắn hộ, giáp gai đâm lại, hay tên bay tới lúc người bắn đã gục đều không tính. */
	static boolean tuTay(ServerPlayer p, DamageSource s) { return s.getEntity() == p && !s.is(DamageTypes.THORNS) && p.isAlive() && !Guc.dangGuc(p); }

	/** Bậc quen tay theo số lần đã ghi: 0 tới 3. */
	static int bac(long lan) { int b = 0; for (int m : MOC) if (lan >= m) b++; return b; }

	/** Quen tay: mỗi bậc thêm 5 phần trăm lực cho đúng cơ chế ấy. */
	static double heQuen(KhungCoChe k, ServerPlayer p) { return 1 + 0.05 * bac(HoSo.docSo(p, k.khoa("lan"))); }

	/** Ghi một lần làm được, có trần mỗi giờ chơi; đủ số lần thì được Tro Canh. Quái từ lồng sinh không tính. Dùng chung cho nhóm bốn cơ chế này. */
	static void ghiCong(KhungCoChe k, ServerPlayer p, LivingEntity e) {
		if (e.entityTags().contains("quantri.spawner") || k.tranGio(p, "lan", 1, k.nguyen("tran_gio", 40)) <= 0) return;
		long n = HoSo.congSo(p, k.khoa("lan"), 1);
		if (n % Math.max(1, k.nguyen("moi_qua", 10)) == 0) k.qua(p, "nl:tro_canh", k.nguyen("qua", 2));
	}

	static void veQuen(KhungCoChe k, ServerPlayer p, Man man) {
		long n = HoSo.docSo(p, k.khoa("lan"));
		int b = bac(n), moc = MOC[Math.min(b, 2)];
		man.them(Khoi.thanh("Quen tay bậc " + b + "/3: " + (b == 3 ? n + " lần" : n + "/" + moc + " lần") + ", lực +" + 5 * b + "%", (double) n / moc).mau("green"));
		man.them(Khoi.dong("Cứ " + k.nguyen("moi_qua", 10) + " lần được " + k.nguyen("qua", 2) + " Tro Canh. Mỗi giờ chơi ghi tối đa " + k.nguyen("tran_gio", 40) + " lần; quái từ lồng sinh không tính.").mau("gray"));
	}

	/** Đẩy một con quái ra xa chỗ tu. */
	static void day(LivingEntity e, Vec3 tu, double luc) {
		Vec3 h = e.position().subtract(tu).horizontal();
		if (h.lengthSqr() < 1.0E-4) return;
		h = h.normalize().scale(luc);
		e.push(h.x, 0.3, h.z);
	}

	/** Đòn tới đúng cửa sổ thì nuốt trọn trước khi vào máu: khiên gốc cần 5 tick mới dựng xong nên không trông vào nó được. */
	private static boolean nuot(KhungCoChe k, ServerPlayer p, LivingEntity doi, DamageSource s) {
		Gio g = k.nho(p, "gio", Gio::new);
		if (!trung(k, g, p, doi, s)) return false;
		if (!g.phan.add(doi.getUUID())) return true; // cùng một con đánh dồn trong một lần giơ thì chỉ bị phản một lần
		var danh = doi.getAttribute(Attributes.ATTACK_DAMAGE);
		double luc = phan(danh == null ? 4 : danh.getValue(), k.so("phan", 0.5) * heQuen(k, p), GayDon.goc(p), k.so("tran_phan", 3));
		boolean gan = s.getDirectEntity() == doi;
		k.sau(1, () -> {
			if (GayDon.don(p, doi, luc) && gan && doi.isAlive() && !CcVachTheThu.laBoss(doi)) day(doi, p.position(), k.so("day", 0.9));
		});
		CcVachTheThu.hieu(gan ? doi : p, "enchanted_hit", 20, "item.shield.block", 1.6);
		if (g.phan.size() > 1) return true; // một lần giơ đỡ được nhiều con, nhưng chỉ được một nấc Thế
		int nay = Nhip2.tick();
		g.the = nay < g.het ? Math.min(3, g.the + 1) : 1;
		g.het = nay + k.nguyen("giu", 160);
		CcVachTheThu.bao(p, doi, 1);
		k.nhanh(p, "Đỡ chuẩn! Thế " + g.the + "/3, đánh trả ngay.", ChatFormatting.GOLD);
		ghiCong(k, p, doi);
		return true;
	}

	private static boolean trung(KhungCoChe k, Gio g, ServerPlayer p, LivingEntity doi, DamageSource s) {
		Vec3 nhin = p.getLookAngle(), toi = (s.getSourcePosition() == null ? doi.position() : s.getSourcePosition()).subtract(p.position());
		return chuan(Nhip2.tick() - g.nay, k.nguyen("cua", 6), g.nay - g.truoc, k.nguyen("nghi", 15)) && !Guc.dangGuc(p) && !s.is(DamageTypeTags.BYPASSES_SHIELD) && truocMat(nhin.x, nhin.z, toi.x, toi.z);
	}

	@Override
	public void mo(KhungCoChe k) {
		k.dungMon((p, tay, mon) -> {
			Gio g = k.nho(p, "gio", Gio::new);
			if (!mon.has(DataComponents.BLOCKS_ATTACKS) || p.isUsingItem() || p.getCooldowns().isOnCooldown(mon) || g.nay == Nhip2.tick()) return InteractionResult.PASS;
			g.truoc = g.nay;
			g.nay = Nhip2.tick();
			g.phan.clear();
			return InteractionResult.PASS;
		});
		k.lopDon(d -> {
			if (!d.nguoiDanh() || d.tuChieu() || !tuTay(d.nguoi(), d.nguon())) return 1;
			Gio g = k.nho(d.nguoi(), "gio", Gio::new);
			return Nhip2.tick() < g.het ? 1 + g.the * k.so("moi_the", 0.1) : 1;
		});
		k.danhTrung((p, e, nguon, st) -> {
			if (tuTay(p, nguon)) k.nho(p, "gio", Gio::new).het = 0;
		});
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, s, st) -> {
			try {
				return !(st > 0 && e instanceof ServerPlayer p && p.isUsingItem() && p.getUseItem().has(DataComponents.BLOCKS_ATTACKS) && k.bat()
					&& s.getEntity() instanceof LivingEntity doi && !(doi instanceof Player) && nuot(k, p, doi, s));
			} catch (RuntimeException x) {
				Khoi2.LOG.error("[2.0] do chuan loi khi xet don", x);
				return true;
			}
		});
		k.biDanh((p, doi, nguon, st) -> { // tới được đây là đòn không được đỡ chuẩn: nói vì sao
			Gio g = k.nho(p, "gio", Gio::new);
			int cua = k.nguyen("cua", 6), tre = Nhip2.tick() - g.nay;
			if (st <= 0 && p.isBlocking() && tre > cua && tre <= 20) k.nhanh(p, "Đỡ được, nhưng giơ khiên sớm " + Math.max(1, (tre - cua) / 2) + " phần mười giây.", ChatFormatting.GRAY);
			else if (p.isUsingItem() && tre <= cua && g.nay - g.truoc < k.nguyen("nghi", 15)) k.nhanh(p, "Bấm khiên dồn dập nên không tính. Hạ khiên gần một giây rồi hãy giơ.", ChatFormatting.GRAY);
		});
		k.trang("minecraft:shield", (p, man) -> {
			Gio g = k.nho(p, "gio", Gio::new);
			man.them(Khoi.dong("Giơ khiên trong khoảng 0,3 giây trước khi đòn chạm vào người, mặt hướng về nó. Bấm khiên liên tục thì không tính: hạ khiên, chờ gần một giây rồi hãy giơ."));
			man.them(Khoi.thanh("Thế đang có: " + (Nhip2.tick() < g.het ? g.the : 0) + "/3", Nhip2.tick() < g.het ? g.the / 3.0 : 0).mau("gold").mon("minecraft:shield"));
			man.them(Khoi.dong("Mỗi nấc Thế cộng " + Math.round(k.so("moi_the", 0.1) * 100) + "% cho đòn đánh trúng kế tiếp, giữ " + k.nguyen("giu", 160) / 20 + " giây rồi mất. Hạ gục ngay bằng đòn ấy thì Thế vẫn còn."));
			veQuen(k, p, man);
		}, (p, nut) -> {});
	}
}
