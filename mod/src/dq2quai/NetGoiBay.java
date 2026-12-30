package dq2quai;

import dq2nen.Bat;
import dq2nen.Chu;
import dq2nen.Nhip2;
import dq2nen.SuatQuai;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;

/**
 * Gọi bầy: máu tụt tới ngưỡng "mau" thì đứng khựng hô một hồi rồi gọi "so" con cùng loài; hạ nó trong lúc đang hô là chặn được.
 * Mỗi đợt một lần: phải hồi máu lên lại trên ngưỡng và hết "nhip" tick mới tính đợt mới. Con được gọi ra máu chỉ bằng nửa, không gọi tiếp,
 * không rơi đồ, không tính điểm; con mẹ chết thì tan theo ngay, còn không thì hết trận một lúc mới tự tan.
 */
public final class NetGoiBay implements Net {
	/** Thẻ của con được gọi ra. */
	static final String THE_DUOC_GOI = "dq2.goibay";
	/** Con được gọi mang cả thẻ quái lồng: các hệ thưởng khi hạ quái đều bỏ qua nó, không thì thành chỗ cày vô tận. */
	static final List<String> THE_CUA_CON = List.of(THE_DUOC_GOI, "quantri.spawner");
	/** Đầu thẻ ghi con mẹ của con được gọi, lưu cùng con quái: vùng ngủ rồi tỉnh, mẹ chết thì nó vẫn tan theo. */
	private static final String THE_ME = "dq2.goibay.";
	/** Thẻ của con mẹ đã gọi trong đợt này, lưu cùng con quái: đi xa rồi quay lại không gọi thêm được. */
	private static final String DA_GOI = "dq2.dagoi";
	static final int TOI_DA_MOI_ME = 4;
	private static final int KHUNG = 24;
	private static final int TUOI_THO = 1800, YEN = 200;
	private static final double TAM = 16;

	@Override
	public void nhip(Con c, int nay) {
		Mob m = c.m;
		if (m.entityTags().contains(THE_DUOC_GOI)) {
			m.skipDropExperience(); // cờ này không được lưu, nạp lại vùng là mất
			if (hetHan(m.tickCount, m.tickCount - m.getLastHurtByMobTimestamp()) && !m.isVehicle() && !SoQuai.coChu(m)) {
				tan(m);
			}
			return;
		}
		if (m.entityTags().contains(NetPhanThan.CON)) return; // con nhỏ tách ra không gọi thêm bầy
		// nho[1]: tick sớm nhất được mở đợt mới
		double nguong = c.p.so("mau");
		if (moDotMoi(m.getHealth(), m.getMaxHealth(), nguong, m.entityTags().contains(DA_GOI), nay, c.nho[1])) m.removeTag(DA_GOI);
		if (!duocGoi(m.getHealth(), m.getMaxHealth(), nguong, m.entityTags().contains(DA_GOI), nay, c.nho[1])) return;
		if (NetGiuKhoangCach.boQua(m) || NetGiuKhoangCach.dangKhung(m) || NetGiuKhoangCach.mucTieu(c, TAM) == null) return;
		if (soGoi(c.p.nguyen("so"), SuatQuai.dangSong(m.getUUID()), SuatQuai.con(m.getUUID())) == 0 || !GoiQuai2.sinhThemDuoc(c)) return;
		m.addTag(DA_GOI);
		c.nho[1] = nay + c.p.nguyen("nhip");
		baoTruoc(c);
		ServerLevel w = c.w();
		Nhip2.sau(KHUNG, () -> {
			if (m.isAlive() && !m.isRemoved() && m.level() == w && Bat.co("nd.quai") && !NetGiuKhoangCach.boQua(m)) goi(c);
		});
	}

	/** Mẹ chết thì mọi con nó gọi ra tan ngay: gỡ thẳng chứ không giết, nên không rơi đồ, không ra kinh nghiệm, không tính là hạ quái. */
	@Override
	public void chet(Con c, DamageSource s) {
		String the = theMe(c.m.getUUID());
		// chọn xong mới gỡ: gỡ con nào là sổ bớt con ấy. Con vừa được thuần (vẹt, sói) còn trong sổ tới lượt xét kế nhưng đã là thú của người chơi
		List<Mob> con = SoQuai.SO.values().stream().map(x -> x.m).filter(m -> m != c.m && m.isAlive() && !SoQuai.coChu(m) && m.entityTags().contains(the)).toList();
		con.forEach(NetGoiBay::tan);
	}

	private static void tan(Mob m) {
		if (m.level() instanceof ServerLevel w) w.sendParticles(ParticleTypes.POOF, m.getX(), m.getY() + m.getBbHeight() / 2, m.getZ(), 12, 0.3, 0.4, 0.3, 0.02);
		if (m.isLeashed()) m.dropLeash(); // dây là của người chơi
		m.discard();
	}

