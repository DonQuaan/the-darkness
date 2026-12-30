package dq2coche;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dq2coche.CcDaiVinhDanhBoss.LuatDai;
import dq2nen.Chu;
import dq2nen.CoChe;
import dq2nen.KhungCoChe;
import dq2nen.Kho2;
import dq2nen.NguyenLieu;
import dq2nen.Nhip2;
import dq2nen.Noi;
import dq2nen.loi.Json2;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.Khoi;
import dqchung.Man;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Liên trảm ba chúa: ba boss nối nhau tại một chỗ. Giữa hai trận có quãng nghỉ để mỗi người chọn một phước; thưởng nhân theo số chúa đã hạ và trao
 * ngay sau từng trận, nên đứt chuỗi không mất phần đã có. Ngã thật thì mất phước, quay lại vòng vẫn đánh tiếp được.
 */
public final class CcLienTramBaChua implements CoChe {
	private final List<ChuoiLienTram> dang = new ArrayList<>();

	@Override
	public void mo(KhungCoChe k) {
		k.dongServer(dang::clear);
		k.lopDon(d -> {
			ChuoiLienTram c = dang.isEmpty() ? null : cua(d.nguoi());
			if (c == null || !c.danh) return 1;
			ServerPlayer p = d.nguoi();
			return LuatLienTram.heSo(c.phuoc.getOrDefault(p.getUUID(), List.of()), d.nguoiDanh(), p.getHealth() < p.getMaxHealth() * 0.5, p.isCrouching(), p.distanceTo(d.doi()) <= 3, Nhip2.tick() - c.luc < 400);
		});
		k.danhTrung((p, e, s, st) -> {
			ChuoiLienTram c = dang.isEmpty() ? null : cua(p);
			if (c != null && c.danh && c.phuoc.getOrDefault(p.getUUID(), List.of()).contains("hut") && k.hoi(p, "hut", 20)) p.heal(1);
		});
		k.chet(p -> {
			for (ChuoiLienTram c : dang) if (c.phuoc.containsKey(p.getUUID())) c.phuoc.put(p.getUUID(), new ArrayList<>());
		});
		k.vao(p -> k.sau(100, () -> {
			if (!p.hasDisconnected() && k.soTheGioi().remove(p.getStringUUID()) instanceof JsonArray no) {
				k.ghi();
				for (JsonElement e : no) thuong(k, p, e.getAsJsonObject());
			}
		}));
		k.trang("minecraft:wither_skeleton_skull", (p, m) -> ve(k, p, m), (p, nut) -> {
			ChuoiLienTram c = cua(p);
			boolean chu = c != null && c.chu.equals(p.getUUID());
			if (nut.equals("vao") && c == null) {
				String loi = vao(k, p);
				if (loi.isEmpty()) return;
				Chu.nhanh(p, loi, ChatFormatting.YELLOW);
			} else if (nut.equals("goi") && chu && !c.danh) c.nghi = Math.min(c.nghi, 6); // chừa đúng 5 giây báo trước
			else if (nut.equals("dung") && chu) c.dut("Chủ chuỗi cho dừng");
			else if (nut.startsWith("p:") && c != null && c.moiChon(p.getUUID()).contains(nut.substring(2))) c.nhan(p.getUUID(), nut.substring(2));
			k.moTrang(p);
		});
	}

