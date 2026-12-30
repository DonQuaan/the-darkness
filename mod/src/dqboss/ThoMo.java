package dqboss;

import dqchung.CongTac;
import dqchung.Guc;
import dqchung.ThoiQuen;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Thợ Mỏ Quên Lãng bản 1.5: dạng chiêu, đòn giả Ngòi Câm, khoảng thở, thẻ tên trong đá, dùng thói quen. */
final class ThoMo {
	private static final int DO = 0xE53935;
	private static final int DAT = 0xFFB300;
	/** Đá kẹt nằm lại, thẻ giữ được, khoảng cách hai nhát gõ, ngồi giơ thẻ (tick). */
	static final int DA_NAM = 200;
	private static final int GIU_THE = 160;
	private static final int CACH_GO = 10;
	private static final int GIO_THE = 10;
	/** Cuốc gõ 2 điểm, thứ khác 1: ba nhát cuốc hoặc sáu nhát tay. */
	private static final int DIEM_VO = 6;
	private static final int TOI = 140;

	private ThoMo() {}

	/** Một tảng đá kẹt: khối trưng bày và khung nhận đòn đánh. */
	static final class Tang {
		final Vec3 c;
		final Entity hinh;
		final Entity cham;
		int diem;
		int lanGo = -CACH_GO;
		boolean vo;

		Tang(Vec3 c, Entity hinh, Entity cham) {
			this.c = c;
			this.hinh = hinh;
			this.cham = cham;
		}
	}

	/** Trạng thái riêng trong một trận. */
	static final class Rieng {
		/** Tâm các vòng hoặc miệng hố của lượt chiêu gần nhất. */
		List<Vec3> vong = List.of();
		final List<Tang> da = new ArrayList<>();
		boolean daGioThe;
	}

	static Rieng rieng(Tran t) {
		if (t.rieng instanceof Rieng r) return r;
		Rieng moi = new Rieng();
		t.rieng = moi;
		return moi;
	}

	private static boolean ngauNhien() {
		return CongTac.bat("boss15.ngaunhien");
	}

	private static boolean phaBat() {
		return CongTac.bat("boss15.pha");
	}

	// ---------- Dùng thói quen ----------
	private static long soMau(ServerPlayer p, String khoa, String giaTri) {
		return Math.round(ThoiQuen.soMau(p.getUUID(), khoa, giaTri));
	}

	private static void noiNe(Tran t, ServerPlayer p, String ne) {
		UUID u = p.getUUID();
		double lan = ThoiQuen.soMau(u, "huong_ne", ne);
		long so = ne.equals("lui") ? Math.round(10 * lan / ThoiQuen.soMau(u, "huong_ne")) : Math.round(lan);
		t.noiDoan(p, "huong_ne", ne, so);
	}

	/** Người bị đoán né sang hướng khác thì boss nhận đoán sai. */
	private static void chamNe(Tran t, ServerPlayer p, Vec3 cho, Vec3 truoc, String ne) {
		Vec3 doi = p.position().subtract(cho).horizontal();
		if (doi.length() >= 1.5 && !Tran.huongDoi(doi, truoc).equals(ne)) t.noiPhu(Tran.LoiPhu.DOAN_SAI);
	}

	/** Quá nửa nhóm quen đứng gần. */
	private static boolean nhomGan(Tran t) {
		ServerPlayer mot = null;
		int so = 0;
		for (ServerPlayer p : t.gan) if (ThoiQuen.thuoc(p.getUUID(), "khoang_cach").orElse("").equals("gan")) so++;
		if (so * 2 <= t.gan.size()) return false;
		mot = t.doanMot("khoang_cach", (p, v) -> v.equals("gan")).map(java.util.Map.Entry::getKey).orElse(null);
		if (mot == null) return false;
		t.noiDoan(mot, "khoang_cach", "gan", soMau(mot, "khoang_cach", "gan"));
		return true;
	}

