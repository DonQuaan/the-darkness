package dq2coche;

import com.google.gson.JsonObject;
import dq2nen.*;
import dq2nen.loi.Json2;
import dq2vai.ChieuVai;
import dqchung.*;
import java.util.*;
import java.util.function.ToIntFunction;
import java.util.function.ToLongFunction;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Tĩnh toạ ngộ chiêu: ngồi yên ở nơi thiêng đủ lâu để một chiêu đã thạo có thêm hoa tiết khi ra chiêu, sức mạnh không đổi. */
public final class CcTinhToaNgoChieu implements CoChe {
	/** Kiểu hoa tiết; hồ sơ nhớ số thứ tự cộng 1, 0 là chưa ngộ. */
	static final List<String> DANG = List.of("chuong", "chu_co", "den", "canh_hoa");
	private static final SimpleParticleType[] HAT = {ParticleTypes.NOTE, ParticleTypes.ENCHANT, ParticleTypes.END_ROD, ParticleTypes.CHERRY_LEAVES};

	private static final class Toa { Vec3 vi; int giay; }

	@Override
	public void mo(KhungCoChe k) {
		int can = k.nguyen("giay", 60), thao = k.nguyen("thao", 40), ttThao = k.nguyen("tt_thao", 100), ban = k.nguyen("ban_kinh", 3);
		JsonObject so = k.o.getAsJsonObject("so"), noi = so.getAsJsonObject("noi"), dang = so.getAsJsonObject("dang");
		if (noi == null || dang == null) return;
		// khung vai gọi sau mỗi chiêu ra được và tự bắt lỗi của người nghe
		ChieuVai.DA_DUNG.add((p, vai, chieu) -> { if (k.bat()) daDung(k, p, vai, chieu, thao); });
		k.moiNguoi(20, p -> {
			Toa t = k.nho(p, "toa", Toa::new);
			Vec3 vi = p.position();
			boolean yen = p.isShiftKeyDown() && t.vi != null && vi.distanceToSqr(t.vi) < 0.09 && Nhip2.tuGiaoChien(p) >= 600 && !Guc.dangGuc(p) && !Noi.vai.vai(p).isEmpty();
			t.vi = vi;
			String kieu = yen ? noiThieng(p, ban, noi) : "";
			t.giay = kieu.isEmpty() ? 0 : t.giay + 1;
			if (kieu.isEmpty()) return;
			if (t.giay < can) k.nhanh(p, "Đang tĩnh toạ, còn " + (can - t.giay) + " giây nữa.", ChatFormatting.LIGHT_PURPLE);
			else {
				t.giay = 0;
				NgoChieu.ngo(k, p, DANG.indexOf(kieu), Json2.chu(dang, kieu, kieu), thao, ttThao);
			}
		});
		k.trang("minecraft:bell", (p, man) -> NgoChieu.ve(k, p, man, can, thao, ttThao, dang), (p, nut) -> {
			if (nut.equals("tat") && k.hoi(p, "tat", 20)) HoSo.ghiSo(p, k.khoa("tat"), 1 - Math.min(1, HoSo.docSo(p, k.khoa("tat"))));
			k.moTrang(p);
		});
	}

	/** Đếm số lần đã ra chiêu (tới mức thạo thì thôi) và vẽ vòng hoa tiết nếu chiêu đã ngộ; chỉ để nhìn. */
	private static void daDung(KhungCoChe k, ServerPlayer p, String vai, String chieu, int thao) {
		long n = HoSo.docSo(p, khoa(k, "dung", vai, chieu));
		if (n < thao) HoSo.ghiSo(p, khoa(k, "dung", vai, chieu), n + 1);
		int i = (int) HoSo.docSo(p, khoa(k, "bt", vai, chieu)) - 1;
		if (i < 0 || i >= HAT.length || HoSo.docSo(p, k.khoa("tat")) > 0) return;
		for (int a = 0; a < 16; a++)
			p.level().sendParticles(HAT[i], p.getX() + Math.cos(a * Math.PI / 8) * 1.1, p.getY() + 0.3, p.getZ() + Math.sin(a * Math.PI / 8) * 1.1, 1, 0, 0.2, 0, 0.02);
	}

	/** Chiêu đã thạo đầu tiên chưa có dáng nào; không còn thì chiêu đầu tiên đang mang dáng khác; không có thì null. */
	static String chon(List<String> ds, ToLongFunction<String> dung, ToIntFunction<String> dang, int can, int moi) {
		List<String> thao = ds.stream().filter(c -> dung.applyAsLong(c) >= can).toList();
		return thao.stream().filter(c -> dang.applyAsInt(c) == 0).findFirst().orElse(thao.stream().filter(c -> dang.applyAsInt(c) != moi).findFirst().orElse(null));
	}

