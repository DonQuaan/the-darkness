package dqboss;

import dqchung.CongTac;
import dqchung.ThoiQuen;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;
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
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Pharaoh Cát Lún bản 1.5: dạng chiêu, đòn giả Thánh Chỉ Suông, khoảng thở, Xoá tên vua, tính khí, thói quen. */
final class Pharaoh {
	private static final int VANG = 0xD9A441;
	private static final int LUU_LY = 0x6FA8FF;
	private static final int TIM = 0x8E24AA;
	static final String THO_DAO = "Trẫm dừng, vì mặt trời cũng phải nghỉ.";
	static final String THO_VE_BINH = "Vệ binh thì trẫm còn nhiều.";
	private static final String[] TEN = {"Mặt Trời", "Sóng Cát", "Con Mắt"};
	private static final String[] HINH = {"sunflower", "heart_of_the_sea", "ender_eye"};
	/** Thời gian chạm sau danh cuối (12 giây), khoảng cách hai lần chạm một phiến. */
	private static final int HAN_CHAM = 240;
	private static final int CACH_CHAM = 10;
	/** Cấm Chỉ: một người đứng ngoài phán quyết trong chừng này tick đầu trận. */
	static final int NGOAI = 600;
	static final Chieu XUNG = Chieu.dung("Xưng Danh", 1, Pharaoh::xungDanh);

	private Pharaoh() {}

	static final class Phien {
		final Vec3 c;
		final Entity khoi;
		final Entity dau;
		final Entity cham;
		int sang;
		int lanCham = -1000;

		Phien(Vec3 c, Entity khoi, Entity dau, Entity cham) {
			this.c = c;
			this.khoi = khoi;
			this.dau = dau;
			this.cham = cham;
		}
	}

	/** Trạng thái riêng trong một trận. */
	static final class Rieng {
		/** Dạng của lượt chiêu gần nhất, các cột lốc, người mang lời nguyền. */
		int dang;
		List<Vec3> cot = new ArrayList<>();
		List<ServerPlayer> mang = new ArrayList<>();
		@Nullable UUID dauTien;
		@Nullable UUID ngoai;
		@Nullable List<Phien> phien;
		final int[] thuTu = {0, 1, 2};
		int tiep;
		int sai;
		boolean mo;
		int han;
		/** demChieu lúc xong lượt Xưng Danh trước. */
		int moc;
		int choLoc;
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

	private static boolean phaBat() {
		return CongTac.bat("boss15.pha");
	}

	private static ParticleOptions cat() {
		return new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState());
	}

	private static @Nullable ServerPlayer nguoi(Tran t, @Nullable UUID u) {
		for (ServerPlayer p : t.gan) if (p.getUUID().equals(u)) return p;
		return null;
	}

	private static long soMau(ServerPlayer p, String khoa, String giaTri) {
		return Math.round(ThoiQuen.soMau(p.getUUID(), khoa, giaTri));
	}

	// ---------- Tính khí ----------
	/** Người đang đứng ngoài phán quyết; null là không ai. */
	private static @Nullable ServerPlayer ngoai(Tran t) {
		if (t.tinhKhi() != TinhKhi.MUU_MO || t.tuoi >= NGOAI || t.gan.size() < 2) return null;
		Rieng r = rieng(t);
		if (r.ngoai == null) r.ngoai = t.gan.get(t.rnd.nextInt(t.gan.size())).getUUID();
		return nguoi(t, r.ngoai);
	}

	private static List<ServerPlayer> duocNham(Tran t) {
		ServerPlayer n = ngoai(t);
		return n == null ? t.gan : t.gan.stream().filter(p -> p != n).toList();
	}

	/** Câu ra mắt số 5 cần tên người đứng ngoài: bốc lúc ra mắt. */
	static @Nullable String tenRaMat(Tran t) {
		if (t.tinhKhi() != TinhKhi.MUU_MO) return null;
		List<ServerPlayer> ds = t.w.players().stream().filter(p -> Tran.hopLe(p) && p.position().distanceTo(t.nha) < t.banKinh()).toList();
		if (ds.size() < 2) return null;
		ServerPlayer p = ds.get(t.rnd.nextInt(ds.size()));
		rieng(t).ngoai = p.getUUID();
		return p.getGameProfile().name();
	}

