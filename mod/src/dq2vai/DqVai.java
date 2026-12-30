package dq2vai;

import com.google.gson.JsonObject;
import dq2nen.BaiThu2;
import dq2nen.Bat;
import dq2nen.Chu;
import dq2nen.Goi2;
import dq2nen.Kho2;
import dq2nen.Khoi2;
import dq2nen.LopDon;
import dq2nen.Moc;
import dq2nen.Mon2;
import dq2nen.Nhip2;
import dq2nen.Noi;
import dq2nen.So2;
import dq2nen.loi.Json2;
import dq2nen.loi.LuatDon;
import dqchung.CongTac;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.LenhChoi;
import java.text.Normalizer;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import org.jspecify.annotations.Nullable;

/**
 * Khung mười hai vai: nhận vai, nối lớp chiêu của từng vai, phím và lệnh. Phần số ở SoVai, phần bấm chiêu ở ChieuVai.
 * Vai chỉ có hiệu lực khi tay chính cầm món 2.0 của vai ấy; cầm món khác thì là người thường.
 */
public final class DqVai implements Goi2 {
	/** Đổi vai sau từng này tick không đánh và không bị đánh. */
	public static final int NGHI_DOI = 600;
	private static final String KHOA = "vai.ma";
	/** Lớp vai lỗi từng này lần thì ngắt tới lần mở server sau, vai còn hệ số nền. */
	private static final int LOI_NGAT = 5;

	/** Vai đang có hiệu lực: người này đã nhận vai và đang cầm món của vai. nhanh là nhánh của món: "", a, b hoặc hop; lop null khi vai chưa có chiêu. */
	record Cam(String vai, JsonObject duLieu, int bac, String nhanh, @Nullable Vai lop) {}

	private static final Map<String, Vai> LOP = new HashMap<>();
	private static final Map<String, Integer> LOI = new HashMap<>();
	/** Ai đang có trạng thái trong lớp vai nào, để gọi roi() đúng một lần. */
	private static final Map<UUID, String> DANG = new HashMap<>();

