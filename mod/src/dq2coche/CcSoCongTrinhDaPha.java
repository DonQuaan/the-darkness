package dq2coche;

import com.google.gson.JsonObject;
import dq2nen.*;
import dq2nen.loi.Json2;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.Khoi;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** Sổ công trình đã phá: dọn xong một công trình thì ghi tên; đủ bộ của một vùng thì chế được vật liệu trang trí và phẩm màu của vùng ấy. */
public final class CcSoCongTrinhDaPha implements CoChe {
	private static final class O {
		String ma = "";
		Level w;
		BoundingBox hop;
		int ha, giay;
	}

	@Override
	public void mo(KhungCoChe k) {
		int canHa = k.nguyen("can_ha", 4), oLai = k.nguyen("o_lai_giay", 30);
		// không xoá lúc rời: mọi chỗ dùng đều hỏi lại chỗ đứng và chiều, còn trận boss được phép lan ra ngoài hộp
		Noi.VAO_CONG_TRINH.add((p, ma, hop, quay, khoa) -> k.sau(1, () -> {
			O o = o(k, p);
			o.ma = ma;
			o.w = p.level();
			o.hop = hop;
			o.ha = o.giay = 0;
		}));
		k.haQuai((p, e, nguon) -> {
			O o = o(k, p);
			if ((e instanceof Enemy || CongThucVung.quaiDu(Noi.quai.ma(e))) && trong(o, e.level(), e.blockPosition(), 0) && ++o.ha >= canHa && CongThucVung.coQuai(o.ma)) ghi(k, p, o.ma);
		});
		k.moiNguoi(20, p -> {
			O o = o(k, p);
			if (!Guc.dangGuc(p) && trong(o, p.level(), p.blockPosition(), 0) && !CongThucVung.coQuai(o.ma) && ++o.giay == oLai) ghi(k, p, o.ma);
		});
		k.bossHa((s, boss, duCong, lanDau, trongRaid) -> {
			for (UUID id : duCong) {
				ServerPlayer p = s.getPlayerList().getPlayer(id);
				O o = p == null ? null : o(k, p);
				// sân boss rộng hơn công trình: đứng quanh đó mà góp công thì vẫn tính
				if (o != null && trong(o, p.level(), p.blockPosition(), CongThucVung.kieu(o.ma).equals("san_boss") ? 32 : 0)) ghi(k, p, o.ma);
			}
		});
		k.trang("minecraft:writable_book", (p, man) -> {
			man.them(Khoi.dong("Nơi có ổ quái hay sân boss: hạ " + canHa + " con bên trong, hoặc góp công hạ boss ở đó. Nơi khác: ở lại " + oLai + " giây."));
			CongThucVung.BANG.keySet().stream().sorted().forEach(v -> {
				int[] t = tien(k, p, v);
				if (t[1] == 0) return;
				int can = CongThucVung.canDu(t[1], k.nguyen("du_bo", 5));
				man.them(Khoi.thanh(Vung.ten(v) + " " + Math.min(t[0], can) + "/" + can, (double) t[0] / can));
				for (int i = 0; i < 2 && t[0] >= can; i++) {
					CongThucVung.Che x = CongThucVung.BANG.get(v)[i];
					man.them(Khoi.muc(x.soVao() + " " + x.tenVao() + " thành 8 " + x.tenRa()).mon("minecraft:" + x.ra()).nut("che:" + v + ":" + i, "Chế"));
				}
			});
		}, (p, nut) -> {
			String[] a = nut.split(":");
			if (a.length == 3 && a[0].equals("che") && CongThucVung.BANG.containsKey(a[1])) {
				int[] t = tien(k, p, a[1]);
				if (t[1] > 0 && t[0] >= CongThucVung.canDu(t[1], k.nguyen("du_bo", 5))) CongThucVung.che(k, p, CongThucVung.BANG.get(a[1])[a[2].equals("0") ? 0 : 1]);
			}
			k.moTrang(p);
		});
	}

	private static O o(KhungCoChe k, ServerPlayer p) {
		return k.nho(p, "o", O::new);
	}

	private static boolean trong(O o, Level w, BlockPos cho, int le) {
		return o.hop != null && o.w == w && o.hop.inflatedBy(le).isInside(cho);
	}

	/** {đã dọn, tổng} công trình thật của một vùng. */
	private static int[] tien(KhungCoChe k, ServerPlayer p, String vung) {
		int[] t = new int[2];
		Kho2.tatCa("congtrinh").forEach((ma, o) -> {
			if (Json2.co(o, "nhap", false) || !Json2.chu(o, "vung", "").equals(vung)) return;
			t[1]++;
			if (HoSo.docSo(p, Mon2.khoa(k.khoa("d." + ma))) > 0) t[0]++;
		});
		return t;
	}

	private static void ghi(KhungCoChe k, ServerPlayer p, String ma) {
		JsonObject o = Kho2.mot("congtrinh", ma);
		String khoa = Mon2.khoa(k.khoa("d." + ma)), vung = o == null ? "" : Json2.chu(o, "vung", "");
		if (o == null || Json2.co(o, "nhap", false) || !CongThucVung.BANG.containsKey(vung) || HoSo.docSo(p, khoa) > 0) return;
		HoSo.ghiSo(p, khoa, 1);
		int[] t = tien(k, p, vung);
		int can = CongThucVung.canDu(t[1], k.nguyen("du_bo", 5));
		Chu.chat(p, "Sổ công trình: đã dọn " + Json2.chu(o, "ten", ma) + " (" + Vung.ten(vung) + " " + Math.min(t[0], can) + "/" + can + ")", ChatFormatting.GOLD);
		if (t[0] == can) Chu.chat(p, "Đủ bộ " + Vung.ten(vung) + ": công thức trang trí và phẩm màu đã mở trong Sổ Thắp Đêm.", ChatFormatting.GREEN);
	}
}

