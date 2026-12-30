package dqboss;

import dq2nen.Chu;
import dq2nen.KhoiTam;
import dq2nen.loi.ThamSo;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Cột sụp: vài cột đá che được tia và đạn. Nấp sát cột lúc boss dứt chiêu thì cột nứt một bậc, hết bậc thì báo rồi sập.
 * Chỗ nấp có hạn nên đội phải chia nhau và đổi cột. Boss đi bộ mà thân rộng thì ít cột hơn, để chính nó còn lọt ra khỏi vòng cột.
 * Lớp này còn giữ phần tính lối đi cho thân rộng, dùng chung với góc khuất và cách phá dụ tường.
 */
final class LsCotSup implements LuatSan {
	static final int CAO = 3, BAO_SAP = 24;
	static final double SAT = 2.5, VONG_SAP = 2;
	/** Cột đứng quanh tâm, trong khoảng cách này; tâm hai cột cách nhau ít nhất CACH_COT. */
	private static final double GAN = 7.5, XA = 8.5, CACH_COT = 4;
	/** Chiêu ghép phát hai lần kết thúc gần nhau: chỉ tính một. */
	static final int CACH_NUT = 30;
	private static final int DA = 0xC9A27A;

	@Override
	public Dang dung(Tran t, ThamSo p) {
		return new Cua(t, p.nguyen("so"), p.nguyen("ben"));
	}

	// ---------- Lối đi cho thân rộng ----------
	/** Bề ngang thân boss khi nó phải lách qua khối mà đi; con bay thì lượn bên trên nên là 0. Tính từ loài, vì lúc lặn mất thân bị thu nhỏ. */
	static double rongDi(Tran t) {
		return t.loai.kieu == LoaiBoss.Kieu.BAY ? 0 : t.loai.than.getDimensions().width() * t.loai.co;
	}

	/** Số ô trống liền nhau mà bộ tìm đường của game đòi cho thân rộng chừng ấy. */
	static int loiDi(double rong) {
		return Mth.floor(rong + 1);
	}

	/** Quãng trống giữa hai ô tính theo trục xa hơn: thân boss là hộp vuông theo trục nên chỉ quãng này quyết định lọt hay không. */
	static int khe(BlockPos a, BlockPos b) {
		return Math.max(Math.abs(a.getX() - b.getX()), Math.abs(a.getZ() - b.getZ())) - 1;
	}

	/** Dựng thêm ở o thì thân rộng này vẫn lọt giữa o và mọi ô đã có. */
	static boolean conLoi(BlockPos o, Iterable<BlockPos> daCo, double rong) {
		for (BlockPos x : daCo) if (khe(o, x) < loiDi(rong)) return false;
		return true;
	}

	/** Vòng cột bán kính 8 chứa được bao nhiêu cột để thân rộng này vẫn đi lọt giữa hai cột kề; không quá so. */
	static int soCot(double rong, int so) {
		return Math.min(so, (int) (Math.PI / Math.asin(Math.min(1, (rong + 2.5) / (GAN + XA)))));
	}

	/** Sổ của một cột. */
	static final class So {
		final int ben;
		int con;
		/** Số tick còn lại trước lúc sập; -1: chưa tới lúc. */
		int sap = -1;

		So(int ben) {
			this.ben = ben;
			con = ben;
		}

		/** Mất một bậc; hết bậc thì bắt đầu đếm ngược. false: cột đang sập sẵn. */
		boolean nut() {
			if (con <= 0) return false;
			if (--con == 0) sap = BAO_SAP;
			return true;
		}

		/** Mỗi tick; true: sập ngay bây giờ. */
		boolean nhip() {
			return sap > 0 && --sap == 0;
		}

		/** Mức vết nứt vẽ trên khối, 0 tới 9; -1: còn nguyên. */
		int vet() {
			return con == ben ? -1 : Math.min(9, 9 * (ben - con) / ben);
		}
	}

	/** Hướng văng ra khỏi cột, dài luc; đứng đúng tâm thì văng theo góc du. */
	static double[] vang(double dx, double dz, double luc, double du) {
		double d = Math.hypot(dx, dz);
		return d < 0.05 ? new double[] {Math.cos(du) * luc, Math.sin(du) * luc} : new double[] {dx / d * luc, dz / d * luc};
	}

	private static final class Cot {
		final BlockPos day;
		final Vec3 c;
		final So so;

		Cot(BlockPos day, int ben) {
			this.day = day;
			c = Vec3.atBottomCenterOf(day);
			so = new So(ben);
		}
	}

	private static final class Cua implements Dang {
		private final Tran t;
		private final int so, ben;
		private final double rong;
		private final BlockState da = Blocks.STONE_BRICKS.defaultBlockState();
		private final List<Cot> ds = new ArrayList<>();
		private int dem, nutLuc = -CACH_NUT;
		private boolean daDat, daNhac, het;

		Cua(Tran t, int so, int ben) {
			this.t = t;
			rong = rongDi(t);
			this.so = soCot(rong, so);
			this.ben = ben;
		}

