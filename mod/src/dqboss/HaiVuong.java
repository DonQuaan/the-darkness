package dqboss;

import dqchung.CongTac;
import dqchung.ThoiQuen;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Hải Vương Đáy Vực bản 1.5: dạng chiêu, đòn giả, khoảng thở, kéo vua lên nước nông, dùng thói quen. */
final class HaiVuong {
	private static final int XANH = 0x26C6DA;
	private static final int XOAY = 0x00ACC1;
	private static final int BONG = 0x80D8FF;
	private static final int XAM = 0x9E9E9E;
	/** Lớp bọt cao hơn chỗ ra mắt chừng này khối. */
	static final double CAO_BOT = 5;
	/** Trên (dưới) lớp bọt chừng này tick thì một viên ngọc tắt (sáng lại). */
	static final int NHIP_NGOC = 80;
	static final int CHOANG = 120;

	private HaiVuong() {}

	/** Trạng thái riêng trong một trận. */
	static final class Rieng {
		/** Chỗ các bong bóng thật của lượt Thuỷ Áp gần nhất có biến thể. */
		List<Vec3> vong = List.of();
		@Nullable Vec3 rong;
		/** Chỗ từng nạp hơi trong bong bóng. */
		final List<Vec3> bongCu = new ArrayList<>();
		int tat;
		int len;
		int xuong;
		int lanCuoi = -1;
		boolean sauPha;
		int chim;
		int lanPha;
		int choDoi;
		/** Vừa nhử xong: mũi đinh ba thật phải báo đủ. */
		boolean sauGia;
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

	// ---------- Dùng thói quen ----------
	private static Vec3 phia(Vec3 o, Vec3 boss, String ne) {
		Vec3 truoc = Mau.huong(o, boss);
		return switch (ne) {
			case "phai" -> new Vec3(-truoc.z, 0, truoc.x);
			case "trai" -> new Vec3(truoc.z, 0, -truoc.x);
			default -> truoc.scale(-1);
		};
	}

	private static void noiNe(Tran t, ServerPlayer p, String ne) {
		UUID u = p.getUUID();
		double lan = ThoiQuen.soMau(u, "huong_ne", ne);
		long so = ne.equals("lui") ? Math.round(10 * lan / ThoiQuen.soMau(u, "huong_ne")) : Math.round(lan);
		t.noiDoan(p, "huong_ne", ne, so);
	}

	private record Doan(ServerPlayer p, Vec3 cho, Vec3 truoc, String ne) {}

	/** Chiêu xong mà người bị đoán né sang hướng khác thì boss nhận đoán sai. */
	private static Chieu.Dien chamDoan(Tran t, List<Doan> ds, Chieu.Dien d) {
		return Mau.coDut(i -> {
			if (d.tick(i)) return true;
			for (Doan x : ds) {
				Vec3 doi = x.p.position().subtract(x.cho).horizontal();
				if (doi.length() >= 1.5 && !Tran.huongDoi(doi, x.truoc).equals(x.ne)) t.noiPhu(Tran.LoiPhu.DOAN_SAI);
			}
			return false;
		}, d::dut);
	}

	/** Để Xoáy Nước lúc người hay uống ở một mốc sắp chạm mốc ấy, tối đa 1 lần mỗi 4 chiêu. */
	static Chieu doiChieu(Tran t, Chieu c) {
		Rieng r = rieng(t);
		if (r.choDoi > 0) {
			r.choDoi--;
			return c;
		}
		if (c.ten().equals("Xoáy Nước") || t.chieuTruoc != null && t.chieuTruoc.ten().equals("Xoáy Nước")) return c;
		var q = t.doanMot("moc_thuoc", (p, v) -> {
			int moc = Integer.parseInt(v.substring(1));
			int tim = Math.min(20, (int) (p.getHealth() / 4) * 2);
			return tim == moc || tim == moc + 2;
		}).orElse(null);
		if (q != null) {
			ServerPlayer p = q.getKey();
			String quen = q.getValue();
			int moc = Integer.parseInt(quen.substring(1));
			for (Chieu x : t.loai.chieu) if (x.ten().equals("Xoáy Nước")) {
				r.choDoi = 3;
				t.bamMuc(p);
				t.noiDoan(p, "moc_thuoc", quen, moc);
				return x;
			}
		}
		return c;
	}

