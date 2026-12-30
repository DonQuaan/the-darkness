package dq2raid;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import dq2nen.Chu;
import dq2nen.Goi2;
import dq2nen.He;
import dq2nen.Kho2;
import dq2nen.SoTG;
import dq2nen.loi.Json2;
import dqboss.RaidApi;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;

/**
 * Soạn trận raid: đề bài (chiến dịch, hệ, số đợt, sân), quái từng đợt theo chủ đề, trùm đợt cuối. Mọi thứ rút từ túi nhớ các trận trước,
 * nhớ trong sổ thế giới "raid_dot" nên tắt mở server không làm lặp lại. Hai phần: hàm tĩnh thuần tính toán, và phần mỏng đọc sổ, nhắn người chơi.
 */
public final class SoanDot implements Goi2, MoRaid.SoanDot, MoRaid.Nghe {
	static final String SO = "raid_dot";
	/** Điểm của một con tinh anh; quái thường 1 điểm. */
	static final int DIEM_TINH_ANH = 4;
	static final double PHAN_HE = 0.6;
	private static final int NHO_TRAN = 3, NHO_TRUM = 5, NHO_TRUM_XA = 20, NHO_CHU_DE = 14, GIU = 24, TRAN_DIEM = 90;
	/** Thân chỉ sống dưới nước, hoặc bay cao quá tầm kiếm: sân khô không dùng. */
	private static final Set<String> BO_THAN = Set.of("cod", "salmon", "tropical_fish", "pufferfish", "squid", "glow_squid", "dolphin", "axolotl", "tadpole",
		"guardian", "elder_guardian", "nautilus", "zombie_nautilus", "ghast");

	/** Một loài dùng được trong sân; nhan gồm thân, các nết, và "tinh_anh" nếu là tinh anh. */
	record Loai(String ma, String he, boolean tinhAnh, Set<String> nhan) {}

	record Trum(String ma, String hang, String he) {}

	/** Một mảng của chủ đề: phần điểm, và các nhãn (thân hoặc nết), loài có một nhãn là hợp. Mảng đứng trước là hàng đầu. */
	record Mang(double phan, Set<String> nhan) {
		boolean hop(Loai l) {
			return !Collections.disjoint(nhan, l.nhan);
		}

		/** Có loài thường của hệ này (he null: hệ nào cũng được); mảng cận vệ thì tính tinh anh, còn lại tinh anh chỉ là thêm vào. */
		boolean co(String he, List<Loai> kho) {
			return kho.stream().anyMatch(l -> (he == null || l.he.equals(he)) && (!l.tinhAnh || nhan.contains("tinh_anh")) && hop(l));
		}
	}

	/** cach: người chơi phải đánh kiểu gì, dùng để không có ba đợt liền cùng một kiểu. loiMot: lời dặn khi chỉ có một người, không nhắc tới đồng đội. */
	record ChuDe(String ma, String ten, String cach, String loi, String loiMot, List<Mang> mang) {
		boolean canTinhAnh() {
			return mang.stream().anyMatch(m -> m.nhan.contains("tinh_anh"));
		}
	}

	/** loi có dấu | thì phần sau là lời dặn cho người đi một mình. */
	private static ChuDe ct(String ma, String ten, String cach, String loi, Object... mang) {
		List<Mang> ds = new ArrayList<>();
		for (int i = 0; i < mang.length; i += 2) ds.add(new Mang((Double) mang[i], Set.of(((String) mang[i + 1]).split(" "))));
		int c = loi.indexOf('|');
		return new ChuDe(ma, ten, cach, c < 0 ? loi : loi.substring(0, c), loi.substring(c + 1), List.copyOf(ds));
	}

