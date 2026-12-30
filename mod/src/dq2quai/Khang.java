package dq2quai;

import com.google.gson.JsonObject;
import dq2nen.Bat;
import dq2nen.Chu;
import dq2nen.Goi2;
import dq2nen.He;
import dq2nen.LopDon;
import dq2nen.Mon2;
import dq2nen.Nhip2;
import dq2nen.Noi;
import dq2nen.loi.Json2;
import dq2nen.loi.LuatDon;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Kháng và thích nghi: món có hệ khắc loài thì đau hơn (He.nhan); đánh mãi một hệ lên một loài thì loài ấy quen dần, đổi hệ là hết.
 * Chỉ tính đòn của chính người chơi lên quái 2.0, nhớ riêng từng người và từng loài, mất khi thoát.
 */
final class Khang implements Goi2 {
	/** Chuỗi đòn cùng hệ lên một loài. dem: số nấc đã tính; demLuc: tick tính nấc gần nhất; luc: tick đòn gần nhất. */
	record Chuoi(String he, int dem, int demLuc, int luc) {}

	/** Số chỉnh được: quên sau nho tick không đánh, hai nấc cách nhau cach tick, mien nấc đầu chưa giảm, mỗi nấc sau giảm buoc, tối đa toiDa. */
	record So(int nho, int cach, int mien, double buoc, double toiDa) {
		static So doc(JsonObject s) {
			return new So(Json2.nguyen(s, "phut", 10) * 1200, Json2.nguyen(s, "cach", 10), Json2.nguyen(s, "mien", 8),
				LuatDon.kep(Json2.so(s, "buoc", 0.01), 0, 1), LuatDon.kep(Json2.so(s, "toi_da", 0.15), 0, 0.15));
		}

		/** Phần sát thương còn lại sau dem nấc. */
		double con(int dem) {
			return 1 - Math.min(toiDa, Math.max(0, dem - mien) * buoc);
		}
	}

	private static final Map<UUID, Map<String, Chuoi>> NHO = new HashMap<>();

	@Override
	public void dangKy() {
		LopDon.them("dq2quai.khang", LuatDon.CO_CHE, Khang::he);
		Nhip2.RA.add(p -> NHO.remove(p.getUUID()));
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> NHO.clear());
	}

	/** Chuỗi sau một đòn hệ he: đổi hệ hoặc nghỉ quá lâu thì đếm lại, đòn dồn dập chỉ tính một nấc mỗi cach tick. */
	static Chuoi sau(@Nullable Chuoi cu, String he, int nay, So so) {
		if (cu == null || !cu.he.equals(he) || nay - cu.luc > so.nho) return new Chuoi(he, 1, nay, nay);
		return nay - cu.demLuc >= so.cach ? new Chuoi(he, cu.dem + 1, nay, nay) : new Chuoi(he, cu.dem, cu.demLuc, nay);
	}

	/** Câu báo khi có gì đổi ở đòn này (đầu chuỗi, bắt đầu quen, quen hẳn); null khi không cần nói. */
	static @Nullable String loiNhan(@Nullable Chuoi cu, Chuoi moi, double khac, So so, String tenHe) {
		if (cu == null || !cu.he.equals(moi.he) || moi.luc - cu.luc > so.nho) { // đầu một chuỗi mới
			if (khac > 1) return "Món hệ " + tenHe + " khắc loài này, đòn đau hơn.";
			return khac < 1 ? "Loài này khắc món hệ " + tenHe + ", nên đổi sang hệ khác." : null;
		}
		if (moi.dem == cu.dem) return null;
		double con = so.con(moi.dem);
		if (con == so.con(cu.dem)) return null;
		if (so.con(cu.dem) == 1) return "Loài này đang quen đòn hệ " + tenHe + ". Đổi món hệ khác là hết.";
		return con == 1 - so.toiDa ? "Loài này đã chai với hệ " + tenHe + ", đổi hệ ngay đi." : null;
	}

	private static double he(LopDon.Don d) {
		if (!d.nguoiDanh() || d.nguon().getEntity() != d.nguoi() || !Bat.co("nd.quai")) return 1;
		String ma = Noi.quai.ma(d.doi());
		if (ma.isEmpty()) return 1;
		SoQuai.Loai l = SoQuai.loai(ma);
		if (l == null) return 1;
		ServerPlayer p = d.nguoi();
		// đinh ba đã ném, tên đã bay: hệ là của món đã phóng ra đòn, không phải món đang cầm lúc trúng
		ItemStack vuKhi = d.nguon().getWeaponItem();
		JsonObject mon = Mon2.duLieu(Mon2.ma(vuKhi == null ? p.getMainHandItem() : vuKhi));
		String he = mon == null ? "" : Json2.chu(mon, "he", "");
		Map<String, Chuoi> cua = NHO.computeIfAbsent(p.getUUID(), k -> new HashMap<>());
		if (he.isEmpty()) { // đổi sang món không hệ cũng là đổi tay
			cua.remove(ma);
			return 1;
		}
		So so = So.doc(SoSan.so("khang_va_thich_nghi"));
		Chuoi cu = cua.get(ma), moi = sau(cu, he, Nhip2.tick(), so);
		cua.put(ma, moi);
		double khac = He.cua(he).nhan(l.he().ma());
		String noi = loiNhan(cu, moi, khac, so, He.cua(he).ten());
		if (noi != null) Chu.nhanh(p, noi, khac > 1 && moi.dem == 1 ? ChatFormatting.GREEN : ChatFormatting.YELLOW);
		return khac * so.con(moi.dem);
	}
}