	/** Ngọc tắt hết thì chiêu kế luôn là Thuỷ Áp. */
	static Chieu chieuPha(Tran t, Chieu c) {
		if (!CongTac.bat("boss15.pha") || rieng(t).tat < 4) return c;
		for (Chieu x : t.loai.chieu) if (x.ten().equals("Thuỷ Áp")) return x;
		return c;
	}

	// ---------- Đèn biển: dấu của đòn thật và đòn nhử ----------
	private static void den(Tran t, int i, boolean that) {
		if (i % 2 != 0) return;
		double goc = (that ? 1 : -1) * i * 9;
		for (int k = 0; k < 4; k++) {
			Vec3 q = t.boss.position().add(Mau.xoayNgang(new Vec3(1.6, 0, 0), goc + 90 * k)).add(0, t.boss.getBbHeight() * 0.7, 0);
			Ve.hat(t.w, that ? ParticleTypes.END_ROD : Ve.bui(0x80CBC4, 1), q, that ? 4 : 1, 0.05, 0.01);
		}
	}

	/** Đòn thật (lúc đã có đòn nhử): đèn sáng rực, tiếng ốc trầm. */
	private static void denThat(Tran t) {
		if (t.gd < 2) return;
		Ve.am(t.w, t.boss.position(), SoundEvents.CONDUIT_ACTIVATE, 3, 0.5);
		t.nen(i -> {
			if (t.boss == null) return false;
			den(t, i, true);
			return i < 20;
		});
	}

	/** Lao Đinh Ba giả: kẻ đường tới từng người rồi thôi. Chỉ vẽ. */
	static void daoGia(Tran t, int i) {
		rieng(t).sauGia = true;
		den(t, i, false);
		if (i % 4 != 0) return;
		Vec3 a = t.bung();
		for (ServerPlayer p : t.gan) Ve.duong(t.w, Ve.bui(XANH, 1.1), a, p.position().add(0, 0.9, 0), 1.2);
		Ve.am(t.w, a, SoundEvents.NOTE_BLOCK_BIT, 0.9, 0.6 + i / 16.0);
	}

	/** Xoáy Nước giả: bọt gom vào người boss. Chỉ vẽ. */
	static void xoayGia(Tran t, int i) {
		rieng(t).sauGia = true;
		den(t, i, false);
		if (i % 3 != 0) return;
		Vec3 c = t.bung();
		for (int k = 0; k < 12; k++) {
			Vec3 a = Mau.quanh(t, c, 6, 13);
			Vec3 v = c.subtract(a).scale(0.12);
			t.w.sendParticles(ParticleTypes.BUBBLE, true, true, a.x, a.y, a.z, 0, v.x, v.y, v.z, 1);
		}
		Ve.vong(t.w, Ve.bui(XOAY, 1.6), t.boss.position(), 13);
	}

