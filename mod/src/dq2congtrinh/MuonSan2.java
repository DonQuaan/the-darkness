package dq2congtrinh;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dq2nen.BaiThu2;
import dq2nen.Bat;
import dq2nen.Goi2;
import dq2nen.Khoi2;
import dq2nen.Kho2;
import dq2nen.Nhip2;
import dq2nen.Noi;
import dq2nen.loi.TuiRut;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;
import java.util.random.RandomGenerator;
import java.util.zip.CRC32;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Cho mượn sân đấu ở chiều thapdem:san: bốn ô, mỗi ô một người mượn. Gán Noi.san.
 * Ai mượn là "đang giữ" chỉ nằm trong bộ nhớ, nên mở lại server thì mọi ô đều trống; ô đang có sân gì thì DanSan ghi trong sổ "san".
 */
final class MuonSan2 implements Goi2 {
	private static final ResourceKey<Level> CHIEU = ResourceKey.create(Registries.DIMENSION, Identifier.fromNamespaceAndPath("thapdem", "san"));
	/** Tổng thời gian dán mỗi tick cho cả bốn ô, mili giây; chừa 2 ms cho lần xem giờ cuối để không quá 10. */
	private static final long MS = 8;

	private static final SanMuon[] O = new SanMuon[DanSan.O_SAN];
	/** Mã sân -> phiên bản khuôn; rỗng là thiếu khuôn. */
	private static final Map<String, String> BAN = new HashMap<>();
	/** Sân dán không được trong lần mở server này. */
	private static final Set<String> HONG = new HashSet<>();
	private static final Set<String> DA_BAO = new HashSet<>();
	private static @Nullable TuiRut<String> tui;
	/** Thời gian đọc khuôn và tính dấu từ lần mượn trước, nano giây; chỉ để máy thử in. */
	private static long docNs;

