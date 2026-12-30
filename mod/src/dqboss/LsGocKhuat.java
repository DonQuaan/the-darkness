package dqboss;

import dq2nen.Chu;
import dq2nen.KhoiTam;
import dq2nen.loi.ThamSo;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Góc khuất: vài bức tường thấp quanh tâm sân. Tia và đạn tự dừng ở khối nên nấp sau tường là tránh được, còn vòng nổ
 * tính theo khoảng cách nên vẫn phải chạy. Tường cách nhau đủ xa để lúc nào cũng có lối đi, kể cả cho thân của chính boss.
 */
final class LsGocKhuat implements LuatSan {
	static final int RONG = 3, CAO = 2;
	static final double GAN = 5, XA = 10, CACH = 4;
	private static final int THU_LAI = 100;
	private static final int LUOT = 200;

	@Override
	public Dang dung(Tran t, ThamSo p) {
		return new Cua(t, p.nguyen("so"));
	}

	/** Một bức tường: ô giữa tính từ ô tâm sân; theoX: chạy dọc trục x, không thì dọc trục z. */
	record Tuong(int x, int z, boolean theoX) {
		/** Ô thứ i (0 tới RONG - 1) tính từ ô tâm sân: {x, z}. */
		int[] o(int i) {
			int lech = i - RONG / 2;
			return theoX ? new int[] {x + lech, z} : new int[] {x, z + lech};
		}
	}

	/** Quãng hở giữa hai bức tường theo trục x và trục z, tính mép tới mép. */
	private static int[] ho(Tuong a, Tuong b) {
		int[] a0 = a.o(0), a1 = a.o(RONG - 1), b0 = b.o(0), b1 = b.o(RONG - 1);
		return new int[] {Math.max(0, Math.max(b0[0] - a1[0] - 1, a0[0] - b1[0] - 1)), Math.max(0, Math.max(b0[1] - a1[1] - 1, a0[1] - b1[1] - 1))};
	}

	/** Quãng hở giữa hai bức tường trên mặt bằng, tính mép tới mép. */
	static double khoangCach(Tuong a, Tuong b) {
		int[] h = ho(a, b);
		return Math.hypot(h[0], h[1]);
	}

	/** Hai bức tường này có chừa đủ lối cho thân rộng rong không: hở ít nhất CACH, hở hơn bề ngang một khối, và cả hộp vuông của thân lọt được. */
	static boolean chuaLoi(Tuong a, Tuong b, double rong) {
		int[] h = ho(a, b);
		return Math.hypot(h[0], h[1]) >= Math.max(CACH, rong + 1) && Math.max(h[0], h[1]) >= LsCotSup.loiDi(rong);
	}

	/** Chỗ đặt tường khi boss nhỏ hoặc bay; xem bản dưới. */
	static List<Tuong> boTri(long hat, int so, double xaNhat) {
		return boTri(hat, so, xaNhat, 0);
	}

	/**
	 * Chỗ đặt so bức tường theo hạt giống hat: cách tâm GAN tới xaNhat, quay mặt về tâm, hở nhau đủ cho thân boss rộng rong (xem chuaLoi). Mỗi lượt
	 * bốc ngẫu nhiên từng bức trong những ô còn hợp lệ; không xếp đủ sau LUOT lượt thì trả bản nhiều tường nhất.
	 */
	static List<Tuong> boTri(long hat, int so, double xaNhat, double rong) {
		Random r = new Random(hat);
		double xa = Math.max(GAN, xaNhat);
		List<Tuong> oHopLe = new ArrayList<>();
		for (int x = (int) -xa; x <= xa; x++) for (int z = (int) -xa; z <= xa; z++) {
			double d = Math.hypot(x, z);
			if (d >= GAN && d <= xa) oHopLe.add(new Tuong(x, z, Math.abs(z) >= Math.abs(x)));
		}
		List<Tuong> totNhat = List.of();
		for (int luot = 0; luot < LUOT && totNhat.size() < so; luot++) {
			List<Tuong> ds = new ArrayList<>(), con = new ArrayList<>(oHopLe);
			while (ds.size() < so && !con.isEmpty()) {
				Tuong moi = con.get(r.nextInt(con.size()));
				ds.add(moi);
				con.removeIf(c -> !chuaLoi(moi, c, rong));
			}
			if (ds.size() > totNhat.size()) totNhat = ds;
		}
		return totNhat;
	}

	private static final class Cua implements Dang {
		private final Tran t;
		private final BlockState da = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
		/** Những bức chưa dựng được (có người đứng, ô bị chiếm): lát nữa thử lại. */
		private final List<Tuong> cho;
		private int dem;
		private boolean daNhac, het;

		Cua(Tran t, int so) {
			this.t = t;
			long hat = t.id.getMostSignificantBits() ^ t.id.getLeastSignificantBits();
			cho = new ArrayList<>(boTri(hat, so, Math.min(XA, t.banKinh() - 4), LsCotSup.rongDi(t)));
		}

		@Override
		public void nhip(int tuoi) {
			if (het || cho.isEmpty() || dem++ % THU_LAI != 0) return;
			cho.removeIf(this::dung);
		}

		/** Dựng trọn một bức; vướng một ô thì gỡ hết phần vừa đặt. */
		private boolean dung(Tuong c) {
			BlockPos tam = BlockPos.containing(t.nha);
			List<BlockPos> day = new ArrayList<>();
			for (int i = 0; i < RONG; i++) {
				int[] o = c.o(i);
				int x = tam.getX() + o[0], z = tam.getZ() + o[1];
				if (!Ve.nap(t.w, x, z)) return false;
				Vec3 tho = new Vec3(x + 0.5, t.nha.y, z + 0.5);
				Vec3 san = Ve.tren(t.w, tho);
				// boss dưới nước đánh giữa lòng biển: không có đáy quanh đó thì dựng ngang tầm tâm sân
				if (!Ve.dungDuoc(t.w, san)) {
					if (t.loai.kieu != LoaiBoss.Kieu.BOI || Ve.ran(t.w, tho.x, tho.y + 0.5, tho.z)) return false;
					san = tho;
				}
				if (Math.abs(san.y - t.nha.y) > 5) return false;
				BlockPos chan = new BlockPos(x, Mth.ceil(san.y - 1e-4), z);
				if (!t.w.getEntitiesOfClass(LivingEntity.class, new AABB(chan).expandTowards(0, CAO - 1, 0).inflate(0.3)).isEmpty()) return false;
				day.add(chan);
			}
			List<BlockPos> daDat = new ArrayList<>();
			for (BlockPos chan : day) for (int i = 0; i < CAO; i++) {
				BlockPos o = chan.above(i);
				if (!KhoiTam.dat(t.w, o, da, LsCayHoi.SONG, t.id)) {
					for (BlockPos x : daDat) KhoiTam.go(t.w, x);
					return false;
				}
				daDat.add(o);
			}
			Vec3 giua = Vec3.atBottomCenterOf(day.get(RONG / 2));
			Ve.vo(t.w, giua, da.getBlock(), 1.2, 0.8);
			if (!daNhac && !t.gan.isEmpty()) {
				daNhac = true;
				for (ServerPlayer p : t.gan) Chu.nhanh(p, "Nấp sau tường tránh được tia và đạn, vòng nổ thì vẫn phải chạy", ChatFormatting.GOLD);
			}
			return true;
		}

		@Override
		public void don() {
			het = true;
			cho.clear();
			KhoiTam.go(t.id);
		}
	}
}