	static final List<ChuDe> CHU_DE = List.of(
		ct("cung_sau_khien", "Cung Sau Hàng Khiên", "xong", "Vòng qua hàng đỡ đòn, hạ đám bắn tên trước.",
			0.4, "giap_truoc day_lui dung_tuong", 0.6, "skeleton stray bogged pillager giu_khoang_cach"),
		ct("mua_ten", "Mưa Tên", "nap", "Chạy ngang hoặc nấp chỗ khuất, ngớt tên hãy xông lên.", 1.0, "skeleton stray bogged pillager illusioner"),
		ct("bay_chay", "Bầy Chạy Rông", "giu", "Đứng sát nhau. Ai tách ra trước sẽ bị cả bầy vây.|Đừng để bị vây: chạy vòng cho chúng dồn về một phía rồi hãy chém.", 0.6, "theo_dan wolf fox", 0.4, "lao_toi hoglin"),
		ct("tho_no", "Thợ Nổ", "chay", "Hạ từ xa, hoặc chém nhát cuối rồi lùi ngay.", 1.0, "no_khi_chet creeper"),
		ct("ke_rinh", "Kẻ Rình", "tim", "Tựa lưng vào nhau, đừng để ai quay lưng một mình.|Nhìn thẳng vào nó là nó đứng lại. Nghe tiếng thở sau lưng thì quay người ngay.", 1.0, "rinh_sau tang_hinh"),
		ct("dan_lao", "Đàn Lao", "chay", "Thấy nó khựng lấy đà thì bước ngang, đừng lùi thẳng.", 1.0, "lao_toi ravager hoglin"),
		ct("dat_dong", "Đất Động", "chay", "Đất rung cạnh chân là rời chỗ. Nó trồi lên thì đánh.", 0.6, "don_tho silverfish", 0.4, "endermite rinh_sau nhay_cao"),
		ct("hoi_phep", "Hội Gọi Bầy", "chon", "Nhắm kẻ gọi bầy trước khi nó kịp gọi thêm.", 0.4, "theo_dan day_lui vindicator zombie", 0.6, "goi_bay evoker witch illusioner"),
		ct("thay_thuoc", "Thầy Thuốc Theo Quân", "chon", "Hạ con chữa thương trước, không thì đánh mãi chẳng ai ngã.",
			0.7, "giap_truoc theo_dan day_lui zombie husk", 0.3, "chua_ban"),
		ct("ke_trom", "Phường Trộm", "chon", "Bị lấy đồ thì đuổi đúng tên ấy, hạ nó là lấy lại gấp đôi.", 0.35, "cap_do", 0.65, "lao_toi tang_hinh goi_bay day_lui"),
		ct("tren_troi", "Trên Đầu Có Cánh", "nap", "Nép vào chỗ khuất khi nó sà xuống, để dành cung cho con đang bay.", 1.0, "phantom vex breeze blaze bat parrot allay"),
		ct("giam_dat", "Những Cú Giậm", "chay", "Nó bật lên thì chạy khỏi bóng, nó vừa chạm đất thì đánh.", 1.0, "nhay_cao slime magma_cube"),
		ct("nen_doc", "Nền Độc", "chay", "Kéo cả bầy sang nền sạch, đừng quay lại chỗ có vũng.", 1.0, "de_vung cave_spider"),
		ct("to_vo", "Tổ Vỡ", "giu", "Tìm chỗ hẹp mà đứng cho chúng chỉ tới được một phía, quét từng nhát rộng.", 1.0, "spider cave_spider silverfish endermite theo_dan"),
		ct("xo_day", "Hàng Xô Đẩy", "giu", "Đừng quay lưng ra hố, ra nước hay nền nóng: một cú hất là rơi xuống đó.", 1.0, "day_lui iron_golem ravager"),
		ct("day_moc", "Dây Móc", "xong", "Bị kéo thì thuận đà lao vào chém luôn kẻ kéo.", 0.6, "keo_gan", 0.4, "day_lui lao_toi canh_giu"),
		ct("giap_lung", "Áo Giáp Hở Lưng", "vong", "Một người giữ mặt trước, người kia chém sau lưng.|Đừng chém mặt trước. Chạy vòng ra sau lưng nó rồi mới ra đòn.", 1.0, "giap_truoc yeu_lung"),
		ct("bong_toi", "Đám Sợ Đèn", "giu", "Đánh ở chỗ sáng nhất sân, chúng yếu hẳn đi.", 1.0, "so_sang manh_dem"),
		ct("khat_mau", "Bọn Khát Máu", "chay", "Né cho sạch. Mỗi nhát trúng bạn là chúng lành lại.", 0.5, "hut_mau", 0.5, "lao_toi rinh_sau theo_dan"),
		ct("tach_doi", "Một Thành Nhiều", "chon", "Hạ hẳn một con cùng các mảnh của nó rồi mới sang con khác.", 1.0, "phan_than slime magma_cube"),
		ct("nghia_dia", "Nghĩa Địa Trở Mình", "giu", "Vừa đánh vừa lùi thành vòng, đừng để bị ép vào góc.", 1.0, "zombie husk zombie_villager drowned zombie_horse"),
		ct("co_den", "Cờ Đen", "xong", "Đám búa chậm chân. Lách qua chúng để tới kẻ đứng sau.", 0.5, "vindicator ravager piglin_brute", 0.5, "pillager evoker illusioner witch"),
		ct("lo_lua", "Lò Mở Cửa", "nap", "Nấp khỏi tầm kẻ ném lửa, xử đám cầm kiếm trước.", 0.5, "piglin piglin_brute hoglin wither_skeleton", 0.5, "blaze magma_cube nem_vat"),
		ct("chot_gac", "Chốt Gác", "xong", "Chúng không rời chỗ canh: nhử từng con ra mà hạ.", 1.0, "canh_giu shulker"),
		ct("nem_da", "Bãi Ném Đá", "nap", "Nhìn đường bay mà lách, rồi áp sát lúc chúng lấy tay.", 0.35, "day_lui dung_tuong giap_truoc zombie", 0.65, "nem_vat giu_khoang_cach"),
		ct("sau_lung", "Tiếng Bước Sau Lưng", "tim", "Mỗi người canh một hướng, gọi nhau khi thấy bóng lạ.|Đừng nhìn mãi một hướng, có tiếng động sau lưng là quay lại.", 1.0, "enderman creaking endermite tang_hinh don_tho"),
		ct("can_ve", "Đội Cận Vệ", "chon", "Cả đội dồn vào một tên cận vệ, xong tên này mới tới tên kia.|Bám lấy một tên cận vệ mà đánh cho ngã, đừng đổi mục tiêu giữa chừng.", 0.5, "tinh_anh", 0.5, "canh_giu theo_dan day_lui"),
		ct("hai_mat", "Trời Và Đất", "tim", "Chia người: nửa nhìn lên, nửa lo đám dưới đất.|Dọn đám dưới đất trước, vừa đánh vừa để ý bóng trên đầu.", 0.5, "zombie husk spider vindicator theo_dan lao_toi", 0.5, "phantom vex breeze blaze nhay_cao"));

