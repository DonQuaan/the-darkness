package dq2vai;

import com.google.gson.JsonObject;
import dq2nen.Chu;
import dq2nen.GayDon;
import dq2nen.Khoi2;
import dq2nen.LopDon;
import dq2nen.Nhip2;
import dq2nen.loi.Json2;
import dq2nen.loi.LuatDon;
import dq2raid.MoRaid;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import org.jspecify.annotations.Nullable;

/** Phần số của vai: hệ số nền, phần cho bạn và luật cùng vai, vạch tuyệt kỹ 0..100. */
public final class SoVai {
	/** Bạn trong tầm này được hưởng và được tính là cùng đội. */
	public static final double TAM_DOI = 24;
	/** Không ai khác trong tầm này là đang đi một mình. */
	static final double TAM_MOT_MINH = 48;
	public static final double VACH_DAY = 100;
	/** Bậc mở bản yếu và bản đủ của tuyệt kỹ. */
	public static final int BAC_TUYET_KY = 5, BAC_TUYET_KY_DU = 8;
	/** Người thứ nhất, hai, ba, bốn cùng một vai; từ người thứ năm giữ mức của người thứ tư. */
	private static final double[] PHAN = {1, 0.45, 0.30, 0.25};
	/** Quét một nhát trúng cả đàn chỉ tính một lần vạch; bị cả đàn cắn cũng vậy. Đơn vị tick. */
	private static final int NHIP_DANH = 4, NHIP_BI_DANH = 10;
	private static final int NHO_DOI = 20;
	/** Hai vai này tự cho đội phần của mình bằng ấn và khúc nhạc, nên không có phần cố định; ban_cong, ban_song trong tệp là tổng ấy, để cân số. */
	static final Set<String> TU_CHO = Set.of("phong_an_su", "trong_tran");

	/** Một người bạn đang góp phần của vai mình. */
	record Ban(String vai, int bac, UUID ai, double cong, double song) {}

	/** Hệ số do bạn cho: cong nhân đòn đánh ra, chiu nhân đòn nhận vào. motMinh: không ai khác trong 48 khối. */
	record Doi(int luc, double cong, double chiu, boolean motMinh) {}

	private static final class Vach {
		double so;
		int lucDanh = -1000, lucBi = -1000, lucVe = -1000;
		int nacVe;
	}

	private static final Map<UUID, Vach> VACH = new HashMap<>();
	private static final Map<UUID, Doi> DOI = new HashMap<>();

	private SoVai() {}

	// ---- phần tính, không đụng game ----

	/** Phần được hưởng của người đứng thứ i (từ 0) trong những người cùng vai. */
	static double phan(int i) {
		return PHAN[Math.min(Math.max(i, 0), PHAN.length - 1)];
	}

	/** Thứ tự trong nhóm cùng vai: món bậc cao đứng trước, bằng bậc thì theo mã người để hai bên tính ra như nhau. */
	static final Comparator<Ban> THU_TU = Comparator.comparingInt(Ban::bac).reversed().thenComparing(Ban::ai);

	/** Gộp phần của các bạn KHÁC vai với mình: {tổng công, tổng sống}. */
	static double[] gop(String vaiMinh, List<Ban> ban) {
		List<Ban> ds = new ArrayList<>(ban);
		ds.sort(THU_TU);
		Map<String, Integer> dem = new HashMap<>();
		double cong = 0, song = 0;
		for (Ban b : ds) {
			if (b.vai.equals(vaiMinh)) continue;
			double k = phan(dem.merge(b.vai, 1, Integer::sum) - 1);
			cong += b.cong * k;
			song += b.song * k;
		}
		return new double[] {cong, song};
	}

	/** Sống lâu hơn x phần nghĩa là nhận 1 / (1 + x) sát thương: 0,45 ra đúng trần 0,69. */
	static Doi heDoi(int luc, double cong, double song, boolean motMinh) {
		return new Doi(luc, LuatDon.kep(1 + cong, 1, 1.35), LuatDon.kep(1 / (1 + Math.max(0, song)), 0.69, 1), motMinh);
	}

	/** Phần cố định {công, sống} mà người cầm món vai này cho mỗi bạn. */
	static double[] phanBan(String vai, JsonObject duLieu) {
		if (TU_CHO.contains(vai)) return new double[] {0, 0};
		return new double[] {Json2.so(duLieu, "ban_cong", 0), Json2.so(duLieu, "ban_song", 0)};
	}

	/** Hệ số nền của vai. Đi một mình thì nhân thêm "mot_minh"; vai không khai là lớp của nó tự bù. */
	static double nen(JsonObject vai, boolean nguoiDanh, boolean motMinh) {
		String o = nguoiDanh ? "gay" : "chiu";
		double v = Json2.so(vai, o, 1);
		return motMinh && vai.get("mot_minh") instanceof JsonObject m ? v * LuatDon.kep(Json2.so(m, o, 1), 0.5, 1.6) : v;
	}

