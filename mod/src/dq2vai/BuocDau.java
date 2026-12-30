package dq2vai;

import com.google.gson.JsonObject;
import dq2nen.Bat;
import dq2nen.Chu;
import dq2nen.Goi2;
import dq2nen.Kho2;
import dq2nen.Khoi2;
import dq2nen.Mon2;
import dq2nen.NguyenLieu;
import dq2nen.Nhip2;
import dq2nen.Noi;
import dq2nen.Qua2;
import dq2nen.So2;
import dq2nen.loi.Json2;
import dqchung.HoSo;
import dqchung.Khoi;
import dqchung.Man;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.ToLongFunction;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * Trang "Bước đầu": bảy việc cho người mới. Sổ chỉ theo dõi người đã mở trang này; việc nào đã đạt thì tự đánh dấu và trao quà một lần.
 * Hồ sơ: hd.bd = 1 đang theo, 2 đang theo và bắt đầu ở việc thứ tư vì lúc mở trang lần đầu đã có đồ netherite; hd.viec = bit các việc đã xong.
 * Không giữ trạng thái nào trong bộ nhớ.
 */
public final class BuocDau implements Goi2 {
	static final String TRANG = "hd.buocdau";
	private static final String KHOA_MO = "hd.bd", KHOA_XONG = "hd.viec";
	/** Thứ tự việc trong VIEC. */
	static final int VAI = 0, VU_KHI = 1, HA_QUAI = 2, SO_SAN = 3, CONG_TRINH = 4, BOSS = 5, REN = 6;
	/** Người đã có đồ netherite bắt đầu ở việc này. */
	static final int BAT_DAU_NETHERITE = 3;

	/** Một việc: tên, cách làm, quà, trang sổ mở được từ nút (rỗng là không có nút) và chữ trên nút. */
	record Viec(String ten, String cach, String qua, int so, String trang, String nut) {}

	/** Một món 2.0 đang nằm trong túi. */
	record Tui(String ma, int bac) {}

	static final List<Viec> VIEC = List.of(
		new Viec("Nhận vai", "Mở trang vai hoặc gõ /vai rồi tên vai. Chưa biết chọn gì thì đọc các trang vai trong Di Thư Người Thắp Đèn.",
			"nl:tro_canh", 10, "vai", "Xem các vai"),
		new Viec("Nhận vũ khí bậc I", "Mở Lò Rèn, vào mục Nhận món bậc I rồi bấm Nhận ở dòng vai của bạn. Lần đầu không mất gì.",
			"nl:tro_canh", 10, "bac", "Mở Lò Rèn"),
		new Viec("Hạ một con quái có tên riêng", "Cầm vũ khí của vai trên tay, tìm con quái mang tên lạ quanh vùng đang đứng mà đánh.",
			"nl:tro_canh", 15, "", ""),
		new Viec("Xem Sổ săn loài", "Bấm nút Mở Sổ săn ở ngay trên dòng này để xem loài bạn đã gặp và cách đối phó với chúng.",
			"nl:tro_canh", 10, "sosan", "Mở Sổ săn"),
		new Viec("Tìm một công trình", "Công trình nằm trong Miền Thắp Đêm. Hạ một boss bất kỳ thì lối vào mở, cách gọi ghi trong Sổ Tay Săn Boss (mất sổ thì ghép sách với thịt thối). Rồi gõ /mien hoặc vào từ trang Miền Thắp Đêm trong Sổ, đi tới một công trình.",
			"nl:tro_canh", 15, "diachi", "Mở Địa Chí"),
		new Viec("Hạ một boss hạng B", "Trong Miền Thắp Đêm, tìm sân có bốn bệ lửa rồi đốt đủ bốn để gọi boss. Ra con hạng A hay S quá sức thì rời sân thật xa, lát sau nó bỏ đi, đốt lại sau. Thấy đòn nặng báo trước thì tránh.",
			"nl:than_hon", 2, "", ""),
		new Viec("Rèn lên bậc II", "Cầm vũ khí bậc I trên tay chính, mở Lò Rèn rồi bấm Rèn.",
			"nl:dong_an", 5, "bac", "Mở Lò Rèn"));

	@Override
	public void dangKy() {
		So2.trang(TRANG, HuongDan.NHOM, "Bước đầu", "minecraft:lantern", () -> Bat.co(HuongDan.CONG_TAC), BuocDau::ve, BuocDau::bam);
		Nhip2.moiNguoi(100, p -> xet(p, 0));
		Nhip2.HA_QUAI.add((p, e, nguon) -> {
			if (!Noi.quai.ma(e).isEmpty()) xet(p, 1 << HA_QUAI);
		});
		Nhip2.BOSS_HA.add((s, ma, duCong, lanDau, trongRaid) -> {
			if (s == null || Kho2.mot("boss", ma) == null) return;
			for (UUID u : duCong) {
				ServerPlayer p = s.getPlayerList().getPlayer(u);
				if (p != null) xet(p, 1 << BOSS);
			}
		});
	}

