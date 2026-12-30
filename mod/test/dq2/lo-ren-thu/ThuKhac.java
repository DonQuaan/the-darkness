package dq2vukhi;

import chung.Kiem;
import dq2nen.Mon2;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import java.util.List;

public class ThuKhac {
	public static void main(String[] a) {
		boolean tang = true;
		long sap = 0;
		for (int n = 1; n <= 2000; n++) {
			long tro = KhacVoTan.gia(n).get("tro_canh");
			if (n > 1) tang &= tro > KhacVoTan.gia(n - 1).get("tro_canh");
			if (n <= 100) sap += KhacVoTan.gia(n).getOrDefault("sap_rang_dong", 0L);
		}
		Kiem.dung("giá tro canh tăng đều qua 2000 vết", tang, KhacVoTan.gia(2000).get("tro_canh"));
		Kiem.dung("vết 1 tốn 40, vết 16 tốn 320", KhacVoTan.gia(1).get("tro_canh") == 40 && KhacVoTan.gia(16).get("tro_canh") == 320, KhacVoTan.gia(16));
		Kiem.dung("giá tăng chậm hơn số vết", KhacVoTan.gia(200).get("tro_canh") < 2 * KhacVoTan.gia(100).get("tro_canh"), "");
		Kiem.dung("100 vết đầu tốn 10 sáp", sap == 10, sap);
		Kiem.dung("chỉ vết thứ mười mới đòi sáp", !KhacVoTan.gia(9).containsKey("sap_rang_dong") && KhacVoTan.gia(10).get("sap_rang_dong") == 1, "");
		Kiem.gan("chưa khắc thì không đổi", KhacVoTan.he(0), 1, 0);
		Kiem.gan("50 vết thêm 20 %", KhacVoTan.he(50), 1.2, 1e-9);
		Kiem.gan("số âm coi như 0", KhacVoTan.he(-5), 1, 0);
		Kiem.dung("phần thêm viết đúng kiểu Việt", KhacVoTan.phanThem(37).equals("+14,8 %") && KhacVoTan.phanThem(25).equals("+10 %"), KhacVoTan.phanThem(37));
		Kiem.dung("chưa tới 25 vết chưa có danh xưng", KhacVoTan.danhXung(24).isEmpty(), "");
		Kiem.dung("mỗi 25 vết đổi một danh xưng", !KhacVoTan.danhXung(25).equals(KhacVoTan.danhXung(50)) && KhacVoTan.danhXung(25).equals(KhacVoTan.danhXung(49)), KhacVoTan.danhXung(25));
		Kiem.dung("không trần: vẫn đổi sau khi hết danh sách", KhacVoTan.danhXung(225).endsWith("lần 2") && !KhacVoTan.danhXung(225).equals(KhacVoTan.danhXung(25)), KhacVoTan.danhXung(225));
		Kiem.moGame();
		Kiem.moKho();
		// ngoài server thì thành phần mặc định của món chưa gắn; bài này chỉ cần một thanh kiếm trơn
		Items.DIAMOND_SWORD.builtInRegistryHolder().bindComponents(DataComponentMap.EMPTY);
		ItemStack s = mon("cay_hiep_si_04", 12);
		s.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("Dòng mô tả cũ"))));
		Kiem.dung("vũ khí bậc XII khắc được, chưa có vết", KhacVoTan.khacDuoc(s) && KhacVoTan.vet(s) == 0, "");
		KhacVoTan.ghi(s, 24);
		KhacVoTan.ghi(s, 25);
		Kiem.dung("số vết ghi vào dấu của món", KhacVoTan.vet(s) == 25, KhacVoTan.vet(s));
		Kiem.dung("seri và mã món giữ nguyên", Mon2.dau(s).getStringOr("sr", "").equals("s1") && Mon2.ma(s).equals("cay_hiep_si_04") && Mon2.bac(s) == 12, Mon2.dau(s));
		List<String> dong = s.get(DataComponents.LORE).lines().stream().map(Component::getString).toList();
		Kiem.dung("mô tả cũ còn, dòng khắc được thay chứ không chồng thêm", dong.size() == 3 && dong.get(0).equals("Dòng mô tả cũ")
			&& dong.get(1).startsWith("Vết khắc: 25") && dong.get(2).startsWith("Danh xưng: "), dong);
		String nutCu = KhacVoTan.maNut(s);
		KhacVoTan.ghi(s, 26);
		Kiem.dung("khắc xong thì nút cũ hết hiệu lực", !KhacVoTan.maNut(s).equals(nutCu), nutCu + " -> " + KhacVoTan.maNut(s));
		Kiem.dung("đổi sang món khác thì nút cũ không khớp", !KhacVoTan.maNut(mon("cay_hiep_si_04", 12)).equals(KhacVoTan.maNut(s)), "");
		Kiem.dung("mã nút hợp lệ", new dqchung.Nut(KhacVoTan.maNut(s), "Khắc").id().equals(KhacVoTan.maNut(s)), KhacVoTan.maNut(s));
		ItemStack thap = mon("cay_hiep_si_04", 11);
		KhacVoTan.ghi(thap, 40);
		Kiem.dung("chưa tới bậc XII thì dấu khắc không tính", !KhacVoTan.khacDuoc(thap) && KhacVoTan.vet(thap) == 0, "");
		Kiem.dung("đồ thường và mã lạ không khắc được", !KhacVoTan.khacDuoc(new ItemStack(Items.DIAMOND_SWORD)) && !KhacVoTan.khacDuoc(mon("khong_co_mon_nay", 12)), "");
		Kiem.xong();
	}

	private static ItemStack mon(String ma, int bac) {
		CompoundTag dq2 = new CompoundTag();
		dq2.putString("m", ma);
		dq2.putInt("bac", bac);
		dq2.putString("sr", "s1");
		CompoundTag goc = new CompoundTag();
		goc.put("dq2", dq2);
		ItemStack s = new ItemStack(Items.DIAMOND_SWORD);
		s.set(DataComponents.CUSTOM_DATA, CustomData.of(goc));
		return s;
	}
}
