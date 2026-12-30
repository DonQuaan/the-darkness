package dq2quai;

import com.google.gson.JsonObject;
import dq2nen.Bat;
import dq2nen.Chu;
import dq2nen.Goi2;
import dq2nen.He;
import dq2nen.Kho2;
import dq2nen.LopDon;
import dq2nen.Mon2;
import dq2nen.Nhip2;
import dq2nen.Noi;
import dq2nen.Qua2;
import dq2nen.So2;
import dq2nen.Vung;
import dq2nen.loi.Json2;
import dq2nen.loi.LuatDon;
import dqchung.HoSo;
import dqchung.Khoi;
import dqchung.Man;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.ToLongFunction;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.jspecify.annotations.Nullable;

/**
 * Sổ săn loài: trang theo vùng trong Sổ Thắp Đêm, mỗi loài mở dần theo số lần hạ, đủ cả vùng ở một mốc thì có quà. Số lần hạ do khung quái
 * ghi ở khoá "quai.&lt;mã&gt;"; lớp này chỉ đọc. Loài hiền luôn hiện và không tính vào mốc, để không ai phải giết bạn hiền cho đủ sổ.
 */
final class SoSan implements Goi2 {
	private static final String TRANG = "sosan";
	static final int MOI_TRANG = 8;
	private static final Map<UUID, Xem> XEM = new HashMap<>();

	/** Vùng và trang người chơi đang xem. */
	record Xem(String vung, int trang) {}

	/** Một mốc: số lần hạ mỗi loài, và quà khi cả vùng đạt. */
	record Nac(int moc, String qua, int so) {}

