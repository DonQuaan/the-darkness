package dq2congtrinh;

import dq2nen.Bat;
import dq2nen.Chu;
import dq2nen.Goi2;
import dq2nen.Khoi2;
import dq2nen.Nhip2;
import dq2nen.So2;
import dq2nen.Vung;
import dqchung.HoSo;
import dqchung.Khoi;
import dqchung.Man;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.QuartPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.biome.NoiseBiomeResolver;

/**
 * Trang "Miền Thắp Đêm" trong Sổ: nút vào hoặc về, và hướng la bàn tới vùng gần nhất của cả 13 vùng.
 * Hướng dò bằng nguồn quần xã của game (không sinh chunk), rải qua nhiều tick, mỗi lúc chỉ một người, mỗi người 30 giây một lần.
 */
final class TrangMien implements Goi2 {
	static final int BUOC = 64, TOI_DA = 3000;
	private static final int HOI = 600;
	/** Số cột dò mỗi tick cho cả server; mỗi cột hỏi ba độ cao. */
	private static final int COT = 100;
	private static final int[] CAO = {72, -32, 200};
	private static final String[] HUONG = {"Bắc", "Đông Bắc", "Đông", "Đông Nam", "Nam", "Tây Nam", "Tây", "Tây Bắc"};

	/** Một lượt dò quanh điểm (gx, gz): với mỗi vùng theo thứ tự Vung.TAT, bình phương khoảng cách gần nhất đã thấy và chỗ đó. */
	private static final class Luot {
		final UUID ai;
		final NoiseBiomeResolver nguon;
		final int gx, gz;
		final boolean trongMien;
		final double[] xa2 = new double[Vung.TAT.size()];
		final int[][] cho = new int[Vung.TAT.size()][];
		List<int[]> o = CongMien.vong(0);
		int vong, i;

		Luot(UUID ai, NoiseBiomeResolver nguon, int gx, int gz, boolean trongMien) {
			this.ai = ai;
			this.nguon = nguon;
			this.gx = gx;
			this.gz = gz;
			this.trongMien = trongMien;
			Arrays.fill(xa2, Double.POSITIVE_INFINITY);
		}
	}

	private static final Deque<Luot> HANG = new ArrayDeque<>();
	private static final Map<UUID, Luot> XONG = new HashMap<>();
	private static final Map<UUID, Integer> LUC = new HashMap<>();

	@Override
	public void dangKy() {
		So2.trang("mien", "Thế giới", "Miền Thắp Đêm", "minecraft:compass", () -> Bat.co("mien"), TrangMien::ve, (p, nut) -> {
			if (nut.equals("vao")) CongMien.vao(p);
			else if (nut.equals("ve")) CongMien.ve(p);
			else if (nut.equals("xem")) So2.moTrang(p, "mien");
		});
		Nhip2.moi(1, s -> nhip());
		Nhip2.RA.add(p -> {
			UUID id = p.getUUID();
			HANG.removeIf(l -> l.ai.equals(id));
			XONG.remove(id);
			LUC.remove(id);
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			HANG.clear();
			XONG.clear();
			LUC.clear();
		});
	}

	private static void ve(ServerPlayer p, Man m) {
		boolean trong = p.level().dimension().equals(CongMien.MIEN);
		if (!trong && !CongMien.daHaBoss(p)) {
			m.them(Khoi.the("Lối vào còn khép. Hạ một boss bất kỳ thì mở.").mau("gray").mon("minecraft:iron_bars"));
			return;
		}
		m.them(Khoi.the(trong ? "Về lại đúng chỗ bạn đã đi. Đứng yên 5 giây, bị đánh thì lối khép." : "Bước sang Miền Thắp Đêm. Đứng yên 5 giây, bị đánh thì lối khép.")
			.mau("light_purple").mon("minecraft:ender_eye").nut(trong ? "ve" : "vao", trong ? "Về chỗ cũ" : "Vào miền"));
		m.them(Khoi.dong("Giường ở Miền Thắp Đêm chỉ để qua đêm, không đặt điểm hồi sinh; gục ở đây thì về điểm hồi sinh cũ.").mau("gray"));
		ServerLevel w = p.level().getServer().getLevel(CongMien.MIEN);
		if (w == null) {
			m.them(Khoi.dong("Máy chủ chưa dựng được Miền Thắp Đêm.").mau("red"));
			return;
		}
		boolean dang = xin(p, w, trong);
		Luot kq = XONG.get(p.getUUID());
		if (kq != null) {
			m.them(Khoi.dong(kq.trongMien ? "Hướng tính từ chỗ bạn đứng lúc dò:" : "Hướng tính từ chỗ bạn sẽ đặt chân khi vào miền:").mau("gold"));
			for (int k = 0; k < kq.xa2.length; k++) {
				String xa = kq.cho[k] == null ? "chưa thấy trong " + TOI_DA + " khối" : ta(kq.cho[k][0] - kq.gx, kq.cho[k][1] - kq.gz);
				m.them(Khoi.muc(Vung.ten(Vung.TAT.get(k)) + ": " + xa).mau(kq.cho[k] == null ? "gray" : "white"));
			}
		}
		if (dang) {
			m.them(Khoi.dong("Đang dò hướng, bấm Xem lại sau vài giây.").mau("gray"));
			m.nut("xem", "Xem lại");
		}
	}