/** Công thức theo vùng, việc chế và luật đủ bộ. */
final class CongThucVung {
	/** Đổi soVao món vao lấy 8 món ra. */
	record Che(String vao, String tenVao, int soVao, String ra, String tenRa) {}

	/** Mỗi vùng: {vật liệu trang trí, phẩm màu}. */
	static final Map<String, Che[]> BANG = Map.ofEntries(
		vung("bai_trieu", new Che("cobblestone", "đá cuội", 8, "prismarine", "đá lăng trụ"), new Che("sand", "cát", 8, "cyan_dye", "phẩm lục lam")),
		vung("bien_sau", new Che("cobblestone", "đá cuội", 16, "dark_prismarine", "đá lăng trụ sẫm"), new Che("kelp", "tảo bẹ", 8, "blue_dye", "phẩm lam")),
		vung("long_dat", new Che("cobbled_deepslate", "đá sâu cuội", 8, "tuff_bricks", "gạch tuff"), new Che("flint", "đá lửa", 4, "gray_dye", "phẩm xám")),
		vung("nether", new Che("netherrack", "đá Nether", 16, "polished_blackstone_bricks", "gạch đá đen"), new Che("netherrack", "đá Nether", 8, "red_dye", "phẩm đỏ")),
		vung("nui_bang", new Che("snow_block", "khối tuyết", 8, "packed_ice", "băng nén"), new Che("snowball", "nắm tuyết", 8, "light_blue_dye", "phẩm lam nhạt")),
		vung("phe_tich", new Che("cobblestone", "đá cuội", 8, "mossy_stone_bricks", "gạch đá phủ rêu"), new Che("moss_block", "khối rêu", 4, "green_dye", "phẩm lục")),
		vung("rung_dam", new Che("dirt", "đất", 16, "mud_bricks", "gạch bùn"), new Che("oak_sapling", "mầm sồi", 2, "lime_dye", "phẩm lục tươi")),
		vung("sa_mac", new Che("sand", "cát", 16, "cut_red_sandstone", "sa thạch đỏ đẽo"), new Che("sand", "cát", 8, "yellow_dye", "phẩm vàng")),
		vung("san_chuong", new Che("stone", "đá", 8, "chiseled_stone_bricks", "gạch đá chạm"), new Che("brick", "viên gạch", 4, "orange_dye", "phẩm cam")),
		vung("the_end", new Che("end_stone", "đá End", 8, "purpur_block", "khối purpur"), new Che("end_stone", "đá End", 8, "magenta_dye", "phẩm đỏ tím")),
		vung("bau_troi", new Che("cobblestone", "đá cuội", 16, "calcite", "đá canxit"), new Che("feather", "lông vũ", 4, "white_dye", "phẩm trắng")),
		vung("co_may", new Che("cobblestone", "đá cuội", 8, "polished_andesite", "andesit mài"), new Che("coal", "than", 2, "black_dye", "phẩm đen")),
		vung("nghia_dia", new Che("cobbled_deepslate", "đá sâu cuội", 8, "deepslate_tiles", "ngói đá sâu"), new Che("bone", "xương", 2, "light_gray_dye", "phẩm xám nhạt")));

	private static Map.Entry<String, Che[]> vung(String ma, Che vatLieu, Che pham) {
		return Map.entry(ma, new Che[] {vatLieu, pham});
	}

	/** Chỉ lấy đồ thường (không tên riêng, không phù phép); số món nhận mỗi giờ chơi có trần. */
	static void che(KhungCoChe k, ServerPlayer p, Che x) {
		ItemStack mau = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(x.vao())));
		int co = 0, con = x.soVao();
		for (int i = 0; i < 36; i++) if (ItemStack.isSameItemSameComponents(p.getInventory().getItem(i), mau)) co += p.getInventory().getItem(i).getCount();
		if (co < con || k.tranGio(p, "che", 8, k.nguyen("tran_gio", 256)) < 8) {
			Chu.nhanh(p, co < con ? "Thiếu " + x.tenVao() + " trong túi." : "Giờ chơi này đã chế đủ số, chơi thêm rồi chế tiếp.", ChatFormatting.YELLOW);
			return;
		}
		for (int i = 0; i < 36 && con > 0; i++) {
			ItemStack s = p.getInventory().getItem(i);
			if (!ItemStack.isSameItemSameComponents(s, mau)) continue;
			int lay = Math.min(con, s.getCount());
			s.shrink(lay);
			con -= lay;
		}
		k.qua(p, "minecraft:" + x.ra(), 8);
	}

	static String kieu(String maCongTrinh) {
		return Json2.chu(Kho2.tatCa("congtrinh").getOrDefault(maCongTrinh, new JsonObject()), "kieu", "");
	}

	/** Công trình dọn bằng cách hạ quái; loại khác thì dọn bằng cách ở lại. */
	static boolean coQuai(String maCongTrinh) {
		return kieu(maCongTrinh).equals("o_quai") || kieu(maCongTrinh).equals("san_boss");
	}

	/** Loài 2.0 đánh người (thù địch, tinh anh): nhiều con mang thân thú hiền nên game không coi là Enemy. */
	static boolean quaiDu(String maQuai) {
		String loai = Json2.chu(Kho2.tatCa("quai").getOrDefault(maQuai, new JsonObject()), "loai", "");
		return loai.equals("thu_dich") || loai.equals("tinh_anh");
	}

	/** Bộ của một vùng: số công trình cần dọn, vùng ít công trình thì chỉ cần hết số đang có. */
	static int canDu(int tong, int can) {
		return Math.max(1, Math.min(tong, can));
	}
}