	/** Kế hoạch của một trận, để trong MoRaid.Tran.nho() nên mất cùng trận. */
	static final class KeHoach {
		final Map<Integer, MoRaid.Dot> dot = new HashMap<>();
		final Map<Integer, ChuDe> chuDe = new HashMap<>();
		final List<ChuDe> daDung = new ArrayList<>();
	}

	private final Random r;
	private final Supplier<? extends Collection<String>> trumBat;
	private List<Loai> loai;
	private List<Trum> trum;

	SoanDot() {
		this(new Random(), RaidApi::maDuLieu);
	}

	/** trumBat: mã các boss đang gọi được; rỗng là không biết, lấy theo dữ liệu. */
	SoanDot(Random r, Supplier<? extends Collection<String>> trumBat) {
		this.r = r;
		this.trumBat = trumBat;
	}

	@Override
	public void dangKy() {
		MoRaid.soan = this;
		MoRaid.NGHE.add(this);
	}

	// ---------- phần thuần ----------

	/** Bốc một món, tránh các món vừa dùng trong nhoMay lần gần nhất (nho xếp cũ tới mới). Túi nhỏ thì chỉ tránh tới khi còn nửa túi. */
	static String rut(List<String> tui, List<String> nho, int nhoMay, Random r) {
		if (tui.isEmpty()) return "";
		List<String> con = new ArrayList<>(tui);
		for (int i = nho.size() - 1; i >= Math.max(0, nho.size() - nhoMay) && con.size() > (tui.size() + 1) / 2; i--) con.remove(nho.get(i));
		return con.get(r.nextInt(con.size()));
	}

