package dq2vai;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dq2nen.Bat;
import dq2nen.Chu;
import dq2nen.Goi2;
import dq2nen.Kho2;
import dq2nen.LopDon;
import dq2nen.Mon2;
import dq2nen.Nhip2;
import dq2nen.loi.Json2;
import dq2nen.loi.LuatDon;
import dqchung.Guc;
import dqchung.HoSo;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import org.jspecify.annotations.Nullable;

/**
 * Tinh thông vai (mười nấc, trần điểm theo giờ chơi, mỗi nấc bớt 1 % hồi chiêu) và vai phụ (hệ số nền của vai thứ hai ở 40 %).
 * Số ở dq2/coche/bac_tinh_thong_vai.json và vai_phu.json. Điểm nằm trong hồ sơ: vai.tt.&lt;mã&gt;.
 */
public final class TinhThong implements Goi2 {
	static final int NAC_CAO_NHAT = 10;
	private static final String KHOA_GIO = "vai.ttg.gio", KHOA_DA_NHAN = "vai.ttg.so", KHOA_PHU = "vai.phu";
	/** Dùng chiêu được tính khi mình hoặc bạn quanh đây vừa đánh nhau trong 10 giây. */
	private static final int VUA_DANH = 200;
	private static final long[] MOC_MAC_DINH = {15, 40, 80, 140, 220, 320, 450, 610, 800, 1000};

	/** Điểm của một nguồn, trần mỗi giờ chơi và mốc tổng điểm của mười nấc. */
	record So(long tranGio, long haQuai, long dungChieu, long boss, long[] moc) {}

	/** gio và daNhan là sổ mới phải ghi lại; duoc là số điểm thật sự được cộng. */
	record Cong(long gio, long daNhan, long duoc) {}

	@Override
	public void dangKy() {
		ChieuVai.HE_HOI.add(TinhThong::heHoi);
		ChieuVai.DA_DUNG.add(TinhThong::daDung);
		Nhip2.HA_QUAI.add((p, e, s) -> haQuai(p, e));
		Nhip2.BOSS_HA.add((s, ma, duCong, lanDau, trongRaid) -> bossHa(s, duCong));
		LopDon.them("vai.phu", LuatDon.VAI, TinhThong::lopPhu);
	}

	// ---- phần tính, không đụng game ----

	/** Số nấc đã đạt với từng này điểm, 0 tới 10. */
	static int nac(long diem, long[] moc) {
		int n = 0;
		while (n < Math.min(moc.length, NAC_CAO_NHAT) && diem >= moc[n]) n++;
		return n;
	}

	/** Cộng điểm trong trần của giờ chơi hiện tại (giờ tính theo phút chơi thật, đứng treo thì giờ không trôi). */
	static Cong congCoTran(long gioCu, long daNhan, long phut, long them, long tran) {
		long gio = Math.max(0, phut) / 60, da = gio == gioCu ? Math.max(0, daNhan) : 0;
		long duoc = Math.max(0, Math.min(them, tran - da));
		return new Cong(gio, da + duoc, duoc);
	}

	/** Mỗi nấc bớt 1 % thời gian hồi, nhiều nhất 10 %. */
	static double heHoiTheoNac(int nac) {
		return 1 - 0.01 * Math.max(0, Math.min(nac, NAC_CAO_NHAT));
	}

	/** Vai phụ chỉ cho một phần độ lệch của hệ số nền: 1,52 ở 40 % thành 1,208. */
	static double heNen(double nen, double tiLe) {
		return Double.isFinite(nen) ? 1 + LuatDon.kep(tiLe, 0, 1) * (nen - 1) : 1;
	}

	static boolean phuHopLe(String chinh, String phu, int nacChinh, int nacCan) {
		return !chinh.isEmpty() && !phu.isEmpty() && !chinh.equals(phu) && nacChinh >= nacCan;
	}

