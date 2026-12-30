package dq2quai;

import dq2nen.Bat;
import dq2nen.Chu;
import dq2nen.Nhip2;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/**
 * Chữa đồng đội: khựng lại, kéo một dây hạt xanh sang con bị thương gần nhất rồi hồi máu cho nó. Đánh trúng kẻ chữa trong lúc ấy là ngắt được,
 * nên gặp nó phải bỏ con đang đánh mà xử nó trước. Loài hiền đặt nguoi = 1 thì ngược lại: chỉ chữa người chơi, không bao giờ chữa quái.
 */
public final class NetChuaBan implements Net {
	static final int KHUNG = 16;
	/** Không quét đồng đội dày hơn chừng này tick. */
	private static final int NGHI_QUET = 40;
	/** Mỗi lần chữa người hồi chừng này máu (1 tim), và một người chỉ nhận một lần trong chừng này tick dù quanh mình có cả bầy. */
	static final float HOI_NGUOI = 2;
	static final int CACH_NGUOI = 80;
	/** Tick được chữa gần nhất của từng người. */
	private static final Map<UUID, Integer> DA_NHAN = new HashMap<>();

	static {
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> DA_NHAN.clear());
		Nhip2.RA.add(p -> DA_NHAN.remove(p.getUUID()));
	}

	@Override
	public void nhip(Con c, int nay) {
		if (nay < c.nho[0] || SoQuai.coChu(c.m) || NetDayLui.dangBan(c.m)) return;
		c.nho[0] = nay + NGHI_QUET;
		Mob m = c.m;
		double r = Math.min(16, c.p.so("ban_kinh"));
		boolean nguoi = c.p.nguyen("nguoi") == 1;
		List<? extends LivingEntity> ds = nguoi ? c.w().players().stream().filter(NetChuaBan::choNguoi).toList()
			: c.w().getEntitiesOfClass(Mob.class, m.getBoundingBox().inflate(r), e -> laBan(m, e));
		double[] xa = new double[ds.size()];
		for (int i = 0; i < xa.length; i++) xa[i] = m.distanceToSqr(ds.get(i));
		int chon = ganNhat(xa, r * r);
		if (chon < 0) return;
		LivingEntity ban = ds.get(chon);
		c.nho[0] = nay + Math.max(NGHI_QUET, c.p.nguyen("nhip"));
		float mau = m.getHealth();
		NetDayLui.khung(m, KHUNG);
		if (nguoi) NetDayLui.tieng(m, SoundEvents.AMETHYST_BLOCK_CHIME, 0.7f, 0.9f);
		else NetDayLui.tieng(m, SoundEvents.EVOKER_PREPARE_SUMMON, 0.8f, 1.6f);
		day(c, ban);
		if (!nguoi && c.w().getNearestPlayer(m, 16) instanceof ServerPlayer p) {
			Chu.nhanh(p, m.getName().getString() + " đang chữa cho đồng bọn, đánh trúng nó để ngắt!", ChatFormatting.GREEN);
		}
		Nhip2.lap(4, 3, i -> {
			if (!m.isAlive() || !ban.isAlive()) return false;
			day(c, ban);
			return true;
		});
		Nhip2.sau(KHUNG, () -> {
			if (!m.isAlive() || SoQuai.coChu(m) || !Bat.co("nd.quai")) return;
			// phù thuỷ uống thuốc giữa chừng máu vẫn tăng dù vừa trúng đòn: hỏi thêm lần bị đánh gần nhất
			boolean trung = m.getLastHurtByMob() != null && m.tickCount - m.getLastHurtByMobTimestamp() < KHUNG;
			if (biNgat(mau, m.getHealth(), trung)) {
				NetDayLui.tieng(m, SoundEvents.FIRE_EXTINGUISH, 0.6f, 1.2f);
				NetDayLui.vong(c, ParticleTypes.SMOKE);
				return;
			}
			if (ban.level() != m.level() || m.distanceTo(ban) > r + 2) return;
			if (ban instanceof ServerPlayer p) {
				// con khác có thể vừa chữa cho người này trong lúc nó đang khựng
				if (!choNguoi(p)) return;
				DA_NHAN.put(p.getUUID(), Nhip2.tick());
				p.heal(HOI_NGUOI);
				Chu.nhanh(p, m.getName().getString() + " vừa chữa cho bạn.", ChatFormatting.GREEN);
			} else {
				if (!(ban instanceof Mob b) || !laBan(m, b)) return;
				b.heal((float) luongHoi(b.getMaxHealth(), b.getHealth(), c.p.so("hoi")));
			}
			c.w().sendParticles(ParticleTypes.HEART, ban.getX(), ban.getY() + ban.getBbHeight() + 0.2, ban.getZ(), 4, 0.3, 0.2, 0.3, 0);
			NetDayLui.tieng(ban, SoundEvents.AMETHYST_BLOCK_CHIME, 1, 1.3f);
		});
	}

	/** Người chơi đang thiếu máu, còn đứng được, và chưa được con nào chữa trong CACH_NGUOI tick. */
	private static boolean choNguoi(ServerPlayer p) {
		return NetDayLui.danhDuoc(p) && !p.isRemoved() && canChua(p.getHealth(), p.getMaxHealth(), DA_NHAN.get(p.getUUID()), Nhip2.tick());
	}

	/** lan: tick được chữa gần nhất, null khi chưa lần nào. */
	static boolean canChua(float mau, float toiDa, @Nullable Integer lan, int nay) {
		return mau > 0 && mau < toiDa && (lan == null || nay - lan >= CACH_NGUOI);
	}

	/** Đồng đội đáng chữa: quái (của 2.0 hoặc thù địch sẵn) còn sống, đang thiếu máu, không thuộc trận boss, không phải thú của người. */
	private static boolean laBan(Mob toi, Mob e) {
		return e != toi && e.isAlive() && e.getHealth() < e.getMaxHealth() && (SoQuai.cua(e) != null || e instanceof Enemy) && e != toi.getTarget()
			&& !SoQuai.coChu(e) && !(e.getFirstPassenger() instanceof Player) && !(e instanceof WitherBoss) && !(e instanceof EnderDragon)
			&& !cuaTran(e.entityTags());
	}

	/** Boss, lính và vật của trận boss, trùm raid, con do máy hay cơ chế khác giữ: hồi cho chúng là phá việc của hệ kia. */
	static boolean cuaTran(Iterable<String> the) {
		for (String t : the) {
			if (t.startsWith("dqboss") || t.startsWith("dqraid.boss") || t.startsWith("dq2.boss") || t.startsWith("dq2.giu") || t.startsWith("dqmay.")) return true;
		}
		return false;
	}

	private static void day(Con c, LivingEntity ban) {
		Mob m = c.m;
		double y = m.getY() + m.getBbHeight() * 0.7, yBan = ban.getY() + ban.getBbHeight() * 0.7;
		for (int i = 0; i <= 8; i++) {
			double t = i / 8.0;
			c.w().sendParticles(ParticleTypes.HAPPY_VILLAGER, m.getX() + (ban.getX() - m.getX()) * t, y + (yBan - y) * t,
				m.getZ() + (ban.getZ() - m.getZ()) * t, 1, 0.05, 0.05, 0.05, 0);
		}
	}

	/** Vị trí số nhỏ nhất không quá tran; -1 khi không có. */
	static int ganNhat(double[] xa, double tran) {
		int chon = -1;
		for (int i = 0; i < xa.length; i++) if (xa[i] <= tran && (chon < 0 || xa[i] < xa[chon])) chon = i;
		return chon;
	}

	/** Trong lúc khựng mà bị đánh trúng hoặc mất máu thì hỏng phép. */
	static boolean biNgat(float mauTruoc, float mauSau, boolean biDanh) {
		return biDanh || mauSau < mauTruoc;
	}

	/** Hồi theo phần máu tối đa của con được chữa, không vượt chỗ đang thiếu. */
	static double luongHoi(double toiDa, double mau, double phan) {
		return Math.max(0, Math.min(toiDa - mau, toiDa * phan));
	}
}
