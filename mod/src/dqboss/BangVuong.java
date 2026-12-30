package dqboss;

import dqchung.CongTac;
import dqchung.ThoiQuen;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Băng Vương Tuyết Vực bản 1.5: dạng chiêu, đòn giả Mẫu Đối Chứng, khoảng thở, cầu lõi, dùng thói quen. */
final class BangVuong {
	private static final int LUA = 0xFFA726;
	private static final int COC = 0x80DEEA;
	private static final int BANG = 0x4FC3F7;
	private static final int TRANG = 0xFFFFFF;
	private static final int TIM = 0xD7A6FF;
	private static final int QUA = 0xB3E5FC;
	/** Cầu lõi: tốc độ (khoảng bấm 2 khối là chừng 14 tick), tầm bay, tốc độ bật về. */
	static final double TOC_LOI = 0.14;
	private static final double TAM_LOI = 20;
	private static final double TOC_VE = 0.6;
	static final int CHOANG = 80;
	static final int THO_BAO = 100;
	private static final int THO_LINH = 80;
	static final int THO_DOI = 60;

	private BangVuong() {}

	/** Cầu lõi đang bay: c là tâm, dich là chỗ người bị nhắm đứng lúc bắn. */
	static final class Loi {
		Vec3 c;
		final Vec3 v;
		final Vec3 dich;
		final Entity hinh;
		final Entity cham;
		@Nullable ServerPlayer tra;
		boolean xong;

		Loi(Vec3 c, Vec3 v, Vec3 dich, Entity hinh, Entity cham) {
			this.c = c;
			this.v = v;
			this.dich = dich;
			this.hinh = hinh;
			this.cham = cham;
		}

		/** Đoạn đường còn lại tới chỗ nhắm. */
		double con() {
			return dich.subtract(c).dot(v.normalize());
		}
	}

	/** Trạng thái riêng trong một trận. */
	static final class Rieng {
		/** Tâm các vòng của lượt Bão Tuyết hoặc Đóng Băng gần nhất. */
		List<Vec3> vong = List.of();
		/** Vòng lửa sẽ tắt của Vòng Tàn; -1 là không có. */
		int tatVong = -1;
		/** Các hàng cọc của lượt gần nhất; chiều uốn của Hàng Cong. */
		final List<List<Vec3>> hang = new ArrayList<>();
		int uon;
		/** Hướng bảy quả của lượt cầu gần nhất và những quả bị bỏ. */
		final List<Vec3> huong = new ArrayList<>();
		final Set<Integer> khuyet = new HashSet<>();
		@Nullable Loi loi;
		/** Vết nứt giáp đang có (0 hoặc 1); seo: đã vỡ một lần. */
		int nut;
		boolean seo;
		/** Đang thở sau Bão Tuyết: băng quanh thân ngừng quay. */
		boolean lang;
		final List<Vec3> choTuong = new ArrayList<>();
		final List<Entity> tuong = new ArrayList<>();
		@Nullable UUID theoDoi;
	}

	static Rieng rieng(Tran t) {
		if (t.rieng instanceof Rieng r) return r;
		Rieng moi = new Rieng();
		t.rieng = moi;
		return moi;
	}

	static boolean ngauNhien() {
		return CongTac.bat("boss15.ngaunhien");
	}

	static boolean phaBat() {
		return CongTac.bat("boss15.pha");
	}

	private static ParticleOptions vun(Block b) {
		return new BlockParticleOption(ParticleTypes.BLOCK, b.defaultBlockState());
	}

	// ---------- Dùng thói quen ----------
	/** Giả Thuyết theo dõi một người cả trận; còn lại (hoặc người đó đã rời) là người boss đang nhắm. */
	private static @Nullable ServerPlayer ai(Tran t) {
		if (t.tinhKhi() != TinhKhi.MUU_MO || t.gan.isEmpty()) return t.muc;
		Rieng r = rieng(t);
		if (r.theoDoi == null) r.theoDoi = t.gan.get(t.rnd.nextInt(t.gan.size())).getUUID();
		for (ServerPlayer p : t.gan) if (p.getUUID().equals(r.theoDoi)) return p;
		return t.muc;
	}

	private static long soMau(ServerPlayer p, String khoa, String giaTri) {
		return Math.round(ThoiQuen.soMau(p.getUUID(), khoa, giaTri));
	}

