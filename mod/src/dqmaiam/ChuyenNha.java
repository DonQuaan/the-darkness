package dqmaiam;

import dqboss.BossApi;
import dqchung.CongTac;
import dqchung.HoSo;
import dqchung.Ngay;
import dqchung.SuKien;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.LongSupplier;
import java.util.function.ToIntFunction;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

/** Ghi, dựng câu, kể chuyện nhà. Sổ giữ mã và tham số, câu dựng lúc xem. */
final class ChuyenNha {
	private static final int GHE_GIAY = 120;
	private static final float LAT_MAU = 6;
	private static final long VE_MS = 24L * 60 * 60 * 1000;
	private static final long[] MOC = {50, 100, 200, 365};
	private static final int CAU_TOI_DA = 140;

	/** Mỗi mã vài mẫu; {ten} = người, {them} = tham số. */
	static final Map<String, List<String>> MAU = Map.ofEntries(
		Map.entry("lap", List.of("{ten} nhóm bếp lửa này thành nhà. Từ nay đi đâu cũng có chỗ để về.",
			"Hôm ấy {ten} đặt tay lên thành bếp và bảo: ở đây nhé. Bếp ấm từ đó.")),
		Map.entry("doi", List.of("{ten} bê cả nếp nhà sang chỗ mới. Tro cũ đã nguội, than mới vừa hồng.",
			"Nhà dời chỗ theo chân {ten}. Chuyện cũ gói ghém mang theo, không sót câu nào.")),
		Map.entry("bac", List.of("{ten} chăm lò lên {them}. Lửa hôm nay đượm hơn hôm qua.",
			"Thêm ít gỗ, thêm ít công: lò nhà ta đã tới {them}, nhờ tay {ten}.")),
		Map.entry("o", List.of("{ten} dọn vào ở cùng. Quanh bếp kê thêm một chỗ ngồi.",
			"Nhà đông thêm một người: {ten} đã treo áo cạnh cửa.")),
		Map.entry("roi", List.of("{ten} dọn đi. Chỗ ngồi quen của bạn ấy vẫn được phủi sạch.",
			"{ten} lên đường tìm chỗ ở khác. Bếp chúc bạn ấy gặp nhiều ngày nắng.")),
		Map.entry("ghe", List.of("{ten} ghé chơi, ngồi hơ tay bên bếp một lúc lâu.",
			"Có tiếng chân quen ngoài hiên: {ten} sang thăm nhà.",
			"{ten} tạt qua, kể dở một chuyện, hẹn lần sau kể nốt.")),
		Map.entry("la", List.of("{them} ghé ngang, xin ngồi nhờ bên bếp.",
			"Hôm ấy nhà có khách: {them}. Lửa được thêm một người ngồi nghe nó reo.")),
		Map.entry("boss", List.of("{ten} góp tay hạ {them}. Tối ấy nồi canh được hâm lại hai lần.",
			"Tin bay về tới nhà: {them} đã ngã, trong số người đứng đó có {ten}.")),
		Map.entry("raid", List.of("{ten} giữ được làng qua cơn cướp phá, lúc về áo còn vương khói.",
			"Tiếng tù và đã tắt. {ten} về, kể rằng làng đêm nay ngủ yên.")),
		Map.entry("ve", List.of("{ten} đã về sau nhiều ngày xa. Bếp nổ lách tách như mừng.",
			"Lâu lắm mới lại thấy {ten} cởi giày bên cửa.")),
		Map.entry("lat", List.of("{ten} lê được về tới nhà khi chỉ còn chút sức. Về đến đây là ổn rồi.",
			"{ten} về, người đầy vết xước. Bếp dành sẵn chỗ ấm nhất.")),
		Map.entry("moc", List.of("Lò này đã tròn {them} ngày. Thành bếp ám khói, sàn mòn theo lối đi quen.",
			"{them} ngày kể từ mồi lửa đầu tiên. Nhà giờ đã có mùi riêng.")));

	/** Cửa sang lát khác và ra ngoài; bài thử thay được. */
	static Function<ServerPlayer, SoNha.@Nullable Lo> trongNha = Bep::trongNha;
	static ToIntFunction<ServerPlayer> nghiLien = HoiAm::nghiLien;
	static LongSupplier ngay = () -> Ngay.homNay(DqMaiAm.may);
	static BiConsumer<ServerPlayer, Component> noi = (p, c) -> p.sendSystemMessage(c.copy().withStyle(x -> x.withInsertion("qt:hien")));

