package dqboss;

import dqchung.CongTac;
import dqchung.Guc;
import dqchung.ThoiQuen;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Diêm Vương Hoả Ngục bản 1.5: dạng chiêu, đòn giả, khoảng thở, Cãi Án Oan, dùng thói quen. */
final class DiemVuong {
	private static final int LUA = 0xFF3D00;
	private static final int XANH = 0x18FFFF;
	private static final int VANG = 0xFFD740;
	private static final int SON = 0xD50000;

	private DiemVuong() {}

	/** Một cột lửa đã đặt: chỗ, tuổi trận lúc đặt, đợt (0-4). */
	record Cot(Vec3 c, int luc, int dot) {}

	/** Trạng thái riêng trong một trận. */
	static final class Rieng {
		final List<Cot> cot = new ArrayList<>();
		/** Lửa quanh thân tắt tới tuổi trận này. */
		int tatLua;
		/** Vòng Phán Xét lượt gần nhất: tâm lúc đầu, tâm cuối, bán kính cuối. */
		List<Vec3> vongCu = List.of();
		List<Vec3> vong = List.of();
		double banKinh;
		/** Chỗ các tảng Thiên Thạch theo thứ tự rơi. */
		List<Vec3> tang = List.of();
		/** Việc đếm được trong trận, cho các bản án. */
		final Set<UUID> ngoai = new HashSet<>();
		final Map<UUID, Integer> guc = new HashMap<>();
		final Map<UUID, Integer> uong = new HashMap<>();
		final Map<UUID, Integer> trung = new HashMap<>();
		final Set<UUID> daKeo = new HashSet<>();
		/** Chắc chắn đã đỡ bạn; nghi: đứng cạnh lúc bạn dậy cùng người khác. */
		final Set<UUID> daDo = new HashSet<>();
		final Set<UUID> nghiDo = new HashSet<>();
		/** Đang gục hay đã chết (đã đếm); trong đó ai đang gục. */
		final Set<UUID> nga = new HashSet<>();
		final Set<UUID> dangGuc = new HashSet<>();
		int soXet;
		/** Quyển sổ đang mở: hình, chỗ đánh; null là không mở. */
		@Nullable Entity so;
		@Nullable Entity cham;
		@Nullable UUID nguoi;
		boolean dung;
		int han;
		int ngoi;
		String cau = "";
		/** Chỉ cho bộ tự kiểm: 0 ép án oan, 1 ép án đúng. */
		int epAn = -1;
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

	static void khi(Tran t) {
		if (t.rieng instanceof Rieng r && t.tuoi < r.tatLua) return;
		BoChieu.khi(t, ParticleTypes.FLAME, 4);
	}

	/** Đòn thật (Phán Xét, Xích): tiếng triện nện và dấu son đỏ trên đầu. */
	private static void trien(Tran t) {
		if (!ngauNhien()) return;
		Ve.am(t.w, t.boss.position(), SoundEvents.ANVIL_LAND, 1.5, 0.6);
		Ve.hat(t.w, Ve.bui(SON, 2.5), t.dinh().add(0, 0.6, 0), 30, 0.3, 0.02);
	}

	/** Đòn giả: trên đầu chỉ là trang giấy trống, không tiếng triện. */
	private static void giayTrang(Tran t) {
		Ve.hat(t.w, Ve.bui(0xFFFFFF, 2.5), t.dinh().add(0, 0.6, 0), 30, 0.3, 0.02);
	}

	// ---------- Cột Lửa Địa Ngục ----------
	/** Hướng người này quen né, theo phía họ khi quay mặt về boss. */
	private static Vec3 huongNe(Tran t, ServerPlayer p, String ne) {
		Vec3 truoc = Mau.huong(p.position(), t.boss.position());
		return switch (ne) {
			case "phai" -> new Vec3(-truoc.z, 0, truoc.x);
			case "trai" -> new Vec3(truoc.z, 0, -truoc.x);
			default -> truoc.scale(-1);
		};
	}

	private record Doan(ServerPlayer p, Vec3 cho, Vec3 truoc, String ne) {}