	/** Điểm quái của một đợt; đợt trùm chỉ có đám theo hầu. */
	static int nganSach(int soNguoi, int dot, int tang, boolean coTrum) {
		double d = (8 + 4 * Math.clamp(soNguoi, 1, 12)) * (1 + 0.15 * (Math.max(1, dot) - 1)) * Math.min(1.6, 1 + 0.05 * (Math.max(1, tang) - 1));
		return (int) Math.round(Math.min(TRAN_DIEM, d) * (coTrum ? 0.4 : 1));
	}

	/** Hạng trùm: tầng 1-2 B, 3-5 A, từ 6 xen S, càng sâu càng hay gặp S. may từ 0 tới dưới 1. */
	static String hang(int tang, double may) {
		return tang <= 2 ? "B" : tang <= 5 ? "A" : may < Math.min(0.7, 0.35 + 0.05 * (tang - 6)) ? "S" : "A";
	}

	/** Chủ đề đánh được với hệ này: mảng nào cũng có loài, và các mảng có loài của hệ chiếm đủ phần dành cho hệ. */
	static boolean hopHe(ChuDe c, String he, List<Loai> kho) {
		return c.mang.stream().allMatch(m -> m.co(null, kho)) && phanCoHe(c, he, kho) >= PHAN_HE - 1e-9;
	}

	private static double phanCoHe(ChuDe c, String he, List<Loai> kho) {
		return c.mang.stream().filter(m -> m.co(he, kho)).mapToDouble(Mang::phan).sum();
	}

	/** Chủ đề kế: hợp hệ, chưa dùng trong trận, không để ba đợt liền cùng cách đánh; đợt 1 và đợt ít điểm chưa có cận vệ. */
	static ChuDe chonChuDe(String he, int diem, int dot, List<ChuDe> daDung, List<String> nho, List<Loai> kho, Random r) {
		int n = daDung.size();
		String cam = n >= 2 && daDung.get(n - 1).cach.equals(daDung.get(n - 2).cach) ? daDung.get(n - 1).cach : "";
		List<ChuDe> duoc = CHU_DE.stream().filter(c -> !c.cach.equals(cam) && !(c.canTinhAnh() && (dot < 2 || diem < 3 * DIEM_TINH_ANH))).toList();
		List<ChuDe> hop = duoc.stream().filter(c -> !daDung.contains(c) && hopHe(c, he, kho)).toList();
		if (hop.isEmpty()) hop = duoc.stream().filter(c -> !daDung.contains(c)).toList();
		if (hop.isEmpty()) hop = duoc;
		String ma = rut(hop.stream().map(ChuDe::ma).toList(), nho, NHO_CHU_DE, r);
		return hop.stream().filter(c -> c.ma.equals(ma)).findFirst().orElseThrow();
	}

