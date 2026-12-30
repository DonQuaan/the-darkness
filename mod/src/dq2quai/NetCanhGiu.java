package dq2quai;

import dq2nen.Chu;
import dq2nen.Nhip2;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Canh giữ một chỗ: bị dụ quá bán kính thì bỏ người, quay về; về tới nơi và được yên vài giây thì hồi máu. Muốn hạ nó phải đánh liền tay.
 * Chỗ canh lưu vào thẻ của con quái nên vùng nạp lại vẫn nhớ.
 */
public final class NetCanhGiu implements Net {
	static final String THE = "dq2.canh.";
	/** Đã quay về thì đi tới còn chừng này khối mới thôi. */
	private static final double VE_TOI = 2.5;
	private static final double CHO_HOI = 3.5;
	/** Số tick không ai đánh trúng thì mới hồi. */
	private static final int YEN = 60;
	/** Về mãi chừng này tick không tới (rơi hố, thân tự dời, mắc nước) thì về thẳng chỗ. */
	private static final int KET = 200;

	/** c.nho: ba số đầu là chỗ canh; số cuối 0 chưa biết, 1 đang canh, lớn hơn là đang về (tick bắt đầu về cộng 2). */
	@Override
	public void nhip(Con c, int nay) {
		Mob m = c.m;
		// quái trong trận phải xông lên; con đang cưỡi hay bị cưỡi không tự lái được
		if (SoQuai.coChu(m) || m.isNoAi() || m.isVehicle() || m.isPassenger() || m.entityTags().contains(SoQuai.THE_TRAN)) return;
		// người ta cố ý dắt đi: không giằng dây, chỗ canh là nơi được thả ra
		if (m.isLeashed()) {
			quenCho(c);
			return;
		}
		if (c.nho[3] == 0) nhoCho(c);
		Vec3 cho = new Vec3(c.nho[0] + 0.5, c.nho[1], c.nho[2] + 0.5);
		double xa = m.position().distanceTo(cho);
		// bị khoá thì không giành đường: coi như đang canh, mở khoá rồi mới tính chuyện quay về (không thì đồng hồ kẹt chạy mà nhấc nó về)
		boolean khoa = SoQuai.dangKhoa(m);
		boolean truoc = c.nho[3] > 1, ve = !khoa && dangVe(truoc, xa, c.p.so("ban_kinh"));
		if (!ve) c.nho[3] = 1;
		else if (!truoc) c.nho[3] = nay + 2;
		if (ve) {
			if (truoc && biKet(nay, c.nho[3] - 2)) {
				veThang(c, cho);
				return;
			}
			if (!truoc) {
				NetDayLui.tieng(m, SoundEvents.IRON_DOOR_CLOSE, 0.6f, 1.5f);
				NetDayLui.vong(c, ParticleTypes.SMOKE);
				// người đang đánh cần biết vì sao nó bỏ đi
				if (c.p.so("hoi") > 0 && m.getLastHurtByMob() instanceof ServerPlayer p) {
					Chu.nhanh(p, m.getName().getString() + " quay về chỗ canh, bám theo đánh kẻo nó hồi máu!", ChatFormatting.GRAY);
				}
			}
			keoVe(m, cho);
			// mục tiêu sẵn có của thân cứ vài tick lại nhắm người: giữ hướng về cho tới nhịp sau
			Nhip2.lap(2, 4, i -> {
				if (!m.isAlive() || SoQuai.dangKhoa(m)) return false;
				keoVe(m, cho);
				return true;
			});
			return;
		}
		// game tự xoá người đánh sau 100 tick và ghi lại mốc giờ lúc xoá, nên không còn người đánh nghĩa là đã yên lâu
		int yen = m.getLastHurtByMob() == null ? Integer.MAX_VALUE : m.tickCount - m.getLastHurtByMobTimestamp();
		if (c.p.so("hoi") > 0 && duocHoi(xa, m.getHealth(), m.getMaxHealth(), yen)) {
			m.heal((float) (m.getMaxHealth() * c.p.so("hoi")));
			c.w().sendParticles(ParticleTypes.HAPPY_VILLAGER, m.getX(), m.getY() + m.getBbHeight() * 0.7, m.getZ(), 5, 0.4, 0.4, 0.4, 0);
			if (nay % 40 < 10) NetDayLui.tieng(m, SoundEvents.AMETHYST_BLOCK_CHIME, 0.7f, 0.7f);
		}
		if (!khoa) duoi(c, cho);
	}

