package dqboss;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Sóng khép: vành sóng cao 0,7 khối sinh ở rìa rồi chạy vào giữa sân. Né bằng cách nhảy đúng lúc vành chạm tới chân. */
final class MdSongKhep implements MoDun {
	/** Chiều cao của vành, cũng là độ cao chân phải đạt để qua được. */
	static final double CAO = 0.7;
	/** Cách vành chưa tới chừng này (tính ngang) là bị quét. */
	static final double DAY = 0.6;
	/** Vành tới bán kính này thì tan. */
	static final double TAN = 1;
	private static final int SO_KHOI = 36;
	/** Máy người chơi trượt khối trưng bày trễ 2 tick, nên đặt khối trước chừng đó để hình khớp với chỗ xét trúng. */
	private static final int BU_TRE = 2;

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		int bao = Mau.bao(t, l.bao);
		if (t.boss == null) return i -> false;
		double tam = l.p.so("tam"), toc = l.p.so("toc");
		int chay = (int) Math.ceil((tam - TAN) / toc);
		Vec3 c = Mau.nen(t, t.nha);
		List<Entity> khoi = new ArrayList<>();
		Set<UUID> da = new HashSet<>();
		return new Chieu.Dien() {
			@Override
			public boolean tick(int i) {
				int k = i - bao;
				// dựng khối rải ra 3 tick đầu lúc báo, khỏi dồn cả 36 vật vào một nhịp
				while (i < 3 && khoi.size() < SO_KHOI * (i + 1) / 3) khoi.add(t.vatBao(Ve.khoi(t.w, l.he.khoi(), cho(t, c, khoi.size(), tam), CAO), bao + chay + 5));
				double hinh = Math.max(TAN, tam - Math.max(0, k + BU_TRE) * toc);
				for (int n = 0; n < khoi.size(); n++) {
					Vec3 o = cho(t, c, n, hinh);
					khoi.get(n).setPos(o.x, o.y, o.z);
				}
				if (k < 0) {
					baoTruoc(t, l, c, tam, i, bao);
					return true;
				}
				double r = vanh(k, tam, toc);
				if (r < 0) {
					dut();
					return false;
				}
				if (k == 0) {
					t.vungTay();
					Ve.am(t.w, c, SoundEvents.MACE_SMASH_GROUND_HEAVY, 2, 0.6);
					Ve.am(t.w, c, l.he.tieng(), 2, 0.8);
				}
				Ve.vong(t.w, l.he.hat(), c, r);
				if (k % 2 == 0) Ve.vong(t.w, Ve.bui(l.rgb, 1.8), c.add(0, CAO - 0.1, 0), r);
				for (ServerPlayer p : t.trong(c, r + DAY)) {
					double xa = Math.hypot(p.getX() - c.x, p.getZ() - c.z);
					double cao = p.getY() - Ve.san(t.w, p.getX(), p.getY(), p.getZ());
					if (trung(xa, cao, r) && da.add(p.getUUID())) l.trung(t, p);
				}
				return true;
			}

			@Override
			public void dut() {
				khoi.forEach(t::boVat);
				khoi.clear();
			}
		};
	}

	/** Vành đứng yên ở rìa, có gợn chỉ vào trong và tiếng cao dần cho tới lúc chạy. */
	private static void baoTruoc(Tran t, LuotChieu l, Vec3 c, double tam, int i, int bao) {
		if (i % 4 == 0) Ve.vong(t.w, Ve.bui(0xFFFFFF, 1.4), c.add(0, CAO - 0.1, 0), tam);
		if (i % 2 == 0) Ve.vong(t.w, Ve.bui(l.rgb, 1.4), c, tam - i % 12 * 0.3);
		if (i % 5 == 0) Ve.am(t.w, c, SoundEvents.NOTE_BLOCK_BIT, 2, 0.6 + 1.1 * i / bao);
	}

	/** Chỗ đặt khối thứ n trên vành bán kính r, bám theo mặt sàn. */
	private static Vec3 cho(Tran t, Vec3 c, int n, double r) {
		double g = Math.PI * 2 * n / SO_KHOI;
		return Ve.tren(t.w, c.add(Math.cos(g) * r, 0, Math.sin(g) * r));
	}

	/** Bán kính vành sau k tick kể từ lúc hết báo; -1 khi chưa chạy hoặc đã tan. */
	static double vanh(int k, double tam, double toc) {
		double r = tam - k * toc;
		return k < 0 || r <= TAN ? -1 : r;
	}

	/** Vành bán kính r có quét trúng người cách tâm xa khối, chân cao hơn sàn cao khối không. */
	static boolean trung(double xa, double cao, double r) {
		return r >= 0 && Math.abs(xa - r) < DAY && cao < CAO;
	}
}
