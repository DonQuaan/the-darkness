package dq2quai;

import dq2nen.Bat;
import dq2nen.Chu;
import dq2nen.Nhip2;
import dqchung.Guc;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Nhảy cao: khựng lại, vẽ vòng đỏ ở chỗ sắp rơi, bật lên rồi giậm xuống đó. Thấy vòng thì bước ra ngoài.
 * Lớp này còn giữ vài hàm dùng chung của các nết nhảy cao, nổ khi chết, phân thân, rình sau lưng.
 */
public final class NetNhayCao implements Net {
	/** Thời gian đứng khựng báo trước khi bật lên. */
	static final int KHUNG = 16;
	static final int BAY_TOI_DA = 60;
	static final double XA = 12;
	static final double CAO = 5;
	static final double NGANG_TOI_DA = 1.6;
	private static final int DO = 0xFF5252;

	@Override
	public void nhip(Con c, int nay) {
		Mob m = c.m;
		if (SoQuai.dangKhoa(m) || nay < c.nho[0] || !ranh(c) || NetDayLui.dangBan(m) || !(m.onGround() || m.isInWater())) return;
		ServerPlayer p = muc(c, tamNhay(c.p.so("luc"))); // chỉ nhảy khi với tới được chỗ người đứng
		if (p == null || Math.abs(p.getY() - m.getY()) > CAO || !m.hasLineOfSight(p)) return;
		c.nho[0] = nay + KHUNG + c.p.nguyen("nhip");
		ServerLevel w = c.w();
		Vec3 dich = p.position();
		double r = c.p.so("ban_kinh");
		DustParticleOptions bui = new DustParticleOptions(DO, 1.4f);
		khung(m, KHUNG);
		NetDayLui.ghim(m, KHUNG - 1); // buông trước tick bật nhảy, kẻo xoá mất vận tốc vừa đặt
		am(w, m.position(), SoundEvents.RAVAGER_ROAR, 1, 1.4f);
		Chu.nhanh(p, "Nó sắp giậm xuống, bước ra khỏi vòng đỏ!", ChatFormatting.GOLD);
		vong(w, bui, dich, r);
		Nhip2.lap(4, 4, i -> {
			if (!m.isAlive() || m.isRemoved()) return false;
			vong(w, bui, dich, r);
			hat(w, c.he.hat(), m.position().add(0, 0.2, 0), 8, 0.4, 0.1);
			return true;
		});
		Nhip2.sau(KHUNG, () -> batLen(c, dich));
	}

	private void batLen(Con c, Vec3 dich) {
		Mob m = c.m;
		if (!Bat.co("nd.quai") || !ranh(c) || DqQuai2.dangOm(m) || SoQuai.dangKhoa(m)) return; // vừa cắp được đồ hay vừa bị khoá thì bỏ cú bật
		ServerLevel w = c.w();
		double luc = c.p.so("luc");
		double dx = dich.x - m.getX(), dz = dich.z - m.getZ(), kc = Math.hypot(dx, dz);
		double v = vanTocNgang(kc, luc);
		khung(m, tickBay(luc)); // giữ chân trước rồi mới đặt vận tốc: khung xoá vận tốc ngang
		m.setDeltaMovement(kc < 0.01 ? 0 : dx / kc * v, luc, kc < 0.01 ? 0 : dz / kc * v);
		m.needsSync = true;
		am(w, m.position(), SoundEvents.GOAT_LONG_JUMP, 1.5f, 0.8f);
		Nhip2.lap(1, BAY_TOI_DA, i -> {
			if (!m.isAlive() || m.isRemoved() || m.level() != w) return false;
			m.fallDistance = 0; // tự nhảy thì không tự đau
			if (i < 5 || !(m.onGround() || m.isInWater())) return true;
			giam(c, dich);
			return false;
		});
	}

	private void giam(Con c, Vec3 dich) {
		Mob m = c.m;
		if (!Bat.co("nd.quai")) return;
		ServerLevel w = c.w();
		double r = c.p.so("ban_kinh");
		// đòn chỉ nổ trong vòng đã vẽ: tường, trần, nước cản cho rơi ra ngoài vòng thì hỏng đòn
		if (!trongVong(m.getX() - dich.x, m.getY() - dich.y, m.getZ() - dich.z, r)) {
			am(w, m.position(), SoundEvents.GENERIC_SMALL_FALL, 1, 0.8f);
			hat(w, ParticleTypes.POOF, m.position().add(0, 0.3, 0), 10, 0.3, 0.02);
			return;
		}
		am(w, dich, SoundEvents.MACE_SMASH_GROUND, 1.5f, 0.9f);
		hat(w, ParticleTypes.EXPLOSION, dich.add(0, 0.3, 0), 1, 0, 0);
		vong(w, ParticleTypes.CLOUD, dich, r);
		float st = (float) satThuong(c);
		for (ServerPlayer p : List.copyOf(w.players())) {
			if (!nhamDuoc(c, p) || !trongVong(p.getX() - dich.x, p.getY() - dich.y, p.getZ() - dich.z, r)) continue;
			// đỡ được bằng khiên thì không bị hất
			if (st > 0 && !DqQuai2.gay(m, p, st)) continue;
			// chuyển động của người chơi do máy họ tính: phải gửi vận tốc sang
			Vec3 tung = new Vec3(p.getDeltaMovement().x, 0.45, p.getDeltaMovement().z);
			p.setDeltaMovement(tung);
			if (p.connection != null) p.connection.send(new ClientboundSetEntityMotionPacket(p.getId(), tung));
		}
	}

