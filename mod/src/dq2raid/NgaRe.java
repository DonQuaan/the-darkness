package dq2raid;

import com.google.gson.JsonObject;
import dq2nen.Bat;
import dq2nen.Chu;
import dq2nen.Goi2;
import dq2nen.Kho2;
import dq2nen.Nhip2;
import dq2nen.Noi;
import dq2nen.Qua2;
import dq2nen.loi.Json2;
import dq2nen.loi.TuiRut;
import dqchung.Guc;
import dqchung.Khoi;
import dqchung.Man;
import dqchung.ManHinh;
import dqchung.Nut;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiPredicate;
import java.util.random.RandomGenerator;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Ngã rẽ giữa các đợt: nghỉ sau đợt 2 và đợt 4, cả đội bầu một cửa (bấm bảng hoặc đứng vào ô sáng), thấy trước lợi và hại.
 * Mỗi cửa là một tệp dq2/raid/nr_*.json. Cửa thắng phiếu áp vào đợt kế qua MoRaid.Tran (hệ số, thả thêm quái), quà trao khi xong đợt.
 */
public final class NgaRe implements Goi2, MoRaid.Nghe {
	private static final String GOI = "raid-nga-re", MAN = "ngare", COCHE = "nga_re_giua_cac_dot";
	/** Bảng phước cũng mở đúng lúc nghỉ này: bầu xong thì chuyển người chơi sang đó. Chưa ai đăng ký mã này thì thôi. */
	private static final String MAN_PHUOC = "raid2.phuoc";
	/** Bằng nhịp MoRaid.Nghe.nhip. */
	static final int BUOC = 10;
	/** Đứng trong ô sáng chừng này nhịp liền thì tính là bầu, để đi ngang qua không thành phiếu. */
	static final int VAO_O = 4;
	/** Đã đứng sẵn trong ô lúc bảng vừa mở thì chờ thêm chừng này nhịp, để người đang đọc bảng không bị chọn hộ. */
	static final int CHO_DOC = 6;
	private static final String LOI_TRUM = "Đợt kế là đợt cuối, trùm cũng chịu các thay đổi về máu và sát thương.";
	static final double BAN_KINH_O = 2.2;
	private static final double XA_O = 7;
	/** Quái thả thêm dừng ở mức này, chừa suất cho đợt chính và cho trùm. */
	private static final int SONG_TOI_DA = 24;
	/** Thả hụt liền chừng này nhịp thì bỏ phần còn lại, để đợt không treo. */
	static final int HUT_TOI_DA = 40;
	private static final String[] TEN_O = {"đỏ", "xanh", "vàng"};
	private static final ChatFormatting[] MAU_O = {ChatFormatting.RED, ChatFormatting.AQUA, ChatFormatting.GOLD};
	private static final int[] RGB_O = {0xFF5252, 0x40C4FF, 0xFFD54F};
	private static final String[] MON_O = {"minecraft:red_wool", "minecraft:light_blue_wool", "minecraft:yellow_wool"};
	private static final Set<String> THAN_CAN = Set.of("zombie", "zombie_villager", "husk", "drowned", "skeleton", "stray", "bogged", "wither_skeleton",
		"vindicator", "pillager", "witch", "spider", "cave_spider", "silverfish", "creeper", "blaze", "piglin_brute", "ravager", "evoker", "iron_golem", "hoglin");