	static String theMe(UUID me) {
		return THE_ME + me;
	}

	static boolean duocGoi(double mau, double toiDa, double nguong, boolean daGoi, int nay, int henSau) {
		return !daGoi && nay >= henSau && mau > 0 && mau <= toiDa * nguong;
	}

	static boolean moDotMoi(double mau, double toiDa, double nguong, boolean daGoi, int nay, int henSau) {
		return daGoi && nay >= henSau && mau > toiDa * nguong;
	}

	/** Số con gọi được lần này, sau khi trừ con còn sống của chính mẹ và suất chung. */
	static int soGoi(int so, int dangSong, int conSuat) {
		return Math.max(0, Math.min(Math.min(so, TOI_DA_MOI_ME - dangSong), conSuat));
	}

	static boolean hetHan(int tuoi, int tuBiDanh) {
		return tuoi > TUOI_THO && tuBiDanh > YEN;
	}

	private static void baoTruoc(Con c) {
		Mob m = c.m;
		ServerLevel w = c.w();
		NetGiuKhoangCach.khung(m, KHUNG);
		w.playSound(null, m.getX(), m.getY(), m.getZ(), SoundEvents.EVOKER_PREPARE_SUMMON, SoundSource.HOSTILE, 1.2f, 1f);
		w.playSound(null, m.getX(), m.getY(), m.getZ(), c.he.tieng(), SoundSource.HOSTILE, 1f, 0.7f);
		Nhip2.lap(4, KHUNG / 4, i -> {
			if (!m.isAlive() || m.isRemoved()) return false;
			m.getNavigation().stop();
			double r = 0.8 + i * 0.25;
			for (int k = 0; k < 12; k++) w.sendParticles(c.he.hat(), m.getX() + r * Math.cos(k * Math.PI / 6), m.getY() + 0.2, m.getZ() + r * Math.sin(k * Math.PI / 6), 1, 0, 0.1, 0, 0);
			return true;
		});
		SoQuai.Loai l = SoQuai.loai(c.ma);
		if (l == null) return;
		for (ServerPlayer p : w.players()) if (m.distanceToSqr(p) <= TAM * TAM) Chu.nhanh(p, l.ten() + " đang gọi bầy! Cứ dồn đánh nó, nó chết là bầy tan.", ChatFormatting.GOLD);
	}

	/** Qua GoiQuai2 để có chỗ đứng an toàn và tính suất theo con mẹ; không còn chỗ hay hết suất thì bỏ qua con ấy. */
	private static void goi(Con c) {
		Mob me = c.m;
		ServerLevel w = c.w();
		int so = soGoi(c.p.nguyen("so"), SuatQuai.dangSong(me.getUUID()), SuatQuai.con(me.getUUID()));
		double goc = me.getRandom().nextDouble() * Math.PI * 2;
		for (int i = 0; i < so; i++) {
			double g = goc + i * Math.PI * 2 / so;
			Mob con = GoiQuai2.goi(c.ma, w, me.position().add(Math.cos(g) * 1.8, 0, Math.sin(g) * 1.8), me.getUUID(), x -> khongRoi(x, me.getUUID()));
			if (con == null) continue;
			thanhVienBinh(con);
			con.addTag(theMe(me.getUUID()));
			if (me.getTarget() != null) SoQuai.nham(con, me.getTarget());
			w.sendParticles(c.he.hat(), con.getX(), con.getY() + con.getBbHeight() / 2, con.getZ(), 16, 0.3, 0.5, 0.3, 0.05);
		}
	}

	/** Phần không rơi đồ chỉ đặt được qua dữ liệu lưu; phải có trước lúc con ấy vào thế giới, là lúc Runeforged quay tinh anh và đặt tỉ lệ rơi món cầm tay. */
	private static void khongRoi(Mob con, UUID me) {
		var ra = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, con.registryAccess());
		con.saveWithoutId(ra);
		CompoundTag tag = ra.buildResult();
		SoQuai.khongRoi(tag, me);
		con.load(TagValueInput.create(ProblemReporter.DISCARDING, con.registryAccess(), tag));
	}

	private static void thanhVienBinh(Mob con) {
		THE_CUA_CON.forEach(con::addTag);
		con.skipDropExperience();
		var mau = con.getAttribute(Attributes.MAX_HEALTH);
		if (mau != null) mau.addOrReplacePermanentModifier(new AttributeModifier(Identifier.fromNamespaceAndPath("dq2", "goibay"), -0.5, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		con.setHealth(con.getMaxHealth());
	}
}
