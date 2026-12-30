package dq2quai;

import dq2nen.Nhip2;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * Nết "đi theo đàn": rảnh thì xúm lại gần đồng loại; mỗi con cùng loài trong ban_kinh khối cộng thêm gay phần sức đánh, tối đa năm con. Đầu chúng
 * bốc hạt càng nhiều thì đàn càng đông. Người chơi phải tách đàn ra mà đánh từng con.
 */
public final class NetTheoDan implements Net {
	static final int DAN_TOI_DA = 5;
	/** Cách nhau chừng này tick mới đếm lại đàn. */
	private static final int QUET = 40;
	/** Xa đồng loại gần nhất quá chừng này (bình phương khoảng cách) thì lại gần. */
	private static final double ROI_DAN = 16;
	static final Identifier DAN = Identifier.fromNamespaceAndPath("dq2", "dan");

	// nho[0]: tick đếm lại; nho[1]: số đồng loại đang tính
	@Override
	public void nhip(Con c, int nay) {
		if (nay >= c.nho[0]) {
			c.nho[0] = nay + QUET;
			xet(c);
		}
		if (c.nho[1] > 0 && c.m.getTarget() instanceof ServerPlayer)
			c.w().sendParticles(c.he.hat(), c.m.getX(), c.m.getY() + c.m.getBbHeight() + 0.25, c.m.getZ(), c.nho[1], 0.2, 0.05, 0.2, 0);
	}

	private static void xet(Con c) {
		Mob m = c.m;
		String the = SoQuai.THE + c.ma;
		List<Mob> dan = c.w().getEntitiesOfClass(Mob.class, m.getBoundingBox().inflate(Math.min(16, c.p.so("ban_kinh"))),
			x -> x != m && x.isAlive() && x.entityTags().contains(the));
		int so = soDan(dan.size());
		if (so > c.nho[1]) c.w().playSound(null, m.getX(), m.getY(), m.getZ(), c.he.tieng(), SoundSource.HOSTILE, 0.7f, 0.7f + 0.1f * so);
		c.nho[1] = so;
		// cộng số cố định, không lưu cùng con quái: nạp lại thì đếm lại từ đầu
		AttributeInstance a = m.getAttribute(Attributes.ATTACK_DAMAGE);
		if (a != null) {
			if (so == 0) a.removeModifier(DAN);
			else a.addOrUpdateTransientModifier(new AttributeModifier(DAN, themDanh(a.getBaseValue(), c.p.so("gay"), so), AttributeModifier.Operation.ADD_VALUE));
		}
		if (m.getTarget() != null || SoQuai.dangKhoa(m) || NetSoSang.boQua(m)) return;
		Mob gan = null;
		for (Mob x : dan) if (gan == null || m.distanceToSqr(x) < m.distanceToSqr(gan)) gan = x;
		if (gan != null && m.distanceToSqr(gan) > ROI_DAN) m.getNavigation().moveTo(gan, 1);
	}

	/**
	 * Thân không có sát thương tay thì khung gây đòn chạm bằng số của loài: bù phần đàn bằng một đòn lớn hơn ngay sau đó, game chỉ trừ phần chênh
	 * (người vừa trúng còn đang trong nhịp miễn đòn).
	 */
	@Override
	public void danhTrung(Con c, LivingEntity nan, float st) {
		SoQuai.Song s = SoQuai.cua(c.m);
		if (s == null || !c.m.isAlive() || !canBu(s.chamLuc, Nhip2.tick(), c.nho[1], st)) return;
		double goc = DqQuai2.phanCon(c.m, s.loai.danh());
		DqQuai2.gay(c.m, nan, goc + themDanh(goc, c.p.so("gay"), c.nho[1]));
	}

	/**
	 * Chỉ bù cho đúng đòn chạm vừa gây ở tick này. Đòn khác của con quái (vật ném, cú giậm, đòn tay) mà bù thì người đứng xa cũng ăn thêm nguyên
	 * một đòn chạm.
	 */
	static boolean canBu(int chamLuc, int nay, int dan, float st) {
		return chamLuc == nay && dan > 0 && st > 0;
	}

	static int soDan(int dem) {
		return Math.max(0, Math.min(DAN_TOI_DA, dem));
	}

	/** Phần sức đánh cộng thêm nhờ đàn. */
	static double themDanh(double goc, double gay, int dan) {
		return goc * gay * soDan(dan);
	}
}