	@Override
	public void dangKy() {
		Kho2.tatCa("vai").forEach((ma, o) -> {
			Vai v = moLop(ma, o);
			if (v != null) LOP.put(ma, v);
		});
		Noi.vai = DqVai::ma;
		LopDon.them("vai", LuatDon.VAI, SoVai::lopVai);
		LopDon.them("vai.doi", LuatDon.DOI, SoVai::lopDoi);
		Moc.PHIM_F.add(ChieuVai::phimF);
		LenhChoi.dang("vai", DqVai::lenh, () -> Bat.co("vai"));
		Nhip2.DANH_TRUNG.add(SoVai::danhTrung);
		Nhip2.HA_QUAI.add((p, e, s) -> SoVai.haQuai(p, e));
		// nghe thẳng sự kiện vì danh sách chung không cho biết đòn có bị chặn không
		ServerLivingEntityEvents.AFTER_DAMAGE.register((e, s, goc, nhan, chan) -> {
			if (e instanceof ServerPlayer p && s.getEntity() instanceof LivingEntity ke && !(ke instanceof Player)) {
				try {
					SoVai.biDanh(p, ke, nhan, chan);
				} catch (RuntimeException x) {
					Khoi2.LOG.error("[Vai] loi khi tinh don chiu", x);
				}
			}
		});
		Nhip2.moiNguoi(10, DqVai::nhip);
		Nhip2.moi(1200, s -> ChieuVai.don());
		Nhip2.RA.add(DqVai::roi);
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> List.copyOf(s.getPlayerList().getPlayers()).forEach(DqVai::roi));
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			DANG.clear();
			LOI.clear();
			SoVai.xoa();
			ChieuVai.xoa();
		});
		BaiThu2.dang("vai", DqVai::baiThu);
	}

	// ---- phần tính, không đụng game ----

	/** Còn mấy tick nữa mới đổi được vai, 0 là đổi được ngay. */
	static int choDoi(int tuGiaoChien) {
		return Math.max(0, NGHI_DOI - Math.max(0, tuGiaoChien));
	}

	/** Chữ người chơi gõ thành mã: "Hiệp Sĩ", "hiep si", "HIEP_SI" đều ra hiep_si. */
	static String thanhMa(String chu) {
		String s = Normalizer.normalize(chu.strip().toLowerCase(Locale.ROOT), Normalizer.Form.NFD).replaceAll("\\p{M}+", "").replace('đ', 'd');
		return s.replaceAll("[^a-z0-9]+", "_").replaceAll("^_|_$", "");
	}

	/** Phần sau "/vai" khi không phải "chieu": mã vai, rỗng khi muốn thôi vai, null khi gõ toàn dấu nên không hiểu được. */
	static @Nullable String docVai(String[] a) {
		String ma = thanhMa(String.join(" ", a));
		return ma.isEmpty() ? null : ma.equals("thoi") ? "" : ma;
	}

	/** Dựng lớp chiêu của một vai; thiếu hoặc hỏng thì ghi log và trả null, vai ấy chỉ còn hệ số nền. Lớp có mà dựng không được thì ghi cả vào HONG. */
	static @Nullable Vai moLop(String ma, JsonObject o) {
		String lop = Json2.chu(o, "lop", "");
		try {
			return (Vai) Khoi2.dung(lop);
		} catch (ClassNotFoundException e) {
			Khoi2.LOG.warn("[Vai] {} chua co lop chieu {}, chi dung he so nen", ma, lop);
		} catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
			Khoi2.HONG.put("vai " + ma, (e.getCause() != null ? e.getCause() : e).toString());
			Khoi2.LOG.error("[Vai] {} co lop chieu {} nhung khong dung duoc, chi dung he so nen", ma, lop, e);
		}
		return null;
	}

	/** Gọi vào lớp vai: lỗi thì ghi log và trả macDinh, lỗi nhiều lần thì ngắt lớp ấy. */
	static <T> T goi(String ma, String viec, T macDinh, Supplier<T> f) {
		try {
			return f.get();
		} catch (RuntimeException | LinkageError e) {
			int n = LOI.merge(ma, 1, Integer::sum);
			Khoi2.LOG.error("[Vai] {} loi khi {}, lan {}{}", ma, viec, n, n == LOI_NGAT ? ", ngat chieu cua vai nay toi lan mo server sau" : "", e);
			return macDinh;
		}
	}

	static boolean ngat(String ma) {
		return LOI.getOrDefault(ma, 0) >= LOI_NGAT;
	}

	// ---- hỏi ----

	/** Mã vai đang theo; rỗng khi chưa nhận, vai không còn, hoặc công tắc đang tắt. */
	public static String ma(ServerPlayer p) {
		if (!Bat.co("vai")) return "";
		String ma = HoSo.docChu(p, KHOA);
		return !ma.isEmpty() && mo(ma) ? ma : "";
	}

	/** Vai này có dữ liệu và công tắc đang bật. */
	public static boolean mo(String ma) {
		return Kho2.mot("vai", ma) != null && Bat.co("vai." + ma);
	}

	public static String ten(String ma) {
		JsonObject o = Kho2.mot("vai", ma);
		return o == null ? ma : Json2.chu(o, "ten", ma);
	}

	/** Còn mấy tick nữa người này mới đổi được vai. */
	public static int choDoi(ServerPlayer p) {
		return choDoi(Nhip2.tuGiaoChien(p));
	}

	/** Đang cầm món của vai mình, tức vai đang có hiệu lực. */
	public static boolean dangCam(ServerPlayer p) {
		return cam(p) != null;
	}

	static @Nullable Cam cam(ServerPlayer p) {
		String ma = ma(p);
		if (ma.isEmpty() || !p.isAlive() || p.isSpectator() || Guc.dangGuc(p)) return null;
		CompoundTag dau = Mon2.dau(p.getMainHandItem());
		JsonObject mon = dau == null ? null : Mon2.duLieu(dau.getStringOr("m", ""));
		if (mon == null || !ma.equals(Json2.chu(mon, "vai", ""))) return null;
		return new Cam(ma, Kho2.mot("vai", ma), dau.getIntOr("bac", 0), Json2.chu(mon, "nhanh", ""), ngat(ma) ? null : LOP.get(ma));
	}

	/** Bối cảnh cho lớp vai. Gọi hàm này là đã đánh dấu người ấy có trạng thái trong lớp vai. */
	static Vai.Luot luot(ServerPlayer p, Cam c, double hieuQua) {
		DANG.put(p.getUUID(), c.vai());
		return new Vai.Luot(p, c.duLieu(), c.bac(), c.nhanh(), hieuQua, SoVai.banGan(p));
	}

	// ---- nhận, rời ----

	/** Nhận hoặc đổi vai, tự báo cho người chơi. true khi sau lời gọi này người ấy đang theo vai ma; mã rỗng là thôi không theo vai nào. */
	public static boolean nhan(ServerPlayer p, String ma) {
		if (!Bat.co("vai") || Guc.dangGuc(p)) return false;
		if (!ma.isEmpty() && !mo(ma)) {
			Chu.chat(p, "Chưa có vai này. Gõ /vai để xem các vai đang mở.", ChatFormatting.YELLOW);
			return false;
		}
		String cu = ma(p);
		if (cu.equals(ma)) {
			Chu.chat(p, ma.isEmpty() ? "Bạn chưa theo vai nào." : "Bạn đang theo vai " + ten(ma) + " rồi.", ChatFormatting.GRAY);
			return true;
		}
		int cho = choDoi(p);
		if (cho > 0) {
			Chu.chat(p, "Vừa giao chiến xong, đợi thêm " + ChieuVai.giay(cho) + " giây không đánh nhau rồi đổi vai.", ChatFormatting.YELLOW);
			return false;
		}
		roi(p);
		HoSo.ghiChu(p, KHOA, ma);
		if (ma.isEmpty()) Chu.chat(p, "Bạn đã thôi vai " + ten(cu) + ".", ChatFormatting.GRAY);
		else Chu.chat(p, "Bạn theo vai " + ten(ma) + ". Cầm vũ khí của vai trên tay chính thì vai có hiệu lực.", ChatFormatting.GREEN);
		return true;
	}

	/** Xoá trạng thái của người này trong lớp vai và vạch tuyệt kỹ; hồi chiêu giữ nguyên. */
	private static void roi(ServerPlayer p) {
		String cu = DANG.remove(p.getUUID());
		Vai v = cu == null ? null : LOP.get(cu);
		SoVai.quen(p.getUUID());
		if (v != null) goi(cu, "roi vai", null, () -> {
			v.roi(p);
			return null;
		});
	}

	private static void nhip(ServerPlayer p) {
		// công tắc vừa tắt, hoặc hồ sơ vừa được nhập lại: vai trong hồ sơ không còn là vai đang có trạng thái
		String cu = DANG.get(p.getUUID());
		if (cu != null && !cu.equals(ma(p))) roi(p);
		Cam c = cam(p);
		if (c == null) return;
		if (c.lop() != null) goi(c.vai(), "nhip", null, () -> {
			c.lop().nhip(luot(p, c, 1));
			return null;
		});
		SoVai.ve(p, c);
	}

	private static void lenh(ServerPlayer p, String[] a) {
		if (a.length > 0 && thanhMa(a[0]).equals("chieu")) {
			ChieuVai.lenh(p, a.length > 1 ? thanhMa(a[1]) : "");
			return;
		}
		if (a.length > 0) {
			String ma = docVai(a);
			if (ma == null) Chu.chat(p, "Chưa rõ bạn muốn vai nào. Gõ /vai để xem các vai đang mở.", ChatFormatting.YELLOW);
			else nhan(p, ma);
			return;
		}
		if (So2.moTrang(p, "vai")) return;
		String dang = ma(p);
		Chu.chat(p, dang.isEmpty() ? "Bạn chưa theo vai nào." : "Bạn đang theo vai " + ten(dang) + (dangCam(p) ? "." : ", chưa cầm vũ khí của vai."), ChatFormatting.AQUA);
		List<String> ds = Kho2.tatCa("vai").keySet().stream().filter(DqVai::mo).map(DqVai::ten).toList();
		Chu.chat(p, ds.isEmpty() ? "Chưa có vai nào mở." : "Các vai: " + String.join(", ", ds) + ". Gõ /vai và tên vai để nhận, /vai thoi để bỏ.", ChatFormatting.GRAY);
	}

	/** Bài thử trong game trên máy thử: nhận vai, cầm đúng món, hệ số thật của một đòn, phím F. */
	private static void baiThu(BaiThu2.Bai b) {
		String ten = "ThuVai", vai = "hiep_si", mon = "cay_hiep_si_04";
		boolean chaBat = Bat.co("vai");
		CongTac.dat("vai", true); // cha tắt thì con luôn đọc ra tắt, nên bật cha rồi mới nhớ được trạng thái thật của con
		boolean conBat = Bat.co("vai." + vai);
		CongTac.dat("vai." + vai, true);
		b.don(() -> {
			CongTac.dat("vai." + vai, conBat);
			CongTac.dat("vai", chaBat);
		});
		b.goiNguoi(ten);
		b.nghi(5);
		b.lam(() -> {
			ServerPlayer p = b.nguoi(ten);
			b.kiem("nhan vai", nhan(p, vai) && Noi.vai.vai(p).equals(vai), Noi.vai.vai(p));
			b.kiem("tay khong thi vai chua co hieu luc", !dangCam(p), "");
			ItemStack s = new ItemStack(Items.DIAMOND_SWORD);
			CustomData.update(DataComponents.CUSTOM_DATA, s, t -> {
				CompoundTag d = new CompoundTag();
				d.putString("m", mon);
				d.putInt("bac", 4);
				t.put("dq2", d);
			});
			p.setItemInHand(InteractionHand.MAIN_HAND, s);
			b.kiem("cam dung mon thi co hieu luc", dangCam(p), Mon2.vai(s));
			var xacSong = net.minecraft.world.entity.EntityTypes.ZOMBIE.create(p.level(), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
			double he = SoVai.lopVai(new LopDon.Don(p, xacSong, p.damageSources().playerAttack(p), true, false));
			b.kiem("he so gay o khoang cua khung", he >= 0.51 && he <= 2.5, he);
			boolean coChieu = cam(p).lop() != null;
			b.kiem("phim F chi bi giu khi vai co chieu", Moc.phimF(p) == coChieu, coChieu);
			SoVai.datVach(p, 55);
			b.kiem("thoi vai thi het hieu luc va mat vach", nhan(p, "") && Noi.vai.vai(p).isEmpty() && !dangCam(p) && SoVai.vach(p) == 0, SoVai.vach(p));
		});
	}
}