	/** Người không ở lò này đang ở trong vùng nhà: {id lò, giây liền}. */
	private static final Map<UUID, int[]> KHACH_BAN = new HashMap<>();
	/** Nhịp trước người này có ở trong vùng nhà mình không. */
	private static final Map<UUID, Boolean> TRONG_NHA = new HashMap<>();
	private static long ngayTruoc = Long.MIN_VALUE;

	private ChuyenNha() {}

	static void dangKy() {
		ServerPlayerEvents.LEAVE.register(p -> quen(p.getUUID()));
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			KHACH_BAN.clear();
			TRONG_NHA.clear();
			ngayTruoc = Long.MIN_VALUE;
		});
		SuKien.ngheBossHa((ma, duCong, lanDau, trongRaid) -> bossHa(ma, duCong));
		SuKien.ngheRaidThang(ChuyenNha::raidThang);
		SuKien.ngheSangNgay(ChuyenNha::sangNgay);
	}

	static void quen(UUID u) {
		KHACH_BAN.remove(u);
		TRONG_NHA.remove(u);
	}

	private static boolean mo() {
		return CongTac.bat("maiam") && !SoNha.so.ngung && DqMaiAm.may != null;
	}

	/** them: "bac" = số bậc; "la" = mã khách hoặc tên khách; "moc" = số ngày; "boss" = tên boss. */
	static void ghi(SoNha.Lo l, String ma, @Nullable ServerPlayer ai, String them) {
		if (!CongTac.bat("maiam") || !mo()) return;
		// vào ra liên tục không được đẩy trôi chuyện cũ: mỗi người mỗi loại một dòng mỗi ngày game ở mỗi lò
		if (ai != null && (ma.equals("o") || ma.equals("roi")) && daGhi(l, ma, ai.getUUID(), null, ngay.getAsLong())) return;
		them(l, ma,ai == null ? null : ai.getUUID(), ai == null ? "" : ai.getGameProfile().name(), them);
	}

	private static void them(SoNha.Lo l, String ma, @Nullable UUID ai, String ten, String them) {
		if (!mo()) return;
		l.chuyen.add(new SoNha.Chuyen(++l.seq, ngay.getAsLong(), ma, ai, MonKhoe.sach(ten, 40), MonKhoe.sach(them, 60)));
		while (l.chuyen.size() > CauHinh.chuyenToiDa) l.chuyen.removeFirst();
	}

	static String chu(SoNha.Chuyen c) {
		List<String> mau = MAU.get(c.ma());
		if (mau == null) return "";
		String them = c.them();
		if (c.ma().equals("bac")) them = them.isEmpty() ? "bậc mới" : "bậc " + them;
		else if (c.ma().equals("la")) them = tenKhach(them);
		else if (c.ma().equals("boss") && them.isEmpty()) them = "một con trùm";
		String cau = mau.get((int) Math.floorMod(c.seq(), (long) mau.size())).replace("{ten}", c.ten().isEmpty() ? "Ai đó" : c.ten()).replace("{them}", them);
		return MonKhoe.sach(Character.toUpperCase(cau.charAt(0)) + cau.substring(1), CAU_TOI_DA);
	}

	private static String tenKhach(String ma) {
		MonKhoe.KyVat k = MonKhoe.KY_VAT.get(ma);
		if (k != null) return k.khach();
		return ma.isEmpty() ? "một người lạ" : ma;
	}

	private static boolean daGhi(SoNha.Lo l, String ma, @Nullable UUID ai, @Nullable String them, long hom) {
		return l.chuyen.stream().anyMatch(c -> c.ngay() == hom && c.ma().equals(ma) && (ai == null || ai.equals(c.ai())) && (them == null || them.equals(c.them())));
	}

	static void bossHa(String maBoss, Set<UUID> duCong) {
		if (!mo()) return;
		var tt = BossApi.thongTin(maBoss);
		String ten = MonKhoe.sach(tt == null ? maBoss : tt.ten(), 60);
		for (UUID u : duCong) {
			SoNha.Lo l = SoNha.loCua(u);
			if (l == null || daGhi(l, "boss", null, ten, ngay.getAsLong())) continue;
			them(l, "boss", u, SoNha.so.o.get(u).ten(), ten);
		}
	}

	/** Mỗi trận mỗi lò một dòng. */
	static void raidThang(Set<UUID> ai) {
		if (!mo()) return;
		List<SoNha.Lo> roi = new ArrayList<>();
		for (UUID u : ai) {
			SoNha.Lo l = SoNha.loCua(u);
			if (l == null || roi.contains(l)) continue;
			roi.add(l);
			them(l, "raid", u, SoNha.so.o.get(u).ten(), "");
		}
	}

	/** Mốc tuổi lò tính từ l.lap = NGÀY GAME lúc lập. Chỉ ghi ở lần sang ngày bước qua mốc. */
	static void sangNgay(long homNay) {
		long truoc = ngayTruoc != Long.MIN_VALUE && ngayTruoc < homNay ? ngayTruoc : homNay - 1;
		ngayTruoc = homNay;
		if (!mo()) return;
		for (SoNha.Lo l : SoNha.so.lo.values()) {
			if (l.chu == null) continue;
			for (long moc : MOC) {
				if (truoc - l.lap < moc && homNay - l.lap >= moc) them(l, "moc", null, "", Long.toString(moc));
			}
		}
	}

	static void moiGiay(ServerPlayer p) {
		if (!CongTac.bat("maiam") || SoNha.so.ngung || p.isSpectator() || !p.isAlive()) return;
		UUID u = p.getUUID();
		SoNha.Lo minh = SoNha.loCua(u), dang = trongNha.apply(p);
		long hom = ngay.getAsLong();

		if (dang != null && dang != minh) {
			int[] g = KHACH_BAN.get(u);
			if (g == null || g[0] != dang.id) KHACH_BAN.put(u, g = new int[] {dang.id, 0});
			g[1] += DqMaiAm.heSoThu;
			if (g[1] >= GHE_GIAY && !daGhi(dang, "ghe", u, null, hom)) ghi(dang, "ghe", p, "");
		} else KHACH_BAN.remove(u);

		if (minh == null) {
			TRONG_NHA.remove(u);
			return;
		}
		// mới dọn sang lò này: không kể lại chuyện cũ
		if (HoSo.docSo(p, "maiam.nghelo") != minh.id) {
			HoSo.ghiSo(p, "maiam.nghelo", minh.id);
			HoSo.ghiSo(p, "maiam.nghe", minh.seq);
		}
		boolean trong = dang == minh;
		Boolean truoc = TRONG_NHA.put(u, trong);
		if (!trong) return;
		if (Boolean.FALSE.equals(truoc) && p.getHealth() <= LAT_MAU && !daGhi(minh, "lat", u, null, hom)) ghi(minh, "lat", p, "");
		long nay = DqMaiAm.gio.getAsLong(), ve = HoSo.docSo(p, "maiam.ve");
		if (ve > 0 && HoSo.docSo(p, "maiam.velo") == minh.id && nay - ve >= VE_MS) ghi(minh, "ve", p, "");
		HoSo.ghiSo(p, "maiam.ve", nay);
		HoSo.ghiSo(p, "maiam.velo", minh.id);
		if (nghiLien.applyAsInt(p) >= CauHinh.keGiay) ke(p, minh, hom);
	}

	/** Bếp kể: tối đa keDong dòng mới nhất chưa nghe, không do chính mình gây ra; mỗi ngày game một lần. */
	private static void ke(ServerPlayer p, SoNha.Lo l, long hom) {
		// lưu ngày + 1 để 0 nghĩa là chưa kể lần nào
		if (HoSo.docSo(p, "maiam.ke") == hom + 1) return;
		long nghe = HoSo.docSo(p, "maiam.nghe");
		List<SoNha.Chuyen> ds = new ArrayList<>();
		for (int i = l.chuyen.size() - 1; i >= 0 && ds.size() < CauHinh.keDong; i--) {
			SoNha.Chuyen c = l.chuyen.get(i);
			if (c.seq() > nghe && !p.getUUID().equals(c.ai())) ds.add(c);
		}
		if (ds.isEmpty()) return;
		Collections.reverse(ds);
		for (SoNha.Chuyen c : ds) noi.accept(p, Component.literal(chu(c)));
		HoSo.ghiSo(p, "maiam.nghe", l.seq);
		HoSo.ghiSo(p, "maiam.ke", hom + 1);
	}
}
