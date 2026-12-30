package dqboss;

import dqchung.CongTac;
import dqchung.Guc;
import dqchung.ThoiQuen;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Mộc Tinh Cổ Thụ bản 1.5: dạng chiêu, đòn giả, khoảng thở, đốt mây bào tử, dùng thói quen. */
final class MocTinh {
	private static final int RE = 0x5E8C31;
	private static final int MAY = 0x7CB342;
	private static final int VANG = 0xFFD600;
	private static final int GAI = 0x8BC34A;
	/** Thẻ của mầm không hồi máu. */
	static final String MAM_LEP = "dqboss.mamlep";

	private MocTinh() {}

	/** Một đám bào tử; trong > 0 là vành khăn. */
	static final class May {
		Vec3 c;
		final double trong;
		final double ngoai;
		/** Đã qua phần báo trước, còn tác dụng cho tới khi tat. */
		boolean song;
		boolean vang;
		boolean tat;

		May(Vec3 c, double trong, double ngoai) {
			this.c = c;
			this.trong = trong;
			this.ngoai = ngoai;
		}
	}

	/** Trạng thái riêng trong một trận. */
	static final class Rieng {
		final List<May> may = new ArrayList<>();
		/** Tâm các vòng Rễ Trói của lượt gần nhất. */
		List<Vec3> vong = List.of();
		/** Số chiêu còn phải chờ trước khi được đổi sang Mưa Gai lần nữa. */
		int choDoi;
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

	private static ParticleOptions vun(Block b) {
		return new BlockParticleOption(ParticleTypes.BLOCK, b.defaultBlockState());
	}

	// ---------- Rễ Trói ----------
	static Consumer<Vec3> reNo(Tran t) {
		return c -> {
			for (int i = 0; i < 3; i++) t.vat(Ve.khoi(t.w, "mangrove_roots", Mau.quanh(t, c, 0, 1.1), 0.75), 34);
			Ve.hat(t.w, vun(Blocks.ROOTED_DIRT), c, 20, 0.8, 0.3, 0.8, 0.1);
			Ve.am(t.w, c, SoundEvents.CREAKING_ATTACK, 1.2, 0.7);
		};
	}