	/** Hệ số nền nhân hệ số nhất thời của lớp vai; phần nhất thời lạ thì coi như 1. */
	static double heVai(double nen, double rieng) {
		return nen * (Double.isFinite(rieng) ? LuatDon.kep(rieng, 0.5, 1.6) : 1);
	}

	static double congVach(double so, double chung, double rieng) {
		return LuatDon.kep(so + Math.max(0, chung) + (Double.isFinite(rieng) ? rieng : 0), 0, VACH_DAY);
	}

	/** Có vẽ lại vạch không. Chỉ vẽ khi qua một nấc mười điểm, hoặc nhắc lại khi đã đầy: thanh đồ còn phải nhường cho lời báo của boss. */
	static boolean nenVe(int nacCu, int nacMoi, int tuLanVe) {
		if (nacMoi >= 10) return nacCu < 10 || tuLanVe >= 100;
		return nacCu != nacMoi && tuLanVe >= 40;
	}

	static String thanh(int nac) {
		int n = Math.min(10, Math.max(0, nac));
		return "■".repeat(n) + "□".repeat(10 - n);
	}

	// ---- phần đụng game ----

	/** Vạch tuyệt kỹ hiện có, 0 tới 100. */
	public static double vach(ServerPlayer p) {
		Vach v = VACH.get(p.getUUID());
		return v == null ? 0 : v.so;
	}

	static void datVach(ServerPlayer p, double so) {
		Vach v = cua(p);
		v.so = congVach(so, 0, 0);
		v.nacVe = (int) (v.so / 10);
	}

	private static Vach cua(ServerPlayer p) {
		return VACH.computeIfAbsent(p.getUUID(), k -> new Vach());
	}

	/** Người khác đang chơi trong 24 khối, kể cả người đang gục (có chiêu đỡ dậy); xếp gần trước. */
	static List<ServerPlayer> banGan(ServerPlayer p) {
		List<ServerPlayer> ra = new ArrayList<>();
		for (ServerPlayer q : p.level().players()) {
			if (q != p && q.isAlive() && !q.isSpectator() && q.distanceToSqr(p) <= TAM_DOI * TAM_DOI) ra.add(q);
		}
		ra.sort(Comparator.comparingDouble(q -> q.distanceToSqr(p)));
		return ra;
	}

	private static @Nullable Ban ban(ServerPlayer q) {
		DqVai.Cam c = DqVai.cam(q);
		if (c == null) return null;
		double[] cho = phanBan(c.vai(), c.duLieu());
		return new Ban(c.vai(), c.bac(), q.getUUID(), cho[0], cho[1]);
	}

	/** Không ai khác còn sống, đang chơi trong 48 khối cùng chiều. */
	static boolean motMinh(ServerPlayer p) {
		for (ServerPlayer q : p.level().players()) {
			if (q != p && q.isAlive() && !q.isSpectator() && q.distanceToSqr(p) <= TAM_MOT_MINH * TAM_MOT_MINH) return false;
		}
		return true;
	}

	/** Máu vừa bù thật cho người KHÁC tính vào điểm trợ của người hồi khi người ấy đang đứng trong sân raid; có tên trong đội mà ở ngoài thì không. Lỗi ở đây không được làm hỏng chiêu. */
	static void ghiTro(ServerPlayer p, double mau) {
		if (!(mau > 0)) return;
		try {
			MoRaid.Tran t = MoRaid.cua.apply(p.getUUID());
			if (t != null && t.nguoi().stream().anyMatch(q -> q.getUUID().equals(p.getUUID()))) t.diem(p.getUUID()).tro += mau;
		} catch (RuntimeException e) {
			Khoi2.LOG.error("[Vai] loi khi ghi cong tro cho raid", e);
		}
	}

	/** Máu mất thật của đòn đang xét. Số khung đưa cho biDanh là số trước giáp; không đo được thì đành lấy số ấy. */
	static float matThat(ServerPlayer p, float st) {
		float m = Nhip2.vuaMat(p);
		return m >= 0 ? m : st;
	}

	/** Phần chiêu lên bạn mà người này được giữ khi quanh đây có người cùng vai: 1, 0,45, 0,30 hoặc 0,25. Chưa cầm món đúng vai thì 0. */
	public static double phanChoBan(ServerPlayer p) {
		Ban minh = ban(p);
		if (minh == null) return 0;
		int truoc = 0;
		for (ServerPlayer q : banGan(p)) {
			Ban b = ban(q);
			if (b != null && b.vai.equals(minh.vai) && THU_TU.compare(b, minh) < 0) truoc++;
		}
		return phan(truoc);
	}