	// ---------- Phép tính ----------
	/** Số tick ở trên không khi bật với vận tốc đứng luc (trọng lực 0,08 và cản 0,98 như game). */
	static int tickBay(double luc) {
		double y = 0, v = luc;
		int t = 0;
		do {
			y += v;
			v = (v - 0.08) * 0.98;
			t++;
		} while (y > 0 && t < BAY_TOI_DA);
		return t;
	}

	/** Vận tốc ngang để rơi cách chỗ bật khoảng kc khối: tick đầu còn chạm đất (cản 0,546), sau đó cản 0,91. */
	static double vanTocNgang(double kc, double luc) {
		return Math.max(0, Math.min(NGANG_TOI_DA, kc / quangMotDonVi(luc)));
	}

	/** Quãng ngang đi được trong một lần bật với vận tốc ngang đầu là 1. */
	private static double quangMotDonVi(double luc) {
		return 1 + 0.546 * (1 - Math.pow(0.91, tickBay(luc) - 1)) / 0.09;
	}

	/** Tầm xa nhất còn nhảy tới được với vận tốc đứng luc, không quá XA: xa hơn thì rơi hụt giữa đường. */
	static double tamNhay(double luc) {
		return Math.min(XA, NGANG_TOI_DA * quangMotDonVi(luc));
	}

	/** Lệch (dx, dy, dz) so với tâm đòn có nằm trong vòng bán kính r không. */
	static boolean trongVong(double dx, double dy, double dz, double r) {
		return Math.abs(dy) <= 2 && dx * dx + dz * dz <= r * r;
	}

	// ---------- Dùng chung ----------
	static boolean duocDanh(Player p) {
		return p.isAlive() && !p.isRemoved() && !p.isSpectator() && !p.isCreative() && !(p instanceof ServerPlayer x && Guc.dangGuc(x));
	}

	/** Con quái còn tự làm chiêu được: sống, không chở ai, không ngồi trên gì, chưa có chủ. */
	static boolean ranh(Con c) {
		Mob m = c.m;
		return m.isAlive() && !m.isRemoved() && !m.isVehicle() && !m.isPassenger() && !SoQuai.coChu(m);
	}

	/** Con này có được ra đòn lên người ấy không: loài không thù địch chỉ đánh người đã gây với nó. */
	static boolean nhamDuoc(Con c, ServerPlayer p) {
		if (!duocDanh(p) || p.level() != c.m.level()) return false;
		SoQuai.Loai l = SoQuai.loai(c.ma);
		return l != null && (l.dich() || c.m.getTarget() == p || c.m.getLastHurtByMob() == p);
	}

	/** Người gần nhất nhắm được trong tầm, ưu tiên người con quái đang đuổi; null khi không có ai. */
	static @Nullable ServerPlayer muc(Con c, double tam) {
		Mob m = c.m;
		if (m.getTarget() instanceof ServerPlayer p && m.distanceToSqr(p) <= tam * tam && nhamDuoc(c, p)) return p;
		ServerPlayer gan = null;
		double nhat = tam * tam;
		for (ServerPlayer p : c.w().players()) {
			double d = m.distanceToSqr(p);
			if (d <= nhat && nhamDuoc(c, p)) {
				nhat = d;
				gan = p;
			}
		}
		return gan;
	}

	/** Đứng khựng trong chừng ấy tick; hết giờ game tự trả, không để lại gì. Lúc bật nhảy cũng gọi hàm này nên nó không ghim thân tự lái: nơi báo trước đòn tự gọi NetDayLui.ghim. */
	static void khung(Mob m, int tick) {
		m.getNavigation().stop();
		m.setDeltaMovement(0, m.getDeltaMovement().y, 0);
		NetDayLui.cham(m, tick, NetDayLui.CAP_KHUNG);
	}

	/** Số sát thương một đòn của con này. */
	static double satThuong(Con c) {
		SoQuai.Loai l = SoQuai.loai(c.ma);
		var a = c.m.getAttribute(Attributes.ATTACK_DAMAGE);
		return danhChieu(l == null ? 0 : l.danh(), a == null ? null : a.getValue(), c.m.entityTags().contains(NetPhanThan.CON));
	}

	/** Loài đánh 0 thì chiêu không bao giờ đau, dù thân còn sức đánh riêng (ếch hiền giữ nó để ăn mồi). Còn lại lấy số đang có trên thân (null: thân không có). */
	static double danhChieu(double danhLoai, @Nullable Double tay, boolean conNho) {
		if (danhLoai <= 0) return 0;
		return tay != null ? tay : DqQuai2.danhCham(danhLoai, conNho);
	}

	static void hat(ServerLevel w, ParticleOptions loai, Vec3 o, int so, double toa, double toc) {
		w.sendParticles(loai, o.x, o.y, o.z, so, toa, toa, toa, toc);
	}

	static void vong(ServerLevel w, ParticleOptions loai, Vec3 tam, double r) {
		int n = (int) Math.ceil(r * 8);
		for (int i = 0; i < n; i++) {
			double g = i * Math.PI * 2 / n;
			w.sendParticles(loai, tam.x + Math.cos(g) * r, tam.y + 0.15, tam.z + Math.sin(g) * r, 1, 0, 0, 0, 0);
		}
	}

	static void am(ServerLevel w, Vec3 o, SoundEvent tieng, float to, float cao) {
		w.playSound(null, o.x, o.y, o.z, tieng, SoundSource.HOSTILE, to, cao);
	}
}