	@Override
	public void dangKy() {
		So2.trang(TRANG, "Khám phá", "Sổ săn loài", "minecraft:spyglass", () -> Bat.co("nd.quai"), SoSan::ve, SoSan::bam);
		Nhip2.HA_QUAI.add(SoSan::haQuai);
		LopDon.them("dq2quai.sosan", LuatDon.CO_CHE, SoSan::he);
		Nhip2.RA.add(p -> XEM.remove(p.getUUID()));
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> XEM.clear());
	}

	// ---------- Số liệu ----------
	/** Khối "so" của một tệp coche trong gói; rỗng khi thiếu, để nơi đọc dùng số mặc định. */
	static JsonObject so(String coche) {
		JsonObject o = Kho2.mot("coche", coche);
		return o != null && o.has("so") ? o.getAsJsonObject("so") : new JsonObject();
	}

	static List<Nac> cacNac() {
		JsonObject s = so("so_san_loai");
		return List.of(new Nac(Json2.nguyen(s, "moc1", 1), Json2.chu(s, "qua1", "nl:trang_su"), Json2.nguyen(s, "so1", 3)),
			new Nac(Json2.nguyen(s, "moc2", 10), Json2.chu(s, "qua2", "nl:dong_an"), Json2.nguyen(s, "so2", 8)),
			new Nac(Json2.nguyen(s, "moc3", 50), Json2.chu(s, "qua3", "nl:manh_thien_dang"), Json2.nguyen(s, "so3", 2)));
	}

	static boolean hien(JsonObject loai) {
		return Json2.chu(loai, "loai", "").equals("hien");
	}

	/** Mọi loài của một vùng theo thứ tự mã, loài hiền xếp cuối. */
	static List<String> cuaVung(Map<String, JsonObject> quai, String vung) {
		List<String> ra = new ArrayList<>(), ban = new ArrayList<>();
		quai.forEach((ma, o) -> {
			if (Json2.chu(o, "vung", "").equals(vung)) (hien(o) ? ban : ra).add(ma);
		});
		ra.addAll(ban);
		return ra;
	}

	/** Loài của vùng được tính vào mốc. */
	static List<String> canSan(Map<String, JsonObject> quai, String vung) {
		return cuaVung(quai, vung).stream().filter(ma -> !hien(quai.get(ma))).toList();
	}

	static int daDat(List<String> ds, ToLongFunction<String> dem, int moc) {
		int n = 0;
		for (String ma : ds) if (dem.applyAsLong(ma) >= moc) n++;
		return n;
	}

	/** Số mốc liền nhau mà mọi loài trong danh sách đã đạt; danh sách rỗng thì 0. */
	static int bacVung(List<String> ds, ToLongFunction<String> dem, List<Nac> nac) {
		int bac = 0;
		while (!ds.isEmpty() && bac < nac.size() && daDat(ds, dem, nac.get(bac).moc()) == ds.size()) bac++;
		return bac;
	}

	/** Lần hạ này có đưa số từ truoc qua mốc không (truoc có thể đã gồm lần này). */
	static boolean vuaQua(long truoc, long nay, int moc) {
		return moc <= nay && (moc > truoc || moc == nay);
	}

	static double gay(long daHa, int moc, double he) {
		return daHa >= moc ? he : 1;
	}

	static int kepTrang(int trang, int so) {
		return Math.max(0, Math.min(trang, (Math.max(1, so) - 1) / MOI_TRANG));
	}

	/** Tên hệ đánh khắc được hệ này; rỗng khi không hệ nào khắc. */
	static String heKhac(String he) {
		for (String h : He.TAM_HE) if (He.cua(h).khac().equals(he)) return He.cua(h).ten();
		return "";
	}

	/** Hình thân là trứng gọi của nó; riêng pháp sư ảo ảnh không có trứng nên lấy cây cung nó cầm. */
	static String hinh(String than) {
		return than.equals("illusioner") ? "minecraft:bow" : "minecraft:" + than + "_spawn_egg";
	}

	/** Phần chữ của một loài: dòng đầu là tên, các dòng sau mở dần theo số lần hạ. */
	static List<String> dong(JsonObject o, long n, List<Nac> nac) {
		String ten = Json2.chu(o, "ten", Json2.chu(o, "ma", ""));
		if (hien(o)) return List.of(ten, "Bạn hiền, không cần hạ.", Json2.chu(o, "y_tuong", ""));
		int m1 = nac.get(0).moc(), m2 = nac.get(1).moc(), m3 = nac.get(2).moc();
		if (n < m1) return List.of("Loài chưa ghi tên", "Nơi gặp: " + Json2.chu(o, "noi_gap", ""));
		List<String> ra = new ArrayList<>();
		ra.add(ten + " (đã hạ " + n + ")");
		if (n < m2) {
			ra.add("Hạ đủ " + m2 + " con để hiểu cách nó đánh.");
			return ra;
		}
		ra.add(Json2.chu(o, "y_tuong", ""));
		ra.add("Điểm yếu: " + Json2.chu(o, "diem_yeu", ""));
		if (n < m3) {
			ra.add("Hạ đủ " + m3 + " con để biết nó mang gì và sợ hệ nào.");
			return ra;
		}
		ra.add("Chiến lợi phẩm: " + String.join(", ", Json2.dsChu(o, "chien_loi_pham")));
		String he = Json2.chu(o, "he", "tro");
		ra.add("Thuộc hệ " + He.cua(he).ten() + ", sợ món hệ " + heKhac(he) + ". Bạn đã thuộc loài này nên đánh nó đau hơn.");
		return ra;
	}

	/** Người hạ là bạn: đặt tên loài làm chủ ngữ thì đọc thành con quái vừa hạ người. */
	static String baoMoc(String ten, int moc) {
		return "Sổ săn loài: bạn đã hạ " + moc + " con " + ten + ", trang của loài này mở thêm.";
	}

	// ---------- Trong game ----------
	static long daHa(ServerPlayer p, String ma) {
		return HoSo.docSo(p, Mon2.khoa("quai." + ma));
	}

	private static double he(LopDon.Don d) {
		if (!d.nguoiDanh() || d.nguon().getEntity() != d.nguoi() || !Bat.co("nd.quai")) return 1;
		String ma = Noi.quai.ma(d.doi());
		return ma.isEmpty() ? 1 : gay(daHa(d.nguoi(), ma), cacNac().get(2).moc(), Json2.so(so("so_san_loai"), "gay", 1.05));
	}

	private static void haQuai(ServerPlayer p, LivingEntity e, DamageSource nguon) {
		String ma = Noi.quai.ma(e);
		if (ma.isEmpty() || !Bat.co("nd.quai") || DqQuai2.conPhu(e.entityTags())) return;
		JsonObject o = Kho2.mot("quai", ma);
		if (o == null || hien(o)) return;
		long truoc = daHa(p, ma);
		// khung quái cộng số ở cùng sự kiện này, nên đọc lại ở tick sau
		Nhip2.sau(1, () -> {
			if (p.isRemoved()) return; // mở trang sổ sẽ xét quà lại
			long nay = daHa(p, ma);
			for (Nac m : cacNac()) if (vuaQua(truoc, nay, m.moc()))
				Chu.chat(p, baoMoc(Json2.chu(o, "ten", ma), m.moc()), ChatFormatting.GOLD);
			xet(p, Json2.chu(o, "vung", ""));
		});
	}

	/** Trao quà các mốc vùng mới đạt, mỗi mốc một lần. */
	private static void xet(ServerPlayer p, String vung) {
		List<Nac> nac = cacNac();
		String khoa = "sosan.v." + vung;
		int da = (int) HoSo.docSo(p, khoa), dat = bacVung(canSan(Kho2.tatCa("quai"), vung), ma -> daHa(p, ma), nac);
		for (int i = da; i < dat; i++) {
			HoSo.ghiSo(p, khoa, i + 1);
			Qua2.trao(p, nac.get(i).qua(), nac.get(i).so(), "sổ săn " + Vung.ten(vung));
		}
	}

	private static void ve(ServerPlayer p, Man man) {
		Map<String, JsonObject> quai = Kho2.tatCa("quai");
		List<Nac> nac = cacNac();
		ToLongFunction<String> dem = ma -> daHa(p, ma);
		Xem x = XEM.get(p.getUUID());
		if (x == null) {
			man.them(Khoi.dong("Hạ " + nac.get(0).moc() + " con thì ghi tên, " + nac.get(1).moc() + " con thì hiểu nó, " + nac.get(2).moc()
				+ " con thì biết nó sợ gì. Cả vùng cùng đạt một mốc thì có quà."));
			for (String v : Vung.TAT) {
				List<String> ds = canSan(quai, v);
				if (ds.isEmpty()) continue;
				xet(p, v);
				man.them(Khoi.muc(Vung.ten(v) + ": đã ghi tên " + daDat(ds, dem, nac.get(0).moc()) + "/" + ds.size() + " loài").mon("minecraft:map").nut("v:" + v + ":0", "Xem"));
			}
			return;
		}
		List<String> ds = cuaVung(quai, x.vung()), san = canSan(quai, x.vung());
		xet(p, x.vung());
		int bac = bacVung(san, dem, nac), trang = kepTrang(x.trang(), ds.size());
		man.them(Khoi.the(Vung.ten(x.vung())).mau("gold"));
		if (bac < nac.size() && !san.isEmpty()) {
			Nac toi = nac.get(bac);
			int co = daDat(san, dem, toi.moc());
			man.them(Khoi.thanh("Mốc " + toi.moc() + " lần: " + co + "/" + san.size() + " loài", (double) co / san.size()));
		} else man.them(Khoi.dong("Đã thuộc hết mọi loài cần săn ở vùng này.").mau("green"));
		for (String ma : ds.subList(trang * MOI_TRANG, Math.min(ds.size(), (trang + 1) * MOI_TRANG))) {
			JsonObject o = quai.get(ma);
			long n = dem.applyAsLong(ma);
			List<String> chu = dong(o, n, nac);
			String mon = hien(o) || n >= nac.get(0).moc() ? hinh(Json2.chu(o, "than", "")) : "minecraft:paper";
			man.them(Khoi.the(chu.getFirst()).mon(mon));
			for (String c : chu.subList(1, chu.size())) man.them(Khoi.dong(c).mau("gray"));
		}
		if (trang > 0) man.nut("v:" + x.vung() + ":" + (trang - 1), "Trang trước");
		if ((trang + 1) * MOI_TRANG < ds.size()) man.nut("v:" + x.vung() + ":" + (trang + 1), "Trang sau");
		man.nut("goc", "Chọn vùng khác");
	}

	/** Đọc nút "v:&lt;vùng&gt;:&lt;trang&gt;"; nút lạ, vùng lạ thì null. */
	static @Nullable Xem docNut(String nut) {
		String[] x = nut.split(":");
		if (x.length != 3 || !x[0].equals("v") || !Vung.TAT.contains(x[1]) || !x[2].matches("\\d{1,3}")) return null;
		return new Xem(x[1], Integer.parseInt(x[2]));
	}

	private static void bam(ServerPlayer p, String nut) {
		Xem x = docNut(nut);
		if (x != null) XEM.put(p.getUUID(), x);
		else if (nut.equals("goc")) XEM.remove(p.getUUID());
		else return;
		So2.moTrang(p, TRANG);
	}
}
