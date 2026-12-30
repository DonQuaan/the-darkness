package dq2coche;

import dq2nen.*;
import dqchung.Khoi;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/** Lời nguyền trên vũ khí: đánh mạnh hơn nhưng kèm một điều cấm khi cầm; làm xong chuỗi việc thì điều cấm mất, sức mạnh ở lại. */
public final class CcVuKhiMangLoiNguyen implements CoChe {
	static final int SACH = 2; // bước 0 hạ quái, bước 1 hạ quái lúc trời tối, bước 2 đã sạch nguyền
	private static final net.minecraft.resources.Identifier MAU = net.minecraft.resources.Identifier.fromNamespaceAndPath("thapdem", "cc_loi_nguyen");
	private record Nguyen(String kieu, int buoc, int dem) {} // phần ghi trên món, kieu rỗng là chưa nguyền
	@Override
	public void mo(KhungCoChe k) {
		double manh = k.so("manh", 1.2), sach = k.so("sach", 1.12), mau = k.so("mau", 6);
		int quai = k.nguyen("quai", 30), dem = k.nguyen("dem", 10), gio = k.nguyen("gio", 2), tranQuai = k.nguyen("tran_quai", 60);
		k.lopDon(d -> d.nguoiDanh() && d.nguon().getEntity() == d.nguoi() ? heMon(d.nguoi().getMainHandItem(), manh, sach) : 1); // thú nuôi không cầm món
		k.moiNguoi(10, p -> camKy(k, p, mau));
		k.haQuai((p, e, nguon) -> {
			ItemStack s = p.getMainHandItem(); Nguyen n = doc(s);
			if (n.kieu.isEmpty() || n.buoc >= SACH || !CcXuongGiaCongTheoGio.laDich(e) || nguon.getEntity() != p) return;
			int[] moi = tien(n.buoc, n.dem, p.level().isDarkOutside(), quai, dem);
			if (moi[0] == n.buoc && moi[1] == n.dem) k.nhanh(p, "Bước cuối chỉ tính quái hạ lúc trời tối.", ChatFormatting.LIGHT_PURPLE); // không tính thì không ăn vào trần giờ
			else if (k.tranGio(p, "quai", 1, tranQuai) == 0) k.nhanh(p, "Giờ này tính đủ quái rồi, chơi thêm một lát hãy hạ tiếp.", ChatFormatting.YELLOW);
			else {
				ghi(s, n.kieu, moi[0], moi[1]);
				if (moi[0] != n.buoc) Chu.chat(p, viec(moi[0], 0, quai, dem), ChatFormatting.LIGHT_PURPLE);
				else k.nhanh(p, "Gỡ nguyền: " + moi[1] + "/" + (moi[0] == 0 ? quai : dem), ChatFormatting.LIGHT_PURPLE);
			}
		});
		k.trang("minecraft:wither_rose", (p, man) -> {
			ItemStack s = p.getMainHandItem(); Nguyen n = doc(s);
			if (!CcMaiLuoiTruocTran.laVuKhi(s)) man.them(Khoi.dong("Cầm vũ khí trên tay chính rồi mở lại trang này."));
			else if (n.kieu.isEmpty()) {
				man.them(Khoi.dong("Nguyền món đang cầm: đòn mạnh thêm " + phanTram(manh) + ". Gỡ: hạ " + quai + " quái rồi " + dem + " quái lúc trời tối, sau đó còn mạnh thêm " + phanTram(sach) + "."));
				man.them(Khoi.muc("Cấm khiên: cầm món này thì không giơ khiên được").nut("nguyen:khien", "Nhận")).them(Khoi.muc("Cạn máu: cầm món này thì máu tối đa bớt " + Math.round(mau / 2) + " tim").nut("nguyen:mau", "Nhận"));
			} else if (n.buoc >= SACH) man.them(Khoi.dong("Món đang cầm đã sạch nguyền và đánh mạnh thêm " + phanTram(sach) + ".").mau("gold"));
			else man.them(Khoi.dong((n.kieu.equals("khien") ? "Đang cấm khiên. " : "Đang cạn máu. ") + viec(n.buoc, n.dem, quai, dem)).mau("light_purple"));
		}, (p, nut) -> {
			ItemStack s = p.getMainHandItem();
			if ((nut.equals("nguyen:khien") || nut.equals("nguyen:mau")) && CcMaiLuoiTruocTran.laVuKhi(s) && s.getCount() == 1 && doc(s).kieu.isEmpty()) {
				if (k.tranGio(p, "nguyen", 1, gio) == 0) k.nhanh(p, "Giờ này nhận đủ lời nguyền rồi, chơi thêm một lát hãy quay lại.", ChatFormatting.YELLOW);
				else { ghi(s, nut.substring(7), 0, 0); Chu.chat(p, viec(0, 0, quai, dem), ChatFormatting.LIGHT_PURPLE); }
			}
			k.moTrang(p);
		});
	}