	static Chieu.Dien cotLua(Tran t) {
		Rieng r = rieng(t);
		r.cot.clear();
		int dang = t.bienThe(3);
		Map<UUID, String> quen = new HashMap<>();
		List<Doan> doan = new ArrayList<>();
		var q = t.doanMot("huong_ne", (p, v) -> v.equals("trai") || v.equals("phai") || v.equals("lui")).orElse(null);
		if (q != null) {
			ServerPlayer p = q.getKey();
			String ne = q.getValue();
			UUID u = p.getUUID();
			quen.put(u, ne);
			doan.add(new Doan(p, p.position(), Mau.huong(p.position(), t.boss.position()), ne));
			t.noiDoan(p, "huong_ne", ne, Math.round(10 * ThoiQuen.soMau(u, "huong_ne", ne) / ThoiQuen.soMau(u, "huong_ne")));
		}
		if (!quen.isEmpty()) dang = 1;
		int d = dang;
		int n = Math.max(1, Math.min(t.gan.size(), 5));
		int cach = Math.max(1, 12 / n);
		List<Chieu.Dien> ds = new ArrayList<>();
		List<Integer> tu = new ArrayList<>();
		for (int k = 0; k < 5; k++) for (ServerPlayer p : t.gan) if (ds.size() < 25) {
			tu.add(ds.size() * cach + (d == 2 && k >= 3 ? 20 : 0));
			ds.add(cot(t, p, k, d, quen.get(p.getUUID())));
		}
		int nghi = 3 * t.gan.size() * cach;
		boolean[] het = new boolean[ds.size()];
		return Mau.coDut(i -> {
			if (d == 2 && i == nghi) r.tatLua = t.tuoi + 20;
			if (d == 2 && i == nghi + 20) {
				Ve.hat(t.w, ParticleTypes.FLAME, t.bung(), 60, t.boss.getBbWidth() * 0.5, 0.1);
				Ve.am(t.w, t.boss.position(), SoundEvents.FIRECHARGE_USE, 2, 0.5);
			}
			boolean con = false;
			for (int k = 0; k < het.length; k++) {
				if (het[k]) continue;
				if (i < tu.get(k) || ds.get(k).tick(i - tu.get(k))) con = true;
				else het[k] = true;
			}
			if (!con) for (Doan x : doan) {
				Vec3 doi = x.p.position().subtract(x.cho).horizontal();
				if (doi.length() >= 1.5 && !Tran.huongDoi(doi, x.truoc).equals(x.ne)) t.noiPhu(Tran.LoiPhu.DOAN_SAI);
			}
			return con;
		}, () -> ds.forEach(Chieu.Dien::dut));
	}

	private static Chieu.Dien cot(Tran t, ServerPlayer p, int dot, int dang, @Nullable String ne) {
		return new Chieu.Dien() {
			private Chieu.Dien d;
			private Vec3 c;
			private boolean vien;
			private int bao;

			@Override
			public boolean tick(int i) {
				if (i == 0) {
					if (!t.trongTran(p)) return false;
					Vec3 cho = p.position();
					vien = dang == 1 && (dot == 1 || dot == 3);
					if (vien) {
						Vec3 di = p.getKnownMovement().horizontal();
						Vec3 h = ne != null ? huongNe(t, p, ne) : di.lengthSqr() > 1e-3 ? di.normalize() : Vec3.directionFromRotation(0, p.getYRot());
						cho = cho.add(h.scale(3));
					}
					c = Mau.nen(t, cho);
					rieng(t).cot.add(new Cot(c, t.tuoi, dot));
					bao = Math.max(t.baoItNhat(), 20);
					d = Mau.vongNo(t, List.of(c), 1.9, 20, LUA, x -> {
						for (int y = 0; y < 6; y++) Ve.hat(t.w, ParticleTypes.FLAME, x.add(0, y * 0.8, 0), 10, 0.5, 0.02);
						Ve.hat(t.w, ParticleTypes.LAVA, x, 8, 0.6, 0);
						Ve.am(t.w, x, SoundEvents.BLAZE_SHOOT, 1.5, 0.6);
					}, x -> {
						if (t.danh(x, 13, false)) x.igniteForSeconds(4);
					});
				}
				if (vien && i < bao && i % 4 == 0) Ve.vong(t.w, Ve.bui(0xFFD600, 1.4), c, 2.2);
				return d.tick(i);
			}

			@Override
			public void dut() {
				if (d != null) d.dut(); // chưa tới lượt thì chưa có gì để gỡ
			}
		};
	}