	/** Một cửa: số của nó, mặc định là không đổi gì. */
	record Nga(String ma, String ten, String moTa, String loi, String hai, double mau, double dau, double mauHet, double dauHet, double mauTrum, double dauTrum,
			int them, int tinhAnh, int tre, int soCua, boolean giau, int han, double phat, boolean khongGuc, boolean thang, Map<String, Integer> qua) {
		static Nga doc(String ma, JsonObject o) {
			JsonObject s = o.has("so") ? o.getAsJsonObject("so") : new JsonObject();
			Map<String, Integer> qua = new LinkedHashMap<>();
			for (String nl : List.of("than_hon", "dong_an", "tro_canh")) if (Json2.nguyen(s, nl, 0) > 0) qua.put(nl, Math.min(64, Json2.nguyen(s, nl, 0)));
			return new Nga(ma, Json2.chu(o, "ten", ma), Json2.chu(o, "mo_ta", ""), Json2.chu(o, "loi", ""), Json2.chu(o, "hai", ""),
				he(s, "mau"), he(s, "dau"), he(s, "mau_het"), he(s, "dau_het"), he(s, "mau_trum"), he(s, "dau_trum"),
				Math.clamp(Json2.nguyen(s, "them", 0), 0, 30), Math.clamp(Json2.nguyen(s, "tinh_anh", 0), 0, 4), Math.clamp(Json2.nguyen(s, "tre", 0), 0, 60),
				Math.clamp(Json2.nguyen(s, "cua", 0), 0, 2), Json2.nguyen(s, "giau", 0) == 1, Math.clamp(Json2.nguyen(s, "han", 0), 0, 600),
				he(s, "phat"), Json2.nguyen(s, "khong_guc", 0) == 1, Json2.nguyen(s, "thang", 0) == 1, qua);
		}

		private static double he(JsonObject s, String k) {
			return Math.clamp(Json2.so(s, k, 1), 0.4, 2);
		}
	}

	/** Phiếu chọn được: cửa nào, và có phải bốc vì hoà hay vì không ai bầu. */
	record Chot(int cua, boolean boc, int phieu) {}

	/** Một lần bầu đang mở. Chỉ có luật, thử được ngoài game. */
	static final class Bau {
		final int dot;
		final List<Nga> cua;
		final Map<UUID, Integer> phieu = new LinkedHashMap<>();
		/** {ô đang đứng, số nhịp đã đứng}. */
		private final Map<UUID, int[]> dungO = new HashMap<>();
		/** Chỗ các ô sáng trong sân. */
		final List<Vec3> o = new ArrayList<>();
		int con;

		Bau(int dot, List<Nga> cua, int han) {
			this.dot = dot;
			this.cua = cua;
			con = han;
		}

		void bau(UUID ai, int i) {
			if (i >= 0 && i < cua.size()) phieu.put(ai, i);
		}

		/** i: ô đang đứng, -1 là đứng ngoài. Phiếu chỉ ghi một lần cho mỗi lượt bước vào, nên bấm bảng sau đó vẫn đổi được. */
		void dung(UUID ai, int i) {
			int[] cu = dungO.computeIfAbsent(ai, k -> new int[] {i, i < 0 ? 0 : -CHO_DOC});
			if (cu[0] != i) {
				cu[0] = i;
				cu[1] = 0;
			}
			if (i >= 0 && ++cu[1] == VAO_O) bau(ai, i);
		}

		/** Một nhịp: ghi chỗ đứng của những người đứng bầu được, trả true khi đã hết giờ hoặc ai cũng bầu rồi. */
		boolean buoc(Map<UUID, Integer> choDung) {
			choDung.forEach(this::dung);
			con -= BUOC;
			return con <= 0 || !choDung.isEmpty() && phieu.keySet().containsAll(choDung.keySet());
		}

		int dem(int i, Collection<UUID> coMat) {
			return (int) coMat.stream().filter(u -> Integer.valueOf(i).equals(phieu.get(u))).count();
		}

		/** Theo số đông của người còn trong sân; hoà thì bốc giữa các cửa bằng phiếu, không ai bầu thì bốc cả. */
		Chot chon(Collection<UUID> coMat, RandomGenerator r) {
			int cao = 0;
			List<Integer> dau = new ArrayList<>();
			for (int i = 0; i < cua.size(); i++) {
				int n = dem(i, coMat);
				if (n > cao) {
					cao = n;
					dau.clear();
				}
				if (n == cao) dau.add(i);
			}
			return new Chot(dau.get(r.nextInt(dau.size())), dau.size() > 1, cao);
		}
	}

	/** Phần của một trận, để trong Tran.nho(). */
	static final class Trang {
		@Nullable Bau bau;
		/** Cửa đã chọn, chờ đợt kế mở. */
		@Nullable Nga cho;
		/** Cửa đang áp vào đợt đang đánh. */
		@Nullable Nga dang;
		final Set<String> daMoi = new HashSet<>();
		/** Cửa trả quà khi thắng trận. */
		final List<Nga> no = new ArrayList<>();
		final Set<String> loaiDot = new LinkedHashSet<>(), loaiTran = new LinkedHashSet<>();
		List<String> loaiTinh = List.of();
		double trumMau = 1, trumDau = 1;
		boolean dangDanh, guc, trum, choBao;
		int troi, conThem, conTinh, choTre, hut, daTha, cuaDau = -1;

