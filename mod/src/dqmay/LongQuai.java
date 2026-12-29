package dqmay;

import dqchung.CongTac;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/**
 * Lồng quái của máy farm chạy cả khi không ai đứng gần (công tắc "may.long"): máy khai "chayXa" mà cần gạt đang bật thì giữ chunk của máy
 * nạp, và lồng trong hộp máy khỏi cần người trong 16 ô. Chỉ giữ khi server có người online: không ai chơi thì thả hết, để server vẫn ngủ được.
 */
public final class LongQuai {
	private static final TicketType VE = new TicketType(TicketType.NO_TIMEOUT, TicketType.FLAG_LOADING | TicketType.FLAG_SIMULATION | TicketType.FLAG_KEEP_DIMENSION_ACTIVE);
	private static final int NHIP = 20;
	/** Tìm quái lồng thoát ra ngoài hộp máy trong chừng này khối. */
	private static final int XA = 48;
	/** Chunk đang giữ của từng máy. */
	private static final Map<String, Giu> giu = new HashMap<>();
	/** Số quái lồng còn sống trong hộp, đếm lại mỗi giây, cộng ngay khi có con mới. */
	private static final Map<String, Integer> dem = new HashMap<>();
	/** Máy của lồng đang chạy: isNearPlayer luôn được hỏi ngay đầu tick của lồng, trước khi nó thả con nào. */
	private static So.May dangSinh;
	/** Chỉ bộ tự kiểm đặt: số người online giả, -1 là số thật. */
	static int giaNguoi = -1;

	private record Giu(ServerLevel w, List<ChunkPos> o) {}

	private LongQuai() {}

	static boolean dangGiu(String id) {
		return giu.containsKey(id);
	}

	static int soQuai(String id) {
		return dem.getOrDefault(id, 0);
	}

	static void tick(MinecraftServer s) {
		if (s.getTickCount() % NHIP != 0) return;
		boolean coNguoi = (giaNguoi >= 0 ? giaNguoi : s.getPlayerCount()) > 0, mo = CongTac.bat("may.long"), ghi = false;
		for (String id : List.copyOf(giu.keySet())) if (!So.may.containsKey(id)) tha(id);
		dem.keySet().retainAll(So.may.keySet());
		for (So.May m : So.may.values()) {
			if (!Mau.chayXa(m.ten)) continue;
			Boolean b = Canh.dangBat(s, m);
			if (b != null && b != m.bat) { // nhớ cần gạt để bật server lên còn biết mà nạp chunk
				m.bat = b;
				ghi = true;
			}
			// máy bị ngắt vì server nặng thì vẫn giữ chunk, không thì bộ canh không gạt bật lại được
			boolean can = mo && coNguoi && "xong".equals(m.trangThai) && (m.bat || m.ngatLag);
			if (can != giu.containsKey(m.id)) {
				if (can) nhan(s, m);
				else tha(m.id);
			}
			ServerLevel w = Canh.chieu(s, m.chieu);
			if (w == null) continue;
			// con thoát ra ngoài (người Ender dịch chuyển) thì bỏ: nó không tự biến mất, để lâu là dồn đống ngoài đồng
			AABB h = new AABB(m.x, m.y, m.z, m.x + m.dx, m.y + m.dy, m.z + m.dz);
			int n = 0;
			for (Mob q : w.getEntitiesOfClass(Mob.class, h.inflate(XA), e -> e.isPersistenceRequired() && e.entityTags().contains("dqmay." + m.id) && !Viec.cuaNguoi(e))) {
				if (h.intersects(q.getBoundingBox())) n++;
				else q.discard();
			}
			dem.put(m.id, n);
		}
		if (ghi) So.luu();
	}

	private static void nhan(MinecraftServer s, So.May m) {
		ServerLevel w = Canh.chieu(s, m.chieu);
		if (w == null) return;
		List<ChunkPos> o = new ArrayList<>();
		for (int x = m.x >> 4; x <= (m.x + m.dx - 1) >> 4; x++)
			for (int z = m.z >> 4; z <= (m.z + m.dz - 1) >> 4; z++) o.add(new ChunkPos(x, z));
		o.forEach(c -> w.getChunkSource().addTicketWithRadius(VE, c, 2));
		giu.put(m.id, new Giu(w, o));
		DqMay.LOG.info("[May] {} chay khi khong co nguoi dung gan, giu {} chunk", m.id, o.size());
	}

	private static void tha(String id) {
		Giu g = giu.remove(id);
		if (g == null) return;
		// game không đếm vé: hai máy chung một chunk chỉ có một vé, máy kia còn cần thì để lại
		for (ChunkPos c : g.o) if (giu.values().stream().noneMatch(k -> k.w == g.w && k.o.contains(c))) g.w.getChunkSource().removeTicketWithRadius(VE, c, 2);
	}

	static void thaHet() {
		for (String id : List.copyOf(giu.keySet())) tha(id);
		dem.clear();
		dangSinh = null;
	}

	/** Lồng hỏi có người đứng gần không; goc là câu trả lời của game. */
	public static boolean hoi(boolean goc, Level w, BlockPos p) {
		dangSinh = null;
		if (So.may.isEmpty() || !(w instanceof ServerLevel sw)) return goc;
		String chieu = null;
		for (So.May m : So.may.values()) {
			if (!m.chua(p, 0)) continue;
			if (chieu == null) chieu = w.dimension().identifier().toString();
			if (!m.chieu.equals(chieu)) continue;
			boolean xuong = Mau.xuong(m.ten) != null;
			if (!goc || xuong) {
				if (!Boolean.TRUE.equals(Canh.dangBat(sw.getServer(), m))) return !xuong && goc;
				if (xuong && (!CongTac.bat("may.xuong") || Xuong.day(m.id)) || soQuai(m.id) >= CauHinh.tranLong) return false;
				if (!goc && !(CongTac.bat("may.long") && giu.containsKey(m.id))) return false;
				dangSinh = m;
			}
			return true;
		}
		return goc;
	}

	/** Con vừa ra khỏi lồng: mang dấu của máy (gỡ máy thì đi theo), và không tự biến mất dù mọi người ở xa. */
	public static Entity danhDau(Entity e) {
		So.May m = dangSinh;
		if (m == null) return e;
		e.getSelfAndPassengers().forEach(x -> {
			x.addTag("dqmay." + m.id);
			if (x instanceof Mob q) q.setPersistenceRequired();
			dem.merge(m.id, 1, Integer::sum);
		});
		return e;
	}
}