	/** Xếp quái cho đủ đúng số điểm: chia theo mảng, trong mỗi mảng chừng 60 % điểm là loài của hệ chủ đạo; hàng đầu và hàng sau ra xen nhau. */
	static List<Loai> xep(ChuDe c, String he, int diem, int dot, List<Loai> kho, Random r) {
		double phan = Math.max(PHAN_HE, phanCoHe(c, he, kho));
		int[] tinhAnh = {dot < 2 ? 0 : (int) (diem * (c.canTinhAnh() ? 0.5 : 0.3))};
		List<List<Loai>> doi = new ArrayList<>();
		int du = 0, daChia = 0;
		double luy = 0;
		for (Mang m : c.mang) {
			luy += m.phan;
			int toi = (int) Math.round(diem * Math.min(1, luy)), cho = toi - daChia + du;
			daChia = toi;
			List<Loai> cua = kho.stream().filter(l -> l.he.equals(he) && m.hop(l)).toList(), khac = kho.stream().filter(l -> !l.he.equals(he) && m.hop(l)).toList();
			int choHe = cua.isEmpty() ? 0 : khac.isEmpty() ? cho : (int) Math.round(cho * PHAN_HE / phan);
			List<Loai> ra = new ArrayList<>();
			du = lay(ra, cua, choHe, tinhAnh, r);
			du = lay(ra, khac, cho - choHe + du, tinhAnh, r);
			du = lay(ra, cua, du, tinhAnh, r);
			Collections.shuffle(ra, r);
			doi.add(ra);
		}
		if (du > 0) {
			List<Loai> them = new ArrayList<>();
			du = lay(them, kho.stream().filter(l -> l.he.equals(he)).toList(), du, tinhAnh, r);
			lay(them, kho, du, tinhAnh, r);
			doi.add(them);
		}
		return xen(doi);
	}

	/** Lấy quái từ ds cho hết diem, chỉ hai loài thường để đợt nhìn ra nét riêng, thêm tinh anh khi còn suất; trả số điểm chưa tiêu được. */
	private static int lay(List<Loai> ra, List<Loai> ds, int diem, int[] tinhAnh, Random r) {
		List<Loai> to = ds.stream().filter(Loai::tinhAnh).toList(), nho = new ArrayList<>(ds.stream().filter(l -> !l.tinhAnh).toList());
		while (!to.isEmpty() && Math.min(diem, tinhAnh[0]) >= DIEM_TINH_ANH) {
			ra.add(to.get(r.nextInt(to.size())));
			diem -= DIEM_TINH_ANH;
			tinhAnh[0] -= DIEM_TINH_ANH;
		}
		if (nho.isEmpty()) return diem;
		Collections.shuffle(nho, r);
		for (int i = 0; i < diem; i++) ra.add(nho.get(i % Math.min(2, nho.size())));
		return 0;
	}

	/** Trộn các hàng theo đúng tỉ lệ: lúc nào cũng có đủ hàng đầu và hàng sau, không ra hết hàng này mới tới hàng kia. */
	static <T> List<T> xen(List<List<T>> doi) {
		List<T> ra = new ArrayList<>();
		int tong = doi.stream().mapToInt(List::size).sum();
		int[] da = new int[doi.size()];
		while (ra.size() < tong) {
			int chon = -1;
			for (int i = 0; i < da.length; i++) {
				if (da[i] < doi.get(i).size() && (chon < 0 || (da[i] + 0.5) / doi.get(i).size() < (da[chon] + 0.5) / doi.get(chon).size() - 1e-9)) chon = i;
			}
			ra.add(doi.get(chon).get(da[chon]++));
		}
		return ra;
	}

	/** Hạng thay thế khi hạng cần chưa có con nào gọi được: gần nhất trước, bằng nhau thì con dễ hơn. */
	private static List<String> hangGan(String hang) {
		return switch (hang) {
			case "S" -> List.of("S", "A", "B");
			case "A" -> List.of("A", "B", "S");
			default -> List.of("B", "A", "S");
		};
	}