	/** Thứ mở ra ở một nấc: nấc lẻ là một mẹo của vai, nấc chẵn (hoặc khi vai hết mẹo) là một danh xưng. */
	static String moNac(int nac, String tenVai, List<String> meo, List<String> danhXung) {
		int i = (nac - 1) / 2;
		if (nac % 2 == 1 && i >= 0 && i < meo.size()) return "Mẹo: " + meo.get(i);
		if (nac < 1 || danhXung.isEmpty()) return "";
		return "Danh xưng: " + tenVai + " " + danhXung.get(Math.min(nac, danhXung.size()) - 1);
	}

	// ---- số trong dữ liệu ----

	static JsonObject soCua(String coche) {
		JsonObject o = Kho2.mot("coche", coche);
		return o != null && o.get("so") instanceof JsonObject s ? s : new JsonObject();
	}

	static So so() {
		JsonObject s = soCua("bac_tinh_thong_vai");
		long[] moc = MOC_MAC_DINH;
		if (s.get("moc") instanceof JsonArray a && a.size() == NAC_CAO_NHAT) {
			moc = new long[NAC_CAO_NHAT];
			for (int i = 0; i < NAC_CAO_NHAT; i++) moc[i] = a.get(i).getAsLong();
		}
		return new So(Json2.nguyen(s, "tran_gio", 120), Json2.nguyen(s, "ha_quai", 1), Json2.nguyen(s, "dung_chieu", 3), Json2.nguyen(s, "boss", 25), moc);
	}

	static List<String> danhXung() {
		return Json2.dsChu(soCua("bac_tinh_thong_vai"), "danh_xung");
	}

	static int nacPhu() {
		return Json2.nguyen(soCua("vai_phu"), "nac", 5);
	}

	static double tiLePhu() {
		return Json2.so(soCua("vai_phu"), "ti_le", 0.4);
	}

	// ---- phần đụng game ----

	public static long diem(ServerPlayer p, String vai) {
		return HoSo.docSo(p, Mon2.khoa("vai.tt." + vai));
	}

	/** Nấc tinh thông của một vai, 0 tới 10. */
	public static int nac(ServerPlayer p, String vai) {
		return nac(diem(p, vai), so().moc());
	}

	/** Điểm còn nhận được trong giờ chơi này. */
	static long conLai(ServerPlayer p) {
		return congCoTran(HoSo.docSo(p, KHOA_GIO), HoSo.docSo(p, KHOA_DA_NHAN), HoSo.phut(p), Long.MAX_VALUE, so().tranGio()).duoc();
	}

	/** Vai phụ đang có hiệu lực cho vai chính này, rỗng khi chưa chọn hoặc chưa đủ điều kiện. */
	static String phu(ServerPlayer p, String chinh) {
		String phu = HoSo.docChu(p, KHOA_PHU);
		return !phu.isEmpty() && !chinh.isEmpty() && DqVai.mo(phu) && phuHopLe(chinh, phu, nac(p, chinh), nacPhu()) ? phu : "";
	}

	/** Chọn vai phụ (mã rỗng là bỏ), tự báo cho người chơi. */
	static void chonPhu(ServerPlayer p, String ma) {
		if (!Bat.co("vai") || Guc.dangGuc(p)) return;
		String chinh = DqVai.ma(p);
		if (chinh.isEmpty()) {
			Chu.chat(p, "Nhận vai chính trước đã rồi mới chọn vai phụ.", ChatFormatting.YELLOW);
			return;
		}
		if (!ma.isEmpty() && (!DqVai.mo(ma) || ma.equals(chinh))) {
			Chu.chat(p, "Vai phụ phải là một vai đang mở và khác vai chính.", ChatFormatting.YELLOW);
			return;
		}
		if (!ma.isEmpty() && nac(p, chinh) < nacPhu()) {
			Chu.chat(p, "Tinh thông " + DqVai.ten(chinh) + " tới nấc " + nacPhu() + " thì mới chọn được vai phụ.", ChatFormatting.YELLOW);
			return;
		}
		int cho = DqVai.choDoi(p);
		if (cho > 0) {
			Chu.chat(p, "Vừa giao chiến xong, đợi thêm " + ChieuVai.giay(cho) + " giây không đánh nhau rồi đổi vai phụ.", ChatFormatting.YELLOW);
			return;
		}
		HoSo.ghiChu(p, KHOA_PHU, ma);
		if (ma.isEmpty()) Chu.chat(p, "Bạn đã bỏ vai phụ.", ChatFormatting.GRAY);
		else Chu.chat(p, "Vai phụ của bạn là " + DqVai.ten(ma) + ". Khi cầm vũ khí vai chính, bạn hưởng thêm " + Math.round(tiLePhu() * 100) + " % hệ số nền của vai này.", ChatFormatting.GREEN);
	}

