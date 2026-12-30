import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.Kho2;
import dq2vukhi.LoPhu;
import dq2vukhi.LoPhu.Dem;
import dq2vukhi.LoPhu.Loai;
import java.util.List;
import java.util.Map;
import java.util.function.IntFunction;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

public class ThuLoPhu {
	/** Số nguyên liệu đã bỏ vào món theo đường rèn: món cây trả giá từng bậc từ II, đồ nghề trả 0,6 giá bậc, độc bản không trả. */
	private static long daBo(Loai loai, int bac, String ma, IntFunction<Map<String, Long>> gia) {
		long tong = 0;
		if (loai == Loai.CAY) for (int i = 2; i <= bac; i++) tong += gia.apply(i).getOrDefault(ma, 0L);
		if (loai == Loai.DO_NGHE) tong = gia.apply(bac).getOrDefault(ma, 0L) * 6 / 10;
		return tong;
	}

	private static void khongLoi(String ten, IntFunction<Map<String, Long>> gia) {
		String sai = "";
		int xet = 0;
		for (Loai loai : Loai.values()) for (int bac = 1; bac <= 12; bac++) {
			for (var e : LoPhu.hoan(loai, bac, gia).entrySet()) {
				xet++;
				long tra = e.getValue(), bo = daBo(loai, bac, e.getKey(), gia);
				long tran = loai == Loai.DOC_BAN ? gia.apply(bac).getOrDefault(e.getKey(), 0L) * 3 / 10 : bo * 6 / 10;
				if (tra > tran || tra <= 0 || e.getKey().equals("vat_chung")) sai += loai + " bậc " + bac + " " + e.getKey() + " trả " + tra + " trần " + tran + "; ";
			}
		}
		Kiem.dung(ten + ": không loại nào, bậc nào trả quá phần đã bỏ vào", sai.isEmpty(), sai.isEmpty() ? xet + " dòng trả đã xét" : sai);
	}

	private static JsonObject mon(String s) {
		return JsonParser.parseString(s).getAsJsonObject();
	}