	// ---------- Lao Đinh Ba ----------
	static Chieu.Dien laoDinhBa(Tran t) {
		Rieng r = rieng(t);
		int goc = CongTac.bat("boss15.khung") || r.sauGia ? 26 : 20;
		r.sauGia = false;
		int dang = t.bienThe(3);
		List<Doan> doan = new ArrayList<>();
		java.util.Map<UUID, Vec3> lechNe = new java.util.HashMap<>();
		var q = t.doanMot("huong_ne", (p, v) -> v.equals("trai") || v.equals("phai") || v.equals("lui")).orElse(null);
		if (q != null) {
			ServerPlayer p = q.getKey();
			String ne = q.getValue();
			dang = 1;
			Vec3 truoc = Mau.huong(p.position(), t.boss.position());
			lechNe.put(p.getUUID(), phia(p.position(), t.boss.position(), ne));
			doan.add(new Doan(p, p.position(), truoc, ne));
			noiNe(t, p, ne);
		}
		denThat(t);
		boolean donDau = dang == 1;
		java.util.function.Function<ServerPlayer, Vec3> nham = p -> {
			Vec3 o = p.position().add(0, 0.9, 0);
			if (!donDau) return o;
			Vec3 ne = lechNe.get(p.getUUID());
			if (ne != null) return o.add(ne.scale(3));
			Vec3 di = p.getKnownMovement().horizontal();
			return di.lengthSqr() > 1e-3 ? o.add(di.normalize().scale(3)) : o;
		};
		java.util.function.Supplier<List<Vec3>> huong = () -> {
			List<Vec3> v = new ArrayList<>();
			for (ServerPlayer p : t.gan) if (v.size() < 5) v.add(nham.apply(p).subtract(t.bung()).normalize());
			if (t.gd >= 2 && t.muc != null) {
				Vec3 giua = nham.apply(t.muc).subtract(t.bung()).normalize();
				for (int k = -1; k <= 1; k++) v.add(Mau.xoayNgang(giua, k * 14));
				// Dòng Ngầm: một mũi quạt ném về chỗ bong bóng cũ
				List<Vec3> cu = rieng(t).bongCu;
				if (t.tinhKhi() == TinhKhi.MUU_MO && !cu.isEmpty() && t.rnd.nextBoolean())
					v.set(v.size() - 1, cu.get(t.rnd.nextInt(cu.size())).add(0, 0.9, 0).subtract(t.bung()).normalize());
			}
			return v;
		};
		Chieu.Dien d = dang == 2 ? haiLoat(t, huong, goc)
				: Mau.banLoat(t, huong, goc, 1.05, 30, XANH, BoChieu.hinhMon(t, "trident", 1.5), 0.4, ParticleTypes.BUBBLE,
						() -> Ve.am(t.w, t.bung(), SoundEvents.TRIDENT_THROW, 2, 0.6), p -> t.danh(p, 12, false), null);
		return chamDoan(t, doan, d);
	}

	/** Nửa đầu bay trước, nửa sau trễ 12 tick; đậm là đợt trước, nhạt là đợt sau. */
	private static Chieu.Dien haiLoat(Tran t, java.util.function.Supplier<List<Vec3>> huong, int goc) {
		int bao = Mau.bao(t, goc);
		List<Vec3> h = new ArrayList<>();
		Set<UUID> da = new HashSet<>();
		return i -> {
			Vec3 a = t.bung();
			if (i == 0) h.addAll(huong.get());
			if (h.isEmpty()) return false;
			boolean dau = i == bao;
			boolean sau = i == bao + 12;
			if (i % 4 == 0) for (int k = 0; k < h.size(); k++) {
				boolean nhat = k % 2 == 1;
				if (i >= (nhat ? bao + 12 : bao)) continue;
				Ve.duong(t.w, Ve.bui(nhat ? 0xB2EBF2 : 0x00838F, nhat ? 0.7 : 1.5), a.add(h.get(k)), a.add(h.get(k).scale(30 * 0.6)), 1.2);
			}
			if (i < bao && i % 5 == 0) Ve.am(t.w, a, SoundEvents.NOTE_BLOCK_BIT, 0.9, 0.6 + 1.1 * i / bao);
			if (dau || sau) {
				t.vungTay();
				Ve.am(t.w, a, SoundEvents.TRIDENT_THROW, 2, 0.6);
				List<Mau.Dan> ds = new ArrayList<>();
				int song = (int) (30 / 1.05);
				for (int k = dau ? 0 : 1; k < h.size(); k += 2) {
					Vec3 v = h.get(k);
					ds.add(new Mau.Dan(a.add(v), v.scale(1.05), t.vatBao(BoChieu.hinhMon(t, "trident", 1.5).apply(a.add(v), v), song + 2), null, song));
				}
				t.nen(Mau.bay(t, ds, 0.4, ParticleTypes.BUBBLE, p -> {
					if (da.add(p.getUUID())) t.danh(p, 12, false);
				}, null));
			}
			return !sau;
		};
	}