		int conNo() {
			return conThem + conTinh;
		}
	}

	enum Thuong { TRAO, CHO_THANG, QUA_GIO, CO_NGUOI_GUC }

	private final Random r = new Random();
	private @Nullable TuiRut<String> tui;

	// ---------- Luật thuần ----------
	/** Đợt kế là trùm thì bỏ cửa đua giờ, cửa phục quái muộn, và cửa đổi cả đợt lẫn trùm theo hai hướng. */
	static boolean hop(Nga n, boolean keLaTrum) {
		return !keLaTrum || n.han == 0 && n.tre == 0 && !((n.mauTrum != 1 || n.dauTrum != 1) && (n.mau != 1 || n.dau != 1));
	}

	/** Khung ép hệ số của quái ở trần 20: tầng quá sâu thì không mời cửa tăng tạm máu, đòn, vì chia trả lại sẽ hụt. */
	static boolean vuaTran(Nga n, int tang) {
		return (n.mau <= 1 || tang <= 50) && (n.dau <= 1 || tang <= 150);
	}

	static List<Nga> rutCua(TuiRut<String> tui, Map<String, Nga> tat, int so, boolean keLaTrum, Set<String> daMoi, RandomGenerator r) {
		List<Nga> ra = new ArrayList<>();
		for (int i = 0; i < 4 * tat.size() && ra.size() < so; i++) {
			Nga n = tat.get(tui.rut(r));
			if (n != null && hop(n, keLaTrum) && !daMoi.contains(n.ma) && !ra.contains(n)) ra.add(n);
		}
		ra.forEach(n -> daMoi.add(n.ma));
		return ra;
	}

	static Thuong xetQua(Nga n, int troi, boolean guc) {
		if (n.han > 0 && troi > n.han * 20) return Thuong.QUA_GIO;
		if (n.khongGuc && guc) return Thuong.CO_NGUOI_GUC;
		return n.thang ? Thuong.CHO_THANG : Thuong.TRAO;
	}

	/** Độ lệch của ô thứ i so với tâm sân: hai ô ở tây và đông, ba ô chia đều. */
	static double[] lech(int i, int so, double xa) {
		double g = Math.toRadians(so == 2 ? 180 + i * 180 : i * 120 - 90);
		return new double[] {Math.cos(g) * xa, Math.sin(g) * xa};
	}

	static int oDung(double x, double y, double z, List<Vec3> o) {
		for (int i = 0; i < o.size(); i++) {
			Vec3 v = o.get(i);
			if (Math.hypot(x - v.x, z - v.z) <= BAN_KINH_O && Math.abs(y - v.y) <= 2.5) return i;
		}
		return -1;
	}

	static String huong(double dx, double dz) {
		return Math.abs(dx) > Math.abs(dz) ? dx > 0 ? "đông" : "tây" : dz > 0 ? "nam" : "bắc";
	}

	/** Loài tinh anh đi bộ đã làm xong: cùng vùng với quân đã ra, không có thì cùng hệ trận, không có nữa thì loài nào cũng được. */
	static List<String> tinhAnh(Map<String, JsonObject> quai, Set<String> daRa, String he) {
		Set<String> vung = new HashSet<>();
		for (String ma : daRa) if (quai.get(ma) instanceof JsonObject o) vung.add(Json2.chu(o, "vung", ""));
		List<String> cungVung = new ArrayList<>(), cungHe = new ArrayList<>(), tat = new ArrayList<>();
		quai.forEach((ma, o) -> {
			if (!Json2.chu(o, "loai", "").equals("tinh_anh") || Json2.co(o, "nhap", false) || !THAN_CAN.contains(Json2.chu(o, "than", ""))) return;
			tat.add(ma);
			if (vung.contains(Json2.chu(o, "vung", ""))) cungVung.add(ma);
			if (Json2.chu(o, "he", "").equals(he)) cungHe.add(ma);
		});
		return !cungVung.isEmpty() ? cungVung : !cungHe.isEmpty() ? cungHe : tat;
	}

