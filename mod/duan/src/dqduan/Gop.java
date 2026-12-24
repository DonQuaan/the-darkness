package dqduan;

import dqchung.CongTac;
import dqchung.SoDo;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/** Thùng góp: bấm chuột phải cầm đồ là góp ngay, không có hòm trung gian nên không có chỗ để mất hay nhân đôi đồ. */
final class Gop {
	static final String KHONG_LAY_LAI = "Đồ góp không lấy lại được.";
	/** Ai đã được nhắc "không lấy lại được" trong phút này. */
	private static final Set<UUID> DA_NHAC = new HashSet<>();

	/** Vì sao không lấy được món nào. */
	enum Ly { DUOC, SAI_LOAI, DO_LA, DAY_THANH, DAY_LOAI, TRAN_NGUOI, SANG_TAO, TAT }

	record KetQua(Ly ly, int soMon, int soKhoi) {}

	private Gop() {}

	/** 0 đá, 1 gỗ, 2 cát và kính, 3 đồ nén; -1 nếu thùng không nhận loại này. */
	static int loai(ItemStack s) {
		if (s.is(Items.STONE) || s.is(Items.COBBLESTONE)) return 0;
		if (s.is(ItemTags.LOGS)) return 1;
		if (s.is(Items.SAND) || s.is(Items.RED_SAND) || s.is(Items.GLASS)) return 2;
		if (s.is(Items.SLIME_BLOCK) || s.is(Items.EMERALD_BLOCK) || s.is(Items.BONE_BLOCK)) return 3;
		return -1;
	}

	/** Một món tính mấy khối trên thanh. */
	static int heSo(int loai) {
		return loai == 3 ? 9 : 1;
	}

	/** Góp từ một chồng trong túi: chỉ lấy đúng số còn thiếu, phần còn lại ở nguyên trên tay. */
	static KetQua nhan(ServerPlayer p, ItemStack s) {
		if (!CongTac.bat("g2")) return new KetQua(Ly.TAT, 0, 0);
		if (p.isCreative() || p.isSpectator()) return new KetQua(Ly.SANG_TAO, 0, 0);
		int l = s.isEmpty() ? -1 : loai(s);
		if (l < 0) return new KetQua(Ly.SAI_LOAI, 0, 0);
		if (!s.getComponentsPatch().isEmpty()) return new KetQua(Ly.DO_LA, 0, 0); // có tên, phép, chữ riêng...
		int muc = So.mucGop();
		int conThanh = muc - So.daGop();
		if (conThanh <= 0) return new KetQua(Ly.DAY_THANH, 0, 0);
		int conLoai = muc / 2 - So.d.gop.getOrDefault(So.LOAI[l], 0);
		if (conLoai <= 0) return new KetQua(Ly.DAY_LOAI, 0, 0);
		int con = Math.min(conThanh, conLoai);
		if (So.coTran()) {
			int conNguoi = (muc + 1) / 2 - So.d.gopNguoi.getOrDefault(p.getUUID().toString(), 0);
			if (conNguoi <= 0) return new KetQua(Ly.TRAN_NGUOI, 0, 0);
			con = Math.min(con, conNguoi);
		}
		int he = heSo(l);
		int mon = Math.min(s.getCount(), (con + he - 1) / he);
		int khoi = Math.min(mon * he, con);
		String idMon = BuiltInRegistries.ITEM.getKey(s.getItem()).toString();
		s.shrink(mon);
		So.gop(p.getUUID(), l, khoi);
		So.d.ten.put(p.getUUID().toString(), p.getGameProfile().name());
		SoDo.ghi("gop", p.getUUID(), Map.of("mon", idMon, "so", khoi));
		return new KetQua(Ly.DUOC, mon, khoi);
	}

	/** Chuột phải thùng: góp chồng đang cầm; ngồi (Shift) thì góp hết món cùng loại đó trong túi. */
	static void dung(ServerPlayer p) {
		ItemStack tay = p.getMainHandItem();
		if (tay.isEmpty()) {
			DqDuan.bao(p, "Cầm đá, gỗ, cát, kính, hoặc khối slime, ngọc, xương rồi bấm chuột phải vào thùng. Ngồi (Shift) để góp hết. " + KHONG_LAY_LAI, ChatFormatting.YELLOW);
			return;
		}
		Item mon = tay.getItem();
		var kq = nhan(p, tay);
		if (kq.ly() != Ly.DUOC) {
			tuChoi(p, kq.ly());
			return;
		}
		int khoi = kq.soKhoi();
		if (p.isShiftKeyDown()) for (ItemStack s : p.getInventory().getNonEquipmentItems()) {
			if (!s.is(mon)) continue;
			khoi += nhan(p, s).soKhoi(); // hết chỗ thì trả 0, đồ ở nguyên
		}
		DqDuan.bao(p, "Đã góp " + khoi + " khối. Thanh Góp: " + So.daGop() + "/" + So.mucGop() + "." + (DA_NHAC.add(p.getUUID()) ? " " + KHONG_LAY_LAI : ""), ChatFormatting.GREEN);
		So.kiemDay();
		Bang.doiChu();
	}

	private static void tuChoi(ServerPlayer p, Ly ly) {
		DqDuan.bao(p, switch (ly) {
			case SAI_LOAI -> "Thùng không nhận món này. Chỉ nhận đá, gỗ khúc, cát, kính, khối slime, ngọc, xương.";
			case DO_LA -> "Đồ có tên hoặc đồ lạ thì thùng không nhận. Bạn giữ lại nhé.";
			case DAY_THANH -> "Thanh Góp đã đầy. Lấp thanh khác trên Bảng nhé.";
			case DAY_LOAI -> "Loại này đủ rồi. Góp loại khác nhé.";
			case TRAN_NGUOI -> "Phần của bạn đủ rồi, rủ thêm một bạn.";
			case SANG_TAO -> "Đang ở chế độ sáng tạo thì không góp được.";
			default -> "Bảng Dự Án đang tắt.";
		}, ChatFormatting.GRAY);
	}

	static void quenNhac() {
		DA_NHAC.clear();
	}

	/** Chỗ này có phải thùng góp đang dùng không. */
	static boolean laThung(Level w, BlockPos pos) {
		return CongTac.bat("g2") && Bang.laDiem(So.d.diaDiem.thung, w, pos);
	}
}