	private void ve(KhungCoChe k, ServerPlayer p, Man m) {
		ChuoiLienTram c = cua(p);
		List<String> ds = c != null ? c.ds : LuatLienTram.baChua(kho(), p.getUUID().hashCode() + HoSo.docSo(p, k.khoa("luot")));
		m.them(Khoi.the(c == null ? "Ba chúa nối nhau tại chỗ bạn đứng. Thưởng nhân lên sau mỗi con và trao ngay. Cả vòng không còn ai đứng trong mười giây thì đứt chuỗi."
			: c.danh ? "Đang đánh chúa thứ " + (c.daHa + 1) + "." : "Chúa kế tới sau " + c.nghi + " giây.").mon("minecraft:wither_skeleton_skull").mau("gold"));
		for (int i = 0; i < ds.size(); i++) m.them(Khoi.muc((i + 1) + ". " + LuatDai.ten(ds.get(i)) + ", hạng " + Json2.chu(Kho2.mot("boss", ds.get(i)), "hang", "B") + ", thưởng x" + Math.round(LuatLienTram.heThuong(i + 1, k.so("nhan", 1.5)) * 100) / 100.0).mau(c != null && i < c.daHa ? "green" : "white"));
		if (c == null) {
			m.them(Khoi.dong("Bạn đã trọn " + HoSo.docSo(p, k.khoa("tron")) + " chuỗi. Mỗi lượt vào là một bộ ba khác."));
			if (ds.size() == 3) m.nut("vao", "Vào chuỗi ở đây");
			else m.them(Khoi.dong("Chưa đủ ba chúa để nối chuỗi."));
			return;
		}
		for (String x : c.phuoc.getOrDefault(p.getUUID(), List.of())) m.them(Khoi.dong("Đang có " + LuatLienTram.PHUOC.get(x)).mau("aqua"));
		for (String x : c.moiChon(p.getUUID())) m.them(Khoi.muc(LuatLienTram.PHUOC.get(x)).mon("minecraft:glow_berries").nut("p:" + x, "Chọn"));
		if (c.chu.equals(p.getUUID())) {
			if (!c.danh) m.nut("goi", "Gọi chúa kế sớm");
			m.nut("dung", "Dừng chuỗi");
		}
	}

	/** Phần của một người sau một chúa; o: m mã boss, t chúa thứ mấy, r đã trọn chuỗi. */
	private static void thuong(KhungCoChe k, ServerPlayer p, JsonObject o) {
		boolean tron = Json2.co(o, "r", false);
		if (tron) HoSo.congSo(p, k.khoa("tron"), 1);
		if (k.tranGio(p, "thuong", 1, k.nguyen("tran_gio", 6)) == 0) {
			Chu.chat(p, "Giờ chơi này bạn đã nhận đủ thưởng liên trảm, đánh tiếp thì chỉ tính chuỗi.", ChatFormatting.YELLOW);
			return;
		}
		JsonObject b = Kho2.mot("boss", Json2.chu(o, "m", ""));
		double he = LuatLienTram.heThuong(Json2.nguyen(o, "t", 1), k.so("nhan", 1.5)) * NguyenLieu.heSo(p);
		if (b != null && b.get("thuong") instanceof JsonObject t) for (var e : t.entrySet()) k.qua(p, "nl:" + e.getKey(), (int) NguyenLieu.lamTron(e.getValue().getAsDouble() * he, p.getRandom().nextDouble()));
		if (tron) k.qua(p, "nl:sap_rang_dong", k.nguyen("tron", 2));
	}

	private String vao(KhungCoChe k, ServerPlayer p) {
		List<String> ds = LuatLienTram.baChua(kho(), p.getUUID().hashCode() + HoSo.docSo(p, k.khoa("luot")));
		Vec3 cho = CcKyUcTranDanh.choTha(p, 8);
		String vuong = ds.size() < 3 ? "Chưa đủ ba chúa để nối chuỗi." : CcKyUcTranDanh.vuong(k, p, cho, 48);
		if (!vuong.isEmpty()) return vuong;
		ChuoiLienTram c = new ChuoiLienTram(k, dang, ds, p, cho);
		if (!c.goi()) return "Chúa chưa tới được, đợi trận gần đây xong hoặc đổi chỗ.";
		k.hoi(p, "goi", k.nguyen("hoi", 600));
		HoSo.congSo(p, k.khoa("luot"), 1);
		dang.add(c);
		Nhip2.lap(20, 3600, i -> {
			boolean con = false;
			try {
				return con = c.nhip(i);
			} finally {
				if (!con) dang.remove(c);
			}
		});
		return "";
	}

	private @Nullable ChuoiLienTram cua(ServerPlayer p) {
		for (ChuoiLienTram c : dang) if (c.phuoc.containsKey(p.getUUID()) && c.trong(p)) return c;
		return null;
	}

	private static Map<String, String> kho() {
		Map<String, String> ra = new LinkedHashMap<>();
		Kho2.tatCa("boss").forEach((ma, o) -> {
			if (!Json2.co(o, "nhap", false)) ra.put(ma, Json2.chu(o, "hang", "B"));
		});
		return ra;
	}

