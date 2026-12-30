package dq2quai;

import dq2nen.Nhip2;
import dq2nen.mixin.LivingEntity2Accessor;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;

/**
 * Mạnh ban đêm: trời tối thì đánh đau và đi nhanh hơn, mắt toả khói; sáng ra thì như thường. Đòn tay được cộng thẳng vào chỉ số; tên, phép,
 * vật ném và đòn chạm không đi qua chỉ số ấy nên có thêm một nhát bồi sau nửa giây; nhát ấy không dùng chung khoảng miễn đòn với các đòn khác nên
 * không nuốt đòn nào và không bị đòn nào nuốt. Phần cộng đòn dùng chung với nết mạnh trong mưa.
 */
public final class NetManhDem implements Net {
	static final Identifier DANH = Identifier.fromNamespaceAndPath("dq2", "net_dem_danh");
	static final Identifier TOC = Identifier.fromNamespaceAndPath("dq2", "net_dem_toc");
	/** Chiều không có ngày đêm thì chỗ sáng từ mức này trở xuống coi là tối. */
	private static final int SANG_TOI = 7;
	/** Nhát bồi tới sau đòn gốc chừng nửa giây, để người chơi thấy rõ hai lần mất máu. */
	static final int CHO_BOI = 12;
	/** Nết ném vật bật quanh cú ném: đòn đó mang tên con quái nhưng không tính theo chỉ số đánh tay. */
	static boolean donNem;
	/** Đang giáng nhát bồi: không bồi chồng lên nhát bồi. */
	private static boolean dangBoi;

	/** Khoảng miễn đòn của người đang ăn đòn: còn mấy tick, và đòn nặng nhất đã tính trong khoảng ấy. */
	interface MienDon {
		int con();

		float nang();

		void dat(int con, float nang);
	}

