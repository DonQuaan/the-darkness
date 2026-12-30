package dq2quai;

import dq2nen.Bat;
import dq2nen.Chu;
import dq2nen.Nhip2;
import dq2nen.SuatQuai;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.cubemob.AbstractCubeMob;

/**
 * Phân thân: còn nửa máu thì đứng khựng, phồng lên rồi tách ra mấy con nhỏ. Dứt điểm trong lúc nó khựng thì không tách được.
 * Con nhỏ mang thẻ dq2.con: không tách tiếp, không rơi đồ, không cho nguyên liệu, tính chung một suất của toàn server.
 */
public final class NetPhanThan implements Net {
	static final int KHUNG = 16;
	/** Đã tách rồi, hoặc là con con: không tách nữa. Thẻ được lưu cùng con quái. */
	static final String DA_TACH = "dq2.tach";
	static final String CON = "dq2.con";
	/** Con nhỏ đánh bằng chừng này phần của mẹ. */
	static final double PHAN_DANH = 0.6;
	/** Thẻ của con do nết gọi bầy gọi ra: cũng không tách. */
	private static final String DUOC_GOI = "dq2.goibay";
	/** Suất riêng cho con tách ra (SuatQuai: tối đa 30 con cùng sống). */
	private static final UUID SUAT = UUID.nameUUIDFromBytes("dq2.phan_than".getBytes(StandardCharsets.UTF_8));

	@Override
	public void nhip(Con c, int nay) {
		Mob m = c.m;
		if (c.nho[0] != 0 || m.entityTags().contains(DA_TACH) || m.entityTags().contains(DUOC_GOI) || !NetNhayCao.ranh(c) || !toiNguong(m.getHealth(), m.getMaxHealth()) || SuatQuai.con(SUAT) <= 0 || !GoiQuai2.sinhThemDuoc(c)) return;
		c.nho[0] = 1;
		ServerLevel w = c.w();
		NetNhayCao.khung(m, KHUNG);
		NetDayLui.ghim(m, KHUNG);
		NetNhayCao.am(w, m.position(), SoundEvents.ILLUSIONER_PREPARE_MIRROR, 1.5f, 1.2f);
		for (ServerPlayer p : w.players())
			if (NetNhayCao.duocDanh(p) && p.distanceToSqr(m) <= 144) Chu.nhanh(p, "Nó sắp tách ra! Lùi lại rồi dọn từng con nhỏ.", ChatFormatting.GOLD);
		Nhip2.lap(3, 5, i -> {
			if (!m.isAlive() || m.isRemoved()) return false;
			NetNhayCao.vong(w, c.he.hat(), m.position().add(0, m.getBbHeight() * 0.5, 0), 0.6 + 0.2 * i);
			return true;
		});
		Nhip2.sau(KHUNG, () -> tach(c));
	}

	/** Con nhỏ thân nhầy không tách đôi tiếp lúc chết: bản tách của game không mang bảng rơi đồ rỗng nên sẽ rơi đồ. */
	@Override
	public void chet(Con c, DamageSource s) {
		if (c.m.entityTags().contains(CON) && c.m instanceof AbstractCubeMob x) x.setSize(1, false);
	}

	private void tach(Con c) {
		Mob m = c.m;
		SoQuai.Loai l = SoQuai.loai(c.ma);
		int so = soTach(c.p.nguyen("so"), SuatQuai.con(SUAT));
		if (l == null || so == 0 || !Bat.co("nd.quai") || !NetNhayCao.ranh(c)) {
			c.nho[0] = 0;
			return;
		}
		ServerLevel w = c.w();
		m.addTag(DA_TACH);
		nhoLai(m, -0.15);
		NetNhayCao.am(w, m.position(), SoundEvents.SLIME_SQUISH, 1.5f, 0.8f);
		NetNhayCao.hat(w, ParticleTypes.POOF, m.position().add(0, 0.5, 0), 20, 0.5, 0.05);
		double mau = Math.max(1, l.mau() * c.p.so("mau"));
		for (int i = 0; i < so; i++) sinhCon(c, l, mau, choDung(i, so));
	}

	private static void sinhCon(Con c, SoQuai.Loai l, double mau, double[] lech) {
		Mob me = c.m;
		ServerLevel w = c.w();
		CompoundTag nbt = new CompoundTag();
		nbt.putBoolean("CanPickUpLoot", false);
		SoQuai.khongRoi(nbt, me.getUUID());
		Entity e = EntityType.loadEntityRecursive(l.than(), nbt, w, EntitySpawnReason.EVENT, x -> x);
		if (!(e instanceof Mob con)) return;
		con.snapTo(me.getX() + lech[0], me.getY(), me.getZ() + lech[1], me.getYRot(), 0);
		con.addTag(DA_TACH);
		con.addTag(CON);
		con.addTag("quantri.spawner"); // khung không cho nguyên liệu và món từ con mang thẻ này
		if (!SoQuai.mac(con, l.ma(), null)) return;
		var toiDa = con.getAttribute(Attributes.MAX_HEALTH);
		if (toiDa != null) toiDa.setBaseValue(mau);
		var danh = con.getAttribute(Attributes.ATTACK_DAMAGE);
		if (danh != null) danh.setBaseValue(l.danh() * PHAN_DANH);
		nhoLai(con, -0.35);
		con.setHealth(con.getMaxHealth());
		con.skipDropExperience();
		if (!w.noCollision(con)) con.snapTo(me.getX(), me.getY(), me.getZ(), me.getYRot(), 0);
		if (!w.addFreshEntity(con)) {
			SoQuai.bo(con);
			return;
		}
		SuatQuai.nhan(SUAT, con);
		if (me.getTarget() != null) SoQuai.nham(con, me.getTarget());
	}

	private static void nhoLai(Mob m, double them) {
		var co = m.getAttribute(Attributes.SCALE);
		if (co != null) co.addOrReplacePermanentModifier(new AttributeModifier(Identifier.fromNamespaceAndPath("dq2", "tach"), them, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
	}

	// ---------- Phép tính ----------
	/** Còn sống và đã mất ít nhất nửa máu. */
	static boolean toiNguong(float mau, float toiDa) {
		return mau > 0 && mau * 2 <= toiDa;
	}

	/** Số con tách được: theo tham số, không quá suất còn lại. */
	static int soTach(int so, int suat) {
		return Math.max(0, Math.min(so, suat));
	}

	/** Chỗ đứng (lệch x, z) của con thứ i trong so con, chia đều quanh mẹ. */
	static double[] choDung(int i, int so) {
		double g = i * Math.PI * 2 / Math.max(1, so);
		return new double[] {Math.cos(g) * 1.2, Math.sin(g) * 1.2};
	}
}