	// ---------- Ném Thuốc Nổ ----------
	/** 0 Ném Chân (gốc), 1 Ném Rào, 2 Ngòi Dài. */
	static Chieu.Dien nemThuocNo(Tran t) {
		int dang = t.bienThe(3);
		if (ngauNhien()) {
			if (t.tinhKhi() == TinhKhi.MUU_MO && t.epBienThe < 0 && t.rnd.nextBoolean()) dang = 1; // Cài Mìn ưu tiên Ném Rào
			if (nhomGan(t)) dang = 1;
		}
		if (dang == 1 && t.muc == null) dang = 0;
		List<Vec3> c;
		if (dang == 1) {
			c = new ArrayList<>();
			Vec3 o = t.muc.position();
			for (int k = 0; k < 4; k++) c.add(Mau.nen(t, o.add(k < 2 ? 2.5 : -2.5, 0, k % 2 == 0 ? 2.5 : -2.5)));
		} else c = Mau.chan(t, 1, 4);
		rieng(t).vong = c;
		boolean dai = dang == 2;
		int ngoi = dai ? 44 : 26;
		Vec3 a = t.bung();
		List<Entity> v = new ArrayList<>();
		Chieu.Dien no = Mau.vongNo(t, c, 2.7, ngoi, DO, x -> {
			Ve.hat(t.w, ParticleTypes.EXPLOSION, x.add(0, 0.6, 0), 3, 0.7, 0);
			Ve.am(t.w, x, SoundEvents.GENERIC_EXPLODE, 1.6, 1);
		}, p -> {
			t.danh(p, 10, false);
			Tran.day(p, Mau.huong(t.boss.position(), p.position()).scale(0.5).add(0, 0.45, 0));
		});
		return Mau.coDut(i -> {
			if (i == 0) {
				for (int k = 0; k < c.size(); k++) v.add(t.vat(Ve.khoi(t.w, "tnt", a, 0.8), ngoi));
				Ve.am(t.w, a, SoundEvents.TNT_PRIMED, 1.5, dai ? 0.5 : 1);
			}
			if (dai && i > 0 && i < ngoi && i % 12 == 0 && !c.isEmpty()) Ve.am(t.w, c.getFirst(), SoundEvents.TNT_PRIMED, 1.5, 0.5);
			double x = Math.min(1, i / 18.0);
			for (int k = 0; k < v.size(); k++) {
				Vec3 q = a.lerp(c.get(k), x).add(0, Math.sin(Math.PI * x) * 4, 0);
				v.get(k).setPos(q.x, q.y, q.z);
			}
			return no.tick(i);
		}, no::dut);
	}

	/** Đòn giả Ngòi Câm: thỏi không cháy, không tiếng xì, vòng đỏ đứt quãng. Chỉ vẽ. */
	static void ngoiCam(Tran t, int i) {
		if (i != 0 || t.muc == null) return;
		Vec3 c = Mau.nen(t, t.muc.position());
		t.vat(Ve.khoi(t.w, "tnt", c, 0.8), 16);
		t.nen(k -> {
			if (k % 4 == 0) for (int g = 0; g < 24; g++) {
				if (g / 3 % 2 == 1) continue;
				Ve.hat(t.w, Ve.bui(DO, 1.3), c.add(Mau.xoayNgang(new Vec3(2.7, 0, 0), g * 15)).add(0, 0.1, 0), 1, 0, 0);
			}
			return k < 14;
		});
	}