	private static Doi doi(ServerPlayer p) {
		int nay = Nhip2.tick();
		Doi d = DOI.get(p.getUUID());
		if (d != null && nay - d.luc < NHO_DOI && nay >= d.luc) return d;
		List<Ban> ds = new ArrayList<>();
		for (ServerPlayer q : banGan(p)) {
			Ban b = ban(q);
			if (b != null) ds.add(b);
		}
		double[] g = gop(DqVai.ma(p), ds);
		d = heDoi(nay, g[0], g[1], motMinh(p));
		DOI.put(p.getUUID(), d);
		return d;
	}

	static double lopVai(LopDon.Don d) {
		DqVai.Cam c = DqVai.cam(d.nguoi());
		if (c == null) return 1;
		double nen = nen(c.duLieu(), d.nguoiDanh(), doi(d.nguoi()).motMinh());
		return heVai(nen, c.lop() == null ? 1 : DqVai.goi(c.vai(), "tinh he so", 1.0, () -> c.lop().he(d.nguoi(), d)));
	}

	static double lopDoi(LopDon.Don d) {
		if (!dq2nen.Bat.co("vai")) return 1;
		Doi x = doi(d.nguoi());
		return d.nguoiDanh() ? x.cong : x.chiu;
	}

	static void danhTrung(ServerPlayer p, LivingEntity nan, DamageSource s, float st) {
		DqVai.Cam c = DqVai.cam(p);
		if (c == null || !GayDon.duoc(p, nan)) return;
		double rieng = c.lop() == null ? 0 : DqVai.goi(c.vai(), "danh trung", 0.0, () -> c.lop().danhTrung(DqVai.luot(p, c, 1), nan, s, st));
		congDanh(p, c.duLieu(), rieng);
	}

	/** Đòn kết liễu không đi qua danhTrung của game nên cộng phần chung ở đây, nếu không người một nhát một con sẽ không bao giờ đầy vạch. */
	static void haQuai(ServerPlayer p, LivingEntity e) {
		if (GayDon.dang() || !(e instanceof Enemy)) return;
		DqVai.Cam c = DqVai.cam(p);
		if (c != null) congDanh(p, c.duLieu(), 0);
	}

	private static void congDanh(ServerPlayer p, JsonObject vai, double rieng) {
		Vach v = cua(p);
		int nay = Nhip2.tick();
		boolean tinh = nay - v.lucDanh >= NHIP_DANH;
		if (tinh) v.lucDanh = nay;
		v.so = congVach(v.so, tinh ? diem(vai, "danh") : 0, rieng);
	}

	/** chan: đòn bị khiên hay vũ khí chặn; chặn được vẫn tính là chịu đòn. */
	static void biDanh(ServerPlayer p, LivingEntity ke, float st, boolean chan) {
		if (!chan && !(st > 0)) return;
		DqVai.Cam c = DqVai.cam(p);
		if (c == null) return;
		double rieng = c.lop() == null ? 0 : DqVai.goi(c.vai(), "bi danh", 0.0, () -> c.lop().biDanh(DqVai.luot(p, c, 1), ke, st, chan));
		Vach v = cua(p);
		int nay = Nhip2.tick();
		boolean tinh = nay - v.lucBi >= NHIP_BI_DANH;
		if (tinh) v.lucBi = nay;
		v.so = congVach(v.so, tinh ? diem(c.duLieu(), "bi_danh") : 0, rieng);
	}

	static double diem(JsonObject vai, String loai) {
		return vai.get("vach") instanceof JsonObject o ? Json2.so(o, loai, 0) : 0;
	}

	/** Hiện vạch trên thanh đồ khi vừa giao chiến trong 10 giây. */
	static void ve(ServerPlayer p, DqVai.Cam c) {
		if (c.lop() == null || c.bac() < BAC_TUYET_KY || Nhip2.tuGiaoChien(p) > 200) return;
		Vach v = cua(p);
		int nac = (int) (v.so / 10), nay = Nhip2.tick();
		if (!nenVe(v.nacVe, nac, nay - v.lucVe)) return;
		boolean vuaDay = nac >= 10 && v.nacVe < 10;
		v.nacVe = nac;
		v.lucVe = nay;
		if (nac < 10) {
			Chu.nhanh(p, "Tuyệt kỹ " + thanh(nac) + " " + (int) v.so + "/100", ChatFormatting.AQUA);
			return;
		}
		Chu.nhanh(p, ChieuVai.tenTuyetKy(c.duLieu()) + " đã sẵn sàng: nhìn lên trời rồi bấm phím đổi tay (F)", ChatFormatting.GOLD);
		if (vuaDay) ChieuVai.tieng(p, true);
	}

	static void quen(UUID ai) {
		VACH.remove(ai);
		DOI.remove(ai);
	}

	static void xoa() {
		VACH.clear();
		DOI.clear();
	}
}