	/** Trùm: đúng hạng, không trùng năm trận gần nhất, hay cùng hệ với trận; con lâu chưa gặp được ưu tiên. Rỗng khi không có con nào; ít con quá thì nhớ ngắn lại. */
	static String chonTrum(List<Trum> ds, String hang, String he, List<String> nho, Random r) {
		List<Trum> tui = hangGan(hang).stream().map(h -> ds.stream().filter(b -> b.hang.equals(h)).toList()).filter(x -> !x.isEmpty()).findFirst().orElse(ds), dung = List.of();
		for (int k = Math.min(NHO_TRUM, nho.size()); k >= 0 && dung.isEmpty(); k--) {
			List<String> gan = nho.subList(nho.size() - k, nho.size());
			dung = tui.stream().filter(b -> !gan.contains(b.ma)).toList();
		}
		List<Trum> cungHe = dung.stream().filter(b -> b.he.equals(he)).toList();
		if (!cungHe.isEmpty() && r.nextDouble() < PHAN_HE) dung = cungHe;
		return rut(dung.stream().map(Trum::ma).toList(), nho, NHO_TRUM_XA, r);
	}

	// ---------- dữ liệu và sổ ----------

	/** Loài đánh được trong sân khô, bỏ bản nháp; dữ liệu không đổi khi server chạy nên đọc một lần. */
	List<Loai> loai() {
		if (loai == null) {
			List<Loai> ra = new ArrayList<>();
			Kho2.tatCa("quai").forEach((ma, o) -> {
				String kieu = Json2.chu(o, "loai", ""), than = Json2.chu(o, "than", "");
				if (!kieu.equals("thu_dich") && !kieu.equals("tinh_anh") || BO_THAN.contains(than) || Json2.co(o, "nhap", false)) return;
				Set<String> nhan = new HashSet<>(Set.of(than));
				for (JsonObject n : Json2.ds(o, "net")) nhan.add(Json2.chu(n, "ma", ""));
				if (kieu.equals("tinh_anh")) nhan.add(kieu);
				ra.add(new Loai(ma, Json2.chu(o, "he", ""), kieu.equals("tinh_anh"), nhan));
			});
			loai = List.copyOf(ra);
		}
		return loai;
	}

	/** Boss đứng được trên sân khô, đã làm xong và đang bật. Bản nháp đủ khuôn chiêu vẫn nằm trong sổ boss nên phải tự bỏ ở đây. */
	List<Trum> trum() {
		if (trum == null) {
			List<Trum> ra = new ArrayList<>();
			Kho2.tatCa("boss").forEach((ma, o) -> {
				if (!Json2.chu(o, "kieu", "BO").equals("BOI") && !Json2.co(o, "nhap", false)) ra.add(new Trum(ma, Json2.chu(o, "hang", "B"), Json2.chu(o, "he", "")));
			});
			trum = List.copyOf(ra);
		}
		Set<String> bat = new HashSet<>(trumBat.get());
		return bat.isEmpty() ? trum : trum.stream().filter(b -> bat.contains(b.ma)).toList();
	}

	static List<String> nho(String muc) {
		List<String> ra = new ArrayList<>();
		if (SoTG.so(SO).get(muc) instanceof JsonArray a) for (JsonElement e : a) if (e instanceof JsonPrimitive x) ra.add(x.getAsString());
		return ra;
	}

	private static void ghiNho(String muc, String ma) {
		if (ma == null || ma.isEmpty()) return;
		List<String> cu = nho(muc);
		cu.add(ma);
		JsonArray a = new JsonArray();
		cu.subList(Math.max(0, cu.size() - GIU), cu.size()).forEach(a::add);
		SoTG.so(SO).add(muc, a);
		SoTG.ghi(SO);
	}

	// ---------- cắm vào raid ----------