	/** Cộng điểm tinh thông trong trần giờ, lên nấc thì báo. */
	static void cong(ServerPlayer p, String vai, long them) {
		if (vai.isEmpty() || them <= 0) return;
		So s = so();
		Cong c = congCoTran(HoSo.docSo(p, KHOA_GIO), HoSo.docSo(p, KHOA_DA_NHAN), HoSo.phut(p), them, s.tranGio());
		if (c.duoc() <= 0) return;
		HoSo.ghiSo(p, KHOA_GIO, c.gio());
		HoSo.ghiSo(p, KHOA_DA_NHAN, c.daNhan());
		long moi = HoSo.congSo(p, Mon2.khoa("vai.tt." + vai), c.duoc());
		int cu = nac(moi - c.duoc(), s.moc()), len = nac(moi, s.moc());
		for (int n = cu + 1; n <= len; n++) bao(p, vai, n);
	}

	private static void bao(ServerPlayer p, String vai, int nac) {
		String ten = DqVai.ten(vai);
		JsonObject v = Kho2.mot("vai", vai);
		Chu.chat(p, "Tinh thông " + ten + " lên nấc " + nac + "/" + NAC_CAO_NHAT + ": hồi chiêu nhanh hơn " + nac + " %.", ChatFormatting.GOLD);
		String mo = v == null ? "" : moNac(nac, ten, Json2.dsChu(v, "meo"), danhXung());
		if (!mo.isEmpty()) Chu.chat(p, mo, ChatFormatting.AQUA);
		if (nac == nacPhu()) Chu.chat(p, "Giờ bạn được ghép thêm vai phụ: gõ /vai, bấm Xem kỹ một vai khác rồi chọn làm vai phụ.", ChatFormatting.GREEN);
	}

	private static double heHoi(ServerPlayer p) {
		String vai = DqVai.ma(p);
		return vai.isEmpty() ? 1 : heHoiTheoNac(nac(p, vai));
	}

	private static void daDung(ServerPlayer p, String vai, String chieu) {
		if (dangDanh(p)) cong(p, vai, so().dungChieu());
	}

	private static boolean dangDanh(ServerPlayer p) {
		if (Nhip2.tuGiaoChien(p) <= VUA_DANH) return true;
		return SoVai.banGan(p).stream().anyMatch(q -> Nhip2.tuGiaoChien(q) <= VUA_DANH);
	}

	/** Chỉ tính khi đang cầm vũ khí của vai; quái lồng không cho điểm. */
	private static void haQuai(ServerPlayer p, LivingEntity e) {
		if (!(e instanceof Enemy) || e.entityTags().contains("quantri.spawner") || !DqVai.dangCam(p)) return;
		cong(p, DqVai.ma(p), so().haQuai());
	}

	private static void bossHa(@Nullable MinecraftServer s, Iterable<UUID> duCong) {
		if (s == null) return;
		List<ServerPlayer> ds = new ArrayList<>();
		for (UUID u : duCong) if (s.getPlayerList().getPlayer(u) instanceof ServerPlayer p) ds.add(p);
		for (ServerPlayer p : ds) cong(p, DqVai.ma(p), so().boss());
	}

	private static double lopPhu(LopDon.Don d) {
		// đường nóng: người chưa chọn vai phụ thì dừng ngay ở đây
		if (!Bat.co("vai") || HoSo.docChu(d.nguoi(), KHOA_PHU).isEmpty()) return 1;
		DqVai.Cam c = DqVai.cam(d.nguoi());
		if (c == null) return 1;
		JsonObject o = Kho2.mot("vai", phu(d.nguoi(), c.vai()));
		return o == null ? 1 : heNen(Json2.so(o, d.nguoiDanh() ? "gay" : "chiu", 1), tiLePhu());
	}
}
