package dqlinh;

import dqchung.CongTac;
import dqchung.HeSoMoi;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** Sát thương cộng và giảm theo cấp hồn, đăng ký vào HeSoMoi. Chỉ đọc, không đụng thuộc tính hay dữ liệu vật phẩm. */
final class SucLinh {
	private static final double SUAT_GAY = 0.15, SUAT_CHIU = 0.12, SUAT_CHIEU = 0.05;
	private static final EquipmentSlot[] GIAP = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
	private static final EquipmentSlot[] TAY = {EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND};
	/** Phần cộng tạm do chiêu: {suất, tick hết hạn}. Chỉ trong RAM. */
	private static final Map<UUID, double[]> CHIEU = new HashMap<>();

	private SucLinh() {}

	static void dangKy() {
		HeSoMoi.dangKyGayNguon("linh", SUAT_GAY, SucLinh::gay);
		HeSoMoi.dangKyChiu("linh", SUAT_CHIU, SucLinh::chiu);
		HeSoMoi.dangKyGayNguon("linh.chieu", SUAT_CHIEU, SucLinh::chieuGay);
		// số tick đếm lại từ đầu ở server sau, nên không giữ hạn cũ
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> CHIEU.clear());
		TuKiemLinhSuc.khoiDong();
	}

	/** Theo loại của vũ khí gây ra đòn (tên bắn ra giữ đúng cung), không theo món đang cầm. */
	static double gay(ServerPlayer p, LivingEntity nan, DamageSource nguon) {
		if (!DqLinh.laQuai(nan) || !CongTac.bat("linh") || !CongTac.bat("linh.satthuong")) return 0;
		LoaiLinh l = MonLinh.loai(MonLinh.vuKhi(p, nguon));
		return l == null ? 0 : CauHinh.gayMoiCap * Hon.cap(p, l);
	}

	/** Giáp đang mặc và khiên đang cầm. HeSoMoi nhân (1 - h), nên trả s / (1 + s) để đòn bị chia (1 + s). */
	static double chiu(ServerPlayer p) {
		if (!CongTac.bat("linh") || !CongTac.bat("linh.satthuong")) return 0;
		int cap = 0;
		for (EquipmentSlot o : GIAP) cap += capMon(p, p.getItemBySlot(o));
		for (EquipmentSlot o : TAY) {
			ItemStack s = p.getItemBySlot(o);
			if (s.has(DataComponents.BLOCKS_ATTACKS)) cap += capMon(p, s);
		}
		double s = Math.min(CauHinh.chiuMoiCap * cap, SUAT_CHIU);
		return s / (1 + s);
	}

	private static int capMon(ServerPlayer p, ItemStack s) {
		LoaiLinh l = MonLinh.loai(s);
		return l == null ? 0 : Hon.cap(p, l);
	}

	static double chieuGay(ServerPlayer p, LivingEntity nan, DamageSource nguon) {
		if (!DqLinh.laQuai(nan) || !CongTac.bat("linh") || !CongTac.bat("linh.chieu")) return 0;
		double[] o = CHIEU.get(p.getUUID());
		return o != null && p.level().getServer().getTickCount() < o[1] ? o[0] : 0;
	}

	/** Chiêu đặt phần cộng sát thương trong số tick tới, thay giá trị cũ; suất hay số tick không dương thì xoá. */
	static void chieuGay(ServerPlayer p, double suat, int tick) {
		if (suat > 0 && tick > 0) CHIEU.put(p.getUUID(), new double[] {suat, p.level().getServer().getTickCount() + tick});
		else xoaChieuGay(p.getUUID());
	}

	static void xoaChieuGay(UUID ai) {
		CHIEU.remove(ai);
	}
}