	// ---- phần tính, không đụng game ----

	/** Bit của những việc được tính (và có quà) với người này. */
	static int tinhDuoc(boolean netherite) {
		int tat = (1 << VIEC.size()) - 1;
		return netherite ? tat & -(1 << BAT_DAU_NETHERITE) : tat;
	}

	/** Bit của những việc làm được lúc này: hệ liên quan đang bật (bat hỏi công tắc) và đã có dữ liệu. */
	static int dangMo(Predicate<String> bat) {
		boolean lo = bat.test("bac") && bat.test("nd.vukhi"), mien = bat.test("mien") && bat.test("nd.congtrinh");
		int mo = 0;
		if (bat.test("vai") && Kho2.tatCa("vai").keySet().stream().anyMatch(ma -> bat.test("vai." + ma))) mo |= 1 << VAI;
		if (lo && coMonBac(1)) mo |= 1 << VU_KHI;
		if (bat.test("nd.quai")) mo |= 1 << HA_QUAI | 1 << SO_SAN;
		if (mien) mo |= 1 << CONG_TRINH;
		if (mien && bat.test("nd.boss") && Kho2.tatCa("boss").values().stream().anyMatch(HuongDan::sanSang)) mo |= 1 << BOSS;
		if (lo && coMonBac(2)) mo |= 1 << REN;
		return mo;
	}

	private static boolean coMonBac(int bac) {
		return Kho2.tatCa("vukhi").values().stream()
			.anyMatch(o -> HuongDan.sanSang(o) && Json2.chu(o, "loai", "").equals("cay") && Json2.nguyen(o, "bac", 0) == bac);
	}

	/** Việc đang tới lượt trong số việc làm được, -1 khi không còn việc nào. */
	static int hienTai(int xong, boolean netherite, int mo) {
		int con = tinhDuoc(netherite) & mo & ~xong;
		return con == 0 ? -1 : Integer.numberOfTrailingZeros(con);
	}

	/** Việc i đã đạt chưa, chỉ nhìn vào vai, hồ sơ và túi đồ. Xem sổ săn thì chỉ nút bấm mới đánh dấu. */
	static boolean dat(int i, String vai, ToLongFunction<String> so, List<Tui> tui) {
		return switch (i) {
			case VAI -> !vai.isEmpty();
			case VU_KHI -> tui.stream().anyMatch(t -> laMonCay(t.ma()));
			case HA_QUAI -> coSo(so, "quai", "quai.");
			case CONG_TRINH -> coSo(so, "congtrinh", "diachi.");
			case BOSS -> coSo(so, "boss", "boss2.");
			case REN -> tui.stream().anyMatch(t -> t.bac() >= 2 && laMonCay(t.ma()));
			default -> false;
		};
	}

	private static boolean coSo(ToLongFunction<String> so, String loai, String tienTo) {
		return Kho2.tatCa(loai).keySet().stream().anyMatch(ma -> so.applyAsLong(Mon2.khoa(tienTo + ma)) > 0);
	}

	private static boolean laMonCay(String ma) {
		JsonObject o = Kho2.mot("vukhi", ma);
		return o != null && Json2.chu(o, "loai", "").equals("cay");
	}

	/** Đồ dùng được làm bằng netherite; thỏi, mảnh vụn và khuôn thì chưa tính. */
	static boolean laDoNetherite(String ten) {
		return ten.startsWith("netherite_")
			&& List.of("_sword", "_axe", "_pickaxe", "_shovel", "_hoe", "_spear", "_helmet", "_chestplate", "_leggings", "_boots").stream().anyMatch(ten::endsWith);
	}

