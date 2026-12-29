package dqmaiam;

import dqchung.SuatTai;
import dqchung.CongTac;
import dqchung.DemMs;
import dqduan.DuAnApi;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.painting.Painting;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/** Hàng đợi đo (mỗi lượt một lò, trải qua nhiều nhịp), chấm điểm, phòng. */
final class DoNha {
	/** Hoãn quá chừng này thì huỷ lượt. */
	private static final long HOAN_TOI_DA_MS = 60_000;

	private static final class Luot {
		final SoNha.Lo lo;
		final BlockPos cho;
		final UUID ai;
		final Map<Block, Integer> khoi = new LinkedHashMap<>();
		/** Giờ của nhịp đầu tiên được xét; -1 = chưa tới lượt. */
		long batDau = -1;
		int i;

		Luot(SoNha.Lo lo, UUID ai) {
			this.lo = lo;
			cho = lo.cho();
			this.ai = ai;
		}
	}

	/** Mili giây trung bình mỗi nhịp; bài thử thay. */
	static ToDoubleFunction<MinecraftServer> msNhip = s -> SuatTai.nhipNs(s) / 1e6;
	/** Lò nằm trong một công trình đã khánh thành; bài thử thay. */
	static Predicate<SoNha.Lo> trongCongTrinh = l -> {
		for (int[] h : DuAnApi.hopCongTrinh("minecraft:overworld")) {
			if (l.x >= h[0] && l.x <= h[3] && l.y >= h[1] && l.y <= h[4] && l.z >= h[2] && l.z <= h[5]) return true;
		}
		return false;
	};
	private static final Deque<Luot> HANG = new ArrayDeque<>();
	/** id lò -> giờ của lần xin đo được nhận gần nhất. */
	private static final Map<Integer, Long> LAN = new LinkedHashMap<>();
	/** Bộ đếm cho bài thử: số ô nhiều nhất đọc trong một nhịp, số nhịp có đọc, tổng số ô đã đọc. */
	static int demNhieuNhat, demNhip, demO;

	private DoNha() {}

	static void dangKy() {}

	static boolean dangDo() {
		return !HANG.isEmpty();
	}

	/** null = đã xếp lượt, khác null = lý do từ chối. */
	static @Nullable String xin(ServerPlayer p) {
		if (!CongTac.bat("maiam")) return DqMaiAm.CHUA_BAT;
		String loi = Bep.chan(p);
		if (loi != null) return loi;
		SoNha.Lo l = Bep.trongNha(p);
		if (l == null) return "Bạn không ở trong vùng nhà nào.";
		if (HANG.stream().anyMatch(v -> v.lo == l)) return "Nhà này đang được đo.";
		long nay = DqMaiAm.gio.getAsLong();
		Long truoc = LAN.get(l.id);
		if (truoc != null && nay - truoc < CauHinh.doNghiGiay * 1000L) {
			return "Vừa đo xong, chờ " + Math.ceilDiv(CauHinh.doNghiGiay * 1000L - (nay - truoc), 1000L) + " giây nữa.";
		}
		LAN.put(l.id, nay);
		HANG.addLast(new Luot(l, p.getUUID()));
		return null;
	}

	static void tick(MinecraftServer s) {
		if (HANG.isEmpty()) return;
		if (!CongTac.bat("maiam")) {
			huyHet();
			return;
		}
		try (var d = DemMs.do_("maiam")) {
			Luot v = HANG.peekFirst();
			if (SoNha.so.lo.get(v.lo.id) != v.lo || !v.lo.cho().equals(v.cho)) {
				bo(s, v, "Lò đã đổi chỗ, bỏ lượt đo.");
				return;
			}
			long nay = DqMaiAm.gio.getAsLong();
			if (v.batDau < 0) v.batDau = nay;
			if (msNhip.applyAsDouble(s) > CauHinh.doMsToiDa) {
				if (nay - v.batDau > HOAN_TOI_DA_MS) bo(s, v, "Server đang bận, chưa đo được. Thử lại sau.");
				return;
			}
			ServerLevel w = s.overworld();
			int rong = CauHinh.doRong, x0 = v.cho.getX() - rong / 2, z0 = v.cho.getZ() - rong / 2;
			int y0 = Math.max(v.cho.getY() - CauHinh.doCao / 2, w.getMinY()), y1 = Math.min(v.cho.getY() - CauHinh.doCao / 2 + CauHinh.doCao - 1, w.getMaxY());
			if (!daNap(w, x0, z0, rong)) {
				bo(s, v, "Có phần nhà chưa nạp, giữ điểm cũ.");
				return;
			}
			int tong = rong * rong * (y1 - y0 + 1), het = Math.min(v.i + CauHinh.doMoiNhip, tong);
			demNhip++;
			demNhieuNhat = Math.max(demNhieuNhat, het - v.i);
			demO += het - v.i;
			var cho = new BlockPos.MutableBlockPos();
			var tren = new BlockPos.MutableBlockPos();
			for (; v.i < het; v.i++) {
				cho.set(x0 + v.i % rong, y0 + v.i / (rong * rong), z0 + v.i / rong % rong);
				BlockState st = w.getBlockState(cho);
				if (st.isAir() || "ghe".equals(CauHinh.traKhoi.get(st.getBlock())) && !ngoiDuoc(w, st, tren.setWithOffset(cho, 0, 1, 0))) continue;
				v.khoi.merge(st.getBlock(), 1, Integer::sum);
			}
			if (v.i < tong) return;
			HANG.removeFirst();
			SoNha.DoSo so = cham(v.khoi, thucThe(w, x0, y0, z0, x0 + rong, y1 + 1, z0 + rong), trongCongTrinh.test(v.lo));
			so.luc = nay;
			v.lo.do_ = so;
			bao(s, v.ai, "Đã đo nhà: " + so.diem + " điểm tiện nghi.");
		}
	}

