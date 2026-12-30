package dqboss;

import dq2nen.Chu;
import dq2nen.loi.ThamSo;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.phys.Vec3;

/**
 * Phiến trôi: vài phiến mỏng trôi vòng quanh tâm sân. Đứng lên phiến thì được chở đi và chịu đòn nhẹ hơn, đổi lại
 * phải tính chỗ mình sẽ trôi tới trước khi vòng nổ tới. Phiến chỉ để nhìn, không đặt khối nào.
 */
final class LsLangTroi implements LuatSan {
	static final double RONG = 2.2, GAN = 6, XA = 9, CAO_SAN = 0.1, DAY = 0.12;
	static final int CACH = 2, NHIP = 10, LAU = 15;

	@Override
	public Dang dung(Tran t, ThamSo p) {
		return new Cua(t, p.nguyen("so"), p.so("toc"));
	}

	/** Góc của phiến thứ i sau dem tick: chia đều vòng tròn, mỗi tick đi toc khối theo cung bán kính r. */
	static double gocPhien(int i, int so, double dau, double toc, double r, int dem) {
		return dau + Math.PI * 2 * i / so + dem * toc / r;
	}

	/** Chỗ của phiến so với tâm sân: {x, z}. */
	static double[] viTri(double goc, double r) {
		return new double[] {Math.cos(goc) * r, Math.sin(goc) * r};
	}

	/** Vận tốc ngang của phiến (khối mỗi tick): tiếp tuyến của vòng. */
	static double[] vanToc(double goc, double toc) {
		return new double[] {-Math.sin(goc) * toc, Math.cos(goc) * toc};
	}

	/** dx, dz: người so với tâm phiến; dy: chân người so với mặt sàn dưới phiến. */
	static boolean tren(double dx, double dy, double dz) {
		return Math.abs(dx) <= RONG / 2 && Math.abs(dz) <= RONG / 2 && dy > -0.35 && dy < 0.7;
	}

	/**
	 * Vận tốc ngang gửi cho người đang đứng trên phiến, cứ CACH tick một lần. v: quãng đi của tick vừa rồi, masat: phần còn
	 * lại sau ma sát, p: vận tốc phiến. Phần cộng thêm vừa đủ để trung bình mỗi tick trôi đúng p mà vẫn đi lại được.
	 */
	static double[] dayNguoi(double vx, double vz, double masat, double px, double pz) {
		double them = CACH * (1 - masat);
		return new double[] {vx * masat + px * them, vz * masat + pz * them};
	}

	private static final class Cua implements Dang {
		private final Tran t;
		private final int so;
		private final double toc, r, dau;
		private final List<Entity> ds = new ArrayList<>();
		private final double[] san;
		private final Set<UUID> daNhac = new HashSet<>();
		/** Người vừa bị hất hay bị chiêu đẩy: tới tick nào thì phiến mới chở lại. */
		private final Map<UUID, Integer> nhuong = new HashMap<>();
		private int dem;
		private boolean het;

		Cua(Tran t, int so, double toc) {
			this.t = t;
			this.so = so;
			this.toc = toc;
			double xa = Math.min(XA, t.banKinh() - 4);
			r = Math.min(GAN, xa) + t.rnd.nextDouble() * Math.max(0, xa - GAN);
			dau = t.rnd.nextDouble() * Math.PI * 2;
			san = new double[so];
		}

		@Override
		public void nhip(int tuoi) {
			if (het) return;
			if (ds.isEmpty()) for (int i = 0; i < so; i++) {
				san[i] = t.nha.y;
				ds.add(ve(cho(i)));
			}
			dem++;
			// gói vận tốc của phiến mà gửi ngay sau cú hất là xoá mất cú hất, nên hỏi mỗi tick rồi nhường như gió
			for (ServerPlayer p : t.gan) {
				Vec3 v = p.getDeltaMovement();
				if (LsGioThoi.biHat(v.x, v.y, v.z)) nhuong.put(p.getUUID(), dem + LsGioThoi.NHUONG);
			}
			if (dem % CACH != 0) return;
			for (int i = 0; i < so; i++) {
				Vec3 c = cho(i);
				if (dem % 40 == 0 && LsCayHoi.mat(t, ds.get(i))) {
					t.boVat(ds.get(i));
					ds.set(i, ve(c));
				} else ds.get(i).setPos(c.x, c.y, c.z);
			}
			for (ServerPlayer p : t.gan) {
				if (!t.trongTran(p) || p.isPassenger() || p.isFallFlying() || p.getAbilities().flying) continue;
				if (!p.onGround() && !p.isInWater()) continue; // sân ngập thì bơi ngang tầm phiến cũng tính là ở trên phiến
				int k = phienDuoi(p);
				if (k < 0) continue;
				MobEffectInstance con = p.getEffect(MobEffects.RESISTANCE); // vừa bước lên là có ngay, sau đó cứ NHIP tick nối một lần
				if (con == null || con.getDuration() <= LAU - NHIP) p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, LAU, 0, true, false, true));
				if (daNhac.add(p.getUUID())) Chu.nhanh(p, "Đứng trên phiến thì trôi theo và chịu đòn nhẹ hơn", ChatFormatting.AQUA);
				if (dem >= nhuong.getOrDefault(p.getUUID(), 0)) day(p, vanToc(gocPhien(k, so, dau, toc, r, dem), toc));
			}
		}

		/** Chỗ đáy phiến thứ i lúc này, đi theo mặt đất bên dưới. */
		private Vec3 cho(int i) {
			double[] v = viTri(gocPhien(i, so, dau, toc, r, dem), r);
			double x = t.nha.x + v[0], z = t.nha.z + v[1];
			san[i] = Ve.san(t.w, x, t.nha.y, z);
			return new Vec3(x, san[i] + CAO_SAN, z);
		}

		private int phienDuoi(ServerPlayer p) {
			for (int i = 0; i < ds.size(); i++) {
				Entity e = ds.get(i);
				// phiến không ra được thế giới (chạm trần vật) thì không chở ai
				if (VatCham.con(t, e) && tren(p.getX() - e.getX(), p.getY() - san[i], p.getZ() - e.getZ())) return i;
			}
			return -1;
		}

		private void day(ServerPlayer p, double[] phien) {
			if (p.getLastClientInput().jump()) return; // gói vận tốc tới trễ sẽ làm hỏng cú nhảy né đòn
			Vec3 v = p.getKnownMovement();
			boolean nuoc = p.isInWater();
			double masat = nuoc ? 0.8 : 0.91 * t.w.getBlockState(p.getOnPos()).getBlock().getFriction();
			double[] m = dayNguoi(v.x, v.z, masat, phien[0], phien[1]);
			Tran.day(p, new Vec3(m[0], nuoc ? v.y * masat : -0.0784, m[1])); // -0,0784 giữ chân chạm đất như đang đứng
		}

		private Entity ve(Vec3 c) {
			String s = "{block_state:{id:\"minecraft:prismarine_bricks\"},transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],translation:"
				+ Ve.so(-RONG / 2, 0, -RONG / 2) + ",scale:" + Ve.so(RONG, DAY, RONG) + "},brightness:{sky:15,block:15},view_range:2f,teleport_duration:" + CACH
				+ ",Tags:[\"" + DqBoss.VAT + "\"]}";
			return t.vat(Ve.tao(t.w, EntityTypes.BLOCK_DISPLAY, s, c, 0), LsCayHoi.SONG);
		}

		@Override
		public void don() {
			het = true;
			ds.forEach(t::boVat);
			ds.clear();
			nhuong.clear();
		}
	}
}