	private static void camKy(KhungCoChe k, ServerPlayer p, double mau) { // giữ điều cấm khi đang cầm món còn nguyền
		Nguyen n = doc(p.getMainHandItem());
		if (n.kieu.isEmpty() || n.buoc >= SACH) return;
		if (n.kieu.equals("khien")) for (var tay : net.minecraft.world.InteractionHand.values()) {
			ItemStack khien = p.getItemInHand(tay);
			if (!khien.has(DataComponents.BLOCKS_ATTACKS)) continue;
			if (!p.getCooldowns().isOnCooldown(khien)) k.nhanh(p, "Lời nguyền trên vũ khí không cho giơ khiên.", ChatFormatting.LIGHT_PURPLE); // chỉ báo lúc vừa khoá
			p.getCooldowns().addCooldown(khien, 30); // dài hơn nhịp 10 tick nên khiên bị khoá liên tục
			if (p.isUsingItem() && p.getUsedItemHand() == tay) p.stopUsingItem(); // giơ sẵn rồi mới đổi sang món nguyền
		} else {
			var a = p.getAttribute(Attributes.MAX_HEALTH);
			if (!a.hasModifier(MAU)) k.nhanh(p, "Lời nguyền trên vũ khí đang rút bớt " + Math.round(mau / 2) + " tim.", ChatFormatting.LIGHT_PURPLE);
			a.addOrUpdateTransientModifier(new AttributeModifier(MAU, -mau, AttributeModifier.Operation.ADD_VALUE));
			int[] luc = k.nho(p, "mau", () -> new int[1]); int nay = luc[0] = Nhip2.tick();
			Nhip2.sau(15, () -> { if (luc[0] == nay) a.removeModifier(MAU); }); // thôi cầm hoặc công tắc tắt thì trả lại máu
		}
	}

	static int[] tien(int buoc, int dem, boolean toi, int canQuai, int canDem) { // tính thêm một con hạ được, trả {bước, đếm}
		if (buoc >= SACH || buoc == 1 && !toi) return new int[] {buoc, dem}; // đã sạch, hoặc bước đêm mà trời còn sáng
		return dem + 1 >= (buoc == 0 ? canQuai : canDem) ? new int[] {buoc + 1, 0} : new int[] {buoc, dem + 1};
	}
	static double he(String kieu, int buoc, double manh, double sach) { return kieu.isEmpty() ? 1 : buoc >= SACH ? sach : manh; } // món thường là 1
	private static double heMon(ItemStack s, double manh, double sach) { Nguyen n = doc(s); return he(n.kieu, n.buoc, manh, sach); }
	private static String phanTram(double he) { return Math.round((he - 1) * 100) + " %"; }
	static String viec(int buoc, int dem, int canQuai, int canDem) {
		return buoc >= SACH ? "Lời nguyền đã tan. Món này giữ lại sức mạnh và không còn cấm gì." : buoc == 0 ? "Gỡ nguyền bước 1: cầm món này tự tay hạ quái (" + dem + "/" + canQuai + ")." : "Gỡ nguyền bước cuối: hạ quái lúc trời tối, Nether và The End không tính (" + dem + "/" + canDem + ").";
	}
	private static Nguyen doc(ItemStack s) {
		CompoundTag t = s.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getCompoundOrEmpty("dqnguyen");
		return new Nguyen(t.getStringOr("k", ""), t.getIntOr("b", 0), t.getIntOr("d", 0));
	}
	private static void ghi(ItemStack s, String kieu, int buoc, int dem) { // ghi đè trọn phần nguyền, dữ liệu khác của món giữ nguyên
		CompoundTag t = new CompoundTag(); t.putString("k", kieu); t.putInt("b", buoc); t.putInt("d", dem);
		CustomData.update(DataComponents.CUSTOM_DATA, s, goc -> goc.put("dqnguyen", t)); s.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
	}
}
