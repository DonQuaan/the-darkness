package dq2coche;

import dq2nen.Bat;
import dq2nen.Chu;
import dq2nen.CoChe;
import dq2nen.KhungCoChe;
import dq2nen.Mon2;
import dq2nen.Nhip2;
import dq2nen.Noi;
import dq2nen.loi.Json2;
import dqchung.Guc;
import dqchung.Khoi;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.component.TypedDataComponent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

/** Truyền nghề giữa món: món ở tay phụ trao phẩm và ấn cho món ở tay chính. Hao một phẩm, món cho về phẩm I, không món nào mất. */
public final class CcTruyenNgheGiuaMon implements CoChe {
	private static final Pattern CAY = Pattern.compile("cay_([a-z_]+?)_(\\d\\d)(_[ab])?");

	/** Mã món cùng cây với món nhận ở phẩm bac; từ VII tới XI giữ nhánh món nhận, chưa có thì theo món cho. Rỗng khi không phải món cây. */
	static String maDich(String maNhan, String maCho, int bac) {
		Matcher n = CAY.matcher(maNhan), c = CAY.matcher(maCho);
		if (!n.matches() || !c.matches()) return "";
		String nhanh = bac < 7 || bac > 11 ? "" : n.group(3) != null ? n.group(3) : c.group(3) != null ? c.group(3) : "_a";
		return String.format("cay_%s_%02d%s", n.group(1), bac, nhanh);
	}

	/** Phẩm món nhận được sau khi hao; 0 khi không hơn phẩm đang có. */
	static int bacDich(int bacCho, int bacNhan, int hao, int toiDa) {
		int d = Math.min(toiDa, bacCho - hao);
		return d > bacNhan ? d : 0;
	}

	/** Dữ liệu của món dựng lại: giữ mọi thứ của món cũ, chỉ mã, phiên bản và phẩm lấy của bản mới. */
	static CompoundTag gop(CompoundTag cu, CompoundTag moi) {
		CompoundTag ra = cu.copy(), d = ra.getCompoundOrEmpty("dq2"), m = moi.getCompoundOrEmpty("dq2");
		for (String k : new String[] {"m", "v", "bac"}) if (m.contains(k)) d.put(k, m.get(k).copy());
		ra.put("dq2", d);
		return ra;
	}

	static List<String> tach(String an) {
		return new ArrayList<>(an.isEmpty() ? List.of() : List.of(an.split(",")));
	}

	/** Dời ấn (chuỗi "nay,hut" ở khoá khoa) từ món cho vào các ô còn trống của món nhận; ấn không vào được thì ở lại món cho. */
	static void doiAn(CompoundTag cho, CompoundTag nhan, String khoa, int soO) {
		List<String> c = tach(cho.getStringOr(khoa, "")), n = tach(nhan.getStringOr(khoa, ""));
		c.removeIf(an -> n.size() < soO && !n.contains(an) && n.add(an));
		if (c.isEmpty()) cho.remove(khoa);
		else cho.putString(khoa, String.join(",", c));
		if (!n.isEmpty()) nhan.putString(khoa, String.join(",", n));
	}