	// ---------- Xích Linh Hồn ----------
	static Chieu.Dien xich(Tran t) {
		Rieng r = rieng(t);
		int boc = t.bienThe(3);
		// Gài Cung hay ra Đổi Người
		if (t.tinhKhi() == TinhKhi.MUU_MO && t.epBienThe < 0 && t.rnd.nextBoolean()) boc = 1;
		ServerPlayer xa = t.gan.stream().max(Comparator.comparingDouble(p -> p.distanceToSqr(t.boss))).orElse(null);
		ServerPlayer nhi = t.gan.stream().filter(p -> p != xa).max(Comparator.comparingDouble(p -> p.distanceToSqr(t.boss))).orElse(null);
		if (ngauNhien() && xa != null && t.doan(xa, "khoang_cach").orElse("").equals("xa")) {
			boc = 2;
			t.noiDoan(xa, "khoang_cach", "xa", Math.round(ThoiQuen.soMau(xa.getUUID(), "khoang_cach", "xa")));
		}
		int dang = boc == 1 && nhi == null ? 0 : boc;
		int keo = dang == 1 ? 36 : 24;
		int chemTu = keo + (dang == 2 ? 28 : 16);
		int bao = Mau.bao(t, 18);
		ServerPlayer[] ai = {xa};
		double[] d0 = new double[1];
		List<Entity> vet = new ArrayList<>();
		return Mau.coVet(t, vet, i -> {
			if (ai[0] == null || !t.trongTran(ai[0])) return false;
			if (i == 0) trien(t);
			if (dang == 1 && i == 12 && t.trongTran(nhi)) {
				ai[0] = nhi;
				Ve.am(t.w, nhi.position(), SoundEvents.ARMOR_EQUIP_CHAIN.value(), 3, 0.6);
			}
			ServerPlayer p = ai[0];
			Vec3 a = t.bung();
			if (i < keo) {
				if (i % 3 == 0) {
					Vec3 den = p.position().add(0, 1, 0);
					// dây rung sau khi nhảy người
					if (dang == 1 && i >= 12 && i < 24) Ve.duong(t.w, ParticleTypes.SOUL_FIRE_FLAME, a.add(0, (i / 3 % 2 - 0.5) * 1.5, 0), den, 0.8);
					else Ve.duong(t.w, ParticleTypes.SOUL_FIRE_FLAME, a, den, 0.8);
				}
				if (i % 6 == 0) Ve.vo(t.w, p.position(), Blocks.IRON_BARS, 1.5, 0.5 + i * 0.03);
				return true;
			}
			if (i < chemTu) {
				Vec3 v = t.boss.position().subtract(p.position());
				if (i == keo) {
					d0[0] = v.length();
					r.daKeo.add(p.getUUID());
					Ve.vo(t.w, p.position(), Blocks.IRON_BARS, 2, 0.6);
					t.danh(p, 6, true);
				}
				boolean dung = dang == 2 && i >= keo + 8 && i < keo + 20;
				double toi = dang == 2 && i < keo + 8 ? Math.max(3, d0[0] / 2) : 3;
				if (dung) {
					if (i % 3 == 0) Ve.duong(t.w, Ve.bui(0x0D47A1, 1.6), a, p.position().add(0, 1, 0), 0.6);
				} else if (i % 3 == 0 && v.length() > toi) Tran.day(p, v.normalize().scale(Math.min(1.3, 0.2 + v.length() * 0.09)).add(0, 0.12, 0));
				if (i % 4 == 0) Ve.vong(t.w, Ve.bui(0x00B0FF, 2), t.boss.position(), 4.5);
				return true;
			}
			if (i < chemTu + bao) {
				if (i == chemTu) vet.addAll(Ve.phapGiu(t, t.boss.position(), 4.5, 0x00B0FF, bao));
				if (i % 4 == 0) Ve.vong(t.w, Ve.bui(0x00B0FF, 2), t.boss.position(), 4.5);
				return true;
			}
			t.vungTay();
			Ve.am(t.w, a, SoundEvents.WITHER_SHOOT, 2, 0.6);
			for (int k = 0; k < 10; k++) Ve.hat(t.w, ParticleTypes.SWEEP_ATTACK, t.boss.position().add(Math.cos(k * 0.63) * 3.2, 1.2, Math.sin(k * 0.63) * 3.2), 1, 0, 0);
			List<ServerPlayer> gan = t.trong(t.boss.position(), 4.5);
			for (ServerPlayer x : gan) t.danh(x, 17, false);
			if (gan.isEmpty() && t.tho(60, LoiMoi.DIEM_K2)) {
				// rìu mắc trong đất, xích chùng
				Ve.vo(t.w, t.boss.position(), Blocks.ROOTED_DIRT, 3, 0.5);
				Ve.am(t.w, t.boss.position(), SoundEvents.ARMOR_EQUIP_CHAIN.value(), 3, 0.5);
			}
			return false;
		});
	}

	// ---------- Phán Xét ----------
	/** Chỗ vòng lửa xanh, chọn như Mau.anToan. */
	private static List<Vec3> chonVong(Tran t) {
		List<Vec3> ra = new ArrayList<>();
		int so = Math.max(2, (t.gan.size() + 1) / 2);
		for (int i = 0; i < so; i++) {
			ServerPlayer p = t.gan.get(i % t.gan.size());
			Vec3 v = p.position();
			for (int k = 0; k < 12; k++) {
				Vec3 x = Mau.nen(t, Mau.quanh(t, p.position(), 4, 8));
				if (Math.abs(x.y - p.getY()) < 3 && Ve.dungDuoc(t.w, x)) {
					v = x;
					break;
				}
			}
			ra.add(v);
		}
		return ra;
	}