	@Override
	public MoRaid.DeBai deBai(int soNguoi, int tang) {
		List<String> cd = Kho2.tatCa("raid").keySet().stream().filter(m -> m.startsWith("cd_")).toList();
		JsonObject b = Kho2.mot("bang", "san");
		List<String> san = b != null && b.get("muc") instanceof JsonObject m ? List.copyOf(m.keySet()) : List.of();
		return new MoRaid.DeBai(rut(cd, nho("chien_dich"), NHO_TRAN, r), rut(He.TAM_HE, nho("he"), NHO_TRAN, r),
			Integer.parseInt(rut(List.of("5", "6", "7"), nho("so_dot"), NHO_TRAN, r)), rut(san, nho("san"), NHO_TRAN, r));
	}

	/** Trận mở thật mới ghi sổ; đề bài soạn ra mà không mở được, hay trận do bộ soạn khác dựng, thì không tính. */
	@Override
	public void batDau(MoRaid.Tran t) {
		if (MoRaid.soan != this) return;
		ghiNho("chien_dich", t.chienDich());
		ghiNho("he", t.he());
		ghiNho("so_dot", String.valueOf(t.soDot()));
		if (t.san() != null) ghiNho("san", t.san().ma());
	}

	static KeHoach keHoach(MoRaid.Tran t) {
		return (KeHoach) t.nho().computeIfAbsent("raid-dot", k -> new KeHoach());
	}

	/** Gọi lại cùng một đợt thì trả đúng đợt đã soạn. Soạn hỏng thì để lỗi bay ra: khung trận bắt lấy và tự dựng đợt đơn giản, có cả trùm. */
	@Override
	public MoRaid.Dot dot(MoRaid.Tran t, int dot) {
		KeHoach k = keHoach(t);
		MoRaid.Dot co = k.dot.get(dot);
		if (co != null) return co;
		MoRaid.Dot moi = soan(t, dot, k);
		k.dot.put(dot, moi);
		return moi;
	}

	private MoRaid.Dot soan(MoRaid.Tran t, int dot, KeHoach k) {
		boolean cuoi = dot >= t.soDot();
		String he = t.he() == null ? "" : t.he(), boss = "";
		if (cuoi) {
			boss = chonTrum(trum(), hang(t.tang(), r.nextDouble()), he, nho("trum"), r);
			ghiNho("trum", boss);
		}
		if (loai().isEmpty()) return new MoRaid.Dot(List.of(), boss);
		int diem = nganSach(t.nguoi().size(), dot, t.tang(), cuoi);
		ChuDe c = chonChuDe(he, diem, dot, k.daDung, nho("chu_de"), loai(), r);
		k.daDung.add(c);
		k.chuDe.put(dot, c);
		ghiNho("chu_de", c.ma);
		return new MoRaid.Dot(xep(c, he, diem, dot, loai(), r).stream().map(Loai::ma).toList(), boss);
	}

	/** Lời báo đầu đợt: chủ đề và việc phải làm. */
	static String loiBao(ChuDe c, int soNguoi, int dot, int soDot, String tenTrum) {
		String loi = soNguoi == 1 ? c.loiMot : c.loi;
		return tenTrum.isEmpty() ? "Đợt " + dot + "/" + soDot + ": " + c.ten + ". " + loi
			: "Trùm là " + tenTrum + ". Đám theo hầu: " + c.ten + ". " + loi;
	}

	@Override
	public void moDot(MoRaid.Tran t, int dot) {
		if (MoRaid.soan != this) return;
		KeHoach k = keHoach(t);
		MoRaid.Dot x = k.dot.get(dot);
		ChuDe c = k.chuDe.get(dot);
		if (x == null || c == null) return; // đợt này do khung trận tự dựng
		JsonObject o = x.boss().isEmpty() ? null : Kho2.mot("boss", x.boss());
		String chu = loiBao(c, t.nguoi().size(), dot, t.soDot(), o == null ? "" : Json2.chu(o, "ten", x.boss()));
		for (ServerPlayer p : t.nguoi()) if (p != null) Chu.chat(p, chu, ChatFormatting.GOLD);
	}
}