	@Override
	public void dangKy() {
		Noi.san = MuonSan2::muon;
		Nhip2.moi(1, s -> nhip());
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			for (int i = 0; i < O.length; i++) O[i] = null;
			BAN.clear();
			HONG.clear();
			DA_BAO.clear();
			tui = null;
			docNs = 0;
		});
		BaiThu2.dang("san-muon", MuonSan2::baiThu);
	}

	/** Một sân đang có người mượn. */
	private static final class SanMuon implements Noi.San {
		private final ServerLevel w;
		private final String ma;
		private final Vec3 tam;
		private final List<Vec3> cua, be;
		private final DanSan viec;
		private boolean hong, daTra;
		/** Đo tách pha (nano giây) cho máy thử: đọc khuôn, xin vé chunk, các lát dán; lát nặng nhất là lát thứ mấy. */
		private long khuonNs, veNs, latNs, latNang;
		private int soLat, thuNang;
		private boolean daIn;

		SanMuon(ServerLevel w, int so, String ma, String ban, JsonObject m) {
			this.w = w;
			this.ma = ma;
			BlockPos goc = DanSan.goc(so);
			tam = mot(goc, m.getAsJsonArray("tam"));
			cua = nhieu(goc, m, "cua");
			be = nhieu(goc, m, "be");
			List<Vec3> moc = new ArrayList<>(cua);
			moc.addAll(be);
			long dau = System.nanoTime();
			viec = new DanSan(w, so, ma, ban, moc); // hàm dựng xin vé cho mọi chunk của ô và giao việc đọc khuôn cho luồng khác
			veNs = System.nanoTime() - dau;
		}

		/** Một lát dán, có bấm giờ. */
		private void dan(long han) {
			long dau = System.nanoTime();
			viec.chay(han);
			long ns = System.nanoTime() - dau;
			latNs += ns;
			soLat++;
			if (ns > latNang) {
				latNang = ns;
				thuNang = soLat;
			}
		}

		private void inGio(int so) {
			if (daIn || !viec.xong()) return;
			daIn = true;
			if (BaiThu2.MAY_THU) Khoi2.LOG.info("[Thu] ghi chu san {} o {}: doc khuon va dau {} ms, xin ve chunk {} ms, dat khoi {} ms trong {} lat, lat nang nhat {} ms (lat {})",
				ma, so, ms(khuonNs), ms(veNs), ms(latNs), soLat, ms(latNang), thuNang);
		}

		@Override
		public ServerLevel w() {
			return w;
		}

		@Override
		public Vec3 tam() {
			return tam;
		}

		@Override
		public String ma() {
			return ma;
		}

		@Override
		public boolean xong() {
			return !daTra && viec.xong();
		}

		@Override
		public List<Vec3> cua() {
			return cua;
		}

		@Override
		public List<Vec3> be() {
			return be;
		}

		/** Chỉ đánh dấu; nhịp sau mới dọn, khi trong ô không còn người. Gọi nhiều lần cũng được. */
		@Override
		public void tra() {
			daTra = true;
		}
	}

	// ---------- Tính toán thuần ----------
	/** Ô cho sân ma: ô trống đang có sẵn sân ấy, rồi ô trống chưa có sân nào, rồi ô trống bất kỳ; -1 khi hết. dangCo[i] rỗng là ô chưa có gì. */
	static int chonO(boolean[] ban, String[] dangCo, String ma) {
		int trang = -1, batKy = -1;
		for (int i = 0; i < ban.length; i++) {
			if (ban[i]) continue;
			if (dangCo[i].equals(ma)) return i;
			if (trang < 0 && dangCo[i].isEmpty()) trang = i;
			if (batKy < 0) batKy = i;
		}
		return trang >= 0 ? trang : batKy;
	}

	/** Bốc một sân dùng được; túi phát hết một vòng rồi mới trộn lại nên hai vòng là đã hỏi đủ mọi sân. null khi không sân nào dùng được. */
	static @Nullable String boc(TuiRut<String> tui, int coMay, RandomGenerator r, Predicate<String> duoc) {
		for (int i = 0; i < 2 * coMay; i++) {
			String ma = tui.rut(r);
			if (duoc.test(ma)) return ma;
		}
		return null;
	}

	static Vec3 mot(BlockPos goc, JsonArray a) {
		return DanSan.that(goc, a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble());
	}

	static List<Vec3> nhieu(BlockPos goc, JsonObject m, String khoa) {
		List<Vec3> ra = new ArrayList<>();
		for (JsonElement e : m.getAsJsonArray(khoa)) ra.add(mot(goc, e.getAsJsonArray()));
		if (ra.isEmpty()) throw new IllegalStateException("thieu " + khoa);
		return List.copyOf(ra);
	}

	// ---------- Mượn ----------
	private static Noi.@Nullable San muon(ServerLevel tu, String maSan) {
		if (!Bat.co("mien")) return khong("cong tac mien dang tat");
		MinecraftServer s = tu.getServer();
		ServerLevel w = s.getLevel(CHIEU);
		if (w == null) return khong("chua co chieu thapdem:san");
		JsonObject bang = Kho2.mot("bang", "san");
		if (bang == null || !(bang.get("muc") instanceof JsonObject muc) || muc.isEmpty()) return khong("chua co bang/san.json");
		String ma = maSan;
		if (ma.isEmpty()) {
			if (tui == null) tui = new TuiRut<>(List.copyOf(muc.keySet()));
			ma = boc(tui, muc.size(), ThreadLocalRandom.current(), x -> dungDuoc(s, muc, x));
			if (ma == null) return khong("khong san nao dung duoc");
		} else if (!dungDuoc(s, muc, ma)) return null;

		boolean[] ban = new boolean[O.length];
		String[] dangCo = new String[O.length];
		for (int i = 0; i < O.length; i++) {
			// người lạc trong ô chưa ai mượn (vừa vào lại sau khi server sập): dán lúc này là chôn họ trong khối
			ban[i] = O[i] != null || DanSan.coNguoi(w, i);
			JsonObject m = DanSan.muc(i);
			// sân cũ khác phiên bản vẫn đáng chọn trước: dán đè chỉ đổi những ô khác nhau
			dangCo[i] = m != null ? m.get("ma").getAsString() : "";
		}
		int so = chonO(ban, dangCo, ma);
		if (so < 0) return null; // hết ô là chuyện thường, bên mượn tự báo người chơi
		try {
			SanMuon m = O[so] = new SanMuon(w, so, ma, BAN.get(ma), muc.getAsJsonObject(ma));
			m.khuonNs = docNs;
			docNs = 0;
			return m;
		} catch (RuntimeException e) {
			HONG.add(ma);
			Khoi2.LOG.error("[San] {} khai sai trong bang/san.json", ma, e);
			return null;
		}
	}

	private static Noi.@Nullable San khong(String vi) {
		if (DA_BAO.add(vi)) Khoi2.LOG.warn("[San] khong cho muon san duoc: {}", vi);
		return null;
	}

	private static boolean dungDuoc(MinecraftServer s, JsonObject muc, String ma) {
		if (HONG.contains(ma)) return false;
		if (!(muc.get(ma) instanceof JsonObject m)) {
			khong("khong co san ten " + ma);
			return false;
		}
		return !BAN.computeIfAbsent(ma, k -> {
			long dau = System.nanoTime();
			String ban = phienBan(s, k, m);
			docNs += System.nanoTime() - dau;
			return ban;
		}).isEmpty();
	}

	private static String ms(long ns) {
		return String.format(Locale.ROOT, "%.2f", ns / 1e6);
	}

	/** Phiên bản là dấu của chính các tệp khuôn: jar mới đổi khuôn thì tự dán lại, không ai phải nhớ tăng số. */
	private static String phienBan(MinecraftServer s, String ma, JsonObject m) {
		CRC32 c = new CRC32();
		c.update(m.toString().getBytes(StandardCharsets.UTF_8));
		for (int i = 0; i < DanSan.SO_MANH; i++) {
			try (InputStream vao = s.getResourceManager().open(DanSan.tep(ma, i))) {
				c.update(vao.readAllBytes());
			} catch (IOException | RuntimeException e) {
				khong("thieu khuon " + DanSan.tep(ma, i) + " (" + e + ")");
				return "";
			}
		}
		return Long.toHexString(c.getValue());
	}

	// ---------- Nhịp ----------
	private static void nhip() {
		long han = System.nanoTime() + MS * 1_000_000L;
		for (int i = 0; i < O.length; i++) {
			SanMuon m = O[i];
			if (m == null) continue;
			try {
				if (m.daTra) {
					if (m.viec.coNguoi()) continue;
					O[i] = null;
					m.viec.donThucThe();
					m.viec.traVe();
				} else if (!m.hong && !m.viec.xong() && System.nanoTime() < han) {
					m.dan(han);
					m.inGio(i);
				}
			} catch (RuntimeException e) {
				// bên mượn thấy xong() mãi là sai thì tự trả; vé và ô được dọn ở nhánh trên
				Khoi2.LOG.error("[San] {} o {} {}", m.ma, i, m.daTra ? "don loi" : "dan hong", e);
				if (m.daTra) m.viec.traVe();
				else if (!(e instanceof DanSan.ChuaNap)) HONG.add(m.ma);
				m.hong = true;
			}
		}
	}

	// ---------- Bài thử trong game ----------
	/** Mượn, dán, trả; mượn lại không dán; đục một ô rồi mượn lại thì được vá. Cần chiều thapdem:san, khuôn sân và công tắc mien. */
	private static void baiThu(BaiThu2.Bai b) {
		SanMuon[] m = {null};
		int[] dau = {0};
		String[] ma = {""};
		boolean cu = Bat.co("mien");
		b.lam(() -> b.lenh("congtac mien bat"));
		if (!cu) b.don(() -> b.lenh("congtac mien tat"));
		b.don(() -> {
			if (m[0] != null) m[0].tra();
		});
		for (int l = 0; l < 3; l++) {
			int luot = l;
			b.doi("muon duoc san, luot " + l, 40, () -> (m[0] = (SanMuon) Noi.san.muon(b.s.overworld(), ma[0])) != null);
			b.lam(() -> {
				ma[0] = m[0].ma;
				dau[0] = Nhip2.tick();
			});
			b.doi("san xong, luot " + l, 1200, () -> m[0].xong());
			b.lam(() -> {
				String thay = "san " + ma[0] + ", dan: " + m[0].viec.daDan() + ", " + (Nhip2.tick() - dau[0]) + " tick";
				// lượt 0 có dán hay không là tuỳ ô đã có sẵn sân ấy từ lần chạy trước chưa
				if (luot == 0) Khoi2.LOG.info("[Thu] [San] bai thu luot 0: {}", thay);
				else b.kiem(luot == 1 ? "muon lai khong dan lai" : "bi duc thi dan lai", m[0].viec.daDan() == (luot == 2), thay);
				BlockPos san = BlockPos.containing(m[0].be.getFirst()).below();
				b.kiem("co san duoi be hoi sinh", !m[0].w.getBlockState(san).isAir(), m[0].w.getBlockState(san));
				if (luot == 1) m[0].w.setBlock(san, Blocks.AIR.defaultBlockState(), 2);
				m[0].tra();
			});
			b.doi("tra o, luot " + l, 40, () -> {
				for (SanMuon x : O) if (x == m[0]) return false;
				return true;
			});
		}
	}
}