	private static Vec3 doi(Tran t, Vec3 v) {
		double goc = t.rnd.nextDouble() * 360;
		for (int k = 0; k < 8; k++) {
			Vec3 x = Mau.nen(t, v.add(Mau.xoayNgang(new Vec3(3, 0, 0), goc + 45 * k)));
			if (Math.abs(x.y - v.y) < 3 && Ve.dungDuoc(t.w, x)) return x;
		}
		return v;
	}

	private static boolean trongVong(Tran t, List<Vec3> vong, double r, ServerPlayer p) {
		for (Vec3 v : vong) if (t.trong(v, r).contains(p)) return true;
		return false;
	}

	private static void loiXet(Tran t) {
		for (ServerPlayer p : t.gan) p.sendOverlayMessage(Component.literal("PHÁN XÉT! Đứng vào vòng lửa xanh!").withStyle(ChatFormatting.BOLD, ChatFormatting.RED));
		Ve.am(t.w, t.boss.position(), SoundEvents.BELL_RESONATE, 3, 0.6);
	}

	static Chieu.Dien phanXet(Tran t) {
		Rieng r = rieng(t);
		int dang = t.bienThe(3);
		r.ngoai.clear();
		Consumer<ServerPlayer> trung = p -> {
			r.ngoai.add(p.getUUID());
			t.danh(p, 17, true);
			p.igniteForSeconds(5);
			Ve.am(t.w, p.position(), SoundEvents.WITHER_BREAK_BLOCK, 1, 0.7);
		};
		trien(t);
		if (dang == 0) return Mau.anToan(t, Math.max(2, (t.gan.size() + 1) / 2), 2.4, 62, 1, 5, XANH, "PHÁN XÉT! Đứng vào vòng lửa xanh!", ParticleTypes.FLAME, null, trung, p -> p.clearFire());
		int bao = 62;
		int nua = bao / 2;
		t.ghiBao(bao);
		List<Vec3> cu = new ArrayList<>();
		List<Vec3> moi = new ArrayList<>();
		List<Entity> vet = new ArrayList<>();
		return Mau.coVet(t, vet, i -> {
			if (i == 0) {
				cu.addAll(chonVong(t));
				for (Vec3 v : cu) moi.add(dang == 1 ? doi(t, v) : v);
				r.vongCu = cu;
				r.vong = moi;
				r.banKinh = dang == 2 ? Math.max(1.6, 2.4 * 2 / 3) : 2.4;
				for (Vec3 v : cu) vet.addAll(Ve.phapGiu(t, v, 2.4, XANH, nua));
				loiXet(t);
			}
			List<Vec3> vong = i < nua ? cu : moi;
			double rr = i < nua ? 2.4 : r.banKinh;
			if (i == nua) for (Vec3 v : vong) vet.addAll(Ve.phapGiu(t, v, rr, XANH, bao - nua + 1));
			if (i % 4 == 0) {
				for (int k = 0; k < vong.size(); k++) {
					Vec3 v = vong.get(k);
					Ve.vong(t.w, Ve.bui(XANH, 1.7), v, rr);
					Ve.hat(t.w, ParticleTypes.END_ROD, v.add(0, 1.2, 0), 2, rr * 0.3, 0.8, rr * 0.3, 0.01);
					// Vòng Dời: vệt chỉ hướng sẽ dời; Vòng Khép: lớp trong là cỡ cuối
					if (dang == 1 && i < nua) Ve.duong(t.w, Ve.bui(0xFFFFFF, 1.2), v.add(0, 0.2, 0), moi.get(k).add(0, 0.2, 0), 0.4);
					if (dang == 2) Ve.vong(t.w, Ve.bui(0x00838F, 1.2), v, r.banKinh);
				}
				for (ServerPlayer p : t.gan) Ve.hat(t.w, ParticleTypes.FLAME, p.position().add(0, 2, 0), 6, 4, 1.5, 4, 0.02);
			}
			if (i % 10 == 0) for (ServerPlayer p : t.gan) if (trongVong(t, vong, rr, p)) p.clearFire();
			if (i < bao) {
				if (i % 10 == 0) for (ServerPlayer p : t.gan) Ve.am(t.w, p.position(), SoundEvents.NOTE_BLOCK_BIT, 1, 0.5 + 1.0 * i / bao);
				return true;
			}
			if (i == bao) {
				for (ServerPlayer p : List.copyOf(t.gan)) if (!trongVong(t, vong, rr, p)) trung.accept(p);
				return true;
			}
			return false;
		});
	}