	/** Xếp một lượt dò nếu đã qua 30 giây từ lượt trước; true là người này đang có lượt chờ xong. */
	private static boolean xin(ServerPlayer p, ServerLevel w, boolean trong) {
		UUID id = p.getUUID();
		if (HANG.stream().anyMatch(l -> l.ai.equals(id))) return true;
		Integer luc = LUC.get(id);
		if (luc != null && Nhip2.tick() - luc < HOI) return false;
		int gx = 0, gz = 0;
		if (trong) {
			gx = p.getBlockX();
			gz = p.getBlockZ();
		} else if (CongMien.Cho.doc(HoSo.docChu(p, "mien.vao")) instanceof CongMien.Cho cu) {
			gx = (int) Math.floor(cu.x());
			gz = (int) Math.floor(cu.z());
		} else { // chưa vào lần nào: tính từ tâm mà chuyến đi đầu sẽ nhắm tới, có thể xa gốc nếu gốc là biển
			int[] tam = CongMien.tamBo(w).getFirst();
			gx = tam[0];
			gz = tam[1];
		}
		var chunk = w.getChunkSource();
		HANG.add(new Luot(id, chunk.getGenerator().getBiomeSource().createCachingResolver(chunk.randomState()), gx, gz, trong));
		LUC.put(id, Nhip2.tick());
		return true;
	}

	private static void nhip() {
		Luot l = HANG.peek();
		if (l == null) return;
		ServerPlayer p = Nhip2.server().getPlayerList().getPlayer(l.ai);
		if (p == null || !Bat.co("mien")) {
			HANG.poll();
			return;
		}
		try {
			if (!buoc(l)) return;
			XONG.put(l.ai, l);
			Chu.nhanh(p, "Đã dò xong hướng, mở lại trang Miền Thắp Đêm để xem.", ChatFormatting.GREEN);
		} catch (RuntimeException e) {
			Khoi2.LOG.error("[mien] do vung hong", e);
		}
		HANG.poll();
	}

	/** Dò thêm một ít cột, theo vòng từ gần ra xa; true là xong. */
	private static boolean buoc(Luot l) {
		for (int n = 0; n < COT; n++) {
			if (l.i >= l.o.size()) {
				if (du(l.xa2, l.vong, BUOC, TOI_DA)) return true;
				l.o = CongMien.vong(++l.vong);
				l.i = 0;
			}
			int[] d = l.o.get(l.i++);
			int dx = d[0] * BUOC, dz = d[1] * BUOC;
			double xa2 = (double) dx * dx + (double) dz * dz;
			if (xa2 > (double) TOI_DA * TOI_DA) continue;
			for (int y : CAO) {
				var h = l.nguon.getNoiseBiome(QuartPos.fromBlock(l.gx + dx), QuartPos.fromBlock(y), QuartPos.fromBlock(l.gz + dz));
				int k = h.unwrapKey().map(key -> vungCua(key.identifier().toString())).orElse(-1);
				if (k >= 0 && xa2 < l.xa2[k]) {
					l.xa2[k] = xa2;
					l.cho[k] = new int[] {l.gx + dx, l.gz + dz};
				}
			}
		}
		return false;
	}

	/** Vị trí của quần xã "thapdem:vùng" trong Vung.TAT, -1 nếu không phải quần xã của miền. */
	static int vungCua(String quanXa) {
		return quanXa.startsWith("thapdem:") ? Vung.TAT.indexOf(quanXa.substring(8)) : -1;
	}

	/** Dò xong vòng này đã đủ chưa: mọi điểm cách không quá vong*buoc đều đã xem, nên vùng nào thấy trong tầm đó là gần nhất thật. */
	static boolean du(double[] xa2, int vong, int buoc, int toiDa) {
		double xa = (double) vong * buoc;
		return xa >= toiDa || Arrays.stream(xa2).allMatch(v -> v <= xa * xa);
	}

	/** Hướng la bàn của game: x dương là Đông, z âm là Bắc. */
	static String huong(double dx, double dz) {
		return HUONG[Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(dx, -dz)) / 45), 8)];
	}

	static String ta(double dx, double dz) {
		double xa = Math.hypot(dx, dz);
		return xa < 48 ? "ngay quanh đây" : "hướng " + huong(dx, dz) + ", khoảng " + Math.round(xa / 10) * 10 + " khối";
	}
}
