package dq2vukhi;

import dq2nen.Bat;
import dq2nen.Chu;
import dq2nen.Goi2;
import dq2nen.Kho2;
import dq2nen.LopDon;
import dq2nen.Mon2;
import dq2nen.NguyenLieu;
import dq2nen.Nhip2;
import dq2nen.So2;
import dq2nen.loi.Json2;
import dq2nen.loi.LuatDon;
import dqchung.Guc;
import dqchung.Khoi;
import dqchung.Man;
import dqchung.Nut;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

/**
 * Khắc vô tận: vũ khí bậc XII nhận thêm vết khắc không giới hạn, mỗi vết +0,4 % sát thương của nhát do chính tay người cầm.
 * Số vết nằm ở custom_data.dq2.khac của món, nên đi theo món khi cất, trao hay rơi.
 */
final class KhacVoTan implements Goi2 {
	static final double MOI_VET = 0.004;
	static final int MOC_XUNG = 25;
	private static final int NHO_TICK = 10;
	private static final String DONG_VET = "Vết khắc: ", DONG_XUNG = "Danh xưng: ";
	private static final List<String> XUNG = List.of("Người Mài Đêm", "Kẻ Giữ Than", "Tay Khắc Tro", "Người Canh Rạng Đông",
		"Ngọn Lửa Không Tắt", "Bạn Của Bình Minh", "Người Thắp Thiên Đăng", "Dấu Tay Cuối Canh");

	private record Nho(ItemStack mon, int luc, double he) {}

	private static final Map<UUID, Nho> NHO = new HashMap<>();