	/** Một chuỗi đang chạy: người trong vòng, quãng nghỉ, phước từng người đã chọn, trả thưởng. */
	static final class ChuoiLienTram {
		private final KhungCoChe k;
		private final List<ChuoiLienTram> dang;
		final Map<UUID, List<String>> phuoc = new HashMap<>();
		private final Map<UUID, Integer> chon = new HashMap<>();
		final List<String> ds;
		final UUID chu;
		final ServerLevel w;
		final Vec3 cho;
		private UUID tran;
		int daHa, nghi, luc, vang, hut;
		boolean danh, xong;

		ChuoiLienTram(KhungCoChe k, List<ChuoiLienTram> dang, List<String> ds, ServerPlayer p, Vec3 cho) {
			this.k = k;
			this.dang = dang;
			this.ds = ds;
			this.cho = cho;
			chu = p.getUUID();
			w = p.level();
			phuoc.put(chu, new ArrayList<>());
		}

		boolean trong(ServerPlayer p) {
			return w == p.level() && p.isAlive() && !p.isSpectator() && p.position().distanceTo(cho) <= k.so("tam", 48);
		}

		/** Mỗi giây một lần: đếm người trong vòng, đếm nghỉ, gọi chúa kế. */
		boolean nhip(int i) {
			if (xong) return false;
			List<ServerPlayer> gan = w.players().stream().filter(p -> trong(p) && !Guc.dangGuc(p)).toList();
			gan.forEach(p -> phuoc.computeIfAbsent(p.getUUID(), u -> new ArrayList<>()));
			vang = gan.isEmpty() ? vang + 1 : 0;
			String vi = !k.bat() ? "Liên trảm vừa tạm nghỉ" : vang >= 10 ? "Không còn ai trong vòng" : i >= 3598 ? "Đã quá một giờ" : "";
			if (!vi.isEmpty()) dut(vi);
			else if (!danh && --nghi <= 0) {
				for (ServerPlayer p : gan) moiChon(p.getUUID()).stream().findFirst().ifPresent(x -> nhan(p.getUUID(), x)); // chưa chọn thì nhận phước đầu
				if (goi()) hut = 0;
				else if (++hut >= 6) dut("Chúa kế không tới được");
				else nghi = 5; // máy bận hoặc có trận khác ngay cạnh: thử lại sau, đừng bắt người chơi mất chuỗi
			} else if (!danh && nghi == 5 && hut == 0) for (ServerPlayer p : gan) Chu.nhanh(p, LuatDai.ten(ds.get(daHa)) + " tới sau 5 giây, lùi khỏi giữa sân.", ChatFormatting.RED);
			return !xong;
		}

		boolean goi() {
			tran = UUID.randomUUID();
			luc = Nhip2.tick();
			danh = Noi.boss.goi(ds.get(daHa), w, cho, k.so("mau", 0.6), k.so("st", 0.9), tran, (ha, cong) -> {
				danh = false;
				if (ha) thang(cong); // kể cả khi chuỗi vừa bị dừng đúng lúc chúa ngã
				else dut("Chúa bỏ đi");
			});
			return danh;
		}

		private void thang(Set<UUID> cong) {
			daHa++;
			nghi = k.nguyen("nghi", 45);
			boolean tron = daHa >= ds.size();
			String ma = ds.get(daHa - 1);
			for (UUID u : cong) {
				JsonObject o = new JsonObject();
				o.addProperty("m", ma);
				o.addProperty("t", daHa);
				o.addProperty("r", tron);
				if (w.getServer().getPlayerList().getPlayer(u) instanceof ServerPlayer p) thuong(k, p, o);
				else { // đã thoát: ghi nợ, vào lại thì trả và vẫn tính vào trần mỗi giờ chơi
					if (!k.soTheGioi().has(u.toString())) k.soTheGioi().add(u.toString(), new JsonArray());
					k.soTheGioi().getAsJsonArray(u.toString()).add(o);
					k.ghi();
				}
			}
			if (xong) return;
			if (tron) ket("Trọn chuỗi ba chúa! Lần sau là một bộ ba khác.", ChatFormatting.GOLD);
			else for (ServerPlayer p : w.players()) if (phuoc.containsKey(p.getUUID()) && trong(p)) k.moTrang(p);
		}

