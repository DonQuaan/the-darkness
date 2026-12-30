package dq2coche;

import dq2nen.*;
import dq2nen.loi.Json2;
import dqchung.*;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.*;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.util.Prediction;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.level.Level;

/** Ba mảnh bản đồ từ ba việc khác nhau, ghép lại được một la bàn chỉ tới công trình hiếm. */
public final class CcManhBanDoCo implements CoChe {
	private static final String[] NGUON = {"Mảnh góc bắc, do hạ quái", "Mảnh góc giữa, do đào quặng", "Mảnh góc nam, do hạ boss hoặc vào công trình"};

	@Override
	public void mo(KhungCoChe k) {
		double tlQuai = k.so("ti_le_quai", 0.03), tlQuang = k.so("ti_le_quang", 0.04), tlCong = k.so("ti_le_cong_trinh", 0.34);
		int chacQuai = k.nguyen("chac_quai", 40), chacQuang = k.nguyen("chac_quang", 32), chacCong = k.nguyen("chac_cong_trinh", 3), gio = k.nguyen("tran_gio", 1), laBanGio = k.nguyen("la_ban_gio", 2);
		k.haQuai((p, e, nguon) -> { if (CcXuongGiaCongTheoGio.laDich(e)) thu(k, p, 0, tlQuai, chacQuai); });
		k.phaKhoi((p, o, cu) -> { if (laQuang(BuiltInRegistries.BLOCK.getKey(cu.getBlock()).getPath())) thu(k, p, 1, tlQuang, chacQuang); });
		k.bossHa((s, ma, duCong, lanDau, trongRaid) -> {
			for (var u : duCong) if (s.getPlayerList().getPlayer(u) instanceof ServerPlayer p) thu(k, p, 2, 1, 1);
		});
		Noi.VAO_CONG_TRINH.add((p, ma, hop, quay, khoa) -> k.sau(1, () -> { if (!p.isRemoved() && k.hoi(p, "vao", 6000)) thu(k, p, 2, tlCong, chacCong); }));
		k.trang("minecraft:filled_map", (p, man) -> {
			for (int i = 0; i < NGUON.length; i++) {
				boolean da = HoSo.docSo(p, k.khoa("manh" + i)) > 0;
				man.them(Khoi.muc(NGUON[i] + (da ? ": đã có" : ": chưa có")).mau(da ? "green" : "gray"));
			}
			if (du(k, p)) man.them(Khoi.the("Đủ ba mảnh.").nut("ghep", "Ghép bản đồ"));
			String dich = HoSo.docChu(p, k.khoa("ten"));
			if (dich.isEmpty()) return;
			BlockPos o = BlockPos.of(HoSo.docSo(p, k.khoa("cho")));
			man.them(Khoi.the("Đích đang chỉ: " + dich + " (" + o.getX() + ", " + o.getZ() + ") ở Miền Thắp Đêm.").nut("laban", "Làm la bàn mới"));
		}, (p, nut) -> {
			if (nut.equals("ghep")) ghep(k, p, gio);
			// có trần: la bàn là món bán được cho dân làng, làm mãi thì thành máy đẻ ngọc
			if (nut.equals("laban") && !HoSo.docChu(p, k.khoa("ten")).isEmpty() && k.hoi(p, "laban", 100)) {
				if (k.tranGio(p, "laban", 1, laBanGio) > 0) laBan(k, p);
				else Chu.chat(p, "Giờ chơi này bạn đã làm đủ la bàn rồi.", ChatFormatting.YELLOW);
			}
			k.moTrang(p);
		});
	}

	private static boolean du(KhungCoChe k, ServerPlayer p) {
		for (int i = 0; i < NGUON.length; i++) if (HoSo.docSo(p, k.khoa("manh" + i)) <= 0) return false;
		return true;
	}

	private static void thu(KhungCoChe k, ServerPlayer p, int i, double tiLe, int chac) {
		if (HoSo.docSo(p, k.khoa("manh" + i)) > 0) return;
		long truot = HoSo.docSo(p, k.khoa("xui" + i));
		boolean duoc = Mon2.trung(p.getRandom().nextDouble(), tiLe, truot, chac);
		HoSo.ghiSo(p, k.khoa("xui" + i), duoc ? 0 : truot + 1);
		if (!duoc) return;
		HoSo.ghiSo(p, k.khoa("manh" + i), 1);
		Chu.chat(p, "Nhặt được " + NGUON[i].replace("Mảnh", "mảnh bản đồ cổ") + ". Trang Mảnh bản đồ cổ cho biết còn thiếu gì.", ChatFormatting.GOLD);
	}

