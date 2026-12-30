package dq2congtrinh;

import com.google.gson.JsonObject;
import dq2nen.Bat;
import dq2nen.Chu;
import dq2nen.Kho2;
import dq2nen.NguyenLieu;
import dq2nen.Nhip2;
import dq2nen.Noi;
import dq2nen.So2;
import dq2nen.loi.Json2;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.Khoi;
import dqchung.Man;
import dqchung.Nut;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Làng: không đánh nhau, hồi máu chậm, đổi nguyên liệu có trần mỗi ngày game và nghe tin đồn về chỗ chưa tìm ra. Phiên không bao giờ xong. */
public final class ViecLang implements KieuViec {
	/** Đưa soTu nguyên liệu tu, lấy soRa nguyên liệu ra. */
	record TiGia(String tu, int soTu, String ra, int soRa) {}

	/** Đổi đi rồi đổi về luôn lỗ; Mảnh Thiên Đăng và Sáp Rạng Đông chỉ đổi xuống để không mua được đồ của boss. */
	static final List<TiGia> DOI = List.of(
		new TiGia("tro_canh", 12, "dong_an", 1),
		new TiGia("dong_an", 1, "tro_canh", 6),
		new TiGia("dong_an", 8, "than_hon", 1),
		new TiGia("than_hon", 1, "dong_an", 4),
		new TiGia("dong_an", 6, "trang_su", 1),
		new TiGia("trang_su", 1, "dong_an", 2),
		new TiGia("manh_thien_dang", 1, "than_hon", 3),
		new TiGia("sap_rang_dong", 1, "manh_thien_dang", 2));
	static final int TRAN_NGAY = 20;
	private static final String TRANG = "ct.lang";
	private static final int NHIP_HOI_MAU = 8, NGHI_TIN = 1200;
	/** Người đang đứng trong từng làng có phiên. */
	private static final Map<String, Set<UUID>> TRONG = new HashMap<>();
	private static final Map<UUID, Integer> TIN_LUC = new HashMap<>();

	static void dangTrang() {
		So2.trang(TRANG, "Công trình", "Đổi đồ ở làng", "minecraft:emerald", () -> Bat.co("nd.congtrinh") && !TRONG.isEmpty(), ViecLang::ve, ViecLang::bamTrang);
	}

	static void quen(ServerPlayer p) {
		TRONG.values().forEach(s -> s.remove(p.getUUID()));
		TIN_LUC.remove(p.getUUID());
	}

	static void quenHet() {
		TRONG.clear();
		TIN_LUC.clear();
	}

	/** Số lượt đã đổi trong ngày nay; sang ngày khác thì đếm lại. */
	static long daDoi(long ngayLuu, long soLuu, long nay) {
		return ngayLuu == nay ? Math.max(0, soLuu) : 0;
	}

	/** Tám hướng, x dương là đông, z dương là nam. */
	static String huong(double dx, double dz) {
		String[] ten = {"đông", "đông nam", "nam", "tây nam", "tây", "tây bắc", "bắc", "đông bắc"};
		return ten[Math.floorMod((int) Math.round(Math.atan2(dz, dx) / (Math.PI / 4)), 8)];
	}

	private static boolean oLang(ServerPlayer p) {
		return TRONG.values().stream().anyMatch(s -> s.contains(p.getUUID()));
	}

	private static long ngay(ServerPlayer p) {
		return Math.floorDiv(p.level().getServer().overworld().getOverworldClockTime(), 24000L);
	}

	private static long conLuot(ServerPlayer p) {
		return Math.max(0, TRAN_NGAY - daDoi(HoSo.docSo(p, "ct.doi.ngay"), HoSo.docSo(p, "ct.doi.so"), ngay(p)));
	}

	private static void ve(ServerPlayer p, Man m) {
		if (!oLang(p)) {
			m.them(Khoi.dong("Đứng trong làng mới đổi được."));
			return;
		}
		long con = conLuot(p);
		m.them(Khoi.dong("Hôm nay còn " + con + " lượt đổi. Sáng hôm sau trong game lại đủ " + TRAN_NGAY + " lượt."));
		for (int i = 0; i < DOI.size(); i++) {
			TiGia g = DOI.get(i);
			long co = NguyenLieu.co(p, g.tu);
			String chu = g.soTu + " " + NguyenLieu.ten(g.tu) + " lấy " + g.soRa + " " + NguyenLieu.ten(g.ra) + " (bạn có " + co + ")";
			m.them(Khoi.muc(chu).nut(new Nut("doi:" + i, "Đổi", con <= 0 || co < g.soTu)));
		}
	}