	// ---------- Xoáy Nước ----------
	static Chieu.Dien xoayNuoc(Tran t) {
		rieng(t).sauGia = false;
		int dang = t.bienThe(3);
		if (t.tinhKhi() == TinhKhi.MUU_MO && t.epBienThe < 0 && t.rnd.nextBoolean()) dang = 1;
		denThat(t);
		if (dang == 0) return BoChieu.xoayGoc(t);
		boolean doiDong = dang == 1;
		int bao = Mau.bao(t, 24);
		int ngung = doiDong ? 12 : 0;
		int chieu = t.rnd.nextBoolean() ? 1 : -1;
		Vec3[] c = new Vec3[1];
		List<Entity> vet = new ArrayList<>();
		return Mau.coVet(t, vet, i -> {
			if (i == 0) {
				c[0] = t.bung();
				vet.addAll(Ve.phapGiu(t, c[0], 4.2, XOAY, bao + 55 + ngung));
			}
			if (i < bao) {
				if (i % 4 == 0) Ve.vong(t.w, Ve.bui(XOAY, 1.6), c[0], 13);
				if (i % 5 == 0) Ve.am(t.w, c[0], SoundEvents.NOTE_BLOCK_BIT, 0.9, 0.6 + 1.1 * i / bao);
				return true;
			}
			int k = i - bao;
			if (k < 55 + ngung) {
				if (doiDong && k >= 27 && k < 27 + ngung) {
					// bọt đứng khựng, không một tiếng nước
					if (k % 4 == 0) for (int g = 0; g < 24; g++) t.w.sendParticles(ParticleTypes.BUBBLE, true, true, c[0].x + 7 * Math.cos(g), c[0].y + 0.8, c[0].z + 7 * Math.sin(g), 1, 0, 0, 0, 0);
					return true;
				}
				if (i % 3 == 0) {
					for (int n = 0; n < 10; n++) {
						Vec3 a = Mau.quanh(t, c[0], 6.5, 13).add(0, 0.3 + t.rnd.nextDouble() * 1.5, 0);
						Vec3 v = c[0].add(0, 1, 0).subtract(a).scale(0.12);
						if (!doiDong) v = v.add(new Vec3(-v.z, 0, v.x).scale(chieu * 1.4));
						t.w.sendParticles(ParticleTypes.BUBBLE, true, true, a.x, a.y, a.z, 0, v.x, v.y, v.z, 1);
					}
					Ve.vong(t.w, Ve.bui(XOAY, 1.5), c[0], 4.2);
				}
				if (i % 10 == 0) Ve.am(t.w, c[0], SoundEvents.BEACON_AMBIENT, 2, 0.5 + 0.02 * k);
				if (i % 4 == 0) for (ServerPlayer p : t.trong(c[0], 13)) {
					Vec3 v = c[0].subtract(p.position());
					if (v.length() <= 1) continue;
					Vec3 hut = v.normalize().multiply(0.2, 0.08, 0.2);
					if (!doiDong) hut = hut.add(new Vec3(-v.z, 0, v.x).normalize().scale(chieu * 0.12));
					Tran.day(p, p.getKnownMovement().scale(0.5).add(hut).add(0, p.onGround() ? 0.06 : 0, 0));
				}
				return true;
			}
			Ve.hat(t.w, ParticleTypes.EXPLOSION, c[0], 6, 1.6, 0);
			Ve.am(t.w, c[0], SoundEvents.TRIDENT_RIPTIDE_3, 3, 0.6);
			for (ServerPlayer p : t.trong(c[0], 4.2)) {
				t.danh(p, 13, false);
				Tran.day(p, p.position().subtract(t.boss.position()).normalize().scale(1.1));
			}
			return false;
		});
	}