	/** Phán Xét giả: chuông, vòng xanh, rồi vòng tắt trước khi Thiên Thạch hiện hình. Chỉ vẽ. */
	static void xetGia(Tran t, int i) {
		if (i == 0) {
			List<Vec3> vong = chonVong(t);
			for (Vec3 v : vong) Ve.tranPhap(t, v, 2.4, XANH, 32);
			loiXet(t);
			giayTrang(t);
			t.nen(k -> {
				if (k % 4 == 0) for (Vec3 v : vong) Ve.vong(t.w, Ve.bui(XANH, 1.7), v, 2.4);
				return k < 31;
			});
		}
	}

	/** Xích giả: dây giơ lên rồi rơi. Chỉ vẽ. */
	static void xichGia(Tran t, int i) {
		if (i == 0) giayTrang(t);
		if (i % 3 != 0) return;
		Vec3 a = t.bung();
		double cao = i < 12 ? i * 0.3 : Math.max(-t.boss.getBbHeight() * 0.6, 3.6 - (i - 12) * 0.6);
		Ve.duong(t.w, ParticleTypes.SOUL_FIRE_FLAME, a, a.add(Vec3.directionFromRotation(0, t.boss.getYRot()).scale(3)).add(0, cao, 0), 0.5);
		if (i == 12) Ve.am(t.w, a, SoundEvents.ARMOR_EQUIP_CHAIN.value(), 2, 0.5);
	}

	// ---------- Thiên Thạch ----------
	/** Dạng 1 Rơi Nối, 2 Vành Đai; dạng 0 ở BoChieu. Cả lượt dùng chung sổ "đã trúng". */
	static Chieu.Dien thienThach(Tran t, int dang) {
		List<Vec3> c = Mau.chan(t, 1, 7);
		Set<UUID> da = new HashSet<>();
		Consumer<Vec3> no = x -> {
			Ve.hat(t.w, ParticleTypes.EXPLOSION, x.add(0, 0.6, 0), 5, 1.3, 0);
			Ve.am(t.w, x, SoundEvents.GENERIC_EXPLODE, 2, 0.6);
			t.nen(Mau.vung(t, List.of(x), 2.2, 16, 70, 14, LUA, ParticleTypes.FLAME, p -> {
				if (t.danh(p, 5, true)) p.igniteForSeconds(2);
			}));
		};
		Consumer<ServerPlayer> trung = p -> t.danh(p, 16, false);
		Vec3 giua = Vec3.ZERO;
		for (ServerPlayer p : t.gan) giua = giua.add(p.position());
		giua = giua.scale(1.0 / Math.max(1, t.gan.size()));
		if (dang == 1) {
			Vec3 b = t.boss.position();
			c.sort(Comparator.comparingDouble((Vec3 x) -> x.distanceToSqr(b)).reversed());
		} else for (int k = 0; k < c.size(); k++) c.set(k, Mau.nen(t, giua.add(Mau.xoayNgang(new Vec3(6, 0, 0), 360.0 * k / c.size()))));
		rieng(t).tang = c;
		if (dang == 1) {
			List<Chieu.Dien> ds = new ArrayList<>();
			for (Vec3 x : c) ds.add(kem(t, Mau.vongNo(t, List.of(x), 3.4, 32, 0xFF6F00, no, trung, da), BoChieu.vatRoi(t, List.of(x), "magma_block", 2.6, 32)));
			return Mau.noi(ds, 10);
		}
		Vec3 tam = Mau.nen(t, giua);
		Chieu.Dien vanh = kem(t, Mau.vongNo(t, c, 3.4, 32, 0xFF6F00, no, trung, da), BoChieu.vatRoi(t, c, "magma_block", 2.6, 32));
		return Mau.coDut(i -> {
			if (i < 32 && i % 4 == 0) Ve.hat(t.w, ParticleTypes.SOUL_FIRE_FLAME, tam.add(0, 0.3, 0), 8, 0.4, 0.01);
			return vanh.tick(i);
		}, vanh::dut);
	}

	private static Chieu.Dien kem(Tran t, Chieu.Dien chinh, Chieu.Dien phu) {
		return Mau.coDut(i -> {
			if (i == 0) t.nen(phu);
			return chinh.tick(i);
		}, chinh::dut);
	}

	// ---------- Phán Quan ----------
	private static void goiQuan(Tran t, int i, Vec3 c, int[] chet) {
		if (i == 0) t.noi(LoiMoi.DIEM_C1);
		t.goi(EntityTypes.WITHER_SKELETON, i == 0 ? "Phán Quan Trái" : "Phán Quan Phải", c, 45 + 15 * (t.gan.size() - 1), 8, 420, true, m -> mac(m), v -> {
			if (++chet[0] == 2) thoQuan(t);
		});
	}