	@Override
	public void mo(KhungCoChe k) {
		int hao = Math.max(1, k.nguyen("hao", 1)), toiDa = k.nguyen("toi_da", 11), phi = k.nguyen("cap_moi_pham", 2), tran = k.nguyen("tran_gio", 3);
		String khoaAn = k.chu("khoa_an", "dq2an");
		k.trang("minecraft:smithing_table", (p, man) -> {
			ItemStack nhan = p.getMainHandItem(), cho = p.getOffhandItem();
			int bac = bacDich(Mon2.bac(cho), Mon2.bac(nhan), hao, toiDa);
			var moi = Mon2.duLieu(maDich(Mon2.ma(nhan), Mon2.ma(cho), bac));
			man.them(Khoi.dong("Tay chính giữ món nhận, tay phụ giữ món cho. Cả hai là vũ khí có bậc của Lò Rèn."));
			String chan = chan(p);
			if (!chan.isEmpty()) man.them(Khoi.dong(chan).mau("gray"));
			else if (maDich(Mon2.ma(nhan), Mon2.ma(cho), 1).isEmpty()) man.them(Khoi.dong("Chưa đủ hai món để truyền nghề.").mau("gray"));
			else if (Mon2.bac(nhan) >= toiDa) man.them(Khoi.dong("Truyền nghề chỉ đưa lên tới bậc " + toiDa + ". Món nhận đã ở mức đó, muốn hơn phải tự rèn.").mau("gray"));
			else if (bac == 0) man.them(Khoi.dong("Món cho phải hơn món nhận ít nhất " + (hao + 1) + " bậc.").mau("gray"));
			else if (moi == null || Mon2.duLieu(maDich(Mon2.ma(cho), Mon2.ma(cho), 1)) == null) man.them(Khoi.dong("Lò chưa có đủ món để đổi hai món này.").mau("gray"));
			else if (biKhoa(Mon2.dau(cho))) man.them(Khoi.dong("Món cho đang khoá, mở khoá rồi mới truyền nghề được.").mau("gray"));
			else {
				man.them(Khoi.dong(Mon2.ten(nhan) + " (bậc " + Mon2.bac(nhan) + ") thành " + Json2.chu(moi, "ten", "món mới") + " (bậc " + bac + ")"));
				man.them(Khoi.dong(Mon2.ten(cho) + " (bậc " + Mon2.bac(cho) + ") về bậc 1. Ấn đang khảm chuyển sang các ô còn trống của món nhận."));
				// màn hình che khung chat, nên lần bấm đầu phải thấy được ngay trên trang
				man.them(Khoi.dong("Phí " + phi * bac + " cấp kinh nghiệm (bạn có " + p.experienceLevel + "), hao " + hao + " bậc.").mau("gold")
					.nut("truyen", dangCho(k, p) ? "Bấm lần nữa để truyền" : "Truyền nghề"));
			}
		}, (p, nut) -> {
			if (nut.equals("truyen")) truyen(k, p, hao, toiDa, phi, tran, khoaAn);
			k.moTrang(p);
		});
	}

	/** Lý do lúc này không truyền được, chưa xét hai món; rỗng là được. */
	private static String chan(ServerPlayer p) {
		if (!Bat.co("nd.vukhi")) return "Lò Rèn đang nghỉ phần vũ khí.";
		return !p.isAlive() || p.isSpectator() || Guc.dangGuc(p) ? "Đứng dậy rồi hãy truyền nghề." : "";
	}

	/** Hai món đang cầm, để lần bấm thứ hai chỉ tính khi vẫn đúng hai món ấy. */
	private static String haiMon(ServerPlayer p) {
		return Mon2.dau(p.getMainHandItem()) + "|" + Mon2.dau(p.getOffhandItem());
	}

	/** Đã bấm lần đầu cho đúng hai món này trong 10 giây qua. */
	private static boolean dangCho(KhungCoChe k, ServerPlayer p) {
		Object[] cu = k.nho(p, "cho", () -> new Object[] {"", 0});
		return haiMon(p).equals(cu[0]) && Nhip2.tick() - (int) cu[1] <= 200;
	}