	@Override
	public void dangKy() {
		So2.trang("khac", "Lò Rèn", "Khắc vô tận", "minecraft:anvil", () -> Bat.co("bac.khac"), KhacVoTan::ve, KhacVoTan::bam);
		LopDon.them("khac_vo_tan", LuatDon.BAC, KhacVoTan::lop);
		Nhip2.RA.add(p -> NHO.remove(p.getUUID()));
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> NHO.clear());
	}

	// ---------- phần tính ----------
	static double he(int vet) {
		return 1 + MOI_VET * Math.max(0, vet);
	}

	/** Giá của vết thứ n (n từ 1): tro canh tăng theo n mũ 0,75, cứ vết thứ mười thì thêm một sáp. */
	static Map<String, Long> gia(int n) {
		Map<String, Long> g = new LinkedHashMap<>();
		g.put("tro_canh", Math.round(40 * Math.pow(n, 0.75)));
		if (n % 10 == 0) g.put("sap_rang_dong", 1L);
		return g;
	}

	/** Danh xưng ứng với số vết; rỗng khi chưa tới mốc đầu. Hết danh sách thì quay lại từ đầu, kèm số vòng. */
	static String danhXung(int vet) {
		int moc = vet / MOC_XUNG - 1;
		if (moc < 0) return "";
		int vong = moc / XUNG.size();
		return XUNG.get(moc % XUNG.size()) + (vong == 0 ? "" : " lần " + (vong + 1));
	}

	/** "+14,8 %" cho 37 vết. */
	static String phanThem(int vet) {
		long n = 4L * vet;
		return "+" + n / 10 + (n % 10 == 0 ? "" : "," + n % 10) + " %";
	}

	// ---------- phần đụng game ----------
	/** Nút khắc buộc vào đúng món và đúng vết đã vẽ: đổi tay hay bấm hai lần liền thì nút cũ hết hiệu lực, không tốn nhầm nguyên liệu. */
	static String maNut(ItemStack s) {
		return "khac:" + TrangLo.dauTay(s) + ":" + (vet(s) + 1);
	}

	/** Vũ khí 2.0 bậc XII thì khắc được. */
	static boolean khacDuoc(ItemStack s) {
		CompoundTag t = Mon2.dau(s);
		return t != null && t.getIntOr("bac", 0) == 12 && Kho2.mot("vukhi", t.getStringOr("m", "")) != null;
	}

	static int vet(ItemStack s) {
		CompoundTag t = Mon2.dau(s);
		return t == null || !khacDuoc(s) ? 0 : Math.max(0, t.getIntOr("khac", 0));
	}

	/** Ghi số vết vào dấu của món và viết lại hai dòng mô tả của phần khắc, giữ nguyên mọi phần khác. */
	static void ghi(ItemStack s, int vet) {
		CustomData.update(DataComponents.CUSTOM_DATA, s, goc -> {
			CompoundTag t = goc.getCompoundOrEmpty("dq2");
			t.putInt("khac", vet);
			goc.put("dq2", t);
		});
		List<Component> dong = new ArrayList<>();
		for (Component c : s.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines()) {
			String chu = c.getString();
			if (!chu.startsWith(DONG_VET) && !chu.startsWith(DONG_XUNG)) dong.add(c);
		}
		dong.add(Component.literal(DONG_VET + vet + " (" + phanThem(vet) + " sát thương)").withStyle(x -> x.withColor(ChatFormatting.AQUA).withItalic(false)));
		String xung = danhXung(vet);
		if (!xung.isEmpty()) dong.add(Component.literal(DONG_XUNG + xung).withStyle(x -> x.withColor(ChatFormatting.GOLD).withItalic(false)));
		s.set(DataComponents.LORE, new ItemLore(dong));
	}

	private static double lop(LopDon.Don d) {
		if (!d.nguoiDanh() || !Bat.co("bac.khac")) return 1;
		ServerPlayer p = d.nguoi();
		if (d.nguon().getEntity() != p) return 1; // thú nuôi không cầm món
		ItemStack s = p.getMainHandItem();
		int nay = Nhip2.tick();
		Nho n = NHO.get(p.getUUID());
		if (n == null || n.mon != s || nay - n.luc >= NHO_TICK) {
			n = new Nho(s, nay, he(vet(s)));
			NHO.put(p.getUUID(), n);
		}
		return n.he;
	}

	private static void khac(ServerPlayer p) {
		ItemStack s = p.getMainHandItem();
		if (!p.isAlive() || p.isSpectator() || Guc.dangGuc(p)) {
			Chu.chat(p, "Đứng dậy rồi hãy khắc.", ChatFormatting.YELLOW);
			return;
		}
		if (!khacDuoc(s)) {
			Chu.chat(p, "Cầm vũ khí bậc XII ở tay chính rồi mới khắc được.", ChatFormatting.YELLOW);
			return;
		}
		int n = vet(s) + 1;
		if (!NguyenLieu.tru(p, gia(n))) {
			Chu.chat(p, "Chưa đủ nguyên liệu cho vết thứ " + n + ".", ChatFormatting.YELLOW);
			return;
		}
		ghi(s, n);
		NHO.remove(p.getUUID());
		p.level().playSound(null, p.blockPosition(), SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.6f, 1.3f);
		Chu.nhanh(p, "Vết khắc thứ " + n + ": " + phanThem(n) + " sát thương", ChatFormatting.AQUA);
		if (n % MOC_XUNG == 0) Chu.chat(p, "Món của bạn mang danh xưng mới: " + danhXung(n) + ".", ChatFormatting.GOLD);
	}

	// ---------- trang Sổ ----------
	private static void ve(ServerPlayer p, Man m) {
		m.them(Khoi.dong("Mỗi vết khắc thêm 0,4 % sát thương cho vũ khí bậc XII, khắc bao nhiêu cũng được."));
		ItemStack s = p.getMainHandItem();
		if (!khacDuoc(s)) {
			m.them(Khoi.dong("Cầm vũ khí bậc XII ở tay chính rồi mở lại trang này.").mau("gray"));
			return;
		}
		int vet = vet(s), n = vet + 1;
		m.them(Khoi.the(s.getHoverName().getString() + ": " + vet + " vết, " + phanThem(vet) + " sát thương.").mau("gold"));
		m.them(Khoi.dong("Danh xưng kế ở vết " + (vet / MOC_XUNG + 1) * MOC_XUNG + ": " + danhXung((vet / MOC_XUNG + 1) * MOC_XUNG) + "."));
		boolean du = true;
		for (var e : gia(n).entrySet()) {
			long co = NguyenLieu.co(p, e.getKey());
			du &= co >= e.getValue();
			m.them(Khoi.muc(NguyenLieu.ten(e.getKey()) + ": có " + co + ", cần " + e.getValue()).mau(co >= e.getValue() ? "green" : "red"));
			if (co < e.getValue()) m.them(Khoi.dong(nguon(e.getKey())).mau("gray"));
		}
		m.them(Khoi.the("Khắc vết thứ " + n).nut(new Nut(maNut(s), "Khắc", !du)));
	}

	private static String nguon(String ma) {
		var b = Kho2.mot("bang", "nguyenlieu");
		var o = b == null ? null : b.getAsJsonObject("muc").getAsJsonObject(ma);
		return o == null ? "" : Json2.chu(o, "nguon", "");
	}

	private static void bam(ServerPlayer p, String nut) {
		if (!nut.startsWith("khac:")) return;
		if (nut.equals(maNut(p.getMainHandItem()))) khac(p);
		else Chu.nhanh(p, "Món trên tay đã đổi, xem lại rồi bấm.", ChatFormatting.YELLOW);
		So2.moTrang(p, "khac");
	}
}