	/** Sổ đội hình là của cả nhóm nên chỉ bốc một lần (hỏi từng người thì vượt trần); trả người để gắn lời, null là không. */
	private static @Nullable ServerPlayer doiHinh(Tran t, String giaTri) {
		if (t.gan.isEmpty()) return null;
		ServerPlayer p = t.gan.getFirst();
		return t.doan(p, "doi_hinh").orElse("").equals(giaTri) ? p : null;
	}

	// ---------- Bão Tuyết ----------
	private static void tuyetTrung(Tran t, ServerPlayer p) {
		t.danh(p, 11, true);
		p.setTicksFrozen(p.getTicksRequiredToFreeze() + 120);
		p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 1), t.boss);
		Ve.am(t.w, p.position(), SoundEvents.PLAYER_HURT_FREEZE, 1, 0.7);
	}

	/** 0 Vòng Đứng (gốc), 1 Vòng Tàn, 2 Vòng Co. */
	static Chieu.Dien baoTuyet(Tran t) {
		int dang = t.bienThe(3);
		ServerPlayer tan = doiHinh(t, "tan");
		if (tan != null) t.noiDoan(tan, "doi_hinh", "tan", soMau(tan, "doi_hinh", "tan"));
		boolean xaNhau = tan != null;
		double r = 2.6;
		int bao = 60;
		int tatLuc = bao - 30;
		t.ghiBao(bao);
		Rieng rg = rieng(t);
		List<Vec3> c = new ArrayList<>();
		rg.vong = c;
		rg.tatVong = -1;
		List<Entity> vet = new ArrayList<>();
		return Mau.coVet(t, vet, i -> {
			if (i == 0) {
				int so = Math.max(2, (t.gan.size() + 1) / 2) + (dang == 1 ? 1 : 0);
				for (int k = 0; k < so; k++) c.add(choTron(t, t.gan.get(k % t.gan.size()), c, xaNhau));
				if (dang == 1) rg.tatVong = t.rnd.nextInt(so);
				for (int k = 0; k < c.size(); k++) vet.addAll(Ve.phapGiu(t, c.get(k), r, LUA, k == rg.tatVong ? tatLuc : bao + 1));
				for (ServerPlayer p : t.gan) p.sendOverlayMessage(Component.literal("Bão tuyết sắp ập tới! Chạy vào vòng lửa ấm!").withStyle(ChatFormatting.BOLD, ChatFormatting.RED));
				Ve.am(t.w, t.boss.position(), SoundEvents.BELL_RESONATE, 3, 0.6);
			}
			if (i == tatLuc && rg.tatVong >= 0) Ve.am(t.w, c.get(rg.tatVong), SoundEvents.FIRE_EXTINGUISH, 1.5, 1);
			if (i % 4 == 0) {
				for (int k = 0; k < c.size(); k++) {
					Vec3 v = c.get(k);
					if (k == rg.tatVong && (i >= tatLuc || i / 4 % 2 == 1)) continue;
					if (dang == 2) Ve.vong(t.w, Ve.bui(0xFFE0B2, 0.7), v, r + 1.9 * Math.max(0, 1 - i / (bao - 10.0)));
					Ve.vong(t.w, Ve.bui(LUA, 1.7), v, r);
					Ve.hat(t.w, ParticleTypes.END_ROD, v.add(0, 1.2, 0), 2, r * 0.3, 0.8, r * 0.3, 0.01);
				}
				for (ServerPlayer p : t.gan) Ve.hat(t.w, ParticleTypes.SNOWFLAKE, p.position().add(0, 2, 0), 6, 4, 1.5, 4, 0.02);
			}
			if (i % 10 == 0) for (ServerPlayer p : t.gan) if (trongLua(t, c, i >= tatLuc ? rg.tatVong : -1, r, p)) p.setTicksFrozen(0);
			if (i < bao) {
				if (i % 10 == 0) for (ServerPlayer p : t.gan) Ve.am(t.w, p.position(), SoundEvents.NOTE_BLOCK_BIT, 1, 0.5 + 1.0 * i / bao);
				return true;
			}
			if (i == bao) for (ServerPlayer p : List.copyOf(t.gan)) if (!trongLua(t, c, rg.tatVong, r, p)) tuyetTrung(t, p);
			return i < bao + 1;
		});
	}

	private static boolean trongLua(Tran t, List<Vec3> c, int bo, double r, ServerPlayer p) {
		for (int k = 0; k < c.size(); k++) if (k != bo && t.trong(c.get(k), r).contains(p)) return true;
		return false;
	}

	/** Chỗ trốn cách người 4 tới 8 khối; xaNhau thì trong các chỗ hợp lệ chọn chỗ xa các vòng đã đặt nhất. */
	private static Vec3 choTron(Tran t, ServerPlayer p, List<Vec3> da, boolean xaNhau) {
		Vec3 ra = p.position();
		double tot = -1;
		for (int k = 0; k < (xaNhau ? 24 : 12); k++) {
			Vec3 x = Mau.nen(t, Mau.quanh(t, p.position(), 4, 8));
			if (Math.abs(x.y - p.getY()) >= 3 || !Ve.dungDuoc(t.w, x)) continue;
			if (!xaNhau) return x;
			double gan = 99;
			for (Vec3 v : da) gan = Math.min(gan, v.distanceTo(x));
			if (gan > tot) {
				tot = gan;
				ra = x;
			}
		}
		return ra;
	}

	// ---------- Cọc Băng ----------
	private static Consumer<Vec3> cocNo(Tran t) {
		return c -> {
			t.vat(Ve.khoi(t.w, "blue_ice", c.add(0, -0.3, 0), 0.9), 20);
			t.vat(Ve.khoi(t.w, "packed_ice", c.add(0, 0.6, 0), 0.6), 20);
			Ve.hat(t.w, vun(Blocks.ICE), c.add(0, 0.8, 0), 14, 0.5, 0.1);
			Ve.vo(t.w, c, Blocks.GLASS, 1, 0.8);
		};
	}

	private static Consumer<ServerPlayer> cocTrung(Tran t) {
		return p -> {
			t.danh(p, 10, false);
			Tran.day(p, new Vec3(0, 0.55, 0));
		};
	}

	/** 0 Hàng Thẳng (gốc), 1 Hàng Cong, 2 Hàng Dội. */
	static Chieu.Dien cocBang(Tran t) {
		int dang = t.bienThe(3);
		ServerPlayer p = ai(t);
		String ne = p == null ? "" : t.doan(p, "huong_ne").orElse("");
		Vec3 cho = p == null ? Vec3.ZERO : p.position();
		Vec3 truoc = p == null ? Vec3.ZERO : Mau.huong(cho, t.boss.position());
		Vec3 ben = null;
		if (ne.equals("trai") || ne.equals("phai")) {
			dang = 1;
			ben = ne.equals("phai") ? new Vec3(-truoc.z, 0, truoc.x) : new Vec3(truoc.z, 0, -truoc.x);
		} else if (ne.equals("lui")) dang = 2;
		else ne = "";
		if (!ne.isEmpty()) {
			double lan = ThoiQuen.soMau(p.getUUID(), "huong_ne", ne);
			// câu né trái nói tỉ lệ phần trăm, câu né lùi không có số
			t.noiDoan(p, "huong_ne", ne, ne.equals("trai") ? Math.round(100 * lan / ThoiQuen.soMau(p.getUUID(), "huong_ne")) : Math.round(lan));
		}
		int d0 = dang;
		Vec3 a = t.boss.position();
		Rieng r = rieng(t);
		r.hang.clear();
		r.uon = 0;
		Set<UUID> da = new HashSet<>();
		List<Chieu.Dien> di = new ArrayList<>();
		List<Chieu.Dien> ve = new ArrayList<>();
		for (Vec3 q : Mau.quat(t, t.gd >= 2 ? 1 : 0, 25)) {
			Vec3 h = q.horizontal().normalize();
			if (d0 == 1 && r.uon == 0) r.uon = ben == null ? t.rnd.nextBoolean() ? 1 : -1
				: Mau.xoayNgang(h, 8).dot(ben) > Mau.xoayNgang(h, -8).dot(ben) ? 1 : -1;
			List<Vec3> c = new ArrayList<>();
			List<Chieu.Dien> vong = new ArrayList<>();
			for (int i = 1; i <= 7; i++) {
				Vec3 x = Mau.nen(t, a.add((d0 == 1 ? Mau.xoayNgang(h, r.uon * 8 * i) : h).scale(2.1 * i)));
				c.add(x);
				// Hàng Thẳng như gốc: mỗi vòng tính riêng
				vong.add(Mau.vongNo(t, List.of(x), 1.5, 18, COC, cocNo(t), cocTrung(t), d0 == 0 ? new HashSet<>() : da));
			}
			r.hang.add(c);
			di.add(Mau.noi(vong, 1));
			if (d0 != 2) continue;
			List<Chieu.Dien> nguoc = new ArrayList<>();
			for (int i = 6; i >= 0; i--) nguoc.add(Mau.vongNo(t, List.of(c.get(i)), 1.5, 24, COC, cocNo(t), cocTrung(t), da));
			ve.add(Mau.noi(nguoc, 1));
		}
		Chieu.Dien tien = Mau.noi(di, 1);
		int bao = Math.max(t.baoItNhat(), 18);
		Chieu.Dien lui = ve.isEmpty() ? null : Mau.noi(ve, 1);
		int cho2 = bao + 6;
		String quen = ne;
		return new Chieu.Dien() {
			private boolean conDi = true;
			private boolean conVe = lui != null;

			@Override
			public boolean tick(int i) {
				if (lui != null && i < bao && i % 5 == 0) for (List<Vec3> c : r.hang) muiTen(t, c.getLast(), a);
				if (conDi) conDi = tien.tick(i);
				if (conVe && i >= cho2) conVe = lui.tick(i - cho2);
				if (conDi || conVe) return true;
				if (!quen.isEmpty()) {
					Vec3 doi = p.position().subtract(cho).horizontal();
					if (doi.length() >= 1.5 && !Tran.huongDoi(doi, truoc).equals(quen)) t.noiPhu(Tran.LoiPhu.DOAN_SAI);
				}
				if (d0 == 2 && t.tho(THO_DOI + t.thoThem(), null)) dauDoi(t);
				return false;
			}

			@Override
			public void dut() {
				tien.dut();
				if (lui != null) lui.dut();
			}
		};
	}

	/** Mũi tên ở vòng cuối chỉ ngược về boss (Hàng Dội). */
	private static void muiTen(Tran t, Vec3 c, Vec3 boss) {
		Vec3 h = Mau.huong(c, boss);
		Vec3 goc = c.add(0, 0.3, 0);
		Vec3 dau = goc.add(h.scale(1.8));
		ParticleOptions p = Ve.bui(TRANG, 1.1);
		Ve.duong(t.w, p, goc, dau, 0.3);
		Ve.duong(t.w, p, dau, dau.add(Mau.xoayNgang(h, 145).scale(0.8)), 0.25);
		Ve.duong(t.w, p, dau, dau.add(Mau.xoayNgang(h, -145).scale(0.8)), 0.25);
	}

	// ---------- Ném Cầu Băng ----------
	/** 0 Quạt Đều (gốc), 1 Quạt Khuyết, 2 Hai Nhịp. Khi boss15.pha bật, quả giữa là cầu lõi. */
	static Chieu.Dien cauBang(Tran t) {
		int dang = t.bienThe(3);
		boolean coLoi = phaBat();
		int bao = Mau.bao(t, 20);
		Rieng r = rieng(t);
		List<Vec3> h = r.huong;
		Set<Integer> bo = r.khuyet;
		h.clear();
		bo.clear();
		Set<UUID> da = new HashSet<>();
		ServerPlayer muc = t.muc;
		return i -> {
			Vec3 a = t.bung();
			if (i == 0) {
				h.addAll(Mau.quat(t, 3, 11));
				while (dang == 1 && !h.isEmpty() && bo.size() < 2) {
					int k = t.rnd.nextInt(h.size());
					if (coLoi && k == 3 || bo.stream().anyMatch(x -> Math.abs(x - k) < 2)) continue;
					bo.add(k);
				}
			}
			if (h.isEmpty()) return false;
			boolean dau = i == bao;
			boolean sau = dang == 2 && i == bao + 12;
			if (i % 4 == 0) for (int k = 0; k < h.size(); k++) {
				boolean mo = dang == 2 && k % 2 == 1;
				if (bo.contains(k) || i >= (mo ? bao + 12 : bao)) continue;
				boolean loi = coLoi && k == 3;
				Ve.duong(t.w, Ve.bui(loi ? TIM : mo ? 0x6B7F8C : QUA, loi ? 1.5 : mo ? 0.6 : 1.1), a.add(h.get(k)), a.add(h.get(k).scale(26 * 0.6)), 1.2);
			}
			if (i < bao) {
				if (i % 5 == 0) Ve.am(t.w, a, SoundEvents.NOTE_BLOCK_BIT, 0.9, 0.6 + 1.1 * i / bao);
				return true;
			}
			if (dau || sau) {
				t.vungTay();
				Ve.am(t.w, a, SoundEvents.FROSTBITE_THROW, 2, 0.7);
				if (dang == 2) Ve.vo(t.w, a, Blocks.GLASS, 2, sau ? 1.4 : 0.9);
				List<Mau.Dan> ds = new ArrayList<>();
				int song = (int) (26 / 0.8);
				for (int k = 0; k < h.size(); k++) {
					if (bo.contains(k) || dang == 2 && (k % 2 == 1) != sau) continue;
					Vec3 v = h.get(k);
					if (coLoi && k == 3) cauLoi(t, a.add(v), v, muc);
					else ds.add(new Mau.Dan(a.add(v), v.scale(0.8), t.vatBao(BoChieu.hinhMon(t, "ice_ball", 1.6).apply(a.add(v), v), song + 2), null, song));
				}
				t.nen(Mau.bay(t, ds, 0.4, ParticleTypes.SNOWFLAKE, p -> {
					if (dang == 0 || da.add(p.getUUID())) cauTrung(t, p);
				}, null));
			}
			return dang == 2 ? i < bao + 12 : i < bao;
		};
	}

	private static void cauTrung(Tran t, ServerPlayer p) {
		if (t.danh(p, 8, false)) p.setTicksFrozen(Math.max(p.getTicksFrozen(), 200));
	}

	// ---------- Cầu lõi (boss15.pha) ----------
	private static void cauLoi(Tran t, Vec3 a, Vec3 huong, @Nullable ServerPlayer muc) {
		int song = (int) (TAM_LOI / TOC_LOI);
		Vec3 dich = muc == null ? a.add(huong.scale(TAM_LOI)) : muc.position().add(0, 0.9, 0);
		Entity hinh = t.vatBao(Ve.khoi(t.w, "amethyst_block", a.add(0, -0.5, 0), 1), song + 100);
		Entity cham = t.vatBao(Ve.tao(t.w, EntityTypes.INTERACTION, "{width:1.3f,height:1.3f,response:1b,Tags:[\"" + DqBoss.VAT + "\"]}", a.add(0, -0.65, 0), 0), song + 100);
		Loi x = new Loi(a, huong.scale(TOC_LOI), dich, hinh, cham);
		rieng(t).loi = x;
		int[] con = {song};
		t.nen(i -> {
			if (!x.xong && phaBat()) {
				if (x.tra != null) bayVe(t, x);
				else bayDi(t, x, --con[0] <= 0);
			}
			if (x.xong || !phaBat()) {
				x.xong = true;
				t.boVat(x.hinh);
				t.boVat(x.cham);
				return false;
			}
			x.hinh.setPos(x.c.x, x.c.y - 0.5, x.c.z);
			x.cham.setPos(x.c.x, x.c.y - 0.65, x.c.z);
			Ve.hat(t.w, Ve.bui(TIM, 1.6), x.c, 4, 0.3, 0);
			if (i % 10 == 0) Ve.am(t.w, x.c, SoundEvents.BEACON_AMBIENT, 1.5, 1.6);
			return true;
		});
	}

	private static void bayVe(Tran t, Loi x) {
		Vec3 toi = t.bung().subtract(x.c);
		if (toi.length() > TOC_VE + 0.4) {
			x.c = x.c.add(toi.normalize().scale(TOC_VE));
			return;
		}
		x.xong = true;
		nutGiap(t);
	}

	private static void bayDi(Tran t, Loi x, boolean het) {
		Vec3 a = x.c;
		Vec3 b = a.add(x.v);
		if (het || !Ve.nap(t.w, b.x, b.z) || t.w.clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, t.boss)).getType() != HitResult.Type.MISS) {
			x.xong = true;
			return;
		}
		x.c = b;
		// mũi tên đi nhanh hơn một tick: xét cả đoạn nó vừa đi và sắp đi
		for (AbstractArrow m : t.w.getEntitiesOfClass(AbstractArrow.class, new AABB(b, b).inflate(5), m -> m.getOwner() instanceof ServerPlayer && !(m instanceof ThrownTrident))) { // đinh ba không bao giờ bị xoá
			Vec3 v = m.getDeltaMovement();
			if (v.lengthSqr() < 0.04 || !(m.getOwner() instanceof ServerPlayer ai) || !t.gan.contains(ai)) continue;
			Vec3 q = m.position();
			if (new AABB(b, b).inflate(0.8).clip(q.subtract(v), q.add(v)).isEmpty() && !new AABB(b, b).inflate(0.8).contains(q)) continue;
			m.discard();
			danhLoi(t, x, ai);
			if (x.tra != null) return;
		}
		for (ServerPlayer p : t.gan) {
			if (!Tran.hopLe(p)) continue;
			AABB hop = p.getBoundingBox().inflate(0.5);
			if (hop.clip(a, b).isEmpty() && !hop.contains(b)) continue;
			x.xong = true;
			cauTrung(t, p);
			return;
		}
	}

	/** Đúng lúc (còn 2 tới 4 khối) thì cầu bật về, sai lúc thì lời đánh hụt. */
	private static void danhLoi(Tran t, Loi x, ServerPlayer p) {
		double con = x.con();
		if (con < 2 || con > 4) {
			t.noiPhu(Tran.LoiPhu.PHA_HUT);
			return;
		}
		x.tra = p;
		Ve.am(t.w, x.c, SoundEvents.AMETHYST_BLOCK_CHIME, 2, 1.4);
		Ve.vo(t.w, x.c, Blocks.GLASS, 1.5, 1.6);
	}

	/** Chém vào cầu lõi. */
	static InteractionResult chamCau(Player ai, Level w, InteractionHand tay, Entity e, @Nullable EntityHitResult hit) {
		if (!(ai instanceof ServerPlayer p) || p.isSpectator()) return InteractionResult.PASS;
		for (Tran t : SoTran.dang.values()) {
			if (t.w != w || t.boss == null || !(t.rieng instanceof Rieng r)) continue;
			Loi x = r.loi;
			if (x == null || x.cham != e) continue;
			if (!phaBat() || !t.gan.contains(p)) return InteractionResult.PASS;
			if (!x.xong && x.tra == null) danhLoi(t, x, p);
			return InteractionResult.FAIL;
		}
		return InteractionResult.PASS;
	}

	private static void nutGiap(Tran t) {
		Rieng r = rieng(t);
		Ve.vo(t.w, t.bung(), Blocks.GLASS, 2, 0.6);
		Ve.hat(t.w, vun(Blocks.BLUE_ICE), t.bung(), 40, 0.6, 0.15);
		if (r.nut == 0) {
			r.nut = 1;
			t.muonNoi(XepLoi.Muc.PHA, List.of(LoiBoss.c("Ngươi [nghiêng]trả lại[/] nó? Chưa ai trả lại cả.")), t.gan.size(), new XepLoi.Ca(), Set.of());
			t.nenRieng(i -> {
				if (r.nut == 0) return false;
				if (i % 5 == 0) vetNguc(t, Ve.bui(TIM, 0.7), 0.45);
				return true;
			});
		} else if (t.pha(CHOANG, "Giáp băng vỡ, " + t.loai.ten + " choáng!", "Dừng ghi. [nhiễu]Trang này không tính.[/]")) {
			r.nut = 0;
			r.seo = true;
		}
	}

	/** Đường zíc zắc trước ngực boss. */
	private static void vetNguc(Tran t, ParticleOptions p, double rong) {
		float yaw = t.boss.getYRot();
		Vec3 truoc = Vec3.directionFromRotation(0, yaw);
		Vec3 ngang = new Vec3(-truoc.z, 0, truoc.x);
		Vec3 c = t.bung().add(truoc.scale(t.boss.getBbWidth() * 0.55));
		Vec3 a = c.add(ngang.scale(-rong)).add(0, rong, 0);
		for (int k = 1; k <= 4; k++) {
			Vec3 b = c.add(ngang.scale(-rong + rong * k / 2)).add(0, rong - rong * k / 2 + (k % 2 == 1 ? 0.2 : 0), 0);
			Ve.duong(t.w, p, a, b, 0.12);
			a = b;
		}
	}

	/** Dấu miễn choáng: vết nứt hàn lại thành đường sẹo băng nổi. */
	static void seoBang(Tran t) {
		if (rieng(t).seo) vetNguc(t, vun(Blocks.PACKED_ICE), 0.55);
	}

	// ---------- Đóng Băng ----------
	/** 0 Khoá Chân (gốc), 1 Ô Trống, 2 Hẹn Giờ. */
	static Chieu.Dien dongBang(Tran t) {
		int dang = t.bienThe(3);
		ServerPlayer uong = null;
		String moc = "";
		var q = t.doanMot("moc_thuoc", (p, v) -> v.equals("t" + Math.min(20, (int) (p.getHealth() / 4) * 2))).orElse(null);
		if (q != null) {
			uong = q.getKey();
			moc = q.getValue();
		}
		if (uong != null) {
			dang = 2;
			t.noiDoan(uong, "moc_thuoc", moc, Integer.parseInt(moc.substring(1)));
		} else {
			ServerPlayer chum = t.gan.size() >= 2 ? doiHinh(t, "chum") : null;
			if (chum != null) {
				dang = 0;
				t.noiDoan(chum, "doi_hinh", "chum", soMau(chum, "doi_hinh", "chum"));
			}
		}
		List<Vec3> c = Mau.chan(t, 0, 0);
		if (dang == 1) {
			List<Vec3> quanh = new ArrayList<>();
			double goc = t.rnd.nextDouble() * 360;
			for (Vec3 o : c) for (int k = 0; k < 5; k++) quanh.add(Mau.nen(t, o.add(Mau.xoayNgang(new Vec3(3, 0, 0), goc + 72 * k))));
			c = quanh;
		}
		List<Vec3> tam = c;
		rieng(t).vong = tam;
		boolean henGio = dang == 2;
		int bao = Math.max(t.baoItNhat(), henGio ? 40 : 22);
		Chieu.Dien no = Mau.vongNo(t, tam, 2, henGio ? 40 : 22, BANG, x -> {
			t.vat(Ve.khoi(t.w, "ice", x, 2.2), 30);
			Ve.vo(t.w, x, Blocks.GLASS, 2, 0.5);
		}, p -> {
			if (!t.danh(p, 7, true)) return;
			p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 32, 6), t.boss);
			p.setTicksFrozen(p.getTicksRequiredToFreeze() + 60);
		});
		return Mau.coDut(i -> {
			// tiếng thuỷ tinh ngân: dấu của vòng thật
			if (i == 0) Ve.am(t.w, t.boss.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 3, 1.3);
			if (henGio && i < bao && i % 2 == 0) for (Vec3 x : tam)
				Ve.duong(t.w, Ve.bui(TRANG, 0.9), x.add(0, 0.2, 0), x.add(Mau.xoayNgang(new Vec3(0, 0, 1.9), -360.0 * i / bao)).add(0, 0.2, 0), 0.3);
			return no.tick(i);
		}, no::dut);
	}

	/** Đòn giả Mẫu Đối Chứng: nửa vành xanh, một tiếng gõ khô, tắt ở nhịp 16. Chỉ vẽ. */
	static void mauDoiChung(Tran t, int i) {
		if (i != 0) return;
		List<Vec3> tam = Mau.chan(t, 0, 0);
		Ve.am(t.w, t.boss.position(), SoundEvents.NOTE_BLOCK_HAT, 3, 0.8);
		double goc = t.rnd.nextDouble() * 360;
		t.nen(k -> {
			if (k % 4 == 0) for (Vec3 c : tam) for (int g = 0; g <= 12; g++)
				Ve.hat(t.w, Ve.bui(BANG, 1.3), c.add(Mau.xoayNgang(new Vec3(2, 0, 0), goc + g * 15)).add(0, 0.1, 0), 1, 0, 0);
			return k < 14;
		});
	}

	// ---------- Quân Tuyết ----------
	/** Ba tượng băng đứng sẵn, chỗ đứng bốc một lần mỗi trận. */
	private static void dungTuong(Tran t) {
		Rieng r = rieng(t);
		if (r.choTuong.isEmpty()) {
			double goc = t.rnd.nextDouble() * 360;
			for (int k = 0; k < 3; k++) {
				Vec3 ra = null;
				for (int thu = 0; thu < 12 && ra == null; thu++) {
					Vec3 x = Mau.nen(t, t.nha.add(Mau.xoayNgang(new Vec3(8 + t.rnd.nextDouble() * 5, 0, 0), goc + 120 * k + t.rnd.nextDouble() * 40)));
					if (Ve.dungDuoc(t.w, x)) ra = x;
				}
				r.choTuong.add(ra == null ? Mau.nen(t, t.nha) : ra);
			}
		}
		if (!r.tuong.isEmpty() && !r.tuong.getFirst().isRemoved()) return;
		r.tuong.clear();
		for (Vec3 c : r.choTuong) {
			r.tuong.add(t.vat(Ve.khoi(t.w, "packed_ice", c, 0.9), 72000));
			r.tuong.add(t.vat(Ve.khoi(t.w, "ice", c.add(0, 0.9, 0), 0.7), 72000));
		}
	}

	static void nen(Tran t) {
		if (ngauNhien()) dungTuong(t);
	}

	/** 0 Nặn Tại Chỗ, 1 Bước Ra Từ Tủ Mẫu. */
	static Chieu.Dien quanTuyet(Tran t) {
		boolean nn = ngauNhien();
		int dang = t.bienThe(2);
		boolean tu = nn && dang == 1;
		if (tu) dungTuong(t);
		int so = BoChieu.so(t, 3);
		// [số lính đã ra, số lính đã vỡ]
		int[] dem = new int[2];
		List<Vec3> cho = new ArrayList<>();
		List<Entity> vet = new ArrayList<>();
		Chieu.Dien goi = Mau.goi(t, so, 24, 0xE1F5FE, !nn ? null : () -> {
			Vec3 giua = Vec3.ZERO;
			for (ServerPlayer p : t.gan) giua = giua.add(p.position().scale(1.0 / t.gan.size()));
			double goc = t.rnd.nextDouble() * 360;
			for (int i = 0; i < so; i++) {
				if (tu) {
					cho.add(rieng(t).choTuong.get(i % 3));
					continue;
				}
				Vec3 x = Mau.nen(t, giua.add(Mau.xoayNgang(new Vec3(4, 0, 0), goc + 360.0 * i / so)));
				cho.add(t.w.noCollision(EntityTypes.ZOMBIE.getSpawnAABB(x.x, x.y + 0.05, x.z)) ? x : t.boss.position());
			}
			if (!tu) vet.addAll(Ve.phapGiu(t, Mau.nen(t, giua), 5, TRANG, Math.max(t.baoItNhat(), 24)));
			else Ve.vo(t.w, t.boss.position(), Blocks.GLASS, 3, 0.5);
			return cho;
		}, (i, c) -> {
			Mob m = t.goi(EntityTypes.FROSTBITE, "Lính Tuyết", c, 28, 6, 700, false, x -> BoChieu.cam(x, EquipmentSlot.HEAD, Items.IRON_HELMET), v -> {
				if (++dem[1] == dem[0]) thoLinh(t);
			});
			if (m != null) dem[0]++;
		});
		if (!tu) return Mau.coDut(goi, () -> {
			goi.dut();
			vet.forEach(t::boVat);
		});
		int bao = Math.max(t.baoItNhat(), 24);
		return Mau.coDut(i -> {
			if (i < bao && i % 4 == 0) for (Vec3 c : rieng(t).choTuong) Ve.hat(t.w, ParticleTypes.END_ROD, c.add(0, 1, 0), 8, 0.25, 0.6, 0.25, 0.02);
			return goi.tick(i);
		}, goi::dut);
	}

	// ---------- Khoảng thở ----------
	/** Vẽ dấu hiệu suốt lúc boss còn thở. */
	private static void trongLucTho(Tran t, Runnable ve) {
		t.nen(i -> {
			if (t.boss == null || t.choangTho <= 0) return false;
			if (i % 5 == 0) ve.run();
			return true;
		});
	}

	static void dauBao(Tran t) {
		rieng(t).lang = true;
		Ve.vo(t.w, t.boss.position(), Blocks.GLASS, 0.6, 1.8);
		trongLucTho(t, () -> Ve.hat(t.w, ParticleTypes.CLOUD, t.boss.position().add(0, t.boss.getBbHeight() * 0.8, 0), 6, 0.6, 0.1, 0.6, 0.01));
	}

	private static void thoLinh(Tran t) {
		rieng(t).lang = false;
		if (!t.tho(THO_LINH + t.thoThem(), LoiMoi.BANG_THO_LINH)) return;
		Ve.vo(t.w, t.boss.position(), Blocks.ICE, 2, 0.7);
		trongLucTho(t, () -> Ve.hat(t.w, vun(Blocks.ICE), t.boss.position().add(Vec3.directionFromRotation(0, t.boss.getYRot())).add(0, 0.2, 0), 10, 0.4, 0.05));
	}

	private static void dauDoi(Tran t) {
		rieng(t).lang = false;
		Vec3 canh = Vec3.directionFromRotation(0, t.boss.getYRot() + 90).scale(t.boss.getBbWidth());
		t.vat(Ve.mon(t.w, "diamond_sword", t.boss.position().add(canh).add(0, 0.6, 0), t.boss.getYRot(), 1.3), THO_DOI + t.thoThem());
		Ve.am(t.w, t.boss.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 3, 0.5);
	}

	static boolean dungTrang(Tran t) {
		return t.choangTho > 0 && t.rieng instanceof Rieng r && r.lang;
	}
}