	// ---------- Sập Hầm ----------
	/** Một đợt đá rơi: vòng báo, đá rơi từ trên xuống, chung danh sách đã trúng. */
	private static Chieu.Dien dot(Tran t, List<Vec3> c, int rgb, int baoTruoc, Set<UUID> da) {
		Chieu.Dien no = Mau.vongNo(t, c, 1.9, baoTruoc, rgb, x -> {
			Ve.hat(t.w, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COBBLED_DEEPSLATE.defaultBlockState()), x.add(0, 0.3, 0), 25, 0.8, 0.3, 0.8, 0.1);
			Ve.vo(t.w, x, Blocks.COBBLED_DEEPSLATE, 1.5, 0.6);
		}, p -> {
			if (t.danh(p, 9, false)) p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 1), t.boss);
		}, da);
		Chieu.Dien roi = BoChieu.vatRoi(t, c, "cobbled_deepslate", 1.6, baoTruoc);
		return Mau.coDut(i -> {
			if (i == 0) t.nen(roi);
			return no.tick(i);
		}, no::dut);
	}

	/** 0 Rơi Rải (gốc), 1 Rơi Dải, 2 Rơi Hai Lớp. */
	static Chieu.Dien sapHam(Tran t) {
		boolean nn = ngauNhien();
		int dang = t.bienThe(3);
		ServerPlayer muc = t.muc;
		String ne = null;
		if (nn && muc != null) {
			String quen = t.doan(muc, "huong_ne").orElse("");
			if (quen.equals("trai") || quen.equals("phai")) {
				ne = quen;
				dang = 1;
				noiNe(t, muc, ne);
			}
		}
		if (dang == 1 && muc == null) dang = 0;
		List<Vec3> tam = new ArrayList<>();
		Set<UUID> da = new HashSet<>();
		Chieu.Dien d;
		Vec3 cho = muc == null ? Vec3.ZERO : muc.position();
		Vec3 truoc = muc == null ? Vec3.ZERO : Mau.huong(cho, t.boss.position());
		if (dang == 1) {
			boolean phai = ne != null ? ne.equals("phai") : t.rnd.nextBoolean();
			Vec3 ben = phai ? new Vec3(-truoc.z, 0, truoc.x) : new Vec3(truoc.z, 0, -truoc.x);
			for (int k = 0; k < 6; k++) tam.add(Mau.nen(t, cho.add(ben.scale(3)).add(truoc.scale(2 * k - 5))));
			d = dot(t, tam, 0x9E9E9E, 24, da);
		} else if (dang == 2) {
			List<Vec3> trong = new ArrayList<>();
			for (ServerPlayer p : t.gan) {
				double goc = t.rnd.nextDouble() * 360;
				for (int k = 0; k < 6; k++) tam.add(Mau.nen(t, p.position().add(Mau.xoayNgang(new Vec3(3.8, 0, 0), goc + 60 * k))));
				trong.add(Mau.nen(t, p.position()));
			}
			int bao = Mau.bao(t, 24);
			Chieu.Dien ngoaiD = dot(t, List.copyOf(tam), 0x616161, bao, da);
			Chieu.Dien trongD = dot(t, trong, 0xBDBDBD, bao + 20, da);
			tam.addAll(trong);
			d = Mau.noi(List.of(ngoaiD, trongD), 0);
		} else {
			tam.addAll(Mau.chan(t, 3, 7));
			d = dot(t, tam, 0x9E9E9E, 24, da);
		}
		rieng(t).vong = tam;
		int bao = Math.max(t.baoItNhat(), 24);
		int d0 = dang;
		String doan = ne;
		ParticleOptions bui = new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.COBBLED_DEEPSLATE.defaultBlockState());
		return Mau.coDut(i -> {
			if (nn && i < bao && i % 4 == 0 && d0 == 0) for (Vec3 c : tam) Ve.hat(t.w, bui, c.add(0, 2.5, 0), 2, 0.6, 0);
			if (i < bao && i % 4 == 0 && d0 == 1) Ve.duong(t.w, bui, tam.getFirst().add(0, 2.5, 0), tam.getLast().add(0, 2.5, 0), 0.4);
			if (d.tick(i)) return true;
			if (doan != null) chamNe(t, muc, cho, truoc, doan);
			if (phaBat() && !tam.isEmpty()) daKet(t, tam.get(t.rnd.nextInt(tam.size())));
			if (d0 == 2 && t.tho(60 + t.thoThem(), null)) dauBuiPhu(t);
			return false;
		}, d::dut);
	}

	// ---------- Đào Ngầm ----------
	/** 0 Trồi Thẳng (gốc), 1 Đào Vòng, 2 Trồi Hai Lần. Trả null là chạy đúng chiêu gốc. */
	static Chieu.@Nullable Dien daoNgam(Tran t) {
		if (!ngauNhien()) return null;
		int dang = t.bienThe(3);
		var q = t.doanMot("khoang_cach", (p, v) -> v.equals("xa")).orElse(null);
		if (q != null) {
			t.bamMuc(q.getKey());
			t.noiDoan(q.getKey(), "khoang_cach", "xa", soMau(q.getKey(), "khoang_cach", "xa"));
		}
		ServerPlayer nga = null;
		for (ServerPlayer p : t.w.players()) if (Guc.dangGuc(p) && p.position().distanceTo(t.nha) < t.banKinh()) nga = p;
		Vec3 cuu = null;
		var cuuNgay = nga != null ? t.doanMot("cuu_ngay", (p, v) -> v.equals("co")).orElse(null) : null;
		if (cuuNgay != null) {
			ServerPlayer p = cuuNgay.getKey();
			cuu = Mau.nen(t, nga.position().add(Mau.huong(nga.position(), p.position()).scale(1.5)));
			t.noiDoan(p, "cuu_ngay", "co", soMau(p, "cuu_ngay", "co"));
		}
		ServerPlayer muc = t.muc;
		boolean lui = false;
		if (cuu == null && muc != null && t.doan(muc, "huong_ne").orElse("").equals("lui")) {
			lui = true;
			dang = 1;
			noiNe(t, muc, "lui");
		}
		if (cuu != null) dang = 0;
		if (dang == 0 && cuu == null) return null;
		return troi(t, dang, cuu, lui);
	}

	private static Chieu.Dien troi(Tran t, int dang, @Nullable Vec3 cuu, boolean lui) {
		ServerPlayer muc = t.muc;
		Vec3 cho = muc == null ? Vec3.ZERO : muc.position();
		Vec3 truoc = muc == null ? Vec3.ZERO : Mau.huong(cho, t.boss.position());
		int bao = Mau.bao(t, cuu != null ? 60 : 24);
		int ben = t.rnd.nextBoolean() ? 1 : -1;
		double sau = lui ? 3.5 : 2; // người quen lùi thì miệng hố đón ở phía sau
		return new Chieu.Dien() {
			private final List<Entity> vetBao = new ArrayList<>();
			private Vec3 a = Vec3.ZERO;
			private Vec3 c = Vec3.ZERO;
			private Vec3 c2 = Vec3.ZERO;

			private void vet(Vec3 b) {
				Ve.hat(t.w, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DEEPSLATE.defaultBlockState()), b.add(0, 0.1, 0), 12, 0.5, 0.1, 0.5, 0.1);
			}

			@Override
			public boolean tick(int i) {
				if (i == 0) {
					t.an(true);
					a = c = t.boss.position();
					Ve.am(t.w, a, SoundEvents.WARDEN_DIG, 1.5, 1.4);
				}
				if (t.muc == null) {
					t.an(false);
					return false;
				}
				if (i < 40) {
					double s = (i + 1) / 40.0;
					Vec3 b;
					if (cuu != null) b = a.lerp(cuu, s);
					else if (dang == 1) {
						Vec3 m = t.muc.position();
						Vec3 xa = Mau.huong(a, m);
						Vec3 dich = m.add(xa.scale(sau));
						Vec3 giua = a.lerp(dich, 0.5).add(new Vec3(-xa.z, 0, xa.x).scale(6 * ben));
						b = a.lerp(giua, s).lerp(giua.lerp(dich, s), s);
					} else {
						Vec3 o = t.boss.position();
						b = o.add(Mau.huong(o, t.muc.position()).scale(Math.min(0.26, o.distanceTo(t.muc.position()))));
					}
					b = Ve.tren(t.w, b);
					t.boss.setPos(b.x, b.y, b.z);
					if (i % 2 == 0) {
						vet(b);
						if (dang == 2) {
							Vec3 h = Mau.huong(a, b);
							vet(b.add(new Vec3(-h.z, 0, h.x).scale(5 * ben)));
						}
					}
					if (i % 8 == 0) Ve.vo(t.w, b, Blocks.GRAVEL, 1.5, 0.6);
					c = b;
					return true;
				}
				int k = i - 40;
				if (k == 0) {
					Vec3 h = Mau.huong(a, c);
					c2 = Ve.tren(t.w, c.add(new Vec3(-h.z, 0, h.x).scale(5 * ben)));
					rieng(t).vong = dang == 2 ? List.of(c, c2) : List.of(c);
					vetBao.addAll(Ve.phapGiu(t, c, 2.5, DAT, bao));
				}
				if (k < bao) {
					if (k % 3 == 0) Ve.vong(t.w, Ve.bui(DAT, 1.6), c, 2.5 * (1 - 0.7 * k / bao));
					return true;
				}
				Vec3 ra = c;
				if (dang == 2) {
					ra = c2;
					if (k == bao) {
						// trồi hụt: đất tung lên mà không có ai
						vet(c.add(0, 0.5, 0));
						Ve.vo(t.w, c, Blocks.DEEPSLATE, 1.5, 0.6);
						vetBao.addAll(Ve.phapGiu(t, c2, 2.5, DAT, 30));
						t.ghiBao(30);
					}
					if (k < bao + 30) {
						if (k % 3 == 0) Ve.vong(t.w, Ve.bui(DAT, 1.6), c2, 2.5 * (1 - 0.7 * (k - bao) / 30));
						return true;
					}
					t.boss.setPos(c2.x, c2.y, c2.z);
				}
				t.an(false);
				Ve.hat(t.w, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DEEPSLATE.defaultBlockState()), ra.add(0, 0.5, 0), 50, 1, 0.6, 1, 0.2);
				Ve.am(t.w, ra, SoundEvents.WARDEN_EMERGE, 1.5, 1.6);
				for (ServerPlayer p : t.trong(ra, 2.5)) {
					t.danh(p, 10, false);
					Tran.day(p, new Vec3(0, 0.8, 0));
				}
				if (lui) chamNe(t, muc, cho, truoc, "lui");
				return false;
			}

			@Override
			public void dut() {
				t.an(false);
				vetBao.forEach(t::boVat);
			}
		};
	}

	// ---------- Tắt Đèn ----------
	private static List<Vec3> haiDau(Tran t, int so) {
		Vec3 giua = Vec3.ZERO;
		for (ServerPlayer p : t.gan) giua = giua.add(p.position().scale(1.0 / t.gan.size()));
		Vec3 huong = Mau.xoayNgang(new Vec3(1, 0, 0), t.rnd.nextDouble() * 360);
		List<Vec3> ra = new ArrayList<>();
		for (int i = 0; i < so; i++) ra.add(Mau.nen(t, Mau.quanh(t, giua.add(huong.scale(i % 2 == 0 ? 8 : -8)), 0, 1.2)));
		return ra;
	}

	/** 0 Vây Quanh (gốc), 1 Hai Đầu Hầm, 2 Tắt Từng Ngọn. */
	static Chieu.Dien tatDen(Tran t) {
		int dang = t.bienThe(3);
		int so = BoChieu.so(t, 2);
		List<Mob> ma = new ArrayList<>();
		Supplier<List<Vec3>> cho = dang == 1 ? () -> haiDau(t, so) : null;
		Chieu.Dien d = Mau.goi(t, so, dang == 2 ? 32 : 22, 0x455A64, cho, (i, c) -> {
			if (i == 0) for (ServerPlayer p : t.gan) {
				p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, TOI, 0), t.boss);
				Ve.am(t.w, p.position(), SoundEvents.WARDEN_NEARBY_CLOSEST, 1, 0.8);
			}
			Mob x = t.goi(EntityTypes.HUSK, "Bóng Ma Thợ Mỏ", c, 22, 4, 500, false, m -> {
				BoChieu.cam(m, EquipmentSlot.MAINHAND, Items.STONE_PICKAXE);
				BoChieu.cam(m, EquipmentSlot.HEAD, Items.COPPER_HELMET);
			}, null);
			if (x != null) ma.add(x);
		});
		return Mau.coDut(i -> {
			// ba ngọn đèn tắt lần lượt, cách nhau nửa giây
			if (dang == 2 && i <= 20 && i % 10 == 0) {
				Vec3 q = t.bung().add(Mau.xoayNgang(new Vec3(1, 0, 0), i * 12));
				Ve.am(t.w, q, SoundEvents.LEVER_CLICK, 2, 1.4);
				Ve.hat(t.w, ParticleTypes.LARGE_SMOKE, q, 8, 0.2, 0.01);
			}
			if (d.tick(i)) return true;
			if (phaBat()) t.nenRieng(moiDen(t, ma));
			return false;
		}, d::dut);
	}

	/** Bóng ma cuối tan hoặc hết 7 giây tối thì boss ngồi mồi đèn (đợi xong chiêu đang ra). */
	private static Chieu.Dien moiDen(Tran t, List<Mob> ma) {
		return k -> {
			boolean het = k >= TOI || !ma.isEmpty() && ma.stream().noneMatch(Tran::conSong);
			if (het && t.dang == null && t.tho(100 + t.thoThem(), LoiMoi.THO_MO_DEN)) {
				for (int n = 0; n < 3; n++) {
					int cach = n * 8;
					t.nenRieng(j -> {
						if (j < cach) return true;
						Ve.am(t.w, t.boss.position(), SoundEvents.FLINTANDSTEEL_USE, 2, 1);
						return false;
					});
				}
				trongLucTho(t, () -> Ve.hat(t.w, ParticleTypes.WAX_ON, t.boss.position().add(0, 0.8, 0), 8, 0.5, 0.1));
				return false;
			}
			return k < TOI * 3;
		};
	}

	// ---------- Khoảng thở ----------
	private static void trongLucTho(Tran t, Runnable ve) {
		t.nenRieng(i -> {
			if (t.boss == null || t.choangTho <= 0) return false;
			if (i % 5 == 0) ve.run();
			return true;
		});
	}

	/** Sau Đào Ngầm: kẹt nửa ống chân trong miệng hố, thở khò khè. */
	static void dauKet(Tran t) {
		Ve.am(t.w, t.boss.position(), SoundEvents.PLAYER_BREATH, 3, 0.3);
		trongLucTho(t, () -> Ve.vong(t.w, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DEEPSLATE.defaultBlockState()), t.boss.position().add(0, 0.3, 0), 0.9));
	}

	/** Sau Sập Hầm Hai Lớp: chống cuốc đứng thở, bụi phủ vai, sỏi rơi thưa dần. */
	private static void dauBuiPhu(Tran t) {
		int[] lan = new int[1];
		trongLucTho(t, () -> {
			Ve.hat(t.w, ParticleTypes.WHITE_ASH, t.boss.position().add(0, t.boss.getBbHeight() * 0.8, 0), 12, 0.6, 0);
			if (lan[0]++ % (1 + lan[0] / 4) == 0) Ve.vo(t.w, t.boss.position(), Blocks.GRAVEL, 1.2, 0.8);
		});
	}

	// ---------- Thẻ tên trong đá (boss15.pha) ----------
	private static void daKet(Tran t, Vec3 c) {
		Entity hinh = t.vatBao(Ve.khoi(t.w, "cobbled_deepslate", c, 1.4), DA_NAM + 5);
		Entity cham = t.vatBao(Ve.tao(t.w, EntityTypes.INTERACTION, "{width:1.6f,height:1.5f,response:1b,Tags:[\"" + DqBoss.VAT + "\"]}", c, 0), DA_NAM + 5);
		Tang x = new Tang(c, hinh, cham);
		rieng(t).da.add(x);
		t.nenRieng(i -> {
			if (x.vo) return false;
			if (i % 5 == 0) Ve.hat(t.w, Ve.bui(0xFFD54F, 1.2), x.c.add(0, 1.2, 0), 6, 0.6, 0);
			if (i < DA_NAM) return true;
			voDa(t, x);
			t.noiPhu(Tran.LoiPhu.PHA_HUT); // để đá tự vụn
			return false;
		});
	}

	private static void voDa(Tran t, Tang x) {
		x.vo = true;
		t.boVat(x.hinh);
		t.boVat(x.cham);
		rieng(t).da.remove(x);
		Ve.vo(t.w, x.c, Blocks.COBBLED_DEEPSLATE, 2, 0.8);
		Ve.hat(t.w, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COBBLED_DEEPSLATE.defaultBlockState()), x.c.add(0, 0.6, 0), 30, 0.5, 0.1);
	}

	/** Đánh vào tảng đá kẹt; không phải đá kẹt thì để game xử lý như thường. */
	static InteractionResult goDa(Player ai, Level w, InteractionHand tay, Entity e, @Nullable EntityHitResult hit) {
		if (!(ai instanceof ServerPlayer p) || p.isSpectator()) return InteractionResult.PASS;
		for (Tran t : SoTran.dang.values()) {
			if (t.w != w || t.boss == null || !(t.rieng instanceof Rieng r)) continue;
			for (Tang x : r.da) {
				if (x.cham != e) continue;
				if (!phaBat() || !t.gan.contains(p)) return InteractionResult.PASS;
				int nay = t.w.getServer().getTickCount();
				if (nay - x.lanGo < CACH_GO) return InteractionResult.FAIL;
				x.lanGo = nay;
				x.diem += p.getMainHandItem().is(ItemTags.PICKAXES) ? 2 : 1;
				Ve.vo(t.w, x.c, Blocks.COBBLED_DEEPSLATE, 1, 0.6 + 0.1 * x.diem);
				if (x.diem >= DIEM_VO) {
					voDa(t, x);
					t.muonNoi(XepLoi.Muc.PHA, List.of(LoiBoss.c("Bỏ xuống.")), t.gan.size(), new XepLoi.Ca(), Set.of());
					camThe(t, p);
				}
				return InteractionResult.FAIL;
			}
		}
		return InteractionResult.PASS;
	}

	/** Thẻ tên cũ (không vào túi đồ): ngồi thụp nửa giây trước mặt boss để giơ. */
	private static void camThe(Tran t, ServerPlayer p) {
		int[] ngoi = new int[1];
		p.sendOverlayMessage(Component.literal("Bạn cầm được một thẻ tên cũ. Đứng trước mặt " + t.loai.ten + " rồi ngồi thụp.").withStyle(ChatFormatting.GOLD));
		t.nenRieng(k -> {
			if (k >= GIU_THE || !t.trongTran(p)) return false;
			if (k % 10 == 0) Ve.hat(t.w, ParticleTypes.WAX_ON, p.position().add(0, 2.2, 0), 4, 0.2, 0);
			Vec3 toi = p.position().subtract(t.boss.position()).horizontal();
			boolean gio = p.isShiftKeyDown() && toi.length() <= 8 && toi.dot(Vec3.directionFromRotation(0, t.boss.getYRot())) > 0;
			ngoi[0] = gio ? ngoi[0] + 1 : 0;
			if (ngoi[0] < GIO_THE) return true;
			if (!t.pha(80, "Thẻ tên hiện ra, " + t.loai.ten + " choáng!", "Cái tên đó... [nhiễu]không còn ai gọi[/].")) return true;
			rieng(t).daGioThe = true;
			t.nhamUuTien(p, 2);
			return false;
		});
	}

	/** Dấu miễn choáng: thẻ tên treo trên cổ. */
	static void theTreo(Tran t) {
		if (!rieng(t).daGioThe) return;
		float yaw = t.boss.getYRot();
		Vec3 c = t.boss.position().add(0, t.boss.getBbHeight() * 0.7, 0).add(Vec3.directionFromRotation(0, yaw).scale(t.boss.getBbWidth() * 0.55));
		t.vatBao(Ve.mon(t.w, "name_tag", c, yaw, 0.5), 11);
	}

	// ---------- Tính khí ----------
	/** Đào Dồn: Đào Ngầm và chiêu kế bám cùng một người. */
	static Chieu doiChieu(Tran t, Chieu c) {
		if (t.tinhKhi() == TinhKhi.HUNG_HANG && c.ten().equals("Đào Ngầm") && t.uuTienChieu == 0 && t.muc != null) t.nhamUuTien(t.muc, 2);
		return c;
	}
}