	/** Thân Chinh đuổi người ra đòn đầu; Cấm Chỉ tránh người đứng ngoài. */
	static @Nullable ServerPlayer mucRieng(Tran t) {
		if (t.tinhKhi() == TinhKhi.HUNG_HANG) return nguoi(t, rieng(t).dauTien);
		if (ngoai(t) == null) return null;
		return duocNham(t).stream().min(java.util.Comparator.comparingDouble(p -> p.distanceToSqr(t.boss))).orElse(null);
	}

	/** Ngự Triều: đứng yên giữa sân. */
	static boolean dungGiua(Tran t) {
		return t.tinhKhi() == TinhKhi.THU_THE;
	}

	// ---------- Lốc Cát ----------
	/** Người quen uống thuốc đang gần chạm mốc (đúng nấc hoặc trên một nấc). */
	private static @Nullable ServerPlayer sapUong(Tran t) {
		List<ServerPlayer> duoc = duocNham(t);
		var q = t.doanMot("moc_thuoc", (p, v) -> {
			int moc = Integer.parseInt(v.substring(1));
			int tim = Math.min(20, (int) (p.getHealth() / 4) * 2);
			return duoc.contains(p) && (tim == moc || tim == moc + 2);
		}).orElse(null);
		if (q == null) return null;
		t.noiDoan(q.getKey(), "moc_thuoc", q.getValue(), Integer.parseInt(q.getValue().substring(1)));
		return q.getKey();
	}

	/** 0 Lốc Đuổi, 1 Lốc Tuần, 2 Lốc Đổi Chủ. */
	static Chieu.Dien locCat(Tran t) {
		Rieng r = rieng(t);
		int dang = t.bienThe(3);
		if (t.epBienThe < 0 && t.tinhKhi() == TinhKhi.THU_THE) dang = 1;
		ServerPlayer uong = sapUong(t);
		if (uong != null) dang = 2;
		int d0 = r.dang = dang;
		int n = Math.min(4, 1 + t.gan.size());
		List<Vec3> c = r.cot = new ArrayList<>();
		java.util.Map<UUID, Integer> da = new java.util.HashMap<>();
		double goc = t.rnd.nextDouble() * 360;
		int chieu = t.rnd.nextBoolean() ? 1 : -1;
		for (int i = 0; i < n; i++) c.add(Mau.nen(t, d0 == 1 ? t.boss.position().add(Mau.xoayNgang(new Vec3(5, 0, 0), goc + 360.0 * i / n)) : Mau.quanh(t, t.boss.position(), 2, 5)));
		int bao = Mau.bao(t, 22);
		int canh = d0 == 2 ? Mau.bao(t, 24) : 0;
		int lucDoi = 75;
		Chieu.Dien d = i -> {
			List<ServerPlayer> ds = duocNham(t);
			if (d0 == 1 && i % 4 == 0) Ve.vong(t.w, cat(), t.boss.position(), 5);
			boolean loe = d0 == 2 && i >= lucDoi - canh && i < lucDoi;
			if (d0 == 2 && i == lucDoi - canh && !c.isEmpty()) for (Vec3 v : c) Ve.am(t.w, v, SoundEvents.BREEZE_WHIRL, 2, 2);
			for (int k = 0; k < c.size(); k++) {
				Vec3 v = c.get(k);
				Vec3 nghieng = Vec3.ZERO;
				if (i < bao) {
					if (i == 0) Ve.tranPhap(t, v, 1.4, 0xE6C35C, bao);
				} else if (d0 == 1) {
					double g = goc + 360.0 * k / n + chieu * (i - bao) * Math.toDegrees(0.17 / 5);
					v = Mau.nen(t, t.boss.position().add(Mau.xoayNgang(new Vec3(5, 0, 0), g)));
					c.set(k, v);
				} else if (!ds.isEmpty()) {
					boolean doi = d0 == 2 && i >= lucDoi;
					ServerPlayer p = doi && uong != null && t.trongTran(uong) ? uong : ds.get((k + (doi ? 1 : 0)) % ds.size());
					nghieng = Mau.huong(v, p.position());
					v = Mau.nen(t, v.add(nghieng.scale(0.17)));
					c.set(k, v);
				}
				if (i % 2 == 0) for (int y = 0; y < 5; y++) {
					double g = i * 0.6 + y * 1.3;
					double rr = 0.3 + y * 0.28;
					ParticleOptions hat = loe ? Ve.bui(0xFFEB3B, 1.8) : y % 2 == 0 ? cat() : ParticleTypes.CLOUD;
					Ve.hat(t.w, hat, v.add(nghieng.scale(y * 0.22)).add(Math.cos(g) * rr, y * 0.75 + 0.2, Math.sin(g) * rr), 2, 0.1, 0);
				}
				if (i >= bao) for (ServerPlayer p : t.trong(v, 1.2)) {
					if (i - da.getOrDefault(p.getUUID(), -99) < 25) continue;
					da.put(p.getUUID(), i);
					t.danh(p, 6, false);
					Tran.day(p, new Vec3(t.rnd.nextGaussian() * 0.25, 0.85, t.rnd.nextGaussian() * 0.25));
				}
			}
			if (i % 20 == 0 && !c.isEmpty()) Ve.am(t.w, c.getFirst(), SoundEvents.BREEZE_WHIRL, 1.5, 0.6);
			return i < 150;
		};
		return Mau.nenRoi(t, d, 26);
	}

