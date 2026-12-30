package dq2vukhi;

import dq2nen.Chu;
import dq2nen.Nhip2;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Thuần Thú: một lần chuột phải vừa gọi thú của mình ở quanh về bên chân (con đang bị bảo ngồi thì để yên),
 * vừa dỗ thú hoang gần đó lẽo đẽo đi theo một lúc.
 */
public final class DongThuanThu implements Dong {
	/** Thú hoang trong tầm này thì dỗ được; đi xa quá BO khối thì nó thôi theo. */
	static final double TAM_DO = 10, BO = 24;
	/** Cứ NHIP tick nhắc đường một lần, LAN lần: tổng 30 giây. */
	static final int NHIP = 10, LAN = 60;
	private static final double CHAY = 1.2;

	@Override
	public boolean dung(Dung d) {
		ServerPlayer p = d.nguoi();
		ServerLevel w = p.level();
		// con đã đứng bên chân thì không tính, để nó không chiếm mất suất của con ở xa
		List<Mob> nha = quanh(p, DongLaoChem.TAM_QUET, m -> cuaMinh(p, m) && m.distanceToSqr(p) > 9);
		List<Mob> hoang = quanh(p, TAM_DO, DongThuanThu::thuHoang);
		// đang lơ lửng hay ngâm dung nham thì không kéo thú vào chỗ chết
		boolean dungYen = p.onGround() && !p.isInLava();
		int ve = 0;
		if (dungYen) for (Mob m : nha) {
			if (!duCho(w, m, p.position())) continue;
			m.getNavigation().stop();
			m.teleportTo(p.getX(), p.getY(), p.getZ());
			m.resetFallDistance();
			DongLaoChem.hat(w, d.he().hat(), DongLaoChem.giua(m), 8, 0.3);
			ve++;
		}
		if (ve == 0 && hoang.isEmpty()) {
			Chu.nhanh(p, loiTuChoi(!nha.isEmpty(), dungYen), ChatFormatting.GRAY);
			return false;
		}
		if (!hoang.isEmpty()) {
			// lần dỗ mới thay lần cũ; lần chỉ gọi thú nhà thì đàn đang theo vẫn theo
			double[] nho = d.nho();
			double lan = ++nho[0];
			for (Mob m : hoang) DongLaoChem.hat(w, ParticleTypes.HEART, m.position().add(0, m.getBbHeight() + 0.2, 0), 3, 0.25);
			List<Mob> theo = new ArrayList<>(hoang);
			dan(p, theo);
			Nhip2.lap(NHIP, LAN, i -> {
				if (nho[0] != lan || !DongLaoChem.conDuoc(p, w)) return false;
				theo.removeIf(m -> !m.isAlive() || m.level() != w || !thuHoang(m) || m.distanceToSqr(p) > BO * BO);
				dan(p, theo);
				return !theo.isEmpty();
			});
		}
		DongLaoChem.tieng(w, DongLaoChem.giua(p), d, 1.2F);
		Chu.nhanh(p, loiBao(ve, hoang.size()), ChatFormatting.GREEN);
		return true;
	}

	/** Chỗ đó đủ rộng cho con thú (chừa phần chân để bậc thang, phiến đá không bị tính); ngựa vào hầm hẹp là ngạt chết. */
	private static boolean duCho(ServerLevel w, Mob m, Vec3 cho) {
		AABB hop = m.getBoundingBox().move(cho.subtract(m.position()));
		return w.noCollision(m, hop.setMinY(hop.minY + Math.min(0.5, m.getBbHeight() / 2)));
	}

	/** Cho cả đàn tiến về người; tới sát rồi thì đứng lại. */
	private static void dan(ServerPlayer p, List<Mob> theo) {
		for (Mob m : theo) {
			if (m.distanceToSqr(p) > 9) m.getNavigation().moveTo(p, CHAY);
			else m.getNavigation().stop();
		}
	}

	/** Gần trước, nhiều nhất TOI_DA con. */
	private static List<Mob> quanh(ServerPlayer p, double tam, Predicate<Mob> chon) {
		return p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(tam), m -> m.isAlive() && chon.test(m))
			.stream().sorted(Comparator.comparingDouble(m -> m.distanceToSqr(p))).limit(DongLaoChem.TOI_DA).toList();
	}

	private static boolean cuaMinh(ServerPlayer p, Mob m) {
		return m instanceof OwnableEntity o && o.getOwner() == p && !(m instanceof TamableAnimal t && t.isOrderedToSit())
			&& !m.isLeashed() && !m.isPassenger() && !m.isVehicle();
	}

	private static boolean thuHoang(Mob m) {
		return m instanceof Animal && !(m instanceof Enemy) && !(m instanceof OwnableEntity o && o.getOwnerReference() != null)
			&& m.getTarget() == null && !m.isLeashed() && !m.isPassenger() && !m.isVehicle() && !theGiu(m.entityTags());
	}

	// ---- tính toán, thử được ngoài game

	/** Con do hệ khác giữ (trùm, trận, máy, quái 2.0) thì không dỗ. */
	static boolean theGiu(Set<String> the) {
		for (String t : the) if (t.startsWith("dq")) return true;
		return false;
	}

	/** Câu báo khi không làm được gì: xa là còn thú nhà ở xa chưa về được. */
	static String loiTuChoi(boolean xa, boolean dungYen) {
		if (!xa) return "Không có con thú nào cần gọi ở gần";
		return dungYen ? "Chỗ này chật quá, ra chỗ rộng rồi gọi thú về" : "Đứng xuống đất rồi mới gọi thú về được";
	}

	/** Câu báo sau khi dùng; ve là số thú nhà vừa về, hoang là số thú hoang đi theo. */
	static String loiBao(int ve, int hoang) {
		String a = ve > 0 ? ve + " con thú của bạn đã về bên chân" : "";
		String b = hoang > 0 ? hoang + " con thú hoang sẽ đi theo bạn " + NHIP * LAN / 20 + " giây, dẫn chúng về chuồng" : "";
		return a.isEmpty() ? b : b.isEmpty() ? a : a + ", " + b;
	}
}