	private static void mac(Mob m) {
		Tran.dat(m, Attributes.SCALE, 1.15);
		m.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
		m.setDropChance(EquipmentSlot.MAINHAND, 0);
		m.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.GOLDEN_HELMET));
		m.setDropChance(EquipmentSlot.HEAD, 0);
	}

	private static void thoQuan(Tran t) {
		if (!t.tho(120, LoiMoi.DIEM_K3)) return;
		// khiên vỡ, chiêng nứt; lửa quanh giáp tự tắt vì boss đang thở
		Ve.am(t.w, t.boss.position(), SoundEvents.BELL_BLOCK, 3, 0.5);
		Ve.am(t.w, t.boss.position(), SoundEvents.SHIELD_BREAK.value(), 2, 0.6);
		Ve.hat(t.w, ParticleTypes.LARGE_SMOKE, t.bung(), 20, 0.8, 0.03);
	}

	private static Vec3 choGoi(Tran t) {
		Vec3 b = t.boss.position();
		for (int k = 0; k < 8; k++) {
			Vec3 x = Mau.nen(t, Mau.quanh(t, b, 2.5, 6));
			if (t.w.noCollision(EntityTypes.ZOMBIE.getSpawnAABB(x.x, x.y + 0.05, x.z))) return x;
		}
		return b;
	}

	/** Hai phía đối nhau qua giữa sân, cách nhau 14 khối. */
	private static List<Vec3> haiDau(Tran t) {
		double goc = t.rnd.nextDouble() * 360;
		Vec3 a = t.nha;
		Vec3 b = t.nha;
		for (int k = 0; k < 8; k++) {
			Vec3 h = Mau.xoayNgang(new Vec3(7, 0, 0), goc + 22.5 * k);
			a = Mau.nen(t, t.nha.add(h));
			b = Mau.nen(t, t.nha.subtract(h));
			if (t.w.noCollision(EntityTypes.ZOMBIE.getSpawnAABB(a.x, a.y + 0.05, a.z)) && t.w.noCollision(EntityTypes.ZOMBIE.getSpawnAABB(b.x, b.y + 0.05, b.z))) break;
		}
		return List.of(a, b);
	}

	static Chieu.Dien phanQuan(Tran t) {
		int dang = t.bienThe(3);
		int[] chet = new int[1];
		if (dang == 0) return Mau.goi(t, 2, 26, VANG, (i, c) -> goiQuan(t, i, c, chet));
		if (dang == 1) {
			List<Vec3> cho = new ArrayList<>();
			Chieu.Dien goi = Mau.goi(t, 2, 26, VANG, () -> {
				cho.addAll(haiDau(t));
				return cho;
			}, (i, c) -> goiQuan(t, i, c, chet));
			return Mau.coDut(i -> {
				if (i == 0 || i == 10) Ve.am(t.w, t.boss.position(), SoundEvents.BELL_BLOCK, 4, 0.7);
				boolean con = goi.tick(i);
				if (con && i % 4 == 0) for (Vec3 c : cho) for (int y = 0; y < 8; y++) Ve.hat(t.w, Ve.bui(VANG, 2), c.add(0, y * 0.7, 0), 3, 0.2, 0);
				return con;
			}, goi::dut);
		}
		int bao = Mau.bao(t, 26);
		List<Vec3> c = new ArrayList<>();
		List<Entity> vet = new ArrayList<>();
		return Mau.coVet(t, vet, i -> {
			if (i == 0) {
				c.add(choGoi(t));
				c.add(choGoi(t));
				vet.addAll(Ve.phapGiu(t, c.get(0), 1, VANG, bao));
				Ve.am(t.w, t.boss.position(), SoundEvents.EVOKER_PREPARE_SUMMON, 2, 0.8);
			}
			if (i == 60) vet.addAll(Ve.phapGiu(t, c.get(1), 1, VANG, bao));
			if (i % 4 == 0) {
				if (i < bao) Ve.hat(t.w, ParticleTypes.PORTAL, c.get(0).add(0, 0.8, 0), 10, 0.3, 0.4);
				if (i < 60) Ve.vong(t.w, Ve.bui(0x6D5F2A, 0.6), c.get(1), 1); // vòng kia mờ
				else Ve.hat(t.w, ParticleTypes.PORTAL, c.get(1).add(0, 0.8, 0), 10, 0.3, 0.4);
			}
			if (i == bao) goiQuan(t, 0, c.get(0), chet);
			if (i == bao + 60) goiQuan(t, 1, c.get(1), chet);
			return i < bao + 60;
		});
	}

	// ---------- Việc đếm trong trận ----------
	static void uong(ServerPlayer p, ItemStack mon) {
		if (!mon.is(Items.POTION) || !phaBat()) return;
		for (Tran t : SoTran.dang.values()) if (!t.xong && t.loai == LoaiBoss.DIEM_VUONG && t.gan.contains(p)) rieng(t).uong.merge(p.getUUID(), 1, Integer::sum);
	}

	static void danhTrung(ServerPlayer p) {
		if (!phaBat()) return;
		for (Tran t : SoTran.dang.values()) if (!t.xong && t.loai == LoaiBoss.DIEM_VUONG && t.gan.contains(p)) rieng(t).trung.merge(p.getUUID(), 1, Integer::sum);
	}

	static void nga(Tran t, ServerPlayer p) {
		if (!phaBat() || p.isAlive() && !Guc.dangGuc(p)) return;
		Rieng r = rieng(t);
		if (p.isAlive()) r.dangGuc.add(p.getUUID());
		else r.dangGuc.remove(p.getUUID());
		if (r.nga.add(p.getUUID())) r.guc.merge(p.getUUID(), 1, Integer::sum);
	}

	/** Mỗi tick boss hoạt động: ai gục, ai vừa được đỡ dậy và ai đứng cạnh lúc đó. */
	static void nhip(Tran t) {
		if (!phaBat()) return;
		Rieng r = rieng(t);
		for (ServerPlayer p : t.w.players()) {
			if (p.position().distanceTo(t.nha) >= t.banKinh()) continue;
			if (!p.isAlive() || Guc.dangGuc(p)) {
				nga(t, p);
				continue;
			}
			r.nga.remove(p.getUUID());
			if (!r.dangGuc.remove(p.getUUID())) continue;
			List<ServerPlayer> canh = t.gan.stream().filter(x -> x != p && x.distanceTo(p) <= 3.5).toList();
			if (canh.size() == 1) r.daDo.add(canh.getFirst().getUUID());
			else canh.forEach(x -> r.nghiDo.add(x.getUUID()));
		}
	}

	// ---------- Khoảng thở sau Phán Xét và Cãi Án Oan ----------
	static void sauXet(Tran t) {
		Rieng r = rieng(t);
		Ve.am(t.w, t.boss.position(), SoundEvents.BOOK_PAGE_TURN, 3, 0.7);
		Ve.hat(t.w, ParticleTypes.ENCHANT, t.bung(), 30, 0.6, 0.3);
		if (++r.soXet % 2 == 0 && phaBat() && !t.gan.isEmpty()) moSo(t, r);
		else t.muonNoi(XepLoi.Muc.THO, List.of(LoiBoss.c(LoiMoi.DIEM_K1)), t.gan.size(), new XepLoi.Ca(), Set.of());
	}

	/** Bản án về p: mọi câu trong danh sách đúng (oan = false) hoặc sai rõ ràng (oan = true). */
	private static String banAn(Tran t, Rieng r, ServerPlayer p, boolean oan) {
		UUID u = p.getUUID();
		String ten = p.getGameProfile().name();
		List<String> ds = new ArrayList<>();
		int guc = r.guc.getOrDefault(u, 0);
		int uong = r.uong.getOrDefault(u, 0);
		int trung = r.trung.getOrDefault(u, 0);
		if (oan || guc > 0) ds.add("Phiên này " + ten + " đã gục " + (oan ? guc + 3 + t.rnd.nextInt(2) : guc) + " lần. Nhận hay cãi?");
		if (oan || uong > 0) ds.add("Phiên này " + ten + " đã uống " + (oan ? uong + 3 + t.rnd.nextInt(2) : uong) + " bình thuốc. Nhận hay cãi?");
		if (oan || trung > 0) ds.add("Từ đầu phiên, " + ten + " đã đánh trúng bản toà " + (oan ? Math.max(2 * trung, trung + 3) : trung) + " lần.");
		if (r.ngoai.contains(u) != oan) ds.add("Lần Phán Xét vừa rồi, " + ten + " đứng ngoài vòng lửa xanh.");
		if (t.gan.size() >= 2 && (oan ? r.daDo.contains(u) : !r.daDo.contains(u) && !r.nghiDo.contains(u))) ds.add(ten + " chưa từng đỡ một người bạn nào trong phiên này.");
		if (r.daKeo.contains(u) != oan) ds.add("Trong phiên này, " + ten + " đã từng bị xích của bản toà kéo.");
		if (ds.isEmpty()) return "Từ đầu phiên, " + ten + " đã đánh trúng bản toà " + trung + " lần."; // chỉ xảy ra với án đúng: số 0 vẫn đúng
		return ds.get(t.rnd.nextInt(ds.size()));
	}

	private static void moSo(Tran t, Rieng r) {
		dongSo(t, r);
		ServerPlayer p = t.gan.get(t.rnd.nextInt(t.gan.size()));
		boolean oan = r.epAn >= 0 ? r.epAn == 0 : t.rnd.nextDouble() < (t.tinhKhi() == TinhKhi.MUU_MO ? 0.6 : 0.5);
		r.nguoi = p.getUUID();
		r.dung = !oan;
		r.ngoi = 0;
		r.han = t.tuoi + 100;
		r.cau = banAn(t, r, p, oan);
		// khoảng thở thành tuyên án: đủ 5 giây trả lời
		t.choangTho = 100;
		Vec3 huong = t.muc == null ? Vec3.directionFromRotation(0, t.boss.getYRot()) : Mau.huong(t.boss.position(), t.muc.position());
		Vec3 c = t.boss.position().add(huong.scale(t.boss.getBbWidth() / 2 + 1.2)).add(0, 1, 0);
		r.so = t.vatBao(Ve.mon(t.w, "written_book", c.add(0, 0.5, 0), Ve.yaw(huong), 1.2), 110);
		r.cham = t.vatBao(Ve.tao(t.w, EntityTypes.INTERACTION, "{width:1.3f,height:1.4f,response:1b,Tags:[\"" + DqBoss.VAT + "\"]}", c, 0), 110);
		t.noi(r.cau);
		p.sendOverlayMessage(Component.literal("Sổ Sinh Tử gọi tên bạn: án đúng thì ngồi (giữ Shift), án oan thì đánh vào sổ").withStyle(ChatFormatting.GOLD));
		Entity so = r.so;
		t.nenRieng(i -> {
			if (r.so != so) return false;
			if (t.tuoi >= r.han) {
				saiAn(t, r);
				return false;
			}
			if (t.choangTho == 0) { // đổi giai đoạn cắt khoảng thở
				dongSo(t, r);
				return false;
			}
			// án đúng: dấu son đỏ và lửa quanh sổ; án oan: trang trống, không lửa
			if (r.dung && i % 4 == 0) {
				Ve.hat(t.w, Ve.bui(SON, 1.8), c.add(0, 1.1, 0), 6, 0.15, 0);
				Ve.hat(t.w, ParticleTypes.FLAME, c.add(0, 0.5, 0), 8, 0.6, 0.4, 0.6, 0.01);
			}
			for (ServerPlayer x : t.gan) if (x.getUUID().equals(r.nguoi)) {
				r.ngoi = x.isShiftKeyDown() ? r.ngoi + 1 : 0;
				if (r.ngoi >= 20) traLoi(t, r, true);
			}
			return r.so == so;
		});
	}

	private static void dongSo(Tran t, Rieng r) {
		if (r.so != null) t.boVat(r.so);
		if (r.cham != null) t.boVat(r.cham);
		r.so = r.cham = null;
		r.nguoi = null;
	}

	private static void saiAn(Tran t, Rieng r) {
		dongSo(t, r);
		t.noi(LoiMoi.DIEM_P3);
	}

	/** nhan: ngồi nhận án; ngược lại là đánh vào sổ để cãi. */
	private static void traLoi(Tran t, Rieng r, boolean nhan) {
		if (nhan != r.dung) {
			saiAn(t, r);
			return;
		}
		Vec3 c = r.cham.position();
		dongSo(t, r);
		if (!t.pha(100, "Trang sách cháy, " + t.loai.ten + " choáng!", null)) return;
		Ve.hat(t.w, ParticleTypes.FLAME, c.add(0, 0.7, 0), 60, 0.4, 0.08);
		Ve.am(t.w, c, SoundEvents.FIRECHARGE_USE, 2, 0.7);
		t.noi(nhan ? LoiMoi.DIEM_P2 : LoiMoi.DIEM_P1);
	}

	/** Đánh vào Sổ Sinh Tử: chỉ người bị nêu tên được tính. */
	static InteractionResult danhSo(Player ai, Level w, InteractionHand tay, Entity e, @Nullable EntityHitResult hit) {
		if (!(ai instanceof ServerPlayer p) || p.isSpectator()) return InteractionResult.PASS;
		for (Tran t : SoTran.dang.values()) {
			if (t.w != w || t.boss == null || !(t.rieng instanceof Rieng r) || r.cham != e) continue;
			if (!phaBat() || !p.getUUID().equals(r.nguoi) || !t.gan.contains(p)) return InteractionResult.PASS;
			traLoi(t, r, false);
			return InteractionResult.FAIL;
		}
		return InteractionResult.PASS;
	}

	/** Dấu miễn choáng: sợi xích vàng quấn quanh quyển sổ bên hông. */
	static void xichVang(Tran t) {
		Vec3 h = Vec3.directionFromRotation(0, t.boss.getYRot() + 90).scale(t.boss.getBbWidth() / 2 + 0.2);
		Vec3 c = t.boss.position().add(h).add(0, t.boss.getBbHeight() * 0.4, 0);
		Ve.vong(t.w, Ve.bui(0xFFD700, 1), c, 0.45);
	}
}