	/** Thả dần phần quái thêm của cửa; tha trả false là hụt (hết suất, không có chỗ). Trả true đúng một lần: nhịp đầu đám chờ sẵn có chỗ để ra sân. */
	static boolean thaThem(Trang tr, int conSong, BiPredicate<String, Integer> tha) {
		if (tr.conNo() == 0) return false;
		if (tr.choTre > 0) {
			tr.choTre -= BUOC;
			if (tr.choTre > 0) return false;
			tr.choBao = true;
		}
		List<String> thuong = List.copyOf(tr.loaiDot.isEmpty() ? tr.loaiTran : tr.loaiDot);
		for (int k = 0; k < 2 && tr.conNo() > 0 && conSong + k < SONG_TOI_DA; k++) {
			boolean tinh = tr.conTinh > 0;
			List<String> ds = tinh ? tr.loaiTinh : thuong;
			if (ds.isEmpty()) {
				if (tinh) tr.conTinh = 0;
				else tr.conThem = 0;
				continue;
			}
			// cua -1: khung bốc cửa; hai cửa thì xen kẽ hai cửa đối diện
			int cua = tr.cuaDau < 0 ? -1 : tr.dang != null && tr.dang.soCua == 2 && tr.daTha % 2 == 1 ? (tr.cuaDau + 2) % 4 : tr.cuaDau;
			// loài vừa hụt (to quá, không có chỗ) thì lần sau thử loài kế, đừng để một loài làm mất cả đám
			if (!tha.test(ds.get((tr.daTha + tr.hut) % ds.size()), cua)) {
				if (++tr.hut >= HUT_TOI_DA) tr.conThem = tr.conTinh = 0;
				break;
			}
			tr.hut = 0;
			tr.daTha++;
			if (tinh) tr.conTinh--;
			else tr.conThem--;
		}
		// sân đông chưa thả được thì chưa báo, kẻo báo "ập tới" mà không thấy con nào
		if (!tr.choBao || conSong >= SONG_TOI_DA) return false;
		tr.choBao = false;
		return true;
	}

