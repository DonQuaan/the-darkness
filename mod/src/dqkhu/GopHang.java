package dqkhu;

import dqchung.CongTac;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Cống hàng vào Rễ. */
final class GopHang {
	private GopHang() {}

	static void dangKy() {
		// chuột phải cầm hàng hoặc củi thì xử lý ở đây, còn lại để móc đang có
		Re.Bam sau = Re.bam;
		Re.bam = (p, o, i) -> {
			if (!camDo(p, o, i)) sau.bam(p, o, i);
		};
		TuKiemGopKhu.khoiDong();
	}

	private static boolean camDo(ServerPlayer p, BanCo.O o, int i) {
		ItemStack tay = p.getMainHandItem();
		if (tay.isEmpty()) return false;
		// đang Tĩnh và tới mốc cần củi thì gỗ, que, than làm củi; không thì đi tiếp đường cống
		if (Tinh.canCui(p, o, i) && Tinh.laCui(tay)) {
			Tinh.themCui(p, o, i);
			return true;
		}
		if (Tinh.vuaLayCui(p, o, i)) return true;
		if (bangDiem(tay) == 0) return false;
		nop(p, o, i);
		return true;
	}

	/** Điểm x10 của một món trong chồng; 0 = không nhận. */
	static int diem(ItemStack s) {
		// thành phần riêng: tên, phù phép, hư hại, dữ liệu
		return s.isEmpty() || !s.getComponentsPatch().isEmpty() ? 0 : bangDiem(s);
	}

	/** Tra bảng diemHang theo loại món: id trước, rồi #tag. */
	private static int bangDiem(ItemStack s) {
		Integer v = CauHinh.diemHang.get(BuiltInRegistries.ITEM.getKey(s.getItem()).toString());
		if (v != null) return v;
		for (Map.Entry<String, Integer> e : CauHinh.diemHang.entrySet()) {
			if (!e.getKey().startsWith("#")) continue;
			Identifier the = Identifier.tryParse(e.getKey().substring(1));
			if (the != null && s.is(TagKey.create(Registries.ITEM, the))) return e.getValue();
		}
		return 0;
	}

	/**
	 * Rễ đang giữ lượt cống của ô, -1 = còn trống. Mỗi ô chỉ một Rễ dọn được bằng Cống; Rễ cống dở mà xong bằng Chiến, Tĩnh thì chưa tính là đã dùng lượt,
	 * không thì ô hết đường cống và hàng đã góp mất trắng.
	 */
	static int congO(BanCo.OSo os) {
		if (os.cong < 0 || os.cong >= os.re.size()) return os.cong;
		BanCo.ReSo r = os.re.get(os.cong);
		return r.xong && !"cong".equals(r.cach) ? -1 : os.cong;
	}

	/** Điểm x10 Rễ i đang có, kể cả hàng cống dở ở Rễ đã dọn bằng cách khác: lần nộp tới sẽ chuyển sang đây. */
	static int diemCo(BanCo.OSo os, int i) {
		boolean theo = os.cong != i && os.cong >= 0 && os.cong < os.re.size() && congO(os) == -1;
		return os.re.get(i).diem + (theo ? os.re.get(os.cong).diem : 0);
	}

	static boolean nop(ServerPlayer p, BanCo.O o, int i) {
		if (!CongTac.bat("khu")) return false;
		if (p.isCreative() || p.isSpectator()) return tuChoi(p, "Chế độ này không cống được.");
		BanCo.OSo os = BanCo.oSo(o);
		if (os == null || i < 0 || i >= os.re.size() || os.re.get(i).xong || !BanCo.moDuoc(o)) return tuChoi(p, "Rễ này chưa cống được.");
		if (TranKhu.dangDanh(o, i)) return tuChoi(p, Tinh.DANG_TRAN);
		if (congO(os) != -1 && congO(os) != i) return tuChoi(p, "Ô này đã cống ở Rễ khác.");
		if (diem(p.getMainHandItem()) == 0) return tuChoi(p, "Món này không nhận (đồ có tên, phép hay hư hại cũng không).");
		BanCo.ReSo r = os.re.get(i);
		int can = CauHinh.congDiem * 10 * os.sau;
		if (os.cong != -1 && os.cong != i) { // Rễ cống dở đã được dọn bằng cách khác: hàng đã góp theo sang đây
			r.diem = diemCo(os, i);
			os.re.get(os.cong).diem = 0;
		}
		os.cong = i;
		r.diem += nhan(p, can - r.diem);
		if (r.diem >= can) {
			BanCo.xongRe(o, i, "cong");
			bao(p, "Cống đủ, Rễ đã tan.");
		} else {
			bao(p, "Cống " + r.diem / 10 + "/" + can / 10 + " điểm hàng.");
		}
		return true;
	}

	/** Lấy món đang cầm (Shift: cả món cùng loại trong túi) cho tới đủ can điểm x10; trả điểm đã lấy. */
	static int nhan(ServerPlayer p, int can) {
		ItemStack tay = p.getMainHandItem();
		if (diem(tay) == 0) return 0;
		Item mon = tay.getItem();
		int them = lay(tay, can);
		if (p.isShiftKeyDown()) for (ItemStack s : p.getInventory().getNonEquipmentItems()) {
			if (s.is(mon)) them += lay(s, can - them);
		}
		return them;
	}

	/** Chỉ lấy đúng số món cần, làm tròn lên từng món. */
	private static int lay(ItemStack s, int can) {
		int d = diem(s);
		if (d == 0 || can <= 0) return 0;
		int mon = Math.min(s.getCount(), Math.ceilDiv(can, d));
		s.shrink(mon);
		return mon * d;
	}

	static void bao(ServerPlayer p, String t) {
		p.sendOverlayMessage(Component.literal(t));
	}

	private static boolean tuChoi(ServerPlayer p, String t) {
		bao(p, t);
		return false;
	}
}