	static void veViec(Man m, int xong, boolean netherite, int mo) {
		int tinh = tinhDuoc(netherite), tong = Integer.bitCount(tinh), da = Integer.bitCount(xong & tinh), nay = hienTai(xong, netherite, mo);
		m.them(Khoi.dong("Bảy việc cho nửa giờ đầu. Làm xong việc nào sổ tự đánh dấu việc ấy, mỗi việc có một phần quà."));
		m.them(Khoi.thanh("Đã xong " + da + " trên " + tong, (double) da / tong));
		if (da == tong) m.them(Khoi.the("Bạn đã đi hết bước đầu. Đọc tiếp trang vai của mình để rèn lên cao.").mau("gold"));
		else if (nay < 0) m.them(Khoi.the("Những việc còn lại chưa mở trên thế giới này, khi nào mở thì làm tiếp.").mau("gold"));
		for (int i = 0; i < VIEC.size(); i++) {
			Viec v = VIEC.get(i);
			String chu = (i + 1) + ". " + v.ten();
			if ((xong & 1 << i) != 0) {
				m.them(Khoi.muc(chu + " (xong)").mau("green"));
				continue;
			}
			if ((tinh & 1 << i) == 0) {
				m.them(Khoi.muc(chu + " (bỏ qua vì bạn đã có đồ netherite)").mau("gray"));
				continue;
			}
			if ((mo & 1 << i) == 0) {
				m.them(Khoi.muc(chu + " (chưa mở)").mau("gray"));
				continue;
			}
			Khoi k = i == nay ? Khoi.the(chu).mau("gold") : Khoi.muc(chu).mau("gray");
			if (!v.trang().isEmpty()) k.nut("mo:" + i, v.nut());
			m.them(k);
			if (i != nay) continue;
			m.them(Khoi.dong(v.cach()));
			JsonObject bac = i == REN ? HuongDan.bac(2) : null;
			String gia = bac == null ? "" : HuongDan.chuGia(bac);
			if (!gia.isEmpty()) m.them(Khoi.dong("Cần: " + gia + "."));
			m.them(Khoi.dong("Quà: " + v.so() + " " + NguyenLieu.ten(v.qua().substring(3)) + ".").mau("gray"));
		}
	}

	// ---- phần đụng game ----

	private static void ve(ServerPlayer p, Man m) {
		try {
			// netherite chỉ xét lúc bắt đầu: người mới được cho đồ giữa chừng không bị mất mấy việc đầu
			if (HoSo.docSo(p, KHOA_MO) == 0) HoSo.ghiSo(p, KHOA_MO, coNetherite(p) ? 2 : 1);
			xet(p, 0);
			veViec(m, (int) HoSo.docSo(p, KHOA_XONG), HoSo.docSo(p, KHOA_MO) == 2, dangMo(Bat::co));
		} catch (RuntimeException e) {
			Khoi2.LOG.error("[2.0] trang buoc dau loi", e);
			m.them(Khoi.dong("Trang này đang chép dở, bạn quay lại sau nhé."));
		}
	}

	private static void bam(ServerPlayer p, String nut) {
		for (int i = 0; i < VIEC.size(); i++) {
			Viec v = VIEC.get(i);
			if (v.trang().isEmpty() || !nut.equals("mo:" + i)) continue;
			if (!So2.moTrang(p, v.trang())) Chu.nhanh(p, "Trang này chưa mở trên thế giới này.", ChatFormatting.YELLOW);
			else if (i == SO_SAN) xet(p, 1 << SO_SAN);
			return;
		}
	}

	/** Soát các việc còn lại của một người đang được theo; them là bit vừa đạt do sự kiện hay nút bấm. */
	static void xet(ServerPlayer p, int them) {
		if (!Bat.co(HuongDan.CONG_TAC)) return;
		long mo = HoSo.docSo(p, KHOA_MO);
		if (mo == 0) return;
		int xong = (int) HoSo.docSo(p, KHOA_XONG), con = tinhDuoc(mo == 2) & ~xong;
		if (con == 0) return;
		String vai = HoSo.docChu(p, "vai.ma");
		List<Tui> tui = tui(p);
		int duoc = them & con;
		for (int i = 0; i < VIEC.size(); i++) {
			if ((con & 1 << i) != 0 && dat(i, vai, k -> HoSo.docSo(p, k), tui)) duoc |= 1 << i;
		}
		if (duoc == 0) return;
		// ghi trước khi trao để một việc không bao giờ có quà hai lần
		HoSo.ghiSo(p, KHOA_XONG, xong | duoc);
		for (int i = 0; i < VIEC.size(); i++) {
			if ((duoc & 1 << i) == 0) continue;
			Viec v = VIEC.get(i);
			Chu.chat(p, "Bước đầu: xong việc " + (i + 1) + ", " + v.ten() + ".", ChatFormatting.GREEN);
			Qua2.trao(p, v.qua(), v.so(), "bước đầu");
		}
	}

	private static List<Tui> tui(ServerPlayer p) {
		List<Tui> ra = new ArrayList<>();
		Inventory tui = p.getInventory();
		for (int i = 0; i < tui.getContainerSize(); i++) {
			ItemStack s = tui.getItem(i);
			String ma = s.isEmpty() ? "" : Mon2.ma(s);
			if (!ma.isEmpty()) ra.add(new Tui(ma, Mon2.bac(s)));
		}
		return ra;
	}

	private static boolean coNetherite(ServerPlayer p) {
		Inventory tui = p.getInventory();
		for (int i = 0; i < tui.getContainerSize(); i++) {
			ItemStack s = tui.getItem(i);
			if (s.isEmpty()) continue;
			Identifier id = BuiltInRegistries.ITEM.getKey(s.getItem());
			if (id.getNamespace().equals("minecraft") && laDoNetherite(id.getPath())) return true;
		}
		return false;
	}
}