	private static ResourceKey<Level> mien() { return ResourceKey.create(Registries.DIMENSION, Identifier.fromNamespaceAndPath("thapdem", "mien")); }

	private static void ghep(KhungCoChe k, ServerPlayer p, int gio) {
		if (!du(k, p)) return;
		if (!k.hoi(p, "tim", 200)) {
			Chu.chat(p, "Vừa thử xong, đợi mười giây rồi ghép lại.", ChatFormatting.YELLOW);
			return;
		}
		var tat = Kho2.tatCa("congtrinh");
		List<String> hiem = tat.keySet().stream().filter(m -> !Json2.co(tat.get(m), "nhap", false) && Json2.chu(tat.get(m), "kieu", "").equals("hiem")).toList();
		long lan = HoSo.docSo(p, k.khoa("lan"));
		String ma = chon(hiem, lan);
		ServerLevel w = p.level().getServer().getLevel(mien());
		if (ma == null || w == null) ghepXong(k, p, gio, lan, ma, null);
		else if (Noi.noi.hoi(p, w, p.blockPosition(), ma, (q, o) -> { if (k.bat() && du(k, q)) ghepXong(k, q, gio, lan, ma, o); }))
			Chu.chat(p, "Ba mảnh đang khớp dần vào nhau, đợi vài giây nhé.", ChatFormatting.GRAY);
	}

	/** Đã có câu trả lời cho công trình ma, o là null khi chưa định được chỗ; chỉ tới đây mới tính lần và trừ mảnh. */
	private static void ghepXong(KhungCoChe k, ServerPlayer p, int gio, long lan, String ma, BlockPos o) {
		if (o == null) {
			HoSo.ghiSo(p, k.khoa("lan"), lan + 1);
			Chu.chat(p, "Chưa định được chỗ nào. Mảnh vẫn còn, thử ghép lại sau ít phút.", ChatFormatting.YELLOW);
		} else if (k.tranGio(p, "ghep", 1, gio) == 0) Chu.chat(p, "Giờ chơi này bạn đã ghép đủ rồi, mảnh vẫn còn.", ChatFormatting.YELLOW);
		else {
			for (int i = 0; i < NGUON.length; i++) HoSo.ghiSo(p, k.khoa("manh" + i), 0);
			HoSo.ghiSo(p, k.khoa("lan"), lan + 1);
			HoSo.ghiSo(p, k.khoa("cho"), o.asLong());
			HoSo.ghiChu(p, k.khoa("ten"), Json2.chu(Kho2.mot("congtrinh", ma), "ten", "Công trình hiếm"));
			laBan(k, p);
		}
	}

	private static void laBan(KhungCoChe k, ServerPlayer p) {
		ItemStack s = new ItemStack(Items.COMPASS);
		s.set(DataComponents.LODESTONE_TRACKER, new LodestoneTracker(Optional.of(GlobalPos.of(mien(), BlockPos.of(HoSo.docSo(p, k.khoa("cho"))))), false));
		s.set(DataComponents.CUSTOM_NAME, Chu.hien("La bàn tới " + HoSo.docChu(p, k.khoa("ten")), ChatFormatting.GOLD));
		p.getInventory().placeItemBackInInventory(s, Prediction.SERVER_ONLY);
		Chu.chat(p, "Bản đồ đã ghép. La bàn chỉ đúng hướng khi bạn ở Miền Thắp Đêm.", ChatFormatting.GOLD);
	}

	static boolean laQuang(String khoi) { return khoi.endsWith("_ore") || khoi.equals("ancient_debris"); }

	/** Mỗi lần ghép (hay mỗi lần tìm trượt) sang công trình hiếm kế tiếp. */
	static String chon(List<String> ds, long lan) { return ds.isEmpty() ? null : ds.get((int) Math.floorMod(lan, (long) ds.size())); }
}