	// ---------- Đăng ký ----------
	@Override
	public void dangKy() {
		MoRaid.NGHE.add(this);
		ManHinh.dangKy(MAN, this::bam, this::ve);
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> tui = null);
	}

	static Trang trang(MoRaid.Tran t) {
		return (Trang) t.nho().computeIfAbsent(GOI, k -> new Trang());
	}

	private static Map<String, Nga> tatCa() {
		Map<String, Nga> ra = new LinkedHashMap<>();
		Kho2.tatCa("raid").forEach((ma, o) -> {
			if (Json2.chu(o, "kieu", "").equals("nga_re") && !Json2.co(o, "nhap", false)) ra.put(ma, Nga.doc(ma, o));
		});
		return ra;
	}

	// ---------- Mốc của trận ----------
	@Override
	public void quaiSinh(MoRaid.Tran t, Mob m) {
		String ma = Noi.quai.ma(m);
		JsonObject o = ma.isEmpty() ? null : Kho2.mot("quai", ma);
		if (o == null || Json2.chu(o, "loai", "").equals("tinh_anh")) return;
		trang(t).loaiDot.add(ma);
		trang(t).loaiTran.add(ma);
	}

	@Override
	public void nghi(MoRaid.Tran t, int dot) {
		Trang tr = trang(t);
		xong(t, tr, false);
		if (Bat.co("raid2") && (dot == 2 || dot == 4) && dot < t.soDot()) mo(t, dot);
	}

	/** Mở lượt bầu sau đợt dot. */
	void mo(MoRaid.Tran t, int dot) {
		Map<String, Nga> tat = tatCa();
		if (tat.size() < 2) return;
		if (tui == null) tui = new TuiRut<>(List.copyOf(tat.keySet()));
		tat.values().removeIf(n -> !vuaTran(n, t.tang()));
		Trang tr = trang(t);
		JsonObject cc = Kho2.mot("coche", COCHE);
		JsonObject so = cc != null && cc.has("so") ? cc.getAsJsonObject("so") : new JsonObject();
		int soCua = Math.clamp(Json2.nguyen(so, dot == 2 ? "cua_dau" : "cua_sau", dot == 2 ? 2 : 3), 2, TEN_O.length);
		boolean truocTrum = dot + 1 >= t.soDot();
		List<Nga> cua = rutCua(tui, tat, soCua, truocTrum, tr.daMoi, r);
		if (cua.size() < 2) return;
		Bau b = new Bau(dot, cua, Math.clamp(Json2.nguyen(so, "giay", 15), 5, 25) * 20);
		tr.bau = b;
		ServerLevel w = t.w();
		for (int i = 0; i < cua.size(); i++) b.o.add(choO(w, t.san().tam(), i, cua.size()));
		// mở trễ một nhịp để nằm trên bảng phước: ngã rẽ hết giờ trước
		Nhip2.sau(1, () -> {
			if (tr.bau == b) for (ServerPlayer p : t.nguoi()) if (p.connection != null) ManHinh.mo(p, MAN);
		});
		for (ServerPlayer p : t.nguoi()) {
			Chu.chat(p, "Ngã rẽ: cả đội có " + b.con / 20 + " giây chọn đường. Bấm trên bảng hoặc đứng vào ô sáng cùng màu.", ChatFormatting.YELLOW);
			if (truocTrum) Chu.chat(p, LOI_TRUM, ChatFormatting.LIGHT_PURPLE);
			for (int i = 0; i < cua.size(); i++) {
				Nga n = cua.get(i);
				p.sendSystemMessage(Chu.hien("Ô " + TEN_O[i] + ", " + n.ten + ". Lợi: " + n.loi + " Hại: " + n.hai + " ", MAU_O[i])
					.append(nutChat("Chọn", "d" + dot + ".c" + i)));
			}
			p.sendSystemMessage(Chu.hien("Lỡ đóng bảng? ", ChatFormatting.GRAY).append(nutChat("Mở lại bảng", "xem")));
		}
		tieng(t, SoundEvents.BELL_BLOCK, 1);
	}

	private static Component nutChat(String chu, String nut) {
		return Chu.hien("[" + chu + "]", ChatFormatting.WHITE).withStyle(x -> x.withClickEvent(new ClickEvent.RunCommand("/dq bam " + MAN + " " + nut)));
	}

	@Override
	public boolean nghiXong(MoRaid.Tran t) {
		return !(t.nho().get(GOI) instanceof Trang tr) || tr.bau == null;
	}

	@Override
	public void moDot(MoRaid.Tran t, int dot) {
		Trang tr = trang(t);
		if (tr.bau != null) chot(t, tr); // khung hết kiên nhẫn trước khi ta kịp đóng
		tr.loaiDot.clear();
		tr.troi = tr.conThem = tr.conTinh = tr.choTre = tr.hut = tr.daTha = 0;
		tr.cuaDau = -1;
		tr.guc = tr.choBao = false;
		tr.dangDanh = true;
		tr.trum = dot >= t.soDot();
		Nga n = tr.cho;
		tr.cho = null;
		tr.dang = n;
		if (n != null) ap(t, tr, n);
		if (tr.trum && (tr.trumMau != 1 || tr.trumDau != 1)) t.nhanHe(tr.trumMau, tr.trumDau);
	}

	private void ap(MoRaid.Tran t, Trang tr, Nga n) {
		if (n.mau * n.mauHet != 1 || n.dau * n.dauHet != 1) t.nhanHe(n.mau * n.mauHet, n.dau * n.dauHet);
		tr.trumMau *= n.mauTrum;
		tr.trumDau *= n.dauTrum;
		tr.conThem = n.them;
		tr.conTinh = n.tinhAnh;
		tr.choTre = n.tre * 20;
		if (n.tinhAnh > 0) tr.loaiTinh = tinhAnh(Kho2.tatCa("quai"), tr.loaiTran, t.he());
		int soCuaSan = t.san().cua().size();
		if (n.soCua > 0 && soCuaSan > 0) tr.cuaDau = r.nextInt(soCuaSan);
		for (ServerPlayer p : t.nguoi()) {
			Chu.chat(p, "Đường đã chọn, " + n.ten + ". " + n.hai, ChatFormatting.GOLD);
			if (tr.cuaDau >= 0 && !n.giau) Chu.chat(p, "Quân thêm sẽ ra ở " + tenCua(t, tr) + ".", ChatFormatting.RED);
		}
	}

	private static String tenCua(MoRaid.Tran t, Trang tr) {
		List<Vec3> cua = t.san().cua();
		Vec3 tam = t.san().tam(), a = cua.get(tr.cuaDau);
		String ten = "cửa " + huong(a.x - tam.x, a.z - tam.z);
		if (tr.dang != null && tr.dang.soCua == 2 && cua.size() == 4) {
			Vec3 b = cua.get((tr.cuaDau + 2) % 4);
			ten += " và cửa " + huong(b.x - tam.x, b.z - tam.z);
		}
		return ten;
	}

	@Override
	public void nhip(MoRaid.Tran t, int tuoi) {
		if (!(t.nho().get(GOI) instanceof Trang tr)) return;
		if (tr.bau != null) {
			nhipBau(t, tr, tr.bau);
			return;
		}
		if (!tr.dangDanh || tr.dang == null) return;
		Nga n = tr.dang;
		tr.troi += BUOC;
		if (n.khongGuc && !tr.guc && t.nguoi().stream().anyMatch(Guc::dangGuc)) guc(t, tr);
		if (n.han > 0) {
			int con = n.han * 20 - tr.troi;
			if (con == 600 || con == 200) t.bao("Còn " + con / 20 + " giây để dọn xong đợt này.");
			if (con == -BUOC) { // đúng nhịp đầu tiên quá hạn: xetQua từ đây trả QUA_GIO
				t.bao("Chuông đổ! Hết quà ngã rẽ, quân địch sẽ mạnh lên.");
				tieng(t, SoundEvents.BELL_BLOCK, 0.5f);
			}
		}
		if (tr.trum && tr.troi > 200) tr.conThem = tr.conTinh = 0; // trùm ngã rồi thì không thả thêm, trận phải kết được
		boolean moRa = thaThem(tr, t.conSong(), (ma, cua) -> t.tha(ma, cua) != null);
		if (moRa) {
			t.bao(n.giau && tr.cuaDau >= 0 ? "Phục binh xông ra từ " + tenCua(t, tr) + "!" : "Quân thêm đang ập tới!");
			tieng(t, SoundEvents.BELL_BLOCK, 0.6f);
		}
	}

	private void nhipBau(MoRaid.Tran t, Trang tr, Bau b) {
		Map<UUID, Integer> choDung = new HashMap<>();
		List<ServerPlayer> ds = t.nguoi();
		for (ServerPlayer p : ds) if (!Guc.dangGuc(p)) choDung.put(p.getUUID(), oDung(p.getX(), p.getY(), p.getZ(), b.o));
		if (b.buoc(choDung)) {
			chot(t, tr);
			for (ServerPlayer p : ds) if (p.connection != null && choPhuoc(t, p.getUUID())) ManHinh.mo(p, MAN_PHUOC); // bảng này đã đè lên bảng phước của họ
			return;
		}
		List<UUID> coMat = ds.stream().map(ServerPlayer::getUUID).toList();
		long daBau = coMat.stream().filter(b.phieu::containsKey).count();
		String con = "còn " + Math.ceilDiv(b.con, 20) + " giây, " + daBau + "/" + coMat.size() + " đã chọn";
		for (ServerPlayer p : ds) {
			int o = choDung.getOrDefault(p.getUUID(), -1);
			Integer chon = b.phieu.get(p.getUUID());
			if (o >= 0 && !Integer.valueOf(o).equals(chon)) Chu.nhanh(p, "Đứng yên trong ô để chọn " + b.cua.get(o).ten + ", " + con, MAU_O[o]);
			else if (chon != null) Chu.nhanh(p, "Bạn chọn " + b.cua.get(chon).ten + ", " + con, MAU_O[chon]);
			else Chu.nhanh(p, "Chọn ngã rẽ: " + con, ChatFormatting.YELLOW);
		}
		ServerLevel w = t.w();
		if (w == null) return;
		for (int i = 0; i < b.o.size(); i++) {
			ParticleOptions hat = new DustParticleOptions(RGB_O[i], 1.6f);
			Vec3 c = b.o.get(i);
			for (int k = 0; k < 20; k++) {
				double g = Math.PI * 2 * k / 20;
				w.sendParticles(hat, true, true, c.x + Math.cos(g) * BAN_KINH_O, c.y + 0.2, c.z + Math.sin(g) * BAN_KINH_O, 1, 0, 0, 0, 0);
			}
			// cột sáng giữa ô, mỗi phiếu cao thêm một nấc
			for (int k = 0; k < 6 + 2 * b.dem(i, coMat); k++) w.sendParticles(hat, true, true, c.x, c.y + 0.5 + k * 0.5, c.z, 1, 0.05, 0, 0.05, 0);
		}
	}

	/** Người này còn đang chờ chọn phước. */
	static boolean choPhuoc(MoRaid.Tran t, UUID ai) {
		return PhuocLuat.cua(t, ai) instanceof PhuocLuat.Nguoi n && !n.moi.isEmpty();
	}

	private void chot(MoRaid.Tran t, Trang tr) {
		Bau b = tr.bau;
		if (b == null) return;
		tr.bau = null;
		Chot c = b.chon(t.nguoi().stream().map(ServerPlayer::getUUID).toList(), r);
		Nga n = b.cua.get(c.cua);
		tr.cho = n;
		String dau = c.phieu == 0 ? "Không ai chọn, bốc được " : c.boc ? "Hoà phiếu, bốc được " : "Cả đội chọn ";
		for (ServerPlayer p : t.nguoi()) Chu.chat(p, dau + n.ten + ". Lợi: " + n.loi + " Hại: " + n.hai, MAU_O[c.cua]);
		tieng(t, SoundEvents.NOTE_BLOCK_BELL.value(), 1);
	}

	@Override
	public void nguoiChet(MoRaid.Tran t, ServerPlayer p) {
		if (t.nho().get(GOI) instanceof Trang tr && tr.dangDanh && tr.dang != null && tr.dang.khongGuc && !tr.guc) guc(t, tr);
	}

	private static void guc(MoRaid.Tran t, Trang tr) {
		tr.guc = true;
		t.bao("Có người gục, giao kèo đứt: đợt này không có quà ngã rẽ.");
	}

	/** Đợt đang đánh đã xong: trả hệ số tạm, xét quà. */
	private void xong(MoRaid.Tran t, Trang tr, boolean hetTran) {
		tr.dangDanh = false;
		tr.conThem = tr.conTinh = 0;
		Nga n = tr.dang;
		tr.dang = null;
		if (n == null) return;
		if (!hetTran && (n.mau != 1 || n.dau != 1)) t.nhanHe(1 / n.mau, 1 / n.dau);
		switch (xetQua(n, tr.troi, tr.guc)) {
			case TRAO -> trao(t, n);
			case CHO_THANG -> tr.no.add(n);
			case QUA_GIO -> {
				if (n.phat != 1) t.nhanHe(n.phat, n.phat);
				for (ServerPlayer p : t.nguoi()) Chu.chat(p, "Chuông đã đổ trước khi sân sạch. Quân địch từ giờ mạnh hơn.", ChatFormatting.RED);
			}
			case CO_NGUOI_GUC -> { } // đã báo lúc gục
		}
	}

	/** Cả đội còn ở chiều sân đều có phần, kể cả đang chờ hồi sinh hay đã hết lượt đứng dậy (t.nguoi() bỏ hai nhóm này). */
	private static void trao(MoRaid.Tran t, Nga n) {
		ServerLevel w = t.w();
		if (w == null) return;
		for (UUID u : t.doi())
			if (w.getServer().getPlayerList().getPlayer(u) instanceof ServerPlayer p && p.level() == w)
				n.qua.forEach((nl, so) -> Qua2.trao(p, "nl:" + nl, so, "ngã rẽ " + n.ten));
	}

	@Override
	public boolean choXong(MoRaid.Tran t, int dot) {
		// đợt trùm không chờ: trùm ngã là trận xong
		if (!(t.nho().get(GOI) instanceof Trang tr) || dot >= t.soDot() || tr.conNo() == 0) return true;
		if (tr.choTre > 0) tr.choTre = 1; // sân sạch sớm thì quân chờ sẵn ra luôn
		return false;
	}

	@Override
	public void het(MoRaid.Tran t, MoRaid.KetQua kq) {
		if (!(t.nho().get(GOI) instanceof Trang tr)) return;
		tr.bau = null;
		tr.cho = null;
		if (kq != MoRaid.KetQua.THANG) {
			tr.dang = null;
			tr.dangDanh = false;
			tr.no.clear();
			return;
		}
		xong(t, tr, true);
		tr.no.forEach(n -> trao(t, n));
		tr.no.clear();
	}

	@Override
	public void don(MoRaid.Tran t) {
		t.nho().remove(GOI);
	}

	// ---------- Màn hình ----------
	private void bam(ServerPlayer p, String nut) {
		MoRaid.Tran t = MoRaid.cua.apply(p.getUUID());
		boolean daBau = false;
		if (t != null && t.nho().get(GOI) instanceof Trang tr && tr.bau != null && t.nguoi().contains(p))
			for (int i = 0; i < tr.bau.cua.size(); i++) {
				if (!nut.equals("d" + tr.bau.dot + ".c" + i)) continue;
				tr.bau.bau(p.getUUID(), i);
				Chu.chat(p, "Bạn chọn đường " + tr.bau.cua.get(i).ten + ".", MAU_O[i]);
				daBau = true;
			}
		if (!daBau || !ManHinh.mo(p, MAN_PHUOC)) ManHinh.mo(p, MAN);
	}

	private Man ve(ServerPlayer p) {
		Man m = new Man(MAN, "Ngã rẽ");
		MoRaid.Tran t = MoRaid.cua.apply(p.getUUID());
		Trang tr = t != null && t.nho().get(GOI) instanceof Trang x ? x : null;
		if (tr == null || tr.bau == null) {
			m.them(Khoi.dong("Ngã rẽ này đã đóng."));
			if (tr != null && tr.cho != null) m.them(Khoi.the("Cả đội đi đường " + tr.cho.ten + ".").mau("gold"));
			return m;
		}
		Bau b = tr.bau;
		List<UUID> coMat = t.nguoi().stream().map(ServerPlayer::getUUID).toList();
		m.them(Khoi.dong("Còn " + Math.ceilDiv(Math.max(0, b.con), 20) + " giây. Cửa nhiều phiếu nhất thắng, hoà thì bốc."));
		if (b.dot + 1 >= t.soDot()) m.them(Khoi.dong(LOI_TRUM).mau("light_purple"));
		for (int i = 0; i < b.cua.size(); i++) {
			Nga n = b.cua.get(i);
			boolean minh = Integer.valueOf(i).equals(b.phieu.get(p.getUUID()));
			m.them(Khoi.the("Ô " + TEN_O[i] + ": " + n.ten + " (" + b.dem(i, coMat) + " phiếu)").mau(i == 0 ? "red" : i == 1 ? "aqua" : "gold")
				.mon(MON_O[i]).nut(new Nut("d" + b.dot + ".c" + i, minh ? "Đã chọn" : "Chọn đường này", minh)));
			m.them(Khoi.muc("Lợi: " + n.loi).mau("green"));
			m.them(Khoi.muc("Hại: " + n.hai).mau("red"));
			m.them(Khoi.dong(n.moTa).mau("gray"));
		}
		m.nut("xem", "Xem phiếu mới");
		return m;
	}

	// ---------- Phần đụng thế giới ----------
	/** Chỗ đặt ô: thử ba khoảng cách tới khi có mặt sàn đứng được. */
	private static Vec3 choO(@Nullable ServerLevel w, Vec3 tam, int i, int so) {
		for (double xa : new double[] {XA_O, XA_O + 3, XA_O - 2}) {
			double[] d = lech(i, so, xa);
			double x = tam.x + d[0], z = tam.z + d[1];
			if (w == null) return new Vec3(x, tam.y, z);
			for (int k = 0; k <= 8; k++) {
				BlockPos o = BlockPos.containing(x, tam.y + (k % 2 == 0 ? k / 2 : -(k + 1) / 2), z);
				if (!rong(w, o.below()) && rong(w, o) && rong(w, o.above())) return new Vec3(x, o.getY(), z);
			}
		}
		double[] d = lech(i, so, XA_O);
		return tam.add(d[0], 0, d[1]);
	}

	private static boolean rong(ServerLevel w, BlockPos o) {
		return w.getBlockState(o).getCollisionShape(w, o).isEmpty();
	}

	private static void tieng(MoRaid.Tran t, SoundEvent s, float cao) {
		Vec3 v = t.san().tam();
		if (t.w() != null) t.w().playSound(null, v.x, v.y, v.z, s, SoundSource.HOSTILE, 4, cao);
	}
}