	public static void main(String[] a) {
		Kiem.moKho();
		khongLoi("giá thật trong dq2/bac", LoPhu::gia);
		IntFunction<Map<String, Long>> thu = i -> Map.of("tro_canh", 37L * i + 3, "than_hon", (long) i, "vat_chung", 10L);
		khongLoi("giá mẫu lẻ số", thu);
		khongLoi("giá mẫu rất nhỏ", i -> Map.of("tro_canh", 1L, "dong_an", 2L, "than_hon", 3L));
		long tong = 0;
		for (int i = 2; i <= 7; i++) tong += 37L * i + 3;
		Kiem.dung("món cây bậc VII trả 60 % tổng giá từ bậc II", LoPhu.hoan(Loai.CAY, 7, thu).get("tro_canh") == tong * 6 / 10, LoPhu.hoan(Loai.CAY, 7, thu));
		Kiem.dung("món phát miễn phí bậc I trả 0", LoPhu.hoan(Loai.CAY, 1, thu).isEmpty(), LoPhu.hoan(Loai.CAY, 1, thu));
		Kiem.dung("độc bản trả 0,3 giá đúng bậc", LoPhu.hoan(Loai.DOC_BAN, 9, thu).get("tro_canh") == (37L * 9 + 3) * 3 / 10, LoPhu.hoan(Loai.DOC_BAN, 9, thu));
		Kiem.dung("đồ nghề trả 60 % của 0,6 giá bậc", LoPhu.hoan(Loai.DO_NGHE, 6, thu).get("tro_canh") == (37L * 6 + 3) * 6 / 10 * 6 / 10, LoPhu.hoan(Loai.DO_NGHE, 6, thu));
		Kiem.dung("giá rỗng coi là 0", LoPhu.hoan(Loai.CAY, 12, i -> Map.of()).isEmpty(), "");

		Kiem.dung("bậc 0, bậc âm không trả gì", java.util.Arrays.stream(Loai.values()).allMatch(l -> LoPhu.hoan(l, 0, thu).isEmpty() && LoPhu.hoan(l, -3, thu).isEmpty()), "");
		Kiem.dung("bậc quá 12 không trả hơn bậc 12", LoPhu.hoan(Loai.CAY, 99, thu).equals(LoPhu.hoan(Loai.CAY, 12, thu)) && LoPhu.hoan(Loai.DOC_BAN, 99, thu).isEmpty(), LoPhu.hoan(Loai.CAY, 99, thu));
		Kiem.dung("giá âm coi là 0", LoPhu.hoan(Loai.CAY, 3, i -> Map.of("tro_canh", -50L)).isEmpty(), "");

		Kiem.dung("phân giải món cây thì mở lại lượt nhận bậc I đúng vai", LoPhu.khoaPhatLai(Loai.CAY, "cay_hiep_si_07_a").equals("bac.phat.hiep_si"), LoPhu.khoaPhatLai(Loai.CAY, "cay_hiep_si_07_a"));
		Kiem.dung("đồ nghề, độc bản, mã lạ không mở lại lượt nào", LoPhu.khoaPhatLai(Loai.DO_NGHE, "cay_hiep_si_05").isEmpty() && LoPhu.khoaPhatLai(Loai.DOC_BAN, "cay_hiep_si_05").isEmpty() && LoPhu.khoaPhatLai(Loai.CAY, "riu_da_go").isEmpty(), "");

		Kiem.dung("món cây", LoPhu.loai(mon("{\"loai\":\"cay\",\"nguon\":{\"lo_ren\":\"cay_hiep_si_03\"}}")) == Loai.CAY, "");
		Kiem.dung("đồ nghề rèn thẳng", LoPhu.loai(mon("{\"loai\":\"congcu\",\"nguon\":{\"lo_ren\":\"\"}}")) == Loai.DO_NGHE, "");
		Kiem.dung("rơi từ boss", LoPhu.loai(mon("{\"loai\":\"doc\",\"nguon\":{\"boss\":\"x\"}}")) == Loai.DOC_BAN, "");
		Kiem.dung("món cây mà có nguồn nhặt thì trả mức thấp", LoPhu.loai(mon("{\"loai\":\"cay\",\"nguon\":{\"lo_ren\":\"\",\"boss\":\"x\"}}")) == Loai.DOC_BAN, "");
		Kiem.dung("cây bậc cao rèn thẳng không được trả theo cả cây", LoPhu.loai(mon("{\"loai\":\"cay\",\"bac\":5,\"nguon\":{\"lo_ren\":\"\"}}")) == Loai.DO_NGHE, "");
		Kiem.dung("cây bậc I thuộc cây", LoPhu.loai(mon("{\"loai\":\"cay\",\"bac\":1,\"nguon\":{\"lo_ren\":\"\"}}")) == Loai.CAY, "");
		// lò leo theo mã món, mỗi lần một bậc: trả theo cả cây chỉ đúng khi số trong mã khớp bậc và món trước (nếu đã có tệp) thấp hơn đúng một bậc
		String lech = "";
		int soCay = 0, chuaCoTruoc = 0;
		for (var e : Kho2.tatCa("vukhi").entrySet()) {
			JsonObject o = e.getValue();
			if (LoPhu.loai(o) != Loai.CAY) continue;
			soCay++;
			int bac = o.get("bac").getAsInt();
			if (!e.getKey().matches("cay_[a-z_]+_" + String.format("%02d", bac) + "(_[ab])?")) lech += e.getKey() + " (mã khác bậc) ";
			if (bac == 1) continue;
			JsonObject truoc = Kho2.mot("vukhi", o.getAsJsonObject("nguon").get("lo_ren").getAsString());
			if (truoc == null) chuaCoTruoc++;
			else if (LoPhu.loai(truoc) != Loai.CAY || truoc.get("bac").getAsInt() != bac - 1) lech += e.getKey() + " (món trước sai bậc) ";
		}
		Kiem.dung("món cây thật: mã khớp bậc, không nhảy bậc", soCay > 0 && lech.isEmpty(), soCay + " món cây, " + chuaCoTruoc + " món chưa có tệp món trước " + lech);
		LoPhu.Hoi h = new LoPhu.Hoi("a", 100);
		Kiem.dung("bấm lần hai trong 10 giây", LoPhu.conHan(h, "a", 100) && LoPhu.conHan(h, "a", 300), "");
		Kiem.dung("quá 10 giây, đổi món, chưa bấm lần nào", !LoPhu.conHan(h, "a", 301) && !LoPhu.conHan(h, "b", 101) && !LoPhu.conHan(null, "a", 101) && !LoPhu.conHan(h, "a", 5), "");

		Dem x = new Dem(3, 1, 12.5), y = new Dem(2, 0, 40);
		Kiem.dung("gộp số đếm: cộng quái và boss, giữ đòn lớn nhất", x.gop(y).equals(new Dem(5, 1, 40)) && y.gop(x).equals(x.gop(y)) && Dem.RONG.gop(x).equals(x), x.gop(y));
		Kiem.dung("mốc 100, 1.000, 10.000", LoPhu.moc(99) == 0 && LoPhu.moc(100) == 1 && LoPhu.moc(999) == 1 && LoPhu.moc(1000) == 2 && LoPhu.moc(10000) == 3, "");
		Kiem.dung("dòng mốc viết số kiểu Việt", LoPhu.dongMoc(99, "An") == null && LoPhu.dongMoc(1500, "An").equals("Lò rèn của An, đã qua mốc 1.000 quái"), LoPhu.dongMoc(1500, "An"));

		Kiem.moGame();
		// ngoài server thì thành phần mặc định của món chưa gắn; bài này chỉ cần một thanh kiếm trơn
		Items.DIAMOND_SWORD.builtInRegistryHolder().bindComponents(DataComponentMap.EMPTY);
		ItemStack s = new ItemStack(Items.DIAMOND_SWORD);
		CompoundTag goc = new CompoundTag(), dq2 = new CompoundTag();
		dq2.putString("m", "cay_hiep_si_04");
		dq2.putInt("bac", 4);
		dq2.putInt("sr", 77);
		goc.put("dq2", dq2);
		goc.putString("khac_he", "giu nguyen");
		s.set(DataComponents.CUSTOM_DATA, CustomData.of(goc));
		s.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("Dòng sẵn có"))));
		LoPhu.ghiRen(s, "An", 12);
		LoPhu.ghiRen(s, "Binh", 99);
		LoPhu.ghi(s, new Dem(60, 0, 8));
		Kiem.dung("chưa tới mốc thì mô tả giữ nguyên", s.get(DataComponents.LORE).lines().size() == 1, s.get(DataComponents.LORE).lines().size());
		LoPhu.ghi(s, new Dem(50, 1, 5));
		CompoundTag sau = s.get(DataComponents.CUSTOM_DATA).copyTag(), d = sau.getCompoundOrEmpty("dq2");
		Kiem.dung("số cộng dồn qua hai lần ghi", LoPhu.doc(d).equals(new Dem(110, 1, 8)), LoPhu.doc(d));
		Kiem.dung("người rèn chỉ ghi lần đầu", d.getCompoundOrEmpty("lo").getStringOr("nguoi", "").equals("An") && d.getCompoundOrEmpty("lo").getLongOr("ngay", 0) == 12, d);
		Kiem.dung("không đè phần khác của món", sau.getStringOr("khac_he", "").equals("giu nguyen") && d.getStringOr("m", "").equals("cay_hiep_si_04") && d.getIntOr("sr", 0) == 77 && d.getIntOr("bac", 0) == 4, sau);
		LoPhu.ghi(s, new Dem(900, 0, 0));
		LoPhu.veDong(s);
		List<Component> dong = s.get(DataComponents.LORE).lines();
		Kiem.dung("mốc mới thay dòng cũ, không chồng thêm", dong.size() == 2 && dong.get(0).getString().equals("Dòng sẵn có") && dong.get(1).getString().contains("1.000"), dong.stream().map(Component::getString).toList());
		s.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("Mô tả mới sau nâng bậc"))));
		LoPhu.veDong(s);
		Kiem.dung("mô tả dựng lại thì dòng mốc được đặt lại", s.get(DataComponents.LORE).lines().size() == 2, s.get(DataComponents.LORE).lines().size());
		ItemStack thuong = new ItemStack(Items.DIAMOND_SWORD);
		LoPhu.ghi(thuong, new Dem(5, 0, 0));
		LoPhu.ghiRen(thuong, "An", 1);
		Kiem.dung("đồ thường không bị ghi gì", thuong.get(DataComponents.CUSTOM_DATA) == null || thuong.get(DataComponents.CUSTOM_DATA).isEmpty(), "");
		Kiem.dung("đồ thường và món chưa khoá thì không coi là khoá", !LoPhu.biKhoa(thuong) && !LoPhu.biKhoa(s), "");
		CustomData.update(DataComponents.CUSTOM_DATA, s, t -> t.getCompoundOrEmpty("dq2").putBoolean("khoa", false));
		boolean mo = !LoPhu.biKhoa(s);
		CustomData.update(DataComponents.CUSTOM_DATA, s, t -> t.getCompoundOrEmpty("dq2").putBoolean("khoa", true));
		Kiem.dung("khoa đúng thì khoá, khoa sai thì mở", mo && LoPhu.biKhoa(s), s.get(DataComponents.CUSTOM_DATA));

		// món nhặt được: dòng mốc không nhận là ai rèn
		String maDocBan = Kho2.tatCa("vukhi").entrySet().stream().filter(e -> LoPhu.loai(e.getValue()) == Loai.DOC_BAN).map(Map.Entry::getKey).findFirst().orElse("");
		ItemStack nhat = new ItemStack(Items.DIAMOND_SWORD);
		CompoundTag gocNhat = new CompoundTag(), dauNhat = new CompoundTag();
		dauNhat.putString("m", maDocBan);
		gocNhat.put("dq2", dauNhat);
		nhat.set(DataComponents.CUSTOM_DATA, CustomData.of(gocNhat));
		LoPhu.ghiRen(nhat, "An", 3);
		LoPhu.ghi(nhat, new Dem(150, 0, 0));
		List<String> dongNhat = nhat.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines().stream().map(Component::getString).toList();
		Kiem.dung("món nhặt được ghi mốc mà không nhận người rèn", !maDocBan.isEmpty() && dongNhat.equals(List.of("Sổ lò: đã qua mốc 100 quái")), maDocBan + " " + dongNhat);
		Kiem.xong();
	}
}