		@Override
		public void nhip(int tuoi) {
			if (het) return;
			if (!daDat && dem % 100 == 0) LsCayHoi.cho(t, so, GAN, XA, CACH_COT, this::dat);
			dem++;
			for (Cot k : List.copyOf(ds)) {
				if (k.so.sap > 0) {
					int con = k.so.sap;
					if (con == BAO_SAP) Ve.tranPhap(t, k.c, VONG_SAP, DA, BAO_SAP);
					if (con % 4 == 0) {
						Ve.vong(t.w, Ve.bui(DA, 1.4), k.c, VONG_SAP);
						bui(k, 4);
					}
					if (con % 6 == 0) Ve.vo(t.w, k.c, Blocks.GRAVEL, 1.4, 0.6 + 0.02 * (BAO_SAP - con));
				}
				if (k.so.nhip()) sap(k);
				else if (dem % 20 == 0 && !nguyen(k)) go(k);
				else if (dem % 100 == 0) veNut(k); // vết nứt trên máy người chơi tự mờ sau 20 giây
			}
		}

		/** Dựng cột có đáy ở c. Ô bị chiếm, có người hay quái đứng, hoặc bịt lối của boss thì thôi, để thử chỗ khác. */
		private boolean dat(Vec3 c) {
			BlockPos o = new BlockPos(Mth.floor(c.x), Mth.ceil(c.y - 1e-4), Mth.floor(c.z));
			if (!conLoi(o, ds.stream().map(k -> k.day).toList(), rong)) return false;
			if (!t.w.getEntitiesOfClass(LivingEntity.class, new AABB(o).expandTowards(0, CAO - 1, 0).inflate(0.3)).isEmpty()) return false;
			for (int i = 0; i < CAO; i++) if (!KhoiTam.dat(t.w, o.above(i), da, LsCayHoi.SONG, t.id)) {
				while (--i >= 0) KhoiTam.go(t.w, o.above(i));
				return false;
			}
			daDat = true;
			Cot k = new Cot(o, ben);
			ds.add(k);
			bui(k, 8);
			Ve.vo(t.w, k.c, da.getBlock(), 1.2, 0.7);
			return true;
		}

		@Override
		public void chieu(String modun, boolean mo) {
			if (mo || het || t.xong || dem - nutLuc < CACH_NUT) return; // trận vừa xong cũng cắt chiêu: đừng báo cột sập nữa
			for (Cot k : ds) {
				List<ServerPlayer> sat = t.gan.stream().filter(p -> LsCayHoi.gan(p, k.c, SAT, 0)).toList();
				if (sat.isEmpty() || !k.so.nut()) continue;
				nutLuc = dem;
				veNut(k);
				bui(k, 10);
				Ve.vo(t.w, k.c, da.getBlock(), 1.6, 0.6);
				if (k.so.con == 0) for (ServerPlayer p : sat) Chu.nhanh(p, "Cột sắp sập, tránh ra!", ChatFormatting.RED);
				else if (!daNhac) {
					daNhac = true;
					for (ServerPlayer p : sat) Chu.nhanh(p, "Nấp sát thì cột nứt dần, nhớ đổi cột", ChatFormatting.GOLD);
				}
			}
		}

		private void sap(Cot k) {
			bui(k, 30);
			Ve.hat(t.w, ParticleTypes.POOF, k.c.add(0, 0.4, 0), 12, 0.7, 0.05);
			Ve.vo(t.w, k.c, da.getBlock(), 2, 0.5);
			go(k);
			for (ServerPlayer p : t.trong(k.c, VONG_SAP)) {
				double[] v = vang(p.getX() - k.c.x, p.getZ() - k.c.z, 0.35, t.rnd.nextDouble() * Math.PI * 2);
				Tran.day(p, new Vec3(v[0], 0.2, v[1]));
			}
		}

		/** Còn đủ khối; boss hay thuốc nổ phá mất một ô thì cả cột coi như đổ. */
		private boolean nguyen(Cot k) {
			if (!Ve.nap(t.w, k.c.x, k.c.z)) return true;
			for (int i = 0; i < CAO; i++) if (!KhoiTam.la(t.w, k.day.above(i)) || t.w.getBlockState(k.day.above(i)) != da) return false;
			return true;
		}

		private void go(Cot k) {
			for (int i = 0; i < CAO; i++) {
				t.w.destroyBlockProgress(maVet(k, i), k.day.above(i), -1);
				KhoiTam.go(t.w, k.day.above(i));
			}
			ds.remove(k);
		}

		private void veNut(Cot k) {
			int v = k.so.vet();
			if (v >= 0) for (int i = 0; i < CAO; i++) t.w.destroyBlockProgress(maVet(k, i), k.day.above(i), v);
		}

		/** Số hiệu vết nứt phải riêng từng ô và không trùng số của người đang đào: dùng số âm. */
		private static int maVet(Cot k, int i) {
			return k.day.above(i).hashCode() | Integer.MIN_VALUE;
		}

		private void bui(Cot k, int n) {
			Ve.hat(t.w, new BlockParticleOption(ParticleTypes.BLOCK, da), k.c.add(0, CAO / 2.0, 0), n, 0.4, 0.9, 0.4, 0.05);
		}

		@Override
		public void don() {
			het = true;
			List.copyOf(ds).forEach(this::go);
			KhoiTam.go(t.id);
		}
	}
}