	private static void truyen(KhungCoChe k, ServerPlayer p, int hao, int toiDa, int phi, int tran, String khoaAn) {
		String chan = chan(p);
		if (!chan.isEmpty()) {
			Chu.chat(p, chan, ChatFormatting.YELLOW);
			return;
		}
		ItemStack nhan = p.getMainHandItem(), cho = p.getOffhandItem();
		int bac = bacDich(Mon2.bac(cho), Mon2.bac(nhan), hao, toiDa);
		String maMoi = maDich(Mon2.ma(nhan), Mon2.ma(cho), bac), maVe = maDich(Mon2.ma(cho), Mon2.ma(cho), 1);
		if (bac == 0 || Mon2.duLieu(maMoi) == null || Mon2.duLieu(maVe) == null) {
			Chu.chat(p, "Hai món này chưa truyền nghề cho nhau được.", ChatFormatting.YELLOW);
			return;
		}
		if (biKhoa(Mon2.dau(cho))) {
			Chu.chat(p, "Món cho đang khoá, mở khoá rồi mới truyền nghề được.", ChatFormatting.YELLOW);
			return;
		}
		int soO = bac >= 7 ? 2 : 1; // cùng luật ô ấn với Ô khảm ấn
		CompoundTag thuCho = tag(cho);
		doiAn(thuCho, tag(nhan), khoaAn, soO);
		if (tach(thuCho.getStringOr(khoaAn, "")).size() > 1) {
			Chu.chat(p, "Món nhận không đủ ô cho ấn. Tháo bớt ấn trên món cho rồi truyền lại.", ChatFormatting.YELLOW);
			return;
		}
		if (p.experienceLevel < phi * bac) {
			Chu.chat(p, "Cần " + phi * bac + " cấp kinh nghiệm để truyền nghề.", ChatFormatting.YELLOW);
			return;
		}
		if (!dangCho(k, p)) {
			Object[] cu = k.nho(p, "cho", () -> new Object[] {"", 0});
			cu[0] = haiMon(p);
			cu[1] = Nhip2.tick();
			Chu.chat(p, "Món cho sẽ về bậc 1. Bấm lần nữa trong 10 giây để truyền.", ChatFormatting.GOLD);
			return;
		}
		ItemStack moiNhan = Noi.mon.tao(maMoi, bac, p.registryAccess()), moiCho = Noi.mon.tao(maVe, 1, p.registryAccess());
		if (moiNhan.isEmpty() || moiCho.isEmpty()) {
			Chu.chat(p, "Lò chưa dựng được món này, hai món còn nguyên.", ChatFormatting.YELLOW);
			return;
		}
		if (k.tranGio(p, "lan", 1, tran) == 0) {
			Chu.chat(p, "Mỗi giờ chơi chỉ truyền nghề được " + tran + " lần. Lát nữa quay lại.", ChatFormatting.YELLOW);
			return;
		}
		CompoundTag tNhan = gop(tag(nhan), tag(moiNhan)), tCho = gop(tag(cho), tag(moiCho));
		doiAn(tCho, tNhan, khoaAn, soO);
		p.giveExperienceLevels(-phi * bac);
		p.setItemInHand(InteractionHand.MAIN_HAND, dung(nhan, moiNhan, tNhan));
		p.setItemInHand(InteractionHand.OFF_HAND, dung(cho, moiCho, tCho));
		k.quen(p, "cho");
		p.level().playSound(null, p.blockPosition(), SoundEvents.SMITHING_TABLE_USE, SoundSource.PLAYERS, 1, 1);
		Chu.chat(p, "Truyền nghề xong: món nhận lên bậc " + bac + ".", ChatFormatting.GREEN);
	}

	private static CompoundTag tag(ItemStack s) {
		return s.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
	}

	/** Khoá của Lò trên dấu dq2: có ghi mà đọc không ra thì vẫn coi là khoá, như Lò Rèn. */
	static boolean biKhoa(CompoundTag dq2) {
		return dq2 != null && dq2.contains("khoa") && dq2.getBooleanOr("khoa", true);
	}

	/** Dòng mô tả của món cũ phải giữ: mọi dòng không do khung món 2.0 viết (Cường Hoá, rune, vệt khắc). */
	static List<Component> dongGiu(List<Component> cu) {
		return new ArrayList<>(cu.stream().filter(x -> x.getStyle().getInsertion() == null || !x.getStyle().getInsertion().startsWith("dq2:")).toList());
	}

	/** Món mới theo khuôn, mang theo tên tự đặt, phép, thành phần của mod khác (đá rune) và dòng mô tả hệ khác viết lên món cũ. */
	private static ItemStack dung(ItemStack cu, ItemStack moi, CompoundTag t) {
		moi.set(DataComponents.CUSTOM_DATA, CustomData.of(t));
		if (cu.has(DataComponents.CUSTOM_NAME)) moi.set(DataComponents.CUSTOM_NAME, cu.get(DataComponents.CUSTOM_NAME));
		if (cu.has(DataComponents.ENCHANTMENTS)) moi.set(DataComponents.ENCHANTMENTS, cu.get(DataComponents.ENCHANTMENTS));
		for (TypedDataComponent<?> c : cu.getComponentsPatch().split().added())
			if (!BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(c.type()).getNamespace().equals("minecraft")) chep(c, moi);
		List<Component> dong = dongGiu(cu.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines());
		if (dong.isEmpty()) return moi;
		dong.addAll(moi.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines());
		moi.set(DataComponents.LORE, new ItemLore(dong.subList(0, Math.min(dong.size(), ItemLore.MAX_LINES))));
		return moi;
	}

	private static <T> void chep(TypedDataComponent<T> c, ItemStack moi) {
		moi.set(c.type(), c.value());
	}
}