	/** Thân không biết đánh không tự đi tới người (khung không đuổi thay nết này): người còn trong vùng canh thì áp sát. */
	private static void duoi(Con c, Vec3 cho) {
		Mob m = c.m;
		LivingEntity dich = m.getTarget();
		if (dich == null || !dich.isAlive() || dich.position().distanceTo(cho) > c.p.so("ban_kinh")) return;
		SoQuai.Loai l = SoQuai.loai(c.ma);
		if (l == null || !DqQuai2.khungDanh(m, l, dich) || SoQuai.coNet(m, "giu_khoang_cach") || SoQuai.coNet(m, "rinh_sau")) return;
		DqQuai2.diToi(m, dich);
	}

	private static void keoVe(Mob m, Vec3 cho) {
		SoQuai.boNham(m);
		PathNavigation n = m.getNavigation();
		if (!n.isDone() && BlockPos.containing(cho).equals(n.getTargetPos())) return;
		if (!n.moveTo(cho.x, cho.y, cho.z, 1.2)) m.getMoveControl().setWantedPosition(cho.x, cho.y, cho.z, 1);
	}

	/** Về thẳng chỗ. Chỗ ấy đã bị lấp (xây đè, qua cổng sang chiều khác) thì canh luôn chỗ đang đứng, không nhét con quái vào khối. */
	private static void veThang(Con c, Vec3 cho) {
		Mob m = c.m;
		// nhích lên cho chỗ canh trên tấm nửa khối hay đường mòn
		for (double len : new double[] {0, 0.5, 1}) {
			Vec3 o = cho.add(0, len, 0);
			if (!c.w().noCollision(m, m.getBoundingBox().move(o.subtract(m.position())))) continue;
			NetDayLui.vong(c, ParticleTypes.POOF);
			m.teleportTo(o.x, o.y, o.z);
			NetDayLui.tieng(m, SoundEvents.IRON_DOOR_CLOSE, 0.6f, 1.5f);
			c.nho[3] = 1;
			return;
		}
		quenCho(c);
	}

	private static void quenCho(Con c) {
		for (String t : List.copyOf(c.m.entityTags())) if (t.startsWith(THE)) c.m.removeTag(t);
		c.nho[3] = 0;
	}

	private static void nhoCho(Con c) {
		int[] cho = null;
		for (String t : c.m.entityTags()) if ((cho = docThe(t)) != null) break;
		if (cho == null) {
			BlockPos o = c.m.blockPosition();
			cho = new int[] {o.getX(), o.getY(), o.getZ()};
			c.m.addTag(maThe(cho[0], cho[1], cho[2]));
		}
		System.arraycopy(cho, 0, c.nho, 0, 3);
		c.nho[3] = 1;
	}

	static String maThe(int x, int y, int z) {
		return THE + x + "." + y + "." + z;
	}

	/** Toạ độ trong thẻ chỗ canh; null khi không phải thẻ ấy hoặc thẻ hỏng. */
	static int @Nullable [] docThe(String the) {
		if (!the.startsWith(THE)) return null;
		String[] s = the.substring(THE.length()).split("\\.");
		if (s.length != 3) return null;
		try {
			return new int[] {Integer.parseInt(s[0]), Integer.parseInt(s[1]), Integer.parseInt(s[2])};
		} catch (NumberFormatException e) {
			return null;
		}
	}

	/** Ra quá bán kính thì quay về, và đã quay về thì đi cho tới chỗ. */
	static boolean dangVe(boolean dang, double xa, double banKinh) {
		return xa > banKinh || dang && xa > VE_TOI;
	}

	static boolean biKet(int nay, int tu) {
		return nay - tu >= KET;
	}

	static boolean duocHoi(double xa, double mau, double toiDa, int tuBiDanh) {
		return xa <= CHO_HOI && mau < toiDa && tuBiDanh >= YEN;
	}
}