	private static void bamTrang(ServerPlayer p, String nut) {
		if (!nut.startsWith("doi:")) return;
		if (Guc.dangGuc(p) || !oLang(p)) {
			Chu.chat(p, Guc.dangGuc(p) ? Guc.CHUA_DUNG : "Đứng trong làng mới đổi được.", ChatFormatting.YELLOW);
			return;
		}
		for (int i = 0; i < DOI.size(); i++) if (nut.equals("doi:" + i)) doi(p, DOI.get(i));
		So2.moTrang(p, TRANG);
	}

	private static void doi(ServerPlayer p, TiGia g) {
		long con = conLuot(p);
		if (con <= 0) {
			Chu.chat(p, "Hôm nay quầy đã đổi đủ cho bạn rồi.", ChatFormatting.YELLOW);
			return;
		}
		if (!NguyenLieu.tru(p, Map.of(g.tu, (long) g.soTu))) {
			Chu.chat(p, "Bạn chưa đủ " + NguyenLieu.ten(g.tu) + ".", ChatFormatting.YELLOW);
			return;
		}
		NguyenLieu.cong(p, g.ra, g.soRa);
		HoSo.ghiSo(p, "ct.doi.ngay", ngay(p));
		HoSo.ghiSo(p, "ct.doi.so", TRAN_NGAY - con + 1);
		Chu.chat(p, "Đổi xong: nhận " + g.soRa + " " + NguyenLieu.ten(g.ra) + ".", ChatFormatting.GREEN);
	}

	/** Kể về công trình gần nhất người này chưa tìm ra; nghe được chuyện rồi thì phải chờ mới hỏi tiếp. */
	private static void tinDon(Cho c, ServerPlayer p) {
		Integer luc = TIN_LUC.get(p.getUUID());
		if (luc != null && Nhip2.tick() - luc < NGHI_TIN) {
			Chu.chat(p, "Chuyện mới thì phải đợi một lát nữa.", ChatFormatting.GRAY);
			return;
		}
		// mã rỗng: hỏi nơi gần nhất chưa tìm ra. Hỏi từng mã thì hầu như luôn hụt, vì mỗi phút chỉ dò được một mã trong 280
		if (Noi.noi.hoi(p, c.w(), p.blockPosition(), "", ViecLang::ke)) Chu.nhanh(p, "Mấy người trong làng hỏi nhau xem ai vừa đi xa về...", ChatFormatting.GRAY);
	}

	private static void ke(ServerPlayer p, @Nullable BlockPos o) {
		if (o == null) {
			Chu.nhanh(p, "Chưa ai có chuyện gì mới để kể, lát nữa hỏi lại nhé.", ChatFormatting.GRAY);
			return;
		}
		TIN_LUC.put(p.getUUID(), Nhip2.tick());
		double dx = o.getX() - p.getX(), dz = o.getZ() - p.getZ();
		long xa = Math.max(50, Math.round(Math.hypot(dx, dz) / 50) * 50);
		String ma = ChiMuc.maTai(o);
		JsonObject t = ma == null ? null : Kho2.mot("congtrinh", ma);
		Chu.chat(p, "Có người kể: về phía " + huong(dx, dz) + ", cách chừng " + xa + " khối, có " + (t == null ? "một chỗ lạ" : Json2.chu(t, "ten", "một chỗ lạ")) + ".", ChatFormatting.AQUA);
	}

	@Override
	public Phien mo(Cho c, ServerPlayer nguoiDau) {
		List<Vec3> o = ViecDiTich.diem(c, 2, 2, "be");
		ViecCT.moc(c, 0, o.get(0), "emerald_block", "Quầy đổi đồ");
		ViecCT.moc(c, 1, o.get(1), "bell", "Nghe tin đồn");
		return new Phien() {
			private int dem;

			@Override
			public KetQua nhip(int tuoi, List<ServerPlayer> trong) {
				Set<UUID> ai = new HashSet<>();
				for (ServerPlayer p : trong) ai.add(p.getUUID());
				TRONG.put(c.khoa(), ai);
				if (++dem % NHIP_HOI_MAU == 0) for (ServerPlayer p : trong)
					if (p.isAlive() && !Guc.dangGuc(p) && p.getHealth() < p.getMaxHealth() && Nhip2.tuGiaoChien(p) >= 100) p.heal(1.0F);
				return KetQua.DANG;
			}

			@Override
			public void bam(ServerPlayer p, int i) {
				if (Guc.dangGuc(p)) return;
				if (i == 0) {
					TRONG.computeIfAbsent(c.khoa(), k -> new HashSet<>()).add(p.getUUID());
					So2.moTrang(p, TRANG);
				} else if (i == 1) tinDon(c, p);
			}

			@Override
			public String nhac() {
				return "Làng yên, nghỉ lại cho lành vết thương. Ghé quầy đổi nguyên liệu hoặc nghe tin đồn.";
			}

			@Override
			public void don() {
				TRONG.remove(c.khoa());
				ViecCT.goMoc(c);
			}
		};
	}
}