		void dut(String vi) {
			if (xong) return;
			xong = true;
			if (danh) Noi.boss.tan(tran); // chúa vừa ngã đúng lúc này thì thang() vẫn chạy và trao phần
			ket(vi + ", chuỗi dừng ở " + daHa + " chúa. Phần thưởng đã nhận vẫn là của bạn.", ChatFormatting.GRAY);
		}

		private void ket(String chu, ChatFormatting mau) {
			xong = true;
			dang.remove(this);
			for (UUID u : phuoc.keySet()) if (w.getServer().getPlayerList().getPlayer(u) instanceof ServerPlayer p) Chu.chat(p, chu, mau);
		}

		/** Các phước người này đang được chọn; rỗng khi đang đánh hoặc đã chọn xong lượt này. */
		List<String> moiChon(UUID u) {
			return danh || chon.getOrDefault(u, 0) >= daHa ? List.of() : LuatLienTram.chonBa(LuatLienTram.PHUOC.keySet(), phuoc.getOrDefault(u, List.of()), u.hashCode() * 31L + luc);
		}

		void nhan(UUID u, String ma) {
			phuoc.computeIfAbsent(u, x -> new ArrayList<>()).add(ma);
			chon.put(u, daHa);
		}
	}

	/** Phần tính của liên trảm, không đụng game. */
	static final class LuatLienTram {
		static final Map<String, String> PHUOC = new LinkedHashMap<>();
		static {
			PHUOC.put("giao", "Mũi Giáo: đánh đau hơn 15 %");
			PHUOC.put("khien", "Khiên Sáp: chịu đòn nhẹ hơn 15 %");
			PHUOC.put("lieu", "Liều Mạng: máu dưới một nửa thì đánh đau hơn 30 %");
			PHUOC.put("vung", "Đứng Vững: cúi người thì chịu đòn nhẹ hơn 30 %");
			PHUOC.put("hut", "Hút Lửa: mỗi giây đánh trúng một đòn thì hồi 1 máu");
			PHUOC.put("mo", "Mở Màn: 20 giây đầu mỗi trận đánh đau hơn 35 %");
			PHUOC.put("sat", "Áp Sát: đứng trong ba khối thì đánh đau hơn 20 %");
		}

		/** Ba chúa khác nhau, sức tăng dần: một hạng B, một hạng A, một hạng S; thiếu hạng nào thì bù bằng con khác. Dưới ba con thì trả rỗng. */
		static List<String> baChua(Map<String, String> kho, long hat) {
			List<String> tron = new ArrayList<>(kho.keySet()), ra = new ArrayList<>();
			Collections.shuffle(tron, new Random(hat));
			for (String h : List.of("B", "A", "S")) tron.stream().filter(x -> h.equals(kho.get(x))).findFirst().ifPresent(ra::add);
			for (String x : tron) if (ra.size() < 3 && !ra.contains(x)) ra.add(x);
			ra.sort(Comparator.comparingInt(x -> "BAS".indexOf(kho.get(x))));
			return ra.size() < 3 ? List.of() : List.copyOf(ra);
		}

		/** Ba phước chưa có, mở lại trang vẫn ra đúng ba phước ấy. */
		static List<String> chonBa(Collection<String> tat, List<String> daCo, long hat) {
			List<String> ds = new ArrayList<>(tat);
			ds.removeAll(daCo);
			Collections.shuffle(ds, new Random(hat));
			return List.copyOf(ds.subList(0, Math.min(3, ds.size())));
		}

		/** Thưởng của chúa thứ thu (từ 1): nhân dồn sau mỗi con. */
		static double heThuong(int thu, double nhan) {
			return Math.pow(nhan, Math.max(0, thu - 1));
		}

		static double heSo(List<String> phuoc, boolean danh, boolean duoiNua, boolean cui, boolean sat, boolean dauTran) {
			double he = 1;
			for (String x : phuoc) he *= switch (x) {
				case "giao" -> danh ? 1.15 : 1;
				case "lieu" -> danh && duoiNua ? 1.3 : 1;
				case "mo" -> danh && dauTran ? 1.35 : 1;
				case "sat" -> danh && sat ? 1.2 : 1;
				case "khien" -> danh ? 1 : 0.85;
				case "vung" -> !danh && cui ? 0.7 : 1;
				default -> 1;
			};
			return he;
		}
	}
}
