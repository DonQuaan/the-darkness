package dq2vukhi;

import dq2nen.GayDon;
import dq2nen.He;
import dq2nen.Nhip2;
import dqchung.Guc;
import java.util.Comparator;
import java.util.List;
import java.util.function.ToDoubleFunction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Cứ đủ "moi" nhát đánh trúng thì nổ quanh mục tiêu. nho: [0] số nhát đã dồn, [1] tick của nhát vừa đếm.
 * Vài hàm dùng chung cho các dòng cùng nhóm (đếm nhịp, chọn mục tiêu gần, vòng hạt) cũng để ở đây.
 */
public final class DongNoLan implements Dong {
	static final int TRAN_MUC_TIEU = 8;

	@Override
	public void trung(Dung d, LivingEntity nan, DamageSource s, float st) {
		if (GayDon.duoc(d.nguoi(), nan)) nhat(d, nan);
	}

	/** Nhát kết liễu không đi qua trung nhưng vẫn là một nhát; con chết vì chiêu (kể cả vụ nổ này) thì không tính. */
	@Override
	public void ha(Dung d, LivingEntity nan) {
		if (!GayDon.dang() && nan.level() == d.nguoi().level() && laDich(nan)) nhat(d, nan);
	}

	private static void nhat(Dung d, LivingEntity nan) {
		ServerPlayer p = d.nguoi();
		ServerLevel w = p.level();
		He he = d.he();
		int moi = d.p().nguyen("moi");
		double truoc = d.nho()[0];
		boolean no = dem(d.nho(), Nhip2.tick(), moi);
		Vec3 tam = nan.getBoundingBox().getCenter();
		if (!no) {
			// còn đúng một nhát: báo bằng tiếng và hạt để người chơi chọn chỗ nổ
			if (d.nho()[0] != truoc && d.nho()[0] == moi - 1) {
				w.playSound(null, tam.x, tam.y, tam.z, he.tieng(), SoundSource.PLAYERS, 0.4f, 1.8f);
				w.sendParticles(he.hat(), nan.getX(), nan.getY(1.1), nan.getZ(), 6, 0.3, 0.1, 0.3, 0.01);
			}
			return;
		}
		double r = d.p().so("ban_kinh"), dame = GayDon.goc(p) * d.p().so("he");
		// nổ ở tick sau: không gây thêm đòn lên mục tiêu khi đòn đang đánh nó còn chưa xong
		Nhip2.sau(1, () -> {
			if (!conDo(p, w)) return;
			vongHat(w, he, tam, r);
			w.sendParticles(he.hat(), tam.x, tam.y, tam.z, 20, r / 3, 0.4, r / 3, 0.05);
			w.playSound(null, tam.x, tam.y, tam.z, he.tieng(), SoundSource.PLAYERS, 1f, 0.7f);
			for (LivingEntity e : quanh(w, p, tam, r, null)) danhPhu(p, e, dame);
		});
	}

	// ---- tính toán, thử được ngoài game

	/** true khi đã cách lần trước ít nhất cach tick (ô o của nho giữ tick cộng 1, 0 là chưa lần nào); true thì ghi lại luôn. */
	static boolean nhip(double[] nho, int o, int nay, int cach) {
		if (nho[o] != 0 && nay + 1 - nho[o] < cach) return false;
		nho[o] = nay + 1;
		return true;
	}

	/** Dồn một nhát (nhiều con trúng cùng một tick chỉ tính một nhát); true khi đủ moi nhát, và đếm lại từ đầu. */
	static boolean dem(double[] nho, int nay, int moi) {
		if (!nhip(nho, 1, nay, 1) || ++nho[0] < moi) return false;
		nho[0] = 0;
		return true;
	}

	/** Tối đa toiDa phần tử gần nhất, gần trước. */
	static <T> List<T> ganNhat(List<T> ds, ToDoubleFunction<T> cach, int toiDa) {
		return ds.stream().sorted(Comparator.comparingDouble(cach)).limit(toiDa).toList();
	}

	// ---- chạm vào game

	/** Người ra đòn còn đứng đó để hiệu ứng nổ chậm, kéo dài chạy tiếp. */
	static boolean conDo(ServerPlayer p, ServerLevel w) {
		return p.isAlive() && !p.isRemoved() && p.level() == w && !Guc.dangGuc(p);
	}

	/** Con vừa ngã có thuộc loại đánh được không; nó hết sống nên không hỏi GayDon.duoc được nữa. */
	static boolean laDich(LivingEntity e) {
		if (e instanceof Enemy || e instanceof Mob m && m.getTarget() instanceof Player) return true;
		for (String t : e.entityTags()) if (t.startsWith("dqboss") || t.startsWith("dq2.thu")) return true;
		return false;
	}

	/** Đòn phụ của dòng (nổ, lan, vùng, trả đòn): giữ nguyên nửa giây bất tử như trước đòn, để nhát đánh kế tiếp của cả đội không bị nuốt. */
	static boolean danhPhu(ServerPlayer p, LivingEntity e, double dame) {
		int cu = e.damageCooldownTime;
		boolean trung = GayDon.don(p, e, dame);
		e.damageCooldownTime = cu;
		return trung;
	}

	/** Mục tiêu đánh được trong bán kính r quanh tam, gần nhất trước, trừ con bo. */
	static List<LivingEntity> quanh(ServerLevel w, ServerPlayer p, Vec3 tam, double r, @Nullable Entity bo) {
		List<LivingEntity> ds = w.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(tam, r * 2, r * 2, r * 2),
			e -> e != bo && GayDon.duoc(p, e) && e.getBoundingBox().distanceToSqr(tam) <= r * r);
		return ganNhat(ds, e -> e.distanceToSqr(tam), TRAN_MUC_TIEU);
	}

	/** Vòng hạt bán kính r để thấy rõ chỗ bị đánh. */
	static void vongHat(ServerLevel w, He he, Vec3 tam, double r) {
		int so = (int) Math.ceil(r * 8);
		for (int i = 0; i < so; i++) {
			double goc = Math.PI * 2 * i / so;
			w.sendParticles(he.hat(), tam.x + Math.cos(goc) * r, tam.y + 0.15, tam.z + Math.sin(goc) * r, 1, 0, 0, 0, 0);
		}
	}
}
