package quantri;

import dqchung.CongTac;
import dqchung.Khoi;
import dqchung.LenhChoi;
import dqchung.Man;
import dqchung.ManHinh;
import dqchung.SoDo;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import quantri.GiapHenXui.Dong;
import quantri.GiapHenXui.Loai;

/** Màn "giap": mỗi món đang mặc hoặc cầm được đổi dòng miễn phí một lần. Mở bằng lệnh "dq giap". */
final class ManGiap {
	static final String MA = "giap";
	private static final EquipmentSlot[] O = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND};

	private ManGiap() {}

	static void dangKy() {
		ManHinh.dangKy(MA, ManGiap::bam, ManGiap::dung);
		LenhChoi.dang("dq giap", (p, a) -> ManHinh.mo(p, MA)); // nút "Đổi dòng giáp" ở màn Của tôi (mod dqduan) chạy lệnh này
	}

	static Man dung(ServerPlayer p) {
		Man man = new Man(MA, "Đổi dòng giáp");
		if (!CongTac.bat("g12")) return man.them(Khoi.dong("Mục này đang tắt."));
		man.them(Khoi.dong("Mỗi món được đổi 1 lần, không mất gì."));
		boolean co = false;
		for (EquipmentSlot o : O) {
			ItemStack s = p.getItemBySlot(o);
			if (!GiapHenXui.laGiap(s)) continue;
			List<Dong> ds = GiapHenXui.doc(s);
			if (ds.isEmpty()) continue;
			co = true;
			String ten = ten(s) + (o.isArmor() ? " đang mặc" : " đang cầm");
			if (!GiapHenXui.laKieuMoi(s)) {
				man.them(Khoi.dong(ten + ": giáp cũ, giữ nguyên. Sách Đổi Mệnh ở đe đổi được sang kiểu mới."));
				continue;
			}
			Dong dang = ds.getFirst();
			Khoi k = Khoi.the(ten + ": " + dang.chu()).mon(BuiltInRegistries.ITEM.getKey(s.getItem()).toString());
			if (GiapHenXui.daDoi(s)) {
				man.them(k);
				man.them(Khoi.dong("Đã đổi rồi. Muốn đổi nữa thì dùng sách Đổi Mệnh ở đe.").mau("gray"));
				continue;
			}
			for (Loai l : GiapHenXui.doiDuoc(s)) {
				if (l != dang.loai()) k.nut(o.name() + "." + l.name(), "Đổi sang " + new Dong(l, true, dang.luc(), dang.cap(), false).chu());
			}
			man.them(k);
		}
		if (!co) man.them(Khoi.dong("Mặc hoặc cầm một món giáp tự chế rồi mở lại."));
		return man;
	}

	/** Người chơi bấm một nút của màn: xong hay không cũng vẽ lại. */
	static void bam(ServerPlayer p, String nut) {
		if (!doi(p, nut)) p.sendSystemMessage(DoKho.hien("Không đổi được món này.", ChatFormatting.GRAY));
		ManHinh.mo(p, MA);
	}

	/** Kiểm lại món đang ở ô đó ngay lúc bấm, không tin màn đã gửi. */
	static boolean doi(ServerPlayer p, String nut) {
		if (!CongTac.bat("g12")) return false;
		for (EquipmentSlot o : O) {
			if (!nut.startsWith(o.name() + ".")) continue;
			ItemStack s = p.getItemBySlot(o);
			if (!GiapHenXui.laGiap(s) || !GiapHenXui.laKieuMoi(s) || GiapHenXui.daDoi(s)) return false;
			List<Dong> ds = GiapHenXui.doc(s);
			if (ds.isEmpty()) return false;
			for (Loai l : GiapHenXui.doiDuoc(s)) {
				if (l == ds.getFirst().loai() || !nut.equals(o.name() + "." + l.name())) continue;
				GiapHenXui.ghiMoi(s, l, ds.getFirst().cap(), true);
				HieuUngGiap.capNhat(p);
				SoDo.ghi("doi_giap", p.getUUID(), Map.of("dong", l.name())); // để biết có dòng nào ai cũng chọn
				p.sendSystemMessage(DoKho.hien("Đã đổi sang " + l.ten + ".", ChatFormatting.GREEN));
				return true;
			}
		}
		return false;
	}

	private static String ten(ItemStack s) {
		return switch (GiapHenXui.doiDuoc(s)[0]) {
			case DAO -> "Mũ";
			case MAU -> "Áo";
			case DANH -> "Quần";
			default -> "Giày";
		};
	}
}