	/** Tinh thông vai đủ cao thì một chiêu chỉ cần một nửa số lần dùng. */
	static int canDung(int thao, long tinhThong, int ttThao) { return tinhThong >= ttThao ? Math.max(1, thao / 2) : thao; }

	private static String noiThieng(ServerPlayer p, int ban, JsonObject noi) {
		BlockPos o = p.blockPosition();
		// cao thêm vì tán anh đào thường ở trên đầu 4 tới 6 khối
		for (BlockPos q : BlockPos.betweenClosed(o.offset(-ban, -1, -ban), o.offset(ban, 6, ban))) {
			String id = BuiltInRegistries.BLOCK.getKey(p.level().getBlockState(q).getBlock()).toString();
			if (noi.has(id)) return noi.get(id).getAsString();
		}
		return "";
	}

	static String khoa(KhungCoChe k, String loai, String vai, String chieu) { return Mon2.khoa(k.khoa(loai + "." + vai + "." + chieu)); }
}

/** Ngộ một dáng mới và trang trong Sổ. */
final class NgoChieu {
	static void ngo(KhungCoChe k, ServerPlayer p, int kieu, String tenDang, int thao, int ttThao) {
		String vai = Noi.vai.vai(p);
		int can = CcTinhToaNgoChieu.canDung(thao, HoSo.docSo(p, Mon2.khoa("vai.tt." + vai)), ttThao);
		Map<String, String> ds = chieu(vai);
		String chon = CcTinhToaNgoChieu.chon(new ArrayList<>(ds.keySet()), c -> HoSo.docSo(p, CcTinhToaNgoChieu.khoa(k, "dung", vai, c)),
			c -> (int) HoSo.docSo(p, CcTinhToaNgoChieu.khoa(k, "bt", vai, c)), can, kieu + 1);
		if (chon == null) {
			Chu.chat(p, "Lòng đã tĩnh nhưng chưa ngộ thêm được gì: cần một chiêu đã ra ít nhất " + can + " lần, hoặc đổi nơi ngồi.", ChatFormatting.GRAY);
			return;
		}
		HoSo.ghiSo(p, CcTinhToaNgoChieu.khoa(k, "bt", vai, chon), kieu + 1);
		Chu.chat(p, "Bạn ngộ ra dáng " + tenDang + " cho chiêu " + ds.get(chon) + ".", ChatFormatting.LIGHT_PURPLE);
	}

	static void ve(KhungCoChe k, ServerPlayer p, Man man, int can, int thao, int ttThao, JsonObject dang) {
		String vai = Noi.vai.vai(p);
		// tinh thông cao thì cần ít lần hơn, trang phải ghi đúng số của người đang xem
		int dich = vai.isEmpty() ? thao : CcTinhToaNgoChieu.canDung(thao, HoSo.docSo(p, Mon2.khoa("vai.tt." + vai)), ttThao);
		man.them(Khoi.dong("Ngồi yên " + can + " giây lúc không giao chiến, cạnh chuông, bàn phù phép, đá chạm khắc hoặc dưới tán anh đào. Chiêu dùng đủ " + dich + " lần được thêm hoa tiết theo nơi ngồi, không mạnh hơn."));
		if (vai.isEmpty()) man.them(Khoi.dong("Bạn chưa nhận vai nên chưa có chiêu để ngộ."));
		else chieu(vai).forEach((ma, ten) -> {
			int i = (int) HoSo.docSo(p, CcTinhToaNgoChieu.khoa(k, "bt", vai, ma)) - 1;
			long n = Math.min(dich, HoSo.docSo(p, CcTinhToaNgoChieu.khoa(k, "dung", vai, ma)));
			String ghi = i >= 0 && i < CcTinhToaNgoChieu.DANG.size() ? ", dáng " + Json2.chu(dang, CcTinhToaNgoChieu.DANG.get(i), "") : "";
			man.them(Khoi.thanh(ten + " " + n + "/" + dich + ghi, (double) n / dich).mau(i >= 0 ? "gold" : "gray"));
		});
		man.nut("tat", HoSo.docSo(p, k.khoa("tat")) == 0 ? "Ẩn hoa tiết" : "Hiện hoa tiết");
	}

	/** Mã chiêu và tên, kể cả tuyệt kỹ, đọc từ tệp vai. */
	private static Map<String, String> chieu(String vai) {
		Map<String, String> ra = new LinkedHashMap<>();
		if (!(Kho2.mot("vai", vai) instanceof JsonObject v)) return ra;
		Json2.ds(v, "chieu").forEach(c -> ra.put(Json2.chu(c, "ma", ""), Json2.chu(c, "ten", "")));
		if (v.get("tuyet_ky") instanceof JsonObject t) ra.put("tuyet_ky", Json2.chu(t, "ten", "Tuyệt kỹ"));
		return ra;
	}
}