	// ---------- Cát Lún ----------
	private static Consumer<Vec3> lunNo(Tran t) {
		return c -> {
			Ve.hat(t.w, cat(), c.add(0, 0.5, 0), 60, 1.4, 0.6, 1.4, 0.2);
			Ve.vo(t.w, c, Blocks.SAND, 2, 0.5);
		};
	}

	private static Consumer<ServerPlayer> lunTrung(Tran t) {
		return p -> {
			t.danh(p, 11, false);
			p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 2), t.boss);
		};
	}

	/** 0 Lún Một Hố, 1 Lún Hai Hố, 2 Lún Muộn. */
	static Chieu.Dien catLun(Tran t) {
		int dang = t.bienThe(3);
		ServerPlayer m = t.muc;
		if (m != null && m == ngoai(t)) m = duocNham(t).getFirst();
		if (t.gan.size() >= 2 && t.doan(t.gan.getFirst(), "doi_hinh").orElse("").equals("tan")) {
			dang = 0;
			m = duocNham(t).stream().max(java.util.Comparator.comparingDouble(p -> p.distanceToSqr(t.boss))).orElse(m);
			if (m != null) t.noiDoan(m, "doi_hinh", "tan", soMau(m, "doi_hinh", "tan"));
		}
		rieng(t).dang = dang;
		ServerPlayer muc = m;
		Supplier<Vec3> tam = () -> Mau.nen(t, muc == null ? t.boss.position() : muc.position());
		if (dang == 1) return haiHo(t, tam);
		Chieu.Dien d = Mau.hut(t, tam, 6, dang == 2 ? 44 : 24, 50, 0.16, 2.6, VANG, cat(), lunNo(t), lunTrung(t));
		if (dang == 0) return d;
		int bao = Math.max(t.baoItNhat(), 44);
		Vec3 cho = tam.get();
		ParticleOptions chay = new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.SAND.defaultBlockState());
		return Mau.coDut(i -> {
			if (i < bao) {
				if (i % 8 == 0) Ve.hat(t.w, chay, cho.add(0, 1.2, 0), 5, 1.2, 0);
				if (i % 10 == 0) Ve.am(t.w, cho, SoundEvents.BEACON_AMBIENT, 2, 0.3);
			}
			return d.tick(i);
		}, d::dut);
	}

	/** Hai hố nhỏ hai bên; khe giữa không hút, không nổ. */
	private static Chieu.Dien haiHo(Tran t, Supplier<Vec3> tam) {
		int bao = Mau.bao(t, 24);
		Vec3[] c = new Vec3[3];
		Vec3[] ben = new Vec3[1];
		Set<UUID> da = new HashSet<>();
		List<Entity> vet = new ArrayList<>();
		return Mau.coVet(t, vet, i -> {
			if (i == 0) {
				c[2] = tam.get();
				Vec3 h = Mau.huong(t.boss.position(), c[2]);
				ben[0] = new Vec3(-h.z, 0, h.x);
				for (int k = 0; k < 2; k++) {
					c[k] = Mau.nen(t, c[2].add(ben[0].scale(k == 0 ? 3 : -3)));
					vet.addAll(Ve.phapGiu(t, c[k], 1.9, VANG, bao + 50));
				}
			}
			if (i < bao + 50) {
				for (int k = 0; k < 2; k++) {
					if (i < bao) {
						if (i % 4 == 0) Ve.vong(t.w, Ve.bui(VANG, 1.6), c[k], 3.2 - 1.3 * i / bao);
						if (i % 5 == 0) Ve.am(t.w, c[k], SoundEvents.NOTE_BLOCK_BIT, 0.9, 0.6 + 1.1 * i / bao);
						continue;
					}
					if (i % 3 == 0) Ve.vong(t.w, cat(), c[k], 1.9);
					if (i % 4 == 0) for (ServerPlayer p : t.trong(c[k], 3.5)) {
						double lech = p.position().subtract(c[2]).dot(ben[0]) * (k == 0 ? 1 : -1);
						Vec3 v = c[k].subtract(p.position());
						if (lech > 1 && v.length() > 1) Tran.day(p, p.getKnownMovement().scale(0.5).add(v.normalize().multiply(0.16, 0.064, 0.16)).add(0, p.onGround() ? 0.06 : 0, 0));
					}
				}
				return true;
			}
			for (int k = 0; k < 2; k++) {
				lunNo(t).accept(c[k]);
				for (ServerPlayer p : t.trong(c[k], 1.9)) if (da.add(p.getUUID())) lunTrung(t).accept(p);
			}
			return false;
		});
	}

	/** Đòn giả Thánh Chỉ Suông: viền xanh lưu ly, cát không chảy vào tâm, một tiếng chiêng ngắn. Chỉ vẽ. */
	static void chiSuong(Tran t, int i) {
		if (i != 0) return;
		Vec3 c = Mau.nen(t, t.muc == null ? t.boss.position() : t.muc.position());
		Ve.am(t.w, c, SoundEvents.BELL_BLOCK, 2, 0.6);
		Ve.tranPhap(t, c, 2.6, LUU_LY, 16);
		t.nen(k -> {
			if (k % 4 == 0) Ve.vong(t.w, Ve.bui(LUU_LY, 1.6), c, 6);
			return k < 14;
		});
	}

	// ---------- Lời Nguyền Xác Ướp ----------
	private static @Nullable ServerPlayer ganNhat(Tran t, ServerPlayer p) {
		return duocNham(t).stream().filter(x -> x != p && t.trongTran(x)).min(java.util.Comparator.comparingDouble(x -> x.distanceToSqr(p))).orElse(null);
	}

	private static void dinhNguyen(ServerPlayer p) {
		p.sendOverlayMessage(Component.literal("Bạn dính lời nguyền! Vòng tím sẽ nổ ở chỗ nó dừng lại").withColor(0xCE93D8));
	}

	/** 0 Đeo Nguyền, 1 Truyền Tay, 2 Dây Nguyền. */
	static Chieu.Dien loiNguyen(Tran t) {
		boolean dong = t.gan.size() >= 2;
		int dang = dong ? t.bienThe(3) : 0;
		if (dong && dang == 0 && t.epBienThe < 0 && t.tinhKhi() == TinhKhi.MUU_MO && t.rnd.nextInt(3) != 0) dang = 1 + t.rnd.nextInt(2);
		boolean chum = dong && t.doan(t.gan.getFirst(), "doi_hinh").orElse("").equals("chum");
		if (chum) {
			dang = 1;
			t.noiDoan(t.gan.getFirst(), "doi_hinh", "chum", soMau(t.gan.getFirst(), "doi_hinh", "chum"));
		}
		List<ServerPlayer> bi = new ArrayList<>(duocNham(t));
		java.util.Collections.shuffle(bi, new java.util.Random(t.rnd.nextLong()));
		var nhiemDau = dong ? t.doanMot(ThoiQuen.DANH_DAU, (p, v) -> bi.contains(p)).orElse(null) : null;
		if (nhiemDau != null) {
			ServerPlayer p = nhiemDau.getKey();
			bi.remove(p);
			bi.addFirst(p);
			t.noiDoan(p, ThoiQuen.DANH_DAU, "co", ThoiQuen.soTranDau(p.getUUID(), ThoiQuen.DANH_DAU));
		}
		Rieng r = rieng(t);
		List<ServerPlayer> chon = r.mang = new ArrayList<>(bi.subList(0, Math.min(2, bi.size())));
		if (dang == 2 && chon.size() < 2) dang = 0;
		int d0 = r.dang = dang;
		if (d0 == 2) return dayNguyen(t, chon);
		List<Vec3> c = new ArrayList<>();
		return i -> {
			chon.removeIf(p -> !t.trongTran(p));
			if (i < 50) {
				if (i % 5 == 0) for (ServerPlayer p : chon) {
					Ve.vong(t.w, Ve.bui(0x6A1B9A, 1.6), p.position(), 3.2);
					if (i % 10 == 0) Ve.am(t.w, p.position(), SoundEvents.HUSK_AMBIENT, 1, 0.5 + i * 0.015);
					ServerPlayer q = d0 == 1 && i < 24 ? ganNhat(t, p) : null;
					if (q == null) continue;
					// mũi tên chỉ về người gần nhất
					Vec3 h = Mau.huong(p.position(), q.position());
					Vec3 dau = p.position().add(h.scale(2.6)).add(0, 0.3, 0);
					Ve.duong(t.w, Ve.bui(TIM, 1.2), p.position().add(0, 0.3, 0), dau, 0.3);
					for (int ben : new int[] {150, -150}) Ve.duong(t.w, Ve.bui(TIM, 1.2), dau, dau.add(Mau.xoayNgang(h, ben).scale(0.8)), 0.2);
				}
				if (i == 0) chon.forEach(Pharaoh::dinhNguyen);
				if (i == 24 && d0 == 1) {
					boolean nhay = false;
					List<ServerPlayer> sang = new ArrayList<>();
					for (ServerPlayer p : chon) {
						ServerPlayer q = ganNhat(t, p);
						if (q != null && q.distanceTo(p) <= 3.2) {
							sang.add(q);
							nhay = true;
							dinhNguyen(q);
							Ve.am(t.w, q.position(), SoundEvents.EVOKER_FANGS_ATTACK, 1, 1.6);
						} else sang.add(p);
					}
					chon.clear();
					chon.addAll(sang);
					if (chum && !nhay) t.noiPhu(Tran.LoiPhu.DOAN_SAI);
				}
				return true;
			}
			if (i == 50) {
				for (ServerPlayer p : chon) c.add(Mau.nen(t, p.position()));
				t.nen(Mau.vongNo(t, c, 3.2, 18, TIM, x -> {
					Ve.hat(t.w, ParticleTypes.WITCH, x.add(0, 0.8, 0), 60, 1.5, 0.3);
					Ve.am(t.w, x, SoundEvents.EVOKER_FANGS_ATTACK, 2, 0.6);
				}, p -> nguyenTrung(t, p)));
			}
			return i < 70;
		};
	}

	private static void nguyenTrung(Tran t, ServerPlayer p) {
		if (t.danh(p, 10, true)) p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 80, 0), t.boss);
	}

	/** Dây tím nối hai người: xa nhau quá 7 khối thì đứt, cả hai thoát. */
	private static Chieu.Dien dayNguyen(Tran t, List<ServerPlayer> chon) {
		int bao = Mau.bao(t, 50);
		ServerPlayer x = chon.get(0);
		ServerPlayer y = chon.get(1);
		return i -> {
			if (!t.trongTran(x) || !t.trongTran(y)) return false;
			if (i == 0) chon.forEach(p -> p.sendOverlayMessage(Component.literal("Dây Nguyền nối hai bạn! Đứng xa nhau trên 7 khối để dứt").withColor(0xCE93D8)));
			if (x.position().subtract(y.position()).horizontalDistance() > 7) {
				Ve.am(t.w, x.position(), SoundEvents.ITEM_BREAK, 2, 1);
				Ve.hat(t.w, ParticleTypes.WITCH, x.position().lerp(y.position(), 0.5).add(0, 1, 0), 20, 1, 0.1);
				return false;
			}
			if (i < bao) {
				if (i % 3 == 0) Ve.duong(t.w, Ve.bui(TIM, 1.4), x.position().add(0, 1, 0), y.position().add(0, 1, 0), 0.4);
				if (i % 10 == 0) Ve.am(t.w, x.position(), SoundEvents.HUSK_AMBIENT, 1, 0.5 + i * 0.015);
				return true;
			}
			for (ServerPlayer p : chon) {
				Ve.hat(t.w, ParticleTypes.WITCH, p.position().add(0, 0.8, 0), 40, 0.8, 0.3);
				nguyenTrung(t, p);
			}
			return false;
		};
	}

	// ---------- Vệ Binh Lăng Mộ ----------
	private static Vec3 choDung(Tran t, Vec3 x) {
		x = Mau.nen(t, x);
		return t.w.noCollision(EntityTypes.ZOMBIE.getSpawnAABB(x.x, x.y + 0.05, x.z)) ? x : t.boss.position();
	}

	/** dang 0 Vòng Chầu quanh nhóm, 1 Hàng Rào Ngai trước mặt boss. */
	private static List<Vec3> choVeBinh(Tran t, int so, int dang) {
		Vec3 giua = Vec3.ZERO;
		for (ServerPlayer p : t.gan) giua = giua.add(p.position().scale(1.0 / t.gan.size()));
		Vec3 b = t.boss.position();
		Vec3 h = Mau.huong(b, giua);
		double goc = t.rnd.nextDouble() * 360;
		List<Vec3> ra = new ArrayList<>();
		for (int i = 0; i < so; i++) ra.add(choDung(t, dang == 1
			? b.add(h.scale(3)).add(new Vec3(-h.z, 0, h.x).scale(2 * (i - (so - 1) / 2.0)))
			: giua.add(Mau.xoayNgang(new Vec3(4, 0, 0), goc + 360.0 * i / so))));
		return ra;
	}

	static Chieu.Dien veBinh(Tran t) {
		int so = BoChieu.so(t, 3);
		int dang = t.bienThe(2);
		if (ngauNhien() && t.epBienThe < 0 && t.tinhKhi() == TinhKhi.THU_THE) dang = 1;
		int d0 = rieng(t).dang = dang;
		// [số đã mọc, số đã ngã]
		int[] dem = new int[2];
		return Mau.goi(t, so, 24, 0xFFD54F, ngauNhien() ? () -> choVeBinh(t, so, d0) : null, (i, c) -> {
			Mob m = t.goi(EntityTypes.HUSK, "Vệ Binh Lăng Mộ", c, 26, 5, 700, false, x -> {
				BoChieu.cam(x, EquipmentSlot.MAINHAND, Items.GOLDEN_SPEAR);
				BoChieu.cam(x, EquipmentSlot.HEAD, Items.GOLDEN_HELMET);
				BoChieu.cam(x, EquipmentSlot.CHEST, Items.GOLDEN_CHESTPLATE);
			}, v -> {
				if (++dem[1] == dem[0]) thoVeBinh(t, v);
			});
			if (m != null) dem[0]++;
		});
	}

	private static void thoVeBinh(Tran t, Vec3 cuoi) {
		if (!t.tho(80 + t.thoThem(), THO_VE_BINH)) return;
		t.nhinVe(cuoi); // lưng hở về phía nhóm
		Ve.vo(t.w, cuoi, Blocks.SAND, 3, 0.6);
	}

	// ---------- Đao Mặt Trời ----------
	/** 1 Đao Vuông, 2 Đao Đảo; null là Đao Thẳng (chiêu gốc). */
	static Chieu.@Nullable Dien daoMatTroi(Tran t) {
		int dang = t.bienThe(3);
		rieng(t).dang = dang;
		if (dang == 0) return null;
		Consumer<ServerPlayer> trung = p -> {
			if (t.danh(p, 9, false)) p.igniteForSeconds(3);
		};
		if (dang == 1) return Mau.tiaXoay(t, 2, 11, 24, 80, 4.2, 0xFFC107, ParticleTypes.FLAME, 90, k -> 1, trung);
		int dung = Mau.bao(t, 24);
		// nửa vòng mất 50 tick (15 tick đầu còn tăng tốc), quay ngược đủ nửa vòng mất 43 tick
		return Mau.tiaXoay(t, 2, 11, 24, 50 + dung + 43, 4.2, 0xFFC107, ParticleTypes.FLAME, 180, k -> k < 50 ? 1 : k < 50 + dung ? 0 : -1, trung);
	}

	// ---------- Khoảng thở ----------
	private static void trongLucTho(Tran t, Runnable ve) {
		t.nenRieng(i -> {
			if (t.boss == null || t.choangTho <= 0) return false;
			if (i % 5 == 0) ve.run();
			return true;
		});
	}

	/** Cắm giáo xuống cát, khối vàng rơi thấp, vàng nguội lách tách. */
	static void dauDao(Tran t) {
		trongLucTho(t, () -> {
			Vec3 c = t.boss.position();
			Ve.hat(t.w, cat(), c.add(0, 0.1, 0), 12, 0.6, 0.05);
			Ve.hat(t.w, Ve.bui(0xFFC107, 1.6), c.add(0, 0.5, 0), 10, 0.7, 0);
			Ve.am(t.w, c, SoundEvents.FIRE_AMBIENT, 1.5, 1.8);
		});
	}

	/** Đứng giang tay chờ được tôn vinh, gió lặng. */
	static void dauCatLun(Tran t) {
		trongLucTho(t, () -> {
			Vec3 c = t.boss.position().add(0, t.boss.getBbHeight() * 0.7, 0);
			for (int ben : new int[] {90, -90}) Ve.duong(t.w, ParticleTypes.WAX_ON, c, c.add(Mau.xoayNgang(Vec3.directionFromRotation(0, t.boss.getYRot()), ben).scale(1.8)), 0.45);
		});
	}

	// ---------- Cách phá riêng: Xoá tên vua ----------
	private static void dungPhien(Tran t, Rieng r) {
		int[] cho = {0, 1, 2};
		for (int i = 2; i > 0; i--) {
			int j = t.rnd.nextInt(i + 1);
			int x = cho[i];
			cho[i] = cho[j];
			cho[j] = x;
		}
		double goc = t.rnd.nextDouble() * 360;
		List<Phien> ds = new ArrayList<>();
		for (int i = 0; i < 3; i++) {
			Vec3 c = Mau.nen(t, t.nha.add(Mau.xoayNgang(new Vec3(8 + 2 * t.rnd.nextDouble(), 0, 0), goc + 120 * cho[i])));
			int lau = 20 * 60 * 60 * 5;
			ds.add(new Phien(c, t.vatBao(Ve.khoi(t.w, "chiseled_sandstone", c, 1.1), lau), t.vatBao(Ve.mon(t.w, HINH[i], c.add(0, 1.6, 0), 0, 0.8), lau),
				t.vatBao(Ve.tao(t.w, EntityTypes.INTERACTION, "{width:1.3f,height:2.0f,response:1b,Tags:[\"" + DqBoss.VAT + "\"]}", c, 0), lau)));
		}
		r.phien = ds;
	}

	private static void boPhien(Tran t, Rieng r) {
		if (r.phien == null) return;
		for (Phien x : r.phien) {
			t.boVat(x.khoi);
			t.boVat(x.dau);
			t.boVat(x.cham);
		}
		r.phien = null;
	}

	private static void dong(Tran t, Rieng r) {
		r.mo = false;
		r.tiep = 0;
		r.moc = t.demChieu;
		if (r.phien != null) r.phien.forEach(x -> x.sang = 0);
	}

	/** Dừng lại xưng ba danh, mỗi danh cách nhau 1,2 giây; câu này không chịu nhịp 8 giây. */
	private static Chieu.Dien xungDanh(Tran t) {
		Rieng r = rieng(t);
		if (r.phien == null) dungPhien(t, r);
		dong(t, r);
		r.sai = 0;
		for (int i = 2; i > 0; i--) {
			int j = t.rnd.nextInt(i + 1);
			int x = r.thuTu[i];
			r.thuTu[i] = r.thuTu[j];
			r.thuTu[j] = x;
		}
		return i -> {
			if (r.phien == null) return false;
			if (i == 0) t.noi(TEN[r.thuTu[0]] + ". " + TEN[r.thuTu[1]] + ". " + TEN[r.thuTu[2]] + ". [đậm]Nhớ lấy tên trẫm.[/]");
			if (i % 24 == 0 && i <= 48) {
				Phien x = r.phien.get(r.thuTu[i / 24]);
				x.sang = t.tuoi + 24;
				Ve.am(t.w, x.c, SoundEvents.AMETHYST_BLOCK_CHIME, 3, 0.7 + 0.3 * r.thuTu[i / 24]);
			}
			if (i == 48) {
				r.mo = true;
				r.han = t.tuoi + HAN_CHAM;
				r.choLoc = 0;
			}
			return i < 60;
		};
	}

	/** Mỗi tick boss hoạt động: người ra đòn đầu, phiến đá, hạn chạm, lượt Xưng Danh. */
	static void nhip(Tran t) {
		Rieng r = rieng(t);
		if (r.dauTien == null && !t.gop.isEmpty() && t.tinhKhi() == TinhKhi.HUNG_HANG) {
			r.dauTien = t.gop.keySet().iterator().next();
			ServerPlayer p = nguoi(t, r.dauTien);
			if (p != null) t.bamMuc(p);
		}
		if (!phaBat()) {
			r.mo = false;
			boPhien(t, r);
			return;
		}
		if (r.phien != null && r.phien.stream().anyMatch(x -> x.cham.isRemoved())) boPhien(t, r);
		if (r.phien == null) dungPhien(t, r);
		if (t.tuoi % 4 == 0) for (int i = 0; i < 3; i++) {
			Phien x = r.phien.get(i);
			boolean xong = false;
			for (int k = 0; k < r.tiep; k++) xong |= r.thuTu[k] == i;
			if (xong || t.tuoi < x.sang) Ve.hat(t.w, ParticleTypes.END_ROD, x.c.add(0, 1.8, 0), 8, 0.4, 0.02);
		}
		// chữ trên vương miện; lúc miễn choáng thì vương miện trơn
		if (t.mienChoang == 0 && t.tuoi % 10 == 0) Ve.hat(t.w, ParticleTypes.ENCHANT, t.dinh().add(0, 0.5, 0), 8, 0.4, 0.3);
		if (r.mo) {
			if (t.tuoi > r.han) {
				dong(t, r);
				return;
			}
			t.nghi = Math.max(t.nghi, 40);
			if (!t.thu && t.dang == null && t.giaThat == null && --r.choLoc <= 0) {
				r.choLoc = 130;
				t.loai.chieu.stream().filter(x -> x.ten().equals("Lốc Cát")).findFirst().ifPresent(t::raChieu);
			}
		} else if (!t.thu && t.dang == null && t.giaThat == null && t.demChieu - r.moc >= (t.tinhKhi() == TinhKhi.THU_THE ? 4 : 5)) {
			t.raChieu(XUNG);
			r.moc = t.demChieu;
		}
	}

	/** Đánh hoặc chuột phải vào phiến; ngoài lúc được tính thì để game xử lý như thường. */
	static InteractionResult chamPhien(Player ai, Level w, InteractionHand tay, Entity e, @Nullable EntityHitResult hit) {
		if (!(ai instanceof ServerPlayer p) || p.isSpectator()) return InteractionResult.PASS;
		for (Tran t : SoTran.dang.values()) {
			if (t.w != w || t.boss == null || !(t.rieng instanceof Rieng r) || r.phien == null) continue;
			for (int i = 0; i < 3; i++) {
				Phien x = r.phien.get(i);
				if (x.cham != e) continue;
				if (!phaBat() || !r.mo || !t.gan.contains(p)) return InteractionResult.PASS;
				int nay = t.w.getServer().getTickCount();
				if (nay - x.lanCham < CACH_CHAM) return InteractionResult.FAIL;
				x.lanCham = nay;
				cham(t, r, i);
				return InteractionResult.FAIL;
			}
		}
		return InteractionResult.PASS;
	}

	private static void cham(Tran t, Rieng r, int i) {
		for (int k = 0; k < r.tiep; k++) if (r.thuTu[k] == i) return;
		Phien x = r.phien.get(i);
		if (r.thuTu[r.tiep] != i) {
			r.tiep = 0;
			r.phien.forEach(y -> y.sang = 0);
			Ve.am(t.w, x.c, SoundEvents.BEACON_DEACTIVATE, 2, 0.8);
			t.noiPhu(Tran.LoiPhu.PHA_HUT);
			if (++r.sai >= 2) dong(t, r);
			return;
		}
		r.tiep++;
		Ve.am(t.w, x.c, SoundEvents.AMETHYST_BLOCK_CHIME, 3, 1 + 0.3 * r.tiep);
		if (r.tiep == 2) t.muonNoi(XepLoi.Muc.PHA, List.of(LoiBoss.c("Ai dạy ngươi đọc chữ ấy?")), t.gan.size(), new XepLoi.Ca(), Set.of());
		if (r.tiep < 3) return;
		dong(t, r);
		if (!t.pha(80, "Chữ trên vương miện vỡ, " + t.loai.ten + " choáng!", null) || !t.dangChoang()) return; // đang miễn chỉ được khoảng thở
		for (ServerPlayer p : t.gan) p.sendOverlayMessage(Component.literal("Tên vua đã bị xoá!").withStyle(ChatFormatting.GOLD));
	}

	/** Dấu miễn choáng: vương miện trơn không còn chữ. */
	static void vuongMienTron(Tran t) {
		Ve.vong(t.w, Ve.bui(0xEEEEEE, 1), t.dinh().add(0, 0.2, 0), 0.6);
	}
}