	static void huyHet() {
		HANG.clear();
		LAN.clear();
	}

	/** Hàm thuần. khoi: số khối từng loại (ghế đã lọc); thucThe: nhóm -> các loại thực thể. */
	static SoNha.DoSo cham(Map<Block, Integer> khoi, Map<String, Set<String>> thucThe, boolean khanhThanh) {
		SoNha.DoSo so = new SoNha.DoSo();
		for (String nhom : CauHinh.NHOM) {
			Set<String> loai = new TreeSet<>(thucThe.getOrDefault(nhom, Set.of()));
			khoi.forEach((b, n) -> {
				if (n > 0 && nhom.equals(CauHinh.traKhoi.get(b))) loai.add(BuiltInRegistries.BLOCK.getKey(b).toString());
			});
			if (loai.isEmpty()) continue;
			so.nhom.put(nhom, new ArrayList<>(loai));
			for (int i = 0; i < Math.min(loai.size(), CauHinh.diemLoai.length); i++) so.diem += CauHinh.diemLoai[i];
		}
		if (khanhThanh) so.diem += CauHinh.diemKhanhThanh;
		CauHinh.phong.forEach((ten, ds) -> {
			if (ds.stream().allMatch(k -> du(k, khoi, thucThe))) so.phong.add(ten);
		});
		return so;
	}

	private static boolean du(CauHinh.DieuKien k, Map<Block, Integer> khoi, Map<String, Set<String>> thucThe) {
		Set<Block> khop = new LinkedHashSet<>();
		Set<String> loaiThucThe = new LinkedHashSet<>();
		for (String m : k.muc()) {
			if (m.equals("@chua")) {
				khop.addAll(CauHinh.khoiChua);
			} else if (m.startsWith("@")) {
				String nhom = m.substring(1);
				CauHinh.traKhoi.forEach((b, n) -> {
					if (n.equals(nhom)) khop.add(b);
				});
				loaiThucThe.addAll(thucThe.getOrDefault(nhom, Set.of()));
			} else {
				khop.addAll(CauHinh.khop(m));
			}
		}
		int tong = k.theoLoai() ? loaiThucThe.size() : 0;
		for (Block b : khop) {
			int n = khoi.getOrDefault(b, 0);
			tong += k.theoLoai() ? Math.min(n, 1) : n;
		}
		return tong >= k.so();
	}

	/** Bậc thang chỉ là ghế khi là nửa dưới và phía trên trống. */
	private static boolean ngoiDuoc(ServerLevel w, BlockState st, BlockPos tren) {
		return !st.hasProperty(BlockStateProperties.HALF) || st.getValue(BlockStateProperties.HALF) == Half.BOTTOM && w.getBlockState(tren).isAir();
	}

	private static boolean daNap(ServerLevel w, int x0, int z0, int rong) {
		for (int x = x0 >> 4; x <= (x0 + rong - 1) >> 4; x++) {
			for (int z = z0 >> 4; z <= (z0 + rong - 1) >> 4; z++) {
				if (w.getChunkSource().getChunkNow(x, z) == null) return false;
			}
		}
		return true;
	}

	private static Map<String, Set<String>> thucThe(ServerLevel w, int x0, int y0, int z0, int x1, int y1, int z1) {
		Map<String, Set<String>> ra = new LinkedHashMap<>();
		for (Entity e : w.getEntitiesOfClass(Entity.class, new AABB(x0, y0, z0, x1, y1, z1))) {
			BlockPos c = e.blockPosition();
			if (c.getX() < x0 || c.getX() >= x1 || c.getY() < y0 || c.getY() >= y1 || c.getZ() < z0 || c.getZ() >= z1) continue;
			// ghế của gói đồ gỗ là thực thể tương tác mang thẻ furniture và chair<n>
			if (e.entityTags().contains("furniture")) {
				for (String the : e.entityTags()) {
					if (the.matches("chair\\d+")) ra.computeIfAbsent("ghe", k -> new LinkedHashSet<>()).add(the);
				}
			}
			if (e instanceof ArmorStand a && (a.isInvisible() || a.isMarker())) continue;
			String id = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString();
			String loai = e instanceof Painting tranh ? id + "/" + tranh.getVariant().unwrapKey().map(k -> k.identifier().toString()).orElse("") : id;
			for (var nhom : CauHinh.thucThe.entrySet()) {
				List<String> ds = nhom.getValue();
				if (ds.contains(id)) ra.computeIfAbsent(nhom.getKey(), k -> new LinkedHashSet<>()).add(loai);
			}
		}
		return ra;
	}

	/** Huỷ lượt: không tính mốc nghỉ, xin đo lại được ngay. */
	private static void bo(MinecraftServer s, Luot v, String vi) {
		HANG.remove(v);
		LAN.remove(v.lo.id);
		bao(s, v.ai, vi);
	}

	private static void bao(MinecraftServer s, UUID ai, String chu) {
		ServerPlayer p = s.getPlayerList().getPlayer(ai);
		if (p != null) p.sendOverlayMessage(Component.literal(chu));
	}
}
