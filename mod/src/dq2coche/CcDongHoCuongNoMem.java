package dq2coche;

import dq2nen.Chu;
import dq2nen.CoChe;
import dq2nen.KhungCoChe;
import dq2nen.Nhip2;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.Khoi;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** Đồng hồ cuồng nộ mềm: trận kéo quá lâu thì boss thêm từng chiêu có báo trước, không chiêu nào gây sát thương hay giết ngay. */
public final class CcDongHoCuongNoMem implements CoChe {
	private static final class Phien {
		final Mob m;
		final int dau = Nhip2.tick();
		int luc, bac, ke;
		Phien(Mob m) { this.m = m; }
	}

	private final Map<UUID, Phien> phien = new HashMap<>();

	@Override
	public void mo(KhungCoChe k) {
		int m1 = k.nguyen("moc1", 240), m2 = k.nguyen("moc2", 420), m3 = k.nguyen("moc3", 600), nhip = k.nguyen("nhip", 8) * 20, bao = k.nguyen("bao", 40);
		int tro = k.nguyen("tro", 8), tran = k.nguyen("tran_tro", 24);
		k.dongServer(phien::clear);
		k.lopDon(d -> {
			LivingEntity e = d.doi();
			if (e instanceof Mob m && !CcCapBossCongSinh.maBoss(m.entityTags()).isEmpty()) phien.computeIfAbsent(m.getUUID(), u -> new Phien(m)).luc = Nhip2.tick();
			return 1;
		});
		k.moiNhip(20, s -> {
			int nay = Nhip2.tick();
			phien.values().removeIf(t -> t.m.isRemoved() || nay - t.luc > 1200);
			for (Phien t : phien.values()) {
				List<ServerPlayer> ds = CcCapBossCongSinh.quanh(t.m, 32);
				int bac = nac((nay - t.dau) / 20, m1, m2, m3);
				if (!ds.isEmpty()) t.luc = nay; // còn người ở quanh thì đồng hồ không tính lại
				if (!t.m.isAlive() || ds.isEmpty() || bac == 0) continue;
				if (bac > t.bac) {
					t.bac = bac;
					String them = bac == 1 ? "Vòng khí hiện dưới chân: bước ra khỏi vòng." : bac == 2 ? "Thêm vòng lửa quanh boss: thấy lửa thì lùi ra xa." : "Vòng kéo đến dồn dập: đừng đứng yên một chỗ.";
					for (ServerPlayer p : ds) Chu.chat(p, "Trận đã kéo dài, boss nổi giận nấc " + bac + ". " + them, ChatFormatting.GOLD);
				}
				if (nay < t.ke) continue;
				t.ke = nay + cach(bac, nhip); // boss tự rũ mọi hiệu ứng nên nấc cuối dồn nhịp chứ không buff
				for (ServerPlayer p : ds) vong(k, t.m, p.position(), 2.5, bao, ParticleTypes.CLOUD);
				if (bac >= 2) vong(k, t.m, t.m.position(), 6, bao, ParticleTypes.FLAME);
			}
		});
		k.bossHa((s, ma, duCong, lanDau, trongRaid) -> {
			Phien t = phien.values().stream().filter(x -> !x.m.isAlive() && CcCapBossCongSinh.maBoss(x.m.entityTags()).equals(ma)).findFirst().orElse(null);
			if (t == null) return;
			phien.remove(t.m.getUUID());
			int giay = (Nhip2.tick() - t.dau) / 20;
			if (giay >= m1) return;
			for (UUID u : duCong) {
				ServerPlayer p = s.getPlayerList().getPlayer(u);
				if (p == null) continue;
				long cu = HoSo.docSo(p, k.khoa("nhanh"));
				if (cu == 0 || giay < cu) HoSo.ghiSo(p, k.khoa("nhanh"), Math.max(1, giay));
				int duoc = k.tranGio(p, "tro", tro, tran);
				if (duoc > 0) k.qua(p, "nl:tro_canh", duoc);
			}
		});
		k.trang("minecraft:clock", (p, man) -> {
			man.them(Khoi.dong("Boss thêm chiêu sau " + m1 + " giây, " + m2 + " giây và " + m3 + " giây giao chiến. Không chiêu nào giết ngay."))
				.them(Khoi.dong("Hạ boss trước " + m1 + " giây thì có Tro Canh. Vắng 60 giây thì đồng hồ tính lại."));
			for (Phien t : phien.values()) if (t.m.level() == p.level() && t.m.distanceToSqr(p) <= 1024)
				man.them(Khoi.thanh("Trận đang đánh: " + (Nhip2.tick() - t.dau) / 20 + " / " + m1 + " giây", (Nhip2.tick() - t.dau) / 20.0 / m1).mau("red"));
			long nhanh = HoSo.docSo(p, k.khoa("nhanh"));
			man.them(Khoi.dong(nhanh == 0 ? "Bạn chưa hạ boss nào kịp giờ." : "Trận nhanh nhất của bạn: " + nhanh + " giây.").mau("gold"));
		}, (p, nut) -> {});
	}

	/** Vẽ vòng báo trước; hết giờ báo ai còn đứng trong vòng bị hất ra và chậm lại. */
	private static void vong(KhungCoChe k, Mob boss, Vec3 c, double r, int bao, SimpleParticleType hat) {
		ServerLevel w = (ServerLevel) boss.level();
		ve(w, c, r, hat);
		k.sau(bao / 2, () -> { // hạt tắt nhanh: vẽ lại giữa chừng cho vòng còn đó tới lúc chạm
			if (boss.isAlive()) ve(w, c, r, hat);
		});
		w.playSound(null, c.x, c.y, c.z, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.HOSTILE, 1, 0.6f);
		k.sau(bao, () -> {
			if (boss.isAlive()) for (ServerPlayer p : w.players()) { // boss ngã rồi thì vòng tan
				if (!p.isAlive() || p.isSpectator() || Guc.dangGuc(p) || Math.abs(p.getY() - c.y) > 3 || !trong(p.getX() - c.x, p.getZ() - c.z, r)) continue;
				Vec3 v = new Vec3(p.getX() - c.x, 0, p.getZ() - c.z).normalize().scale(0.6).add(0, 0.45, 0);
				p.setDeltaMovement(v);
				if (p.connection != null) p.connection.send(new ClientboundSetEntityMotionPacket(p.getId(), v));
				p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 1));
				k.nhanh(p, "Bạn còn đứng trong vòng nên bị hất và làm chậm.", ChatFormatting.RED);
			}
		});
	}

	private static void ve(ServerLevel w, Vec3 c, double r, SimpleParticleType hat) {
		for (int i = 0; i < 24; i++) w.sendParticles(hat, c.x + r * Math.cos(i * Math.PI / 12), c.y + 0.2, c.z + r * Math.sin(i * Math.PI / 12), 3, 0.05, 0.05, 0.05, 0);
	}

	/** Số tick giữa hai đợt vòng: từ nấc 3 thì dồn gấp đôi, nhưng không dưới 3 giây để còn kịp bước ra. */
	static int cach(int bac, int nhip) {
		return bac >= 3 ? Math.max(60, nhip / 2) : nhip;
	}

	static int nac(int giay, int m1, int m2, int m3) {
		return giay >= m3 ? 3 : giay >= m2 ? 2 : giay >= m1 ? 1 : 0;
	}

	static boolean trong(double dx, double dz, double r) {
		return dx * dx + dz * dz <= r * r;
	}
}
