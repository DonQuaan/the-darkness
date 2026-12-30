package dqboss;

import dq2nen.Nhip2;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.entity.projectile.throwableitemprojectile.AbstractThrownPotion;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownExperienceBottle;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Vật người chơi đánh, bắn hoặc bấm được trong trận: dây trói, mắt xích, mồi nổ, cầu trả đạn, nến... Đây chỉ là khung vô hình nhận đòn;
 * hình nhìn thấy (Ve.khoi, Ve.mon) khuôn tự đặt đè lên. Vật tự hết theo song hoặc khi trận dọn.
 */
final class VatCham {
	interface Khi {
		/** luc: 0 tới 1, đòn đã hồi đầy tới đâu (đạn bắn trúng là 1); bam: chuột phải. Đếm nhát bằng nhat(luc). */
		void cham(ServerPlayer p, double luc, boolean bam);
	}

	/** Tên, đinh ba nhanh nhất bay chừng 3 khối mỗi tick: tìm rộng thêm ngần này để thấy cả mũi vừa bay xuyên qua khung. */
	private static final double TAM_DAN = 5;

	private record Cai(Tran t, Khi khi) {}

	private static final Map<UUID, Cai> DANG = new HashMap<>();
	private static final Map<UUID, Integer> VUA = new HashMap<>();
	private static boolean daNghe;

	private VatCham() {}

	/** day: điểm giữa mặt đáy. Trả vật để dời (setPos) hoặc gỡ (t.boVat); chạm trần vệt báo thì vật không vào thế giới, xem con(). */
	static Entity dat(Tran t, Vec3 day, double rong, double cao, int song, Khi khi) {
		nghe();
		String khung = String.format(Locale.ROOT, "{width:%.2ff,height:%.2ff,response:1b,Tags:[\"%s\"]}", rong, cao, DqBoss.VAT);
		Entity e = t.vatBao(Ve.tao(t.w, EntityTypes.INTERACTION, khung, day, 0), song);
		if (!con(t, e)) return e;
		DANG.put(e.getUUID(), new Cai(t, khi));
		Set<UUID> daTinh = new HashSet<>(); // đinh ba không mất đi nên phải nhớ, mỗi cú ném một nhát
		Nhip2.lap(1, song + 2, i -> {
			if (!con(t, e)) {
				DANG.remove(e.getUUID());
				return false;
			}
			AABB hop = e.getBoundingBox().inflate(0.4);
			for (Projectile x : t.w.getEntitiesOfClass(Projectile.class, hop.inflate(TAM_DAN))) {
				if (!quaKhung(hop, x.getBoundingBox(), x.tickCount == 0 ? x.position() : x.oldPosition(), x.position())) continue; // chưa chạy tick nào thì chỗ cũ chưa có nghĩa
				if (!(x.getOwner() instanceof ServerPlayer p) || !t.gan.contains(p) || x.entityTags().contains(DqBoss.VAT)) continue;
				if (!laDon(x) || !dangBay(x) || !daTinh.add(x.getUUID())) continue;
				if (!giuLai(x)) x.discard();
				khi.cham(p, 1, false);
				break;
			}
			return i < song;
		});
		return e;
	}

	/** Đạn đang chạm khung, hoặc đoạn vừa bay trong tick này cắt qua khung: chỉ xét chỗ dừng cuối tick thì tên kéo căng bay lọt qua khung hẹp. */
	static boolean quaKhung(AABB khung, AABB than, Vec3 truoc, Vec3 nay) {
		return khung.intersects(than) || khung.clip(truoc, nay).isPresent();
	}

	/** Đạn dùng để đánh. Thuốc ném, bình kinh nghiệm, ngọc ender, phao câu bay ngang thì để yên cho người chơi dùng. */
	static boolean laDon(Projectile x) {
		return !(x instanceof AbstractThrownPotion || x instanceof ThrownExperienceBottle || x instanceof ThrownEnderpearl || x instanceof FishingHook);
	}

	/** Đinh ba là món của người chơi, có khi đã phù phép: tính nhát rồi để nó rơi xuống cho nhặt lại. */
	static boolean giuLai(Projectile x) {
		return x instanceof ThrownTrident;
	}

	/** Tên đang cắm đất, đinh ba đang tự bay về tay, pháo đang đẩy người bay lượn: không phải một phát bắn. */
	private static boolean dangBay(Projectile x) {
		if (x instanceof FireworkRocketEntity f) return f.isShotAtAngle();
		if (!(x instanceof AbstractArrow m)) return true;
		return !m.isNoPhysics() && (m.tickCount <= 1 || m.position().distanceToSqr(m.oldPosition()) > 1e-6);
	}

	static boolean con(Tran t, Entity e) {
		return !e.isRemoved() && t.w.getEntity(e.getUUID()) == e;
	}

	/** Một nhát đầy lực là 1, bấm liên tục là 0,35: bấm nhanh không lợi hơn đánh đúng nhịp. Không tính theo sát thương để người mới và người đồ xịn cùng làm được. */
	static double nhat(double luc) {
		return luc >= 0.85 ? 1 : 0.35;
	}

	private static void nghe() {
		if (daNghe) return;
		daNghe = true;
		ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> VUA.remove(h.player.getUUID()));
		AttackEntityCallback.EVENT.register((ai, w, tay, e, hit) -> xuLy(ai, e, false));
		UseEntityCallback.EVENT.register((ai, w, tay, e, hit) -> tay == InteractionHand.MAIN_HAND ? xuLy(ai, e, true) : InteractionResult.PASS);
	}

	private static InteractionResult xuLy(Player ai, Entity e, boolean bam) {
		Cai c = DANG.get(e.getUUID());
		if (c == null || !(ai instanceof ServerPlayer p) || p.isSpectator() || !c.t.gan.contains(p)) return InteractionResult.PASS;
		int gio = Nhip2.tick();
		Integer truoc = VUA.put(p.getUUID(), gio);
		if (truoc != null && gio - truoc < 3) return InteractionResult.FAIL; // một cú bấm có thể tới hai lần
		double luc = bam ? 1 : p.getAttackStrengthScale(0.5f);
		if (!bam) p.resetAttackStrengthTicker(); // đòn bị chặn lại ở đây nên game không tự tính hồi
		c.khi.cham(p, luc, bam);
		return InteractionResult.FAIL;
	}
}