	static Consumer<ServerPlayer> reTrung(Tran t) {
		return p -> {
			if (t.danh(p, 8, false)) p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 4), t.boss);
		};
	}

	/** Dấu của rễ thật (rễ khô không có): đất nứt ba nhánh trong lúc báo. */
	static Chieu.Dien nutDat(Tran t, List<Vec3> tam, Chieu.Dien d) {
		if (!ngauNhien()) return d;
		rieng(t).vong = tam;
		int bao = Math.max(t.baoItNhat(), 22);
		return Mau.coDut(i -> {
			if (i < bao && i % 6 == 0) for (Vec3 c : tam) for (int k = 0; k < 3; k++)
				Ve.duong(t.w, vun(Blocks.ROOTED_DIRT), c.add(0, 0.1, 0), c.add(Mau.xoayNgang(new Vec3(1.4, 0, 0), k * 120)).add(0, 0.1, 0), 0.45);
			return d.tick(i);
		}, d::dut);
	}

	/** Người này hay né lùi/trái/phải, và boss trúng xác suất dùng điều đó; null là không. */
	private static @Nullable String doanNe(Tran t, ServerPlayer p) {
		return t.doan(p, "huong_ne").orElse(null);
	}

	private static void noiNe(Tran t, ServerPlayer p, String ne) {
		UUID u = p.getUUID();
		double lan = ThoiQuen.soMau(u, "huong_ne", ne);
		long so = ne.equals("lui") ? Math.round(10 * lan / ThoiQuen.soMau(u, "huong_ne")) : Math.round(lan);
		t.noiDoan(p, "huong_ne", ne, so);
	}

	/** Một lời đoán đang chờ chấm: người, chỗ đứng lúc đoán, hướng về boss, hướng đã đoán. */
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

	/** Năm vòng quanh người, chừa một khe. */
	static Chieu.Dien reKhep(Tran t) {
		List<Vec3> tam = new ArrayList<>();
		List<Doan> doan = new ArrayList<>();
		for (ServerPlayer p : t.gan) {
			Vec3 o = p.position();
			Vec3 khe = Mau.xoayNgang(new Vec3(0, 0, 1), t.rnd.nextDouble() * 360);
			String ne = doanNe(t, p);
			if ("lui".equals(ne)) {
				khe = Mau.huong(o, t.boss.position()); // khe mở phía trước, người quen lùi sẽ vướng
				doan.add(new Doan(p, o, khe, ne));
				noiNe(t, p, ne);
			}
			for (int k = 1; k <= 5; k++) tam.add(Mau.nen(t, o.add(Mau.xoayNgang(khe, 60 * k).scale(3))));
		}
		return chamDoan(t, doan, nutDat(t, tam, Mau.vongNo(t, tam, 1.7, 22, RE, reNo(t), reTrung(t))));
	}

	/** Ba vòng nối nhau theo hướng đang chạy, cách nhau 10 tick. */
	static Chieu.Dien reDuoi(Tran t) {
		List<List<Vec3>> dot = List.of(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
		List<Doan> doan = new ArrayList<>();
		for (ServerPlayer p : t.gan) {
			Vec3 o = p.position();
			Vec3 di = p.getKnownMovement().horizontal();
			Vec3 h = di.lengthSqr() > 1e-3 ? di.normalize() : Mau.huong(t.boss.position(), o);
			String ne = doanNe(t, p);
			if ("trai".equals(ne) || "phai".equals(ne)) {
				Vec3 truoc = Mau.huong(o, t.boss.position());
				h = ne.equals("phai") ? new Vec3(-truoc.z, 0, truoc.x) : new Vec3(truoc.z, 0, -truoc.x);
				doan.add(new Doan(p, o, truoc, ne));
				noiNe(t, p, ne);
			}
			for (int j = 0; j < 3; j++) dot.get(j).add(Mau.nen(t, o.add(h.scale(3 * j))));
		}
		Set<UUID> da = new HashSet<>();
		List<Chieu.Dien> ds = new ArrayList<>();
		for (List<Vec3> tam : dot) {
			Chieu.Dien no = Mau.vongNo(t, tam, 1.7, 22, RE, reNo(t), reTrung(t), da);
			ds.add(Mau.coDut(i -> {
				if (i == 0 && !tam.isEmpty()) Ve.vo(t.w, tam.getFirst(), Blocks.OAK_PLANKS, 2, 0.8);
				return no.tick(i);
			}, no::dut));
		}
		List<Vec3> tat = new ArrayList<>();
		dot.forEach(tat::addAll);
		rieng(t).vong = tat;
		Chieu.Dien noi = Mau.noi(ds, 10);
		int bao = Math.max(t.baoItNhat(), 22);
		return chamDoan(t, doan, Mau.coDut(i -> {
			if (i < bao && i % 6 == 0) for (int k = 0; k < dot.getFirst().size(); k++)
				Ve.duong(t.w, vun(Blocks.ROOTED_DIRT), dot.getFirst().get(k).add(0, 0.1, 0), dot.getLast().get(k).add(0, 0.1, 0), 0.4);
			return noi.tick(i);
		}, noi::dut));
	}

	/** Đòn giả Rễ Khô: viền đứt quãng, không nứt đất, một tiếng gỗ khô. Chỉ vẽ. */
	static void reKho(Tran t, int i) {
		if (i != 0) return;
		List<Vec3> tam = Mau.chan(t, 1, 5);
		if (!tam.isEmpty()) Ve.vo(t.w, tam.getFirst(), Blocks.OAK_PLANKS, 2, 0.5);
		t.nen(k -> {
			if (k % 4 == 0) for (Vec3 c : tam) for (int g = 0; g < 24; g++) {
				if (g / 3 % 2 == 1) continue;
				Vec3 q = c.add(Mau.xoayNgang(new Vec3(1.7, 0, 0), g * 15));
				Ve.hat(t.w, Ve.bui(RE, 1.3), q.add(0, 0.1, 0), 1, 0, 0);
			}
			return k < 14;
		});
	}

	// ---------- Mưa Gai ----------
	private static Chieu.Dien banGai(Tran t, java.util.function.Supplier<List<Vec3>> huong, Consumer<ServerPlayer> cham) {
		return Mau.banLoat(t, huong, 18, 0.85, 26, GAI, BoChieu.hinhMon(t, "arrow", 1.4), 0.35, ParticleTypes.COMPOSTER,
			() -> Ve.am(t.w, t.bung(), SoundEvents.BOGGED_SHEAR, 2, 0.6), cham, null);
	}

	/** Bỏ mũi giữa. */
	static Chieu.Dien hoGiua(Tran t) {
		Set<UUID> da = new HashSet<>();
		Chieu.Dien d = banGai(t, () -> {
			List<Vec3> h = Mau.quat(t, 2, 13);
			if (!h.isEmpty()) h.remove(2);
			return h;
		}, p -> {
			if (da.add(p.getUUID())) t.danh(p, 7, false);
		});
		return i -> {
			if (i == 0 || i == 4) Ve.am(t.w, t.bung(), SoundEvents.CROSSBOW_LOADING_MIDDLE, 2, 0.8);
			return d.tick(i);
		};
	}

	/** Ba mũi trước, hai mũi xen vào sau 12 tick; cả năm vệt hiện từ đầu. */
	static Chieu.Dien haiNhip(Tran t) {
		int bao = Mau.bao(t, 18);
		List<Vec3> h = new ArrayList<>();
		Set<UUID> da = new HashSet<>();
		return i -> {
			Vec3 a = t.bung();
			if (i == 0) h.addAll(Mau.quat(t, 2, 13));
			if (h.isEmpty()) return false;
			boolean dau = i == bao;
			boolean sau = i == bao + 12;
			if (i % 4 == 0) for (int k = 0; k < h.size(); k++) {
				boolean mo = k % 2 == 1;
				if (i >= (mo ? bao + 12 : bao)) continue;
				Ve.duong(t.w, Ve.bui(mo ? 0x4A5D3A : GAI, mo ? 0.7 : 1.4), a.add(h.get(k)), a.add(h.get(k).scale(26 * 0.6)), 1.2);
			}
			if (i < bao && i % 5 == 0) Ve.am(t.w, a, SoundEvents.NOTE_BLOCK_BIT, 0.9, 0.6 + 1.1 * i / bao);
			if (dau || sau) {
				t.vungTay();
				Ve.am(t.w, t.bung(), SoundEvents.BOGGED_SHEAR, 2, 0.6);
				List<Mau.Dan> ds = new ArrayList<>();
				int song = (int) (26 / 0.85);
				for (int k = dau ? 0 : 1; k < h.size(); k += 2) {
					Vec3 v = h.get(k);
					ds.add(new Mau.Dan(a.add(v), v.scale(0.85), t.vatBao(BoChieu.hinhMon(t, "arrow", 1.4).apply(a.add(v), v), song + 2), null, song));
				}
				t.nen(Mau.bay(t, ds, 0.35, ParticleTypes.COMPOSTER, p -> {
					if (da.add(p.getUUID())) t.danh(p, 7, false);
				}, null));
			}
			return !sau;
		};
	}

	// ---------- Bào Tử Độc ----------
	/** Chỉnh chỗ đặt (chan: [dưới chân, cạnh] theo thứ tự t.gan): tính khí Gieo Ngờ và thói quen cứu ngay. */
	static List<Vec3> choDat(Tran t, List<Vec3> ra) {
		if (!ngauNhien()) return ra;
		if (t.tinhKhi() == TinhKhi.MUU_MO && t.gan.size() >= 2 && t.rnd.nextInt(3) != 0)
			ra.set(1, Mau.nen(t, t.gan.get(0).position().lerp(t.gan.get(1).position(), 0.5)));
		ServerPlayer nga = null;
		for (ServerPlayer p : t.w.players()) if (Guc.dangGuc(p) && p.position().distanceTo(t.nha) < t.banKinh()) nga = p;
		if (nga == null) return ra;
		var q = t.doanMot("cuu_ngay", (x, v) -> v.equals("co")).orElse(null);
		if (q != null) {
			ServerPlayer p = q.getKey();
			int k = t.gan.indexOf(p);
			// chắn đường người cứu, các phía còn lại để trống
			ra.set(2 * k + 1, Mau.nen(t, nga.position().add(Mau.huong(nga.position(), p.position()).scale(3.2))));
			t.noiDoan(p, "cuu_ngay", "co", Math.round(ThoiQuen.soMau(p.getUUID(), "cuu_ngay", "co")));
		}
		return ra;
	}

	private static boolean bossCham(Tran t, May m) {
		Vec3 b = t.boss.position();
		double xa = Math.hypot(b.x - m.c.x, b.z - m.c.z);
		double nua = t.boss.getBbWidth() / 2;
		return xa - nua <= m.ngoai && xa + nua >= m.trong && Math.abs(b.y - m.c.y) < 3.6;
	}

	/** Mây có trạng thái: dạng 0 đứng, 1 trôi, 2 vành khăn; đổi vàng và đốt được khi boss15.pha bật. */
	static Chieu.Dien dam(Tran t, List<Vec3> tam, int dang) {
		boolean vanh = dang == 2;
		Vec3 troi = dang == 1 ? Vec3.directionFromRotation(0, t.boss.getYRot()).scale(0.03) : null;
		List<May> ds = new ArrayList<>();
		for (Vec3 c : tam) ds.add(new May(c, vanh ? 2.6 : 0, vanh ? 5.2 : 2.6));
		rieng(t).may.removeIf(m -> m.tat);
		rieng(t).may.addAll(ds);
		int bao = Mau.bao(t, 26);
		int lau = 120;
		return i -> {
			boolean pha = CongTac.bat("boss15.pha");
			for (May m : ds) {
				if (m.tat) continue;
				if (i < bao) {
					if (i == 0) Ve.tranPhap(t, m.c, m.ngoai, MAY, bao);
					if (i % 5 == 0) {
						Ve.vong(t.w, Ve.bui(MAY, 1.2), m.c, m.ngoai);
						if (vanh) Ve.vong(t.w, Ve.bui(MAY, 1.2), m.c, m.trong);
						if (i == 0) Ve.am(t.w, m.c, SoundEvents.NOTE_BLOCK_BIT, 0.9, 0.6);
					}
					// đám trôi: hạt bay xiên về phía sẽ trôi
					if (troi != null && i % 3 == 0) for (int k = 0; k < 3; k++) {
						Vec3 q = Mau.quanh(t, m.c, 0, m.ngoai);
						t.w.sendParticles(ParticleTypes.SNEEZE, true, true, q.x, q.y + 0.8, q.z, 0, troi.x * 6, 0.02, troi.z * 6, 1);
					}
					continue;
				}
				if (troi != null) m.c = Mau.nen(t, m.c.add(troi));
				m.song = true;
				boolean vang = pha && bossCham(t, m);
				int mau = vang ? VANG : MAY;
				if (vang != m.vang || (i - bao) % 10 == 0) {
					if (!vanh) Ve.tranPhap(t, m.c, m.ngoai, mau, 11);
				}
				m.vang = vang;
				if (i % 4 != 0) continue;
				ParticleOptions hat = vang ? Ve.bui(VANG, 1.6) : ParticleTypes.SPORE_BLOSSOM_AIR;
				if (vanh) {
					Ve.vong(t.w, Ve.bui(mau, 1.2), m.c, m.trong);
					Ve.vong(t.w, Ve.bui(mau, 1.2), m.c, m.ngoai);
					for (int k = 0; k < 14; k++) Ve.hat(t.w, hat, Mau.quanh(t, m.c, m.trong, m.ngoai).add(0, 0.5, 0), 1, 0.35, 0.01);
				} else Ve.hat(t.w, hat, m.c.add(0, 0.5, 0), (int) (m.ngoai * 5), m.ngoai * 0.5, 0.35, m.ngoai * 0.5, 0.01);
			}
			if (i >= bao && (i - bao) % 20 == 0) {
				Set<UUID> dot = new HashSet<>();
				for (May m : ds) {
					if (m.tat) continue;
					for (ServerPlayer p : t.trong(m.c, m.ngoai)) {
						if (m.trong > 0 && Math.hypot(p.getX() - m.c.x, p.getZ() - m.c.z) < m.trong - 0.25) continue;
						// dạng gốc: mây chồng nhau thì dính từng đám như cũ
						if (!dot.add(p.getUUID()) && dang != 0) continue;
						t.danh(p, 2, true);
						p.addEffect(new MobEffectInstance(MobEffects.POISON, 45, 0), t.boss);
					}
				}
			}
			if (i >= bao + lau) ds.forEach(m -> m.tat = true);
			return i < bao + lau && ds.stream().anyMatch(m -> !m.tat);
		};
	}

	// ---------- Đốt mây ----------
	/** Chuột phải bằng đuốc hoặc bật lửa ở trong/sát mép mây: chặn đặt đuốc, tạo lửa; mây vàng thì boss choáng. */
	static InteractionResult chamKhoi(Tran t, ServerPlayer p, InteractionHand tay, BlockHitResult hit) {
		if (!CongTac.bat("boss15.pha") || !t.gan.contains(p)) return InteractionResult.PASS;
		ItemStack s = p.getItemInHand(tay);
		if (!s.is(Items.TORCH) && !s.is(Items.SOUL_TORCH) && !s.is(Items.FLINT_AND_STEEL)) return InteractionResult.PASS;
		Vec3 cho = hit.getLocation();
		May trung = null;
		for (May m : rieng(t).may) {
			if (!m.song || m.tat || Math.hypot(cho.x - m.c.x, cho.z - m.c.z) > m.ngoai + 1.5 || Math.abs(cho.y - m.c.y) > 3) continue;
			if (trung == null || m.vang) trung = m;
		}
		if (trung == null) return InteractionResult.PASS;
		p.containerMenu.sendAllDataToRemote(); // máy người chơi đã đoán là đặt được đuốc
		if (!trung.vang) {
			t.noiPhu(Tran.LoiPhu.PHA_HUT);
			return InteractionResult.FAIL;
		}
		if (!t.pha(80, "Mây bào tử bùng lên, " + t.loai.ten + " choáng!", null)) return InteractionResult.FAIL;
		trung.tat = true;
		t.nhamUuTien(p, 2);
		May m = trung;
		Ve.am(t.w, m.c, SoundEvents.FIRECHARGE_USE, 2, 0.7);
		t.nen(i -> {
			if (i % 2 == 0) Ve.hat(t.w, ParticleTypes.FLAME, m.c.add(0, 0.8, 0), 40, m.ngoai * 0.45, 0.5, m.ngoai * 0.45, 0.05);
			return i < 10;
		});
		return InteractionResult.FAIL;
	}

	/** Dấu miễn choáng: vỏ cây cháy sém còn bốc khói. */
	static void khoiChay(Tran t) {
		Ve.hat(t.w, ParticleTypes.SMOKE, t.bung(), 10, t.boss.getBbWidth() * 0.45, t.boss.getBbHeight() * 0.25, t.boss.getBbWidth() * 0.45, 0.01);
	}

	// ---------- Mầm Sống ----------
	/** Chỗ mọc mầm theo dạng: 0 chia đều ba phía, 1 dồn một phía xa boss; 2 (mầm lép) rải như gốc. */
	private static List<Vec3> choMam(Tran t, int so, int dang) {
		Vec3 b = t.boss.position();
		double goc = t.rnd.nextDouble() * 360;
		List<Vec3> ra = new ArrayList<>();
		for (int i = 0; i < so; i++) {
			Vec3 x = dang == 0 ? b.add(Mau.xoayNgang(new Vec3(4.5, 0, 0), goc + 360.0 * i / so))
				: dang == 1 ? Mau.quanh(t, b.add(Mau.xoayNgang(new Vec3(9, 0, 0), goc)), 0, 1.6)
				: Mau.quanh(t, b, 2.5, 6);
			x = Mau.nen(t, x);
			ra.add(t.w.noCollision(net.minecraft.world.entity.EntityTypes.ZOMBIE.getSpawnAABB(x.x, x.y + 0.05, x.z)) ? x : b);
		}
		return ra;
	}

	static Chieu.Dien mamSong(Tran t, int goc) {
		boolean nn = ngauNhien();
		int dang = t.bienThe(3);
		boolean coLep = nn && dang == 2;
		// [số mầm thật đã mọc, số mầm thật đã bị chặt]
		int[] dem = new int[2];
		return Mau.goi(t, coLep ? goc + 1 : goc, 24, 0x9CCC65, nn ? () -> choMam(t, coLep ? goc + 1 : goc, dang) : null, (i, c) -> {
			boolean lep = i >= goc;
			Mob m = t.goi(net.minecraft.world.entity.EntityTypes.BOGGED, "Mầm Sống", c, 16, 1, 300, false, x -> {
				x.setNoAi(true);
				Tran.dat(x, net.minecraft.world.entity.ai.attributes.Attributes.SCALE, 0.6);
				x.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(Items.FLOWERING_AZALEA));
				x.setDropChance(net.minecraft.world.entity.EquipmentSlot.HEAD, 0);
			}, lep ? null : v -> {
				if (++dem[1] == dem[0]) thoMam(t);
			});
			if (m == null) return;
			if (lep) m.addTag(MAM_LEP);
			else dem[0]++;
			t.nen(k -> {
				if (t.boss == null || !Tran.conSong(m)) return false;
				if (lep) {
					if (k % 10 == 5) Ve.duong(t.w, Ve.bui(0xEEEEEE, 0.6), m.position().add(0, 0.8, 0), t.bung(), 0.8);
					return true;
				}
				if (k % 10 == 5) Ve.duong(t.w, ParticleTypes.HAPPY_VILLAGER, m.position().add(0, 0.8, 0), t.bung(), 0.8);
				float max = t.boss.getMaxHealth();
				float tran = max * t.loai.tranHoi(t.gd);
				if (k % 20 == 19 && t.boss.getHealth() < tran) t.boss.setHealth(Math.min(tran, t.boss.getHealth() + max * 0.01f));
				return true;
			});
		});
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

	private static void thoMam(Tran t) {
		if (!t.tho(100 + t.thoThem(), LoiMoi.MOC_THO_MAM)) return;
		Ve.am(t.w, t.boss.position(), SoundEvents.CREAKING_SWAY, 3, 0.5);
		// lá rũ ngang vai
		trongLucTho(t, () -> Ve.hat(t.w, vun(Blocks.AZALEA_LEAVES), t.boss.position().add(0, t.boss.getBbHeight() * 0.75, 0), 14, 0.8, 0.1, 0.8, 0));
	}

	static void dauReDuoi(Tran t) {
		Ve.vo(t.w, t.boss.position(), Blocks.ROOTED_DIRT, 3, 0.5);
		trongLucTho(t, () -> Ve.vong(t.w, Ve.bui(0x6D4C2F, 1.8), t.boss.position(), 1.4));
	}

	static void dauHaiNhip(Tran t) {
		Ve.am(t.w, t.boss.position(), SoundEvents.BREEZE_IDLE_AIR, 3, 0.5);
		trongLucTho(t, () -> Ve.hat(t.w, ParticleTypes.COMPOSTER, t.bung(), 4, 0.6, 0));
	}

	// ---------- Tính khí và thói quen ----------
	/** Tỉa Cành: phần lớn nhắm người ít máu nhất. */
	static @Nullable ServerPlayer mucYeu(Tran t) {
		if (t.tinhKhi() != TinhKhi.HUNG_HANG || t.rnd.nextInt(3) == 0) return null;
		return t.gan.stream().min(java.util.Comparator.comparingDouble(ServerPlayer::getHealth)).orElse(null);
	}

	/** Để dành Mưa Gai: người quen uống ở nấc tim nào mà đang đúng nấc đó thì đổi chiêu vừa rút, tối đa 1 lần mỗi 4 chiêu. */
	static Chieu doiChieu(Tran t, Chieu c) {
		Rieng r = rieng(t);
		if (r.choDoi > 0) {
			r.choDoi--;
			return c;
		}
		if (c.ten().equals("Mưa Gai") || t.chieuTruoc != null && t.chieuTruoc.ten().equals("Mưa Gai")) return c;
		var q = t.doanMot("moc_thuoc", (p, v) -> v.equals("t" + Math.min(20, (int) (p.getHealth() / 4) * 2))).orElse(null);
		if (q != null) {
			ServerPlayer p = q.getKey();
			String quen = q.getValue();
			int tim = Math.min(20, (int) (p.getHealth() / 4) * 2);
			for (Chieu x : t.loai.chieu) if (x.ten().equals("Mưa Gai")) {
				r.choDoi = 3;
				t.muc = p;
				t.noiDoan(p, "moc_thuoc", quen, tim);
				return x;
			}
		}
		return c;
	}
}
