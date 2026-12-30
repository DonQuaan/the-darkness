package dq2coche;

import dq2nen.*;
import dqchung.*;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.Items;

/** Đội hình quái: đứa khoẻ đứng chắn trước đứa bắn và cứng hơn khi còn đứa bắn, đứa còn lại vòng ra sau lưng. */
public final class CcDoiHinhQuai implements CoChe {
	static final int CHE = 0, BAN = 1, VONG = 2;
	/** Quái đang trong đội hình: {vai, tick hết hạn}. */
	private static final Map<UUID, int[]> VAI = new HashMap<>();

	@Override
	public void mo(KhungCoChe k) {
		int bay = Math.max(2, k.nguyen("bay", 3)), thuong = k.nguyen("thuong", 1), tran = k.nguyen("tran", 8);
		double tam = CcDauDan.tam(k.so("tam", 12));
		k.dongServer(VAI::clear);
		k.moiNguoi(20, p -> {
			if (Guc.dangGuc(p)) return;
			List<Mob> toan = new ArrayList<>(p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(tam),
				m -> m instanceof PathfinderMob && !(m instanceof net.minecraft.world.entity.monster.Creeper) && m.getTarget() == p && CcDauDan.hopLe(m) && !CcDauDan.dangRoi(m.getUUID())));
			if (toan.size() < bay) return;
			toan.sort(Comparator.comparing(m -> m.getUUID())); // thứ tự cố định để vai không đổi qua lại
			int[] vai = chiaVai(toan.stream().map(CcDoiHinhQuai::banXa).toList(), toan.stream().map(m -> (double) m.getMaxHealth()).toList());
			int nay = Nhip2.tick();
			VAI.values().removeIf(v -> v[1] <= nay);
			double bx = 0, bz = 0;
			int[] dem = new int[3];
			for (int i = 0; i < vai.length; i++) {
				dem[vai[i]]++;
				if (vai[i] == BAN) { bx += toan.get(i).getX(); bz += toan.get(i).getZ(); }
			}
			var nhin = p.getLookAngle();
			for (int i = 0; i < vai.length; i++) {
				Mob m = toan.get(i);
				VAI.put(m.getUUID(), new int[] {vai[i], nay + 100});
				var hat = vai[i] == CHE ? ParticleTypes.ENCHANTED_HIT : vai[i] == BAN ? ParticleTypes.FLAME : ParticleTypes.SMOKE;
				p.level().sendParticles(hat, m.getX(), m.getY() + m.getBbHeight() + 0.3, m.getZ(), 4, 0.15, 0.05, 0.15, 0);
				double[] d = null;
				if (vai[i] == VONG) d = CcDauDan.huong(p.getX(), p.getZ(), p.getX() - nhin.x, p.getZ() - nhin.z, 3);
				else if (vai[i] == CHE && dem[BAN] > 0) {
					m.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 30, 0));
					d = CcDauDan.huong(p.getX(), p.getZ(), bx / dem[BAN], bz / dem[BAN], 2.5);
				}
				if (d != null && m.distanceToSqr(d[0], p.getY(), d[1]) > 9) m.getNavigation().moveTo(d[0], p.getY(), d[1], vai[i] == VONG ? 1.2 : 1);
			}
			if (k.hoi(p, "tran", 600)) k.nhanh(p, "Quái bày trận: " + dem[CHE] + " chắn, " + dem[BAN] + " bắn, " + dem[VONG] + " vòng sau"
				+ (dem[BAN] > 0 && dem[CHE] > 0 ? ". Hạ hết đứa bắn thì đứa chắn hết cứng." : ". Coi chừng sau lưng."), ChatFormatting.GOLD);
		});
		k.haQuai((p, e, nguon) -> {
			int[] v = VAI.remove(e.getUUID());
			if (v == null || v[0] != BAN || v[1] <= Nhip2.tick()) return;
			var chan = e.level().getEntitiesOfClass(Mob.class, e.getBoundingBox().inflate(tam), m -> m != e && m.isAlive() && conChan(VAI.get(m.getUUID()), Nhip2.tick()));
			if (chan.isEmpty()) return;
			HoSo.congSo(p, k.khoa("so"), 1);
			int duoc = k.tranGio(p, "thuong", thuong, tran);
			if (duoc > 0) k.qua(p, "nl:tro_canh", duoc);
			k.nhanh(p, duoc > 0 ? "Phá trận: đứa bắn đã ngã." : "Phá trận rồi, nhưng giờ này đã nhận đủ Tro Canh.", ChatFormatting.GREEN);
		});
		k.trang("minecraft:shield", (p, man) -> {
			man.them(Khoi.dong("Từ " + bay + " con cùng nhắm bạn sẽ chia vai. Tia lấp lánh: chắn phía trước. Lửa: bắn từ xa. Khói: vòng ra sau lưng."));
			man.them(Khoi.dong("Hạ đứa bắn khi đứa chắn còn sống để phá trận, được Tro Canh, tối đa " + tran + " mỗi giờ chơi."));
			man.them(Khoi.dong("Số lần phá trận: " + HoSo.docSo(p, k.khoa("so"))).mau("gold"));
		}, (p, nut) -> k.moTrang(p));
	}

	private static boolean banXa(Mob m) {
		var s = m.getMainHandItem();
		return m instanceof net.minecraft.world.entity.monster.Witch || m instanceof net.minecraft.world.entity.monster.Blaze || s.is(Items.BOW) || s.is(Items.CROSSBOW) || s.is(Items.TRIDENT);
	}

	static boolean conChan(int[] v, int nay) { return v != null && v[0] == CHE && v[1] > nay; } // vai chắn còn hạn
	/** Đứa bắn xa giữ vai bắn; số còn lại thì nửa máu dày hơn (làm tròn lên) chắn trước, nửa kia vòng sau. */
	static int[] chiaVai(List<Boolean> banXa, List<Double> mau) {
		int[] ra = new int[banXa.size()];
		List<Integer> gan = new ArrayList<>();
		for (int i = 0; i < ra.length; i++) {
			if (banXa.get(i)) ra[i] = BAN;
			else gan.add(i);
		}
		gan.sort(Comparator.comparingDouble(i -> -mau.get(i)));
		for (int i = 0; i < gan.size(); i++) ra[gan.get(i)] = i < (gan.size() + 1) / 2 ? CHE : VONG;
		return ra;
	}
}