	// ---------- Thuỷ Áp ----------
	private static void apSuat(Tran t, ServerPlayer p) {
		t.danh(p, 13, true);
		p.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, 80, 0), t.boss);
	}

	private static boolean trongBong(Tran t, Vec3 v, ServerPlayer p) {
		return t.trong(v, 2.8).contains(p);
	}

	private static boolean nuocDu(Tran t, Vec3 x) {
		return Ve.nuoc(t.w, x) && Ve.nuoc(t.w, x.add(0, 1, 0));
	}

	/** Chỗ cách o từ 4 đến 8 khối, ngập nước, cao hơn o chừng cao khối; không tìm được thì chính o. */
	private static Vec3 choBong(Tran t, Vec3 o, double cao) {
		for (int k = 0; k < 12; k++) {
			Vec3 x = Mau.quanh(t, o, 4, 8).add(0, cao, 0);
			if (nuocDu(t, x)) return x;
		}
		return o;
	}

	private static Vec3 choRong(Tran t, Vec3 o, List<Vec3> that) {
		for (int k = 0; k < 40; k++) {
			Vec3 x = Mau.quanh(t, o, 3.5, k < 30 ? 3.7 : 8);
			if (nuocDu(t, x) && that.stream().allMatch(v -> v.distanceTo(x) >= 4)) return x;
		}
		return o.add(0, -6, 0);
	}

	/** Dạng 0 đứng yên, 1 ba độ cao, 2 thêm một bong bóng rỗng (từ giai đoạn 2). */
	static Chieu.Dien bongBong(Tran t) {
		int chon = t.bienThe(3);
		ServerPlayer quen = null;
		if (t.gd >= 2) quen = t.doanMot("bong_gan", (p, v) -> v.equals("co")).map(java.util.Map.Entry::getKey).orElse(null);
		if (quen != null) {
			chon = 2;
			t.noiDoan(quen, "bong_gan", "co", Math.round(ThoiQuen.soMau(quen.getUUID(), "bong_gan", "co")));
		}
		int dang = chon == 2 && t.gd < 2 ? 0 : chon;
		ServerPlayer bi = quen;
		int bao = Mau.bao(t, 64);
		int so = Math.max(2, (t.gan.size() + 1) / 2);
		List<Vec3> c = new ArrayList<>();
		List<Entity> ca = new ArrayList<>();
		java.util.Map<UUID, Vec3> gan = new java.util.HashMap<>();
		Vec3[] rong = new Vec3[1];
		List<Entity> vet = new ArrayList<>();
		return Mau.coVet(t, vet, i -> {
			if (i == 0) {
				for (int k = 0; k < so; k++) {
					ServerPlayer p = t.gan.get(k % t.gan.size());
					c.add(choBong(t, p.position(), dang == 1 ? new double[] {-3, 0, 3}[k % 3] : 0));
				}
				for (ServerPlayer p : t.gan) c.stream().min(Comparator.comparingDouble(v -> v.distanceTo(p.position()))).ifPresent(v -> gan.put(p.getUUID(), v));
				if (dang == 2) {
					ServerPlayer p = bi != null ? bi : t.gan.get(t.rnd.nextInt(t.gan.size()));
					rong[0] = choRong(t, p.position(), c);
					vet.addAll(Ve.phapGiu(t, rong[0], 2.8, XAM, bao + 1));
					for (Vec3 v : c) for (int k = 0; k < 3; k++) ca.add(t.vat(Ve.mon(t.w, "cod", v, 0, 0.6), bao + 2));
				}
				rieng(t).vong = c;
				rieng(t).rong = rong[0];
				for (Vec3 v : c) vet.addAll(Ve.phapGiu(t, v, 2.8, BONG, bao + 1));
				for (ServerPlayer p : t.gan) p.sendOverlayMessage(Component.literal("Áp suất đang dồn lại! Chui vào bong bóng khí!").withStyle(ChatFormatting.BOLD, ChatFormatting.RED));
				Ve.am(t.w, t.boss.position(), SoundEvents.BELL_RESONATE, 3, 0.6);
			}
			for (int k = 0; k < ca.size(); k++) {
				double g = i * 0.15 + k * 2.1;
				Vec3 q = c.get(k / 3).add(Math.cos(g) * 1.6, 0.6, Math.sin(g) * 1.6);
				ca.get(k).setPos(q.x, q.y, q.z);
			}
			if (i % 4 == 0) {
				for (Vec3 v : c) {
					Ve.vong(t.w, Ve.bui(BONG, 1.7), v, 2.8);
					Ve.hat(t.w, ParticleTypes.END_ROD, v.add(0, 1.2, 0), 2, 2.8 * 0.3, 0.8, 2.8 * 0.3, 0.01);
					if (dang == 1) Ve.duong(t.w, ParticleTypes.BUBBLE, v.add(0, -6, 0), v, 0.5);
				}
				if (rong[0] != null) Ve.vong(t.w, Ve.bui(XAM, 1.7), rong[0], 2.8);
				for (ServerPlayer p : t.gan) Ve.hat(t.w, ParticleTypes.BUBBLE, p.position().add(0, 2, 0), 6, 4, 1.5, 4, 0.02);
			}
			if (dang == 2 && i % 8 == 0) for (Vec3 v : c) Ve.am(t.w, v, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, 1.5, 1);
			if (i % 10 == 0) for (ServerPlayer p : t.gan) if (c.stream().anyMatch(v -> trongBong(t, v, p))) {
				p.setAirSupply(p.getMaxAirSupply());
				nhoBong(t, p.position());
			}
			if (i < bao) {
				if (i % 10 == 0) for (ServerPlayer p : t.gan) Ve.am(t.w, p.position(), SoundEvents.NOTE_BLOCK_BIT, 1, 0.5 + 1.0 * i / bao);
				return true;
			}
			if (i == bao) for (ServerPlayer p : List.copyOf(t.gan)) {
				if (c.stream().noneMatch(v -> trongBong(t, v, p))) apSuat(t, p);
				else { // hai bong bóng có thể chồng nhau: đang ở trong cái gần nhất thì vẫn tính là chọn nó
					Vec3 nhat = gan.get(p.getUUID());
					ThoiQuen.ghi(p.getUUID(), "bong_gan", nhat != null && trongBong(t, nhat, p) ? "co" : "khong");
				}
			}
			return i < bao + 1;
		});
	}

	private static void nhoBong(Tran t, Vec3 v) {
		List<Vec3> cu = rieng(t).bongCu;
		cu.add(v);
		if (cu.size() > 4) cu.removeFirst();
	}

	/** Thuỷ Áp khép (tick 64) mà ngọc tắt hết và boss còn ở nước nông: áp suất dội ngược, chiêu bị huỷ. */
	static Chieu.Dien khep(Tran t, Chieu.Dien d) {
		int bao = Math.max(40, 64);
		return new Chieu.Dien() {
			@Override
			public boolean tick(int i) {
				if (i == bao && phaDuoc(t)) return false;
				return d.tick(i);
			}

			@Override
			public void dut() {
				d.dut();
			}
		};
	}

	private static boolean tren(Tran t) {
		return t.boss.getY() >= t.nha.y + CAO_BOT;
	}

	private static boolean phaDuoc(Tran t) {
		Rieng r = rieng(t);
		if (!CongTac.bat("boss15.pha") || r.tat < 4 || !tren(t)) return false;
		String loi = r.lanPha == 0 ? "Nước ở đây... [nhấn]nông quá[/]. Ngươi đã kéo bản vương lên từ lúc nào?" : "Lại lên chỗ nông. Ngươi kiên nhẫn hơn bản vương tưởng.";
		if (!t.pha(CHOANG, "Nước nông dội ngược áp suất, " + t.loai.ten + " choáng!", loi)) return false;
		r.lanPha++;
		r.sauPha = true;
		Ve.am(t.w, t.boss.position(), SoundEvents.TRIDENT_THUNDER, 2, 0.8);
		return true;
	}

	// ---------- Ngọc trai và lớp bọt (chạy mỗi tick boss không choáng, không thở) ----------
	static void nhip(Tran t) {
		if (t.choang > 0) return; // tick vừa bị phá vẫn gọi tới đây: đợi hết choáng mới chìm và sáng lại
		Rieng r = rieng(t);
		int troi = r.lanCuoi < 0 ? 0 : t.tuoi - r.lanCuoi;
		r.lanCuoi = t.tuoi;
		if (!CongTac.bat("boss15.pha")) {
			r.tat = r.len = r.xuong = r.chim = 0;
			r.sauPha = false;
			return;
		}
		if (r.sauPha) { // choáng xong: chìm về đáy, cả bốn viên sáng lại
			r.sauPha = false;
			r.tat = r.len = r.xuong = 0;
			r.chim = 100;
			troi = 0;
		}
		if (r.chim > 0) {
			r.chim = t.boss.getY() <= t.nha.y + 0.5 ? 0 : r.chim - 1;
			if (r.chim > 0) t.boss.move(MoverType.SELF, new Vec3(0, -0.6, 0));
		}
		if (t.tuoi % 10 == 0) Ve.hat(t.w, ParticleTypes.BUBBLE_POP, t.nha.add(0, CAO_BOT, 0), 90, 11, 0.05, 11, 0);
		if (tren(t)) {
			r.xuong = 0;
			if (r.tat < 4 && (r.len += troi) >= NHIP_NGOC) {
				r.len = 0;
				if (++r.tat == 2) dungLen(t);
			}
		} else {
			r.len = 0;
			if (r.tat > 0 && (r.xuong += troi) >= NHIP_NGOC) {
				r.xuong = 0;
				r.tat--;
			}
		}
		if (t.tuoi % 5 == 0) for (int k = r.tat; k < 4; k++)
			Ve.hat(t.w, ParticleTypes.END_ROD, t.dinh().add(Mau.xoayNgang(new Vec3(0.6, 0, 0), 90 * k)).add(0, 0.35, 0), 1, 0, 0);
	}

	/** Viên thứ hai tắt: người đang bị theo sẽ bị nhắm ở chiêu kế. */
	private static void dungLen(Tran t) {
		ServerPlayer p = t.muc;
		if (p == null) return;
		t.nhamUuTien(p, 1);
		XepLoi.Ca ca = new XepLoi.Ca();
		ca.ai = p.getUUID();
		ca.ten = p.getGameProfile().name();
		t.muonNoi(XepLoi.Muc.PHA, List.of(LoiBoss.c("{ten} cứ dụ bản vương lên cao. Hơi ngươi đủ cho mấy nhịp nữa?")), t.gan.size(), ca, Set.of());
	}

	/** Dấu miễn choáng: vòng san hô trắng quanh vương miện. */
	static void sanHo(Tran t) {
		Ve.vong(t.w, Ve.bui(0xFFFFFF, 1.2), t.dinh().add(0, 0.1, 0), t.boss.getBbWidth() * 0.55 + 0.2);
	}

	// ---------- Cận Vệ San Hô ----------
	/** Dạng 0 như gốc, 1 hai bên boss, 2 sau lưng người đứng xa nhất. */
	static Chieu.Dien canVe(Tran t) {
		int dang = t.bienThe(3);
		int so = BoChieu.so(t, 2);
		List<Vec3> quen = new ArrayList<>();
		var q = t.doanMot("huong_ne", (p, v) -> v.equals("trai") || v.equals("phai") || v.equals("lui")).orElse(null);
		if (q != null) {
			ServerPlayer p = q.getKey();
			String ne = q.getValue();
			Vec3 o = p.position().add(phia(p.position(), t.boss.position(), ne).scale(4));
			for (int k = 0; k < so; k++) quen.add(o.add(k - (so - 1) / 2.0, 0, 0));
			noiNe(t, p, ne);
		}
		java.util.function.Supplier<List<Vec3>> cho = !quen.isEmpty() ? () -> quen : dang == 1 ? () -> {
			Vec3 b = t.boss.position();
			Vec3 truoc = Mau.huong(b, t.muc == null ? b.add(1, 0, 0) : t.muc.position());
			List<Vec3> ra = new ArrayList<>();
			for (int k = 0; k < so; k++) ra.add(b.add(new Vec3(-truoc.z, 0, truoc.x).scale((k % 2 == 0 ? 1 : -1) * (4 + 1.5 * (k / 2)))));
			return ra;
		} : dang == 2 ? () -> {
			ServerPlayer p = t.gan.stream().max(Comparator.comparingDouble(x -> x.distanceToSqr(t.boss))).orElseThrow();
			Vec3 lung = Vec3.directionFromRotation(0, p.getYRot()).scale(-1);
			Vec3 o = p.position().add(lung.scale(6));
			Ve.vo(t.w, o, Blocks.BRAIN_CORAL_BLOCK, 2, 0.6);
			List<Vec3> ra = new ArrayList<>();
			for (int k = 0; k < so; k++) ra.add(o.add(new Vec3(-lung.z, 0, lung.x).scale(1.2 * (k - (so - 1) / 2.0))));
			return ra;
		} : null;
		return Mau.goi(t, so, 24, 0x4DB6AC, cho, (i, c) -> t.goi(EntityTypes.GUARDIAN, "Cận Vệ San Hô", c.add(0, 1, 0), 24, 5, 600, false, m -> {}, null));
	}

	// ---------- Kình Nộ ----------
	/** Dạng 0 như gốc, 1 lượt chẵn đi ngược đường lượt lẻ, 2 mỗi lượt một người. */
	static Chieu.Dien kinhNo(Tran t) {
		int dang = t.bienThe(3);
		int goc = CongTac.bat("boss15.khung") ? 24 : 18;
		int vong = Math.max(t.baoItNhat(), goc) + 15 + 6; // báo + đường lao 15 khối / 1,05 + nghỉ
		Consumer<ServerPlayer> trung = p -> t.danh(p, 13, false);
		int[] luot = {0};
		Vec3[] cu = new Vec3[2]; // hướng và chỗ xuất phát của lượt lẻ
		Chieu.Dien lao = Mau.lao(t, 4, 15, 1.8, goc, 1.05, 0x00E5FF, ParticleTypes.BUBBLE, trung, null, h -> {
			int k = luot[0]++;
			if (dang != 1) return h;
			if (k % 2 == 1) return cu[0].scale(-1);
			cu[0] = h;
			cu[1] = t.boss.position();
			return h;
		}, 0x00E5FF);
		if (dang == 0) return lao;
		List<ServerPlayer> ds = new ArrayList<>(t.gan);
		return new Chieu.Dien() {
			@Override
			public boolean tick(int i) {
				if (dang == 2 && ds.size() > 1) {
					ServerPlayer ke = ds.get((i + 6) / vong % ds.size());
					if (i % vong == 0 && t.trongTran(ds.get(i / vong % ds.size()))) t.bamMuc(ds.get(i / vong % ds.size()));
					// đinh ba chỉ vào người kế trước khi kẻ đường
					else if (i % vong >= vong - 6 && i / vong < 3 && i % 2 == 0) Ve.duong(t.w, ParticleTypes.END_ROD, t.bung(), ke.position().add(0, 0.9, 0), 0.8);
				}
				// đường cũ còn lưu mờ sau lượt lẻ
				if (dang == 1 && cu[1] != null && luot[0] % 2 == 1 && i % vong > vong - 6 && i % 2 == 0)
					Ve.duong(t.w, Ve.bui(0x546E7A, 0.8), cu[1].add(0, 0.6, 0), cu[1].add(cu[0].scale(15)).add(0, 0.6, 0), 1);
				return lao.tick(i);
			}

			@Override
			public void dut() {
				lao.dut();
			}
		};
	}

	// ---------- Khoảng thở ----------
	private static void trongLucTho(Tran t, Runnable ve) {
		t.nen(i -> {
			if (t.boss == null || t.choangTho <= 0) return false;
			if (i % 5 == 0) ve.run();
			return true;
		});
	}

	static void thoXoay(Tran t) {
		Ve.am(t.w, t.boss.position(), SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, 3, 0.7);
		trongLucTho(t, () -> Ve.hat(t.w, ParticleTypes.BUBBLE, t.bung(), 16, 0.6, 0.05));
	}

	static void thoThuyAp(Tran t) {
		Ve.am(t.w, t.boss.position(), SoundEvents.BEACON_DEACTIVATE, 3, 0.5);
		trongLucTho(t, () -> {
			for (int k = -1; k <= 1; k += 2) Ve.hat(t.w, ParticleTypes.DRIPPING_WATER, t.bung().add(0.8 * k, 0, 0), 4, 0.15, 0);
		});
	}

	static void thoKinh(Tran t) {
		Ve.am(t.w, t.boss.position(), SoundEvents.WATER_AMBIENT, 3, 0.5);
		t.nen(i -> {
			if (t.boss == null || t.choangTho <= 0) return false;
			if (t.boss.getY() > t.nha.y - 4) t.boss.move(MoverType.SELF, new Vec3(0, -0.3, 0));
			if (i % 5 == 0) Ve.hat(t.w, new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()), t.boss.position(), 8, 0.8, 0.02);
			return true;
		});
	}
}