	/** nho[0]: đang mạnh. */
	@Override
	public void nhip(Con c, int nay) {
		Mob m = c.m;
		ServerLevel w = c.w();
		if (NetLaoToi.dangCuoi(m) || !toi(!w.dimensionType().hasFixedTime(), w.isDarkOutside(), w.getMaxLocalRawBrightness(m.blockPosition()))) {
			if (c.nho[0] == 0) return;
			c.nho[0] = 0;
			go(m, DANH, Attributes.ATTACK_DAMAGE);
			go(m, TOC, Attributes.MOVEMENT_SPEED);
			go(m, TOC, Attributes.FLYING_SPEED);
			return;
		}
		congDanh(m, DANH, c.p.so("gay"));
		gan(m, TOC, Attributes.MOVEMENT_SPEED, c.p.so("toc"), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
		gan(m, TOC, Attributes.FLYING_SPEED, c.p.so("toc"), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
		double cao = m.getY() + m.getBbHeight() * 0.85;
		if (c.nho[0] == 0) {
			c.nho[0] = 1;
			NetLaoToi.keu(w, m.position(), c.he.tieng(), 1, 0.6f);
			w.sendParticles(ParticleTypes.LARGE_SMOKE, m.getX(), m.getY() + 0.5, m.getZ(), 20, 0.3, 0.5, 0.3, 0.02);
		}
		w.sendParticles(ParticleTypes.SMOKE, m.getX(), cao, m.getZ(), 6, 0.25, 0.1, 0.25, 0.01);
		w.sendParticles(c.he.hat(), m.getX(), cao, m.getZ(), 3, 0.2, 0.1, 0.2, 0);
	}

	@Override
	public void danhTrung(Con c, LivingEntity nan, float st) {
		if (c.nho[0] != 0) boi(c, nan, st, c.p.so("gay"));
	}

	// ---------- Dùng chung với mạnh trong mưa ----------
	/** Cộng một số cố định vào đòn tay (không dùng phần trăm: phần trăm lan sang cả vụ nổ và tiếng thét). */
	static void congDanh(Mob m, Identifier ma, double gay) {
		AttributeInstance a = m.getAttribute(Attributes.ATTACK_DAMAGE);
		if (a != null && !a.hasModifier(ma)) a.addOrUpdateTransientModifier(new AttributeModifier(ma, themVaoTay(a.getBaseValue(), gay), AttributeModifier.Operation.ADD_VALUE));
	}

	private static void gan(Mob m, Identifier ma, Holder<Attribute> loai, double v, AttributeModifier.Operation kieu) {
		AttributeInstance a = m.getAttribute(loai);
		if (a != null && !a.hasModifier(ma)) a.addOrUpdateTransientModifier(new AttributeModifier(ma, v, kieu));
	}

	static void go(Mob m, Identifier ma, Holder<Attribute> loai) {
		AttributeInstance a = m.getAttribute(loai);
		if (a != null) a.removeModifier(ma);
	}

	/** Đòn vừa trúng không đi qua chỉ số đánh tay thì bồi thêm phần chênh, có khói báo. */
	static void boi(Con c, LivingEntity nan, float st, double gay) {
		if (dangBoi || !(nan instanceof ServerPlayer p)) return;
		Mob m = c.m;
		ServerLevel w = c.w();
		DamageSource nguon = p.getLastDamageSource();
		double goc = gocBoi(st, Nhip2.truocGiap(p), nguon != null && nguon.scalesWithDifficulty() ? w.getDifficulty().getId() : 2, FabricLoader.getInstance().isModLoaded("mcendgame"));
		SoQuai.Song s = SoQuai.cua(m);
		Entity truc = nguon == null ? m : nguon.getDirectEntity();
		// đinh ba ném đi có số riêng, không lấy chỉ số của con ném
		boolean mangTen = truc instanceof AbstractArrow && !(truc instanceof ThrownTrident);
		// vụ nổ của creeper mang tên nó nhưng không ăn chỉ số, và lúc bồi thì nó đã tan xác
		boolean no = nguon != null && nguon.is(DamageTypeTags.IS_EXPLOSION);
		boolean daAn = daAnChiSo(truc == m, mangTen, no, s != null && s.dangCham, s == null ? 0 : s.loai.danh());
		if (!canBoi(m.getAttribute(Attributes.ATTACK_DAMAGE) != null, daAn, donNem)) return;
		float them = (float) nhatBoi(goc, gay);
		if (them <= 0) return;
		Nhip2.sau(CHO_BOI, () -> {
			if (!(no || NetLaoToi.song(m, w)) || !NetLaoToi.danhDuoc(p, m)) return;
			w.sendParticles(c.he.hat(), p.getX(), p.getY() + 1, p.getZ(), 16, 0.3, 0.5, 0.3, 0.02);
			dangBoi = true;
			try {
				ngoaiMienDon(cua(p), () -> DqQuai2.gay(m, p, them));
			} finally {
				dangBoi = false;
			}
		});
	}

	private static MienDon cua(ServerPlayer p) {
		LivingEntity2Accessor x = (LivingEntity2Accessor) p;
		return new MienDon() {
			@Override
			public int con() {
				return p.damageCooldownTime;
			}

			@Override
			public float nang() {
				return x.dq2$lastHurt();
			}

			@Override
			public void dat(int con, float nang) {
				p.damageCooldownTime = con;
				x.dq2$lastHurt(nang);
			}
		};
	}

	// ---------- Phần tính ----------
	/**
	 * Giáng một đòn đứng ngoài khoảng miễn đòn: đòn vào trọn dù người đang được miễn, xong thì khoảng ấy trở lại đúng như trước. Để đòn này mở
	 * khoảng mới thì đòn chạm kế tiếp chỉ còn ăn phần chênh, cộng lại ban đêm đau bằng ban ngày.
	 */
	static void ngoaiMienDon(MienDon k, Runnable don) {
		int con = k.con();
		float nang = k.nang();
		k.dat(0, 0);
		try {
			don.run();
		} finally {
			k.dat(con, nang);
		}
	}

	/**
	 * Số để tính nhát bồi: cả đòn trước giáp và trước độ khó, vì nhát bồi còn qua hai thứ ấy một lần. Đòn không mất máu thì 0; không đo được trước giáp
	 * thì lấy máu mất. Có MCEndgame thì số trước giáp đã là số trước khi nhân độ khó. doKho 2 là đòn không theo độ khó.
	 */
	static double gocBoi(double mat, double truocGiap, int doKho, boolean coMce) {
		if (!(mat > 0)) return 0;
		if (!(truocGiap > 0)) return truocDoKho(mat, doKho);
		return coMce ? truocGiap : truocDoKho(truocGiap, doKho);
	}

	/** Chiều có ngày đêm thì theo trời (đêm hay giông); chiều không có thì theo độ sáng tại chỗ. */
	static boolean toi(boolean coNgayDem, boolean troiToi, int sang) {
		return coNgayDem ? troiToi : sang <= SANG_TOI;
	}

	static double themVaoTay(double goc, double gay) {
		return Math.max(0, goc * gay);
	}

	/**
	 * Đòn vừa trúng đã gồm phần cộng thêm chưa. Tên bắn ra lấy chỉ số của con bắn (DqQuai2.tenBan, chỉ khi loài có "danh"). Đòn thẳng từ thân thì
	 * có, trừ vụ nổ, và đòn chạm của khung: nó gây đúng số "danh" chưa cộng gì. Phải hỏi khung có đang gây đòn chạm không: đoán theo số máu mất thì
	 * sai ngay khi người mặc giáp hoặc đòn chỉ ăn phần chênh.
	 */
	static boolean daAnChiSo(boolean tuThan, boolean mangTen, boolean no, boolean cham, double danh) {
		if (no) return false;
		if (mangTen) return danh > 0;
		return tuThan && !cham;
	}

	/** Đòn đã ăn chỉ số thì thôi; không có chỉ số tay, chưa ăn (phép, đòn chạm) hoặc là vật ném thì cần bồi. */
	static boolean canBoi(boolean coChiSoTay, boolean daAn, boolean nem) {
		return nem || !coChiSoTay || !daAn;
	}

	/**
	 * Game nhân đòn theo độ khó (1 dễ, 2 thường, 3 khó) trước khi báo lên, mà nhát bồi còn bị nhân lần nữa: tính nó từ số trước khi nhân.
	 */
	static double truocDoKho(double sau, int doKho) {
		if (doKho == 3) return sau / 1.5;
		return doKho == 1 && sau > 2 ? (sau - 1) * 2 : sau;
	}

	/** Đòn không mất máu thì không bồi; có mất thì bồi ít nhất một điểm để người chơi cảm thấy được. */
	static double nhatBoi(double st, double gay) {
		return st > 0 ? Math.max(1, st * gay) : 0;
	}
}
