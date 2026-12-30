package dq2vukhi;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.Kho2;
import dq2nen.Mon2;
import dq2nen.loi.Json2;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemCooldowns;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Chạy khung dòng thật trên kho dữ liệu nhỏ tự ghi, với các dòng giả cài trong tệp này; không cần người chơi. */
public class ThuChayDong {
	static int lanDung, lanDao, lanDaoB, lanDungHai, lanHa;
	static boolean choDung = true;
	static ChayDong.Cam camDangThu;

	/** Chuột phải, ghi số lần dùng vào nho[0]. */
	static class Mot implements Dong {
		public boolean dung(Dung d) {
			lanDung++;
			if (choDung) d.nho()[0]++;
			return choDung;
		}

		public double he(Dung d, LivingEntity nan) {
			return d.p().so("he");
		}
	}

	static class Hai implements Dong {
		public boolean dung(Dung d) {
			lanDungHai++;
			return true;
		}
	}

	/** Có "hoi" mà không có chuột phải, như đệm rơi. */
	static class BiDong implements Dong {
		public double he(Dung d, LivingEntity nan) {
			return Double.NaN;
		}
	}

	/** Hạ một con thì nổ, hạ thêm con nữa ngay trong ha. */
	static class No implements Dong {
		public void ha(Dung d, LivingEntity nan) {
			if (++lanHa > 50) throw new IllegalStateException("goi lai minh mai");
			ChayDong.ha(camDangThu, nan);
		}
	}

	/** Phá thêm khối ngay trong phaKhoi, như đào rộng: khung phải chặn gọi lại chính nó. */
	static class Dao implements Dong {
		public void phaKhoi(Dung d, BlockPos o, BlockState cu) {
			if (++lanDao > 50) throw new IllegalStateException("goi lai minh mai");
			ChayDong.phaKhoi(camDangThu, o, cu);
		}
	}

	static class DaoB implements Dong {
		public void phaKhoi(Dung d, BlockPos o, BlockState cu) {
			lanDaoB++;
		}
	}

	static class Hong implements Dong {
		public boolean dung(Dung d) {
			throw new IllegalStateException("co y");
		}

		public double he(Dung d, LivingEntity nan) {
			throw new IllegalStateException("co y");
		}

		public void phaKhoi(Dung d, BlockPos o, BlockState cu) {
			throw new IllegalStateException("co y");
		}
	}

	static void ghi(Path goc, String loai, String ma, String json) throws Exception {
		Files.createDirectories(goc.resolve(loai));
		Files.writeString(goc.resolve(loai).resolve(ma + ".json"), json);
	}

	static void khuon(Path goc, String ma, String lop, String so) throws Exception {
		ghi(goc, "dong", ma, "{\"ma\":\"" + ma + "\",\"ten\":\"" + ma + "\",\"loai\":\"vukhi\",\"lop\":\"" + lop + "\",\"so\":{" + so + "}}");
	}

	static void mon(Path goc, String loai, String ma, String dong) throws Exception {
		ghi(goc, loai, ma, "{\"ma\":\"" + ma + "\",\"he\":\"tro\",\"bac\":4,\"dong\":[" + dong + "]}");
	}

	static ChayDong.Cam cam(UUID ai, String ma) {
		ChayDong.Cam n = new ChayDong.Cam(ai);
		n.dat(null, null, ChayDong.mon(ma), 4);
		return n;
	}

	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		thuan();
		String t = "dq2vukhi.ThuChayDong$", hoi = "\"hoi\":{\"mac\":100,\"tu\":40,\"den\":200}", he = "\"he\":{\"mac\":1.2,\"tu\":0.1,\"den\":9}";
		Path goc = Path.of("kho-thu");
		khuon(goc, "mot", t + "Mot", hoi + "," + he);
		khuon(goc, "hai", t + "Hai", hoi);
		khuon(goc, "bi_dong", t + "BiDong", hoi);
		khuon(goc, "dao", t + "Dao", "");
		khuon(goc, "dao_b", t + "DaoB", "");
		khuon(goc, "no", t + "No", "");
		khuon(goc, "hong", t + "Hong", hoi);
		khuon(goc, "chua_viet", "dq2vukhi.DongKhongCoThat", hoi);
		mon(goc, "vukhi", "kiem", "{\"ma\":\"bi_dong\"},{\"ma\":\"chua_viet\"},{\"ma\":\"mot\",\"so\":{\"hoi\":60}},{\"ma\":\"hai\"}");
		mon(goc, "vukhi", "kiem_manh", "{\"ma\":\"mot\",\"so\":{\"he\":5}}");
		mon(goc, "vukhi", "kiem_hong", "{\"ma\":\"hong\"},{\"ma\":\"mot\"},{\"ma\":\"dao_b\"}");
		mon(goc, "vukhi", "kiem_sai_so", "{\"ma\":\"mot\",\"so\":{\"la\":1}},{\"ma\":\"hai\"}");
		mon(goc, "vukhi", "kiem_rong", "{\"ma\":\"chua_viet\"},{\"ma\":\"khong_co_khuon\"}");
		mon(goc, "vukhi", "kiem_no", "{\"ma\":\"no\"}");
		mon(goc, "congcu", "cuoc", "{\"ma\":\"dao\"},{\"ma\":\"dao_b\"}");
		Kho2.nap(goc);

		dungMon();
		donPhong();
		vongHoi();
		hoiChieu();
		nhoTheoNguoi();
		heSo();
		tranRieng(goc);
		loiVaGoiLai();
		bamKhoi();
		tenBan();
		duLieuThat();
		Kiem.xong();
	}

	static void thuan() {
		Kiem.dung("đứng là dòng chuột phải thứ nhất, ngồi là thứ hai", ChayDong.chon(2, false) == 0 && ChayDong.chon(3, true) == 1, ChayDong.chon(3, true));
		Kiem.dung("món một dòng thì ngồi vẫn dùng được dòng ấy", ChayDong.chon(1, true) == 0, ChayDong.chon(1, true));
		Kiem.dung("món không có dòng chuột phải", ChayDong.chon(0, false) == -1 && ChayDong.chon(0, true) == -1, "");
		Kiem.gan("ép trần", ChayDong.ep(3), 1.5, 0);
		Kiem.gan("ép sàn", ChayDong.ep(0.1), 0.8, 0);
		Kiem.gan("trong khoảng thì giữ nguyên", ChayDong.ep(1.23), 1.23, 0);
		Kiem.gan("NaN thì coi là 1", ChayDong.ep(Double.NaN), 1, 0);
		Kiem.gan("dòng trả NaN không làm hỏng tích", ChayDong.gop(ChayDong.gop(1.2, Double.NaN), 1.1), 1.32, 1e-9);
		Kiem.gan("dòng trả 0, số âm hay vô cực cũng không làm hỏng tích", ChayDong.gop(ChayDong.gop(ChayDong.gop(1.2, 0), -3), Double.POSITIVE_INFINITY), 1.2, 0);
		Kiem.dung("số tick âm thì không hiện giây âm", ChayDong.giay(-5) == 0, ChayDong.giay(-5));
		Kiem.dung("giây làm tròn lên", ChayDong.giay(1) == 1 && ChayDong.giay(20) == 1 && ChayDong.giay(21) == 2 && ChayDong.giay(0) == 0, ChayDong.giay(21));
	}

	static ItemStack vat(Item goc, String ma) {
		ItemStack s = new ItemStack(Holder.direct(goc, DataComponentMap.EMPTY));
		if (ma.isEmpty()) return s;
		CompoundTag dau = new CompoundTag(), t = new CompoundTag();
		dau.putString("m", ma);
		t.put("dq2", dau);
		s.set(DataComponents.CUSTOM_DATA, CustomData.of(t));
		return s;
	}

	/** Bắn cung rồi đổi sang kiếm trước khi tên trúng. */
	static void donPhong() {
		Kiem.dung("tên của cung 2.0 trúng lúc vẫn cầm cung ấy thì tính", ChayDong.cungMon(vat(Items.BOW, "cung"), "cung"), "");
		Kiem.dung("tên của cung 2.0 trúng lúc đã đổi sang kiếm thì kiếm không hưởng", !ChayDong.cungMon(vat(Items.BOW, "cung"), "kiem"), "");
		Kiem.dung("tên của cung thường trúng lúc cầm kiếm 2.0 cũng không", !ChayDong.cungMon(vat(Items.BOW, ""), "kiem"), "");
		Kiem.dung("nguồn không nói món nào thì tính cho món đang cầm", ChayDong.cungMon(null, "kiem") && ChayDong.cungMon(ItemStack.EMPTY, "kiem"), "");
	}

	static void vongHoi() {
		ItemStack s = vat(Items.DIAMOND_SWORD, "kiem");
		boolean lan1 = ChayDong.ganNhom(s), lan2 = ChayDong.ganNhom(s);
		Kiem.dung("món được vào nhóm vòng hồi, chỉ gắn một lần", lan1 && !lan2, lan1 + " " + lan2);
		Kiem.dung("game tra nhóm của món ra đúng nhóm vòng hồi", new ItemCooldowns().getCooldownGroup(s).equals(ChayDong.NHOM), new ItemCooldowns().getCooldownGroup(s));
		Kiem.dung("gắn nhóm không làm mất dấu của món", Mon2.ma(s).equals("kiem"), Mon2.ma(s));
		ItemCooldowns bang = new ItemCooldowns();
		bang.addCooldown(ChayDong.NHOM, 60);
		Kiem.dung("vòng hiện trên món 2.0, kiếm kim cương thường không dính", bang.isOnCooldown(s) && !bang.isOnCooldown(vat(Items.DIAMOND_SWORD, "")), "");
	}

	static void dungMon() {
		ChayDong.Mon m = ChayDong.mon("kiem");
		Kiem.dung("lớp chưa có thì bỏ dòng ấy, ba dòng kia vẫn dựng", m.dong().size() == 3, m.dong().size());
		Kiem.dung("dòng bị động có hồi không chiếm chuột phải", m.bam().size() == 2 && m.bam().get(0).ma.equals("mot"), m.bam().get(0).ma);
		Kiem.dung("dựng món một lần", ChayDong.mon("kiem") == m, "");
		Kiem.dung("hai món dùng chung một đối tượng Dong", ChayDong.mon("kiem_manh").dong().get(0).dong == m.bam().get(0).dong, "");
		Kiem.dung("mỗi món một bộ tham số", m.bam().get(0).hoi == 60 && ChayDong.mon("kiem_manh").dong().get(0).hoi == 100, m.bam().get(0).hoi);
		Kiem.dung("món sai tham số chỉ mất dòng sai", ChayDong.mon("kiem_sai_so").dong().size() == 1, "");
		Kiem.dung("món không còn dòng nào, mã lạ, mã rỗng đều là null", ChayDong.mon("kiem_rong") == null && ChayDong.mon("la") == null && ChayDong.mon("") == null, "");
		Kiem.dung("phân biệt công cụ với vũ khí để hỏi đúng công tắc", ChayDong.mon("cuoc").congCu() && !m.congCu(), "");
	}

	static void hoiChieu() {
		UUID ai = new UUID(1, 1), khac = new UUID(1, 2);
		ChayDong.Cam n = cam(ai, "kiem");
		choDung = false;
		ChayDong.Bam b = ChayDong.bam(n, false, 1000);
		Kiem.dung("dòng nói chưa dùng thì không tính hồi", !b.xong() && lanDung == 1 && ChayDong.vong(n, 1000) == 0, lanDung);
		choDung = true;
		b = ChayDong.bam(n, false, 1000);
		Kiem.dung("dùng được thì đặt hồi 60 tick", b.xong() && ChayDong.vong(n, 1000) == 60, ChayDong.vong(n, 1000));
		b = ChayDong.bam(n, false, 1059);
		Kiem.dung("còn hồi thì không gọi dung, báo còn 1 tick", !b.xong() && b.con() == 1 && lanDung == 2, b.con() + " tick, goi " + lanDung);
		b = ChayDong.bam(n, true, 1010);
		Kiem.dung("ngồi dùng dòng thứ hai, hồi tính riêng", b.xong() && b.dong().ma.equals("hai") && lanDungHai == 1 && lanDung == 2, b.dong().ma);
		Kiem.dung("vòng hồi theo dòng còn lâu nhất", ChayDong.vong(n, 1010) == 100, ChayDong.vong(n, 1010));
		Kiem.dung("người khác không dính hồi của mình", ChayDong.bam(cam(khac, "kiem"), false, 1010).xong(), "");
		Kiem.dung("đổi sang món khác cùng dòng vẫn còn hồi", ChayDong.bam(cam(ai, "kiem_manh"), false, 1010).con() == 50, "");
		Kiem.dung("hết hồi thì dùng lại được", ChayDong.bam(n, false, 1060).xong(), "");
		Kiem.dung("không cầm món 2.0 thì bấm không ra gì", ChayDong.bam(cam(ai, ""), false, 5000).dong() == null && ChayDong.bam(null, false, 5000).dong() == null, "");
		ChayDong.xoaHet();
		Kiem.dung("đóng server thì xoá hồi", ChayDong.vong(n, 1060) == 0, ChayDong.vong(n, 1060));
	}

	static void nhoTheoNguoi() {
		UUID ai = new UUID(2, 1);
		ChayDong.Cam n = cam(ai, "kiem"), m = cam(new UUID(2, 2), "kiem");
		ChayDong.bam(n, false, 100);
		Kiem.dung("nho có bốn số", n.nho.get("mot").length == 4, n.nho.get("mot").length);
		Kiem.dung("nho riêng từng người", n.nho.get("mot")[0] == 1 && m.nho.get("mot")[0] == 0, m.nho.get("mot")[0]);
		Kiem.dung("nho riêng từng dòng", n.nho.get("hai")[0] == 0, n.nho.get("hai")[0]);
		n.dat(null, null, null, 0);
		n.dat(null, null, ChayDong.mon("kiem"), 4);
		ChayDong.bam(n, false, 400);
		Kiem.dung("cất món rồi cầm lại vẫn nhớ", n.nho.get("mot")[0] == 2, n.nho.get("mot")[0]);
		ChayDong.xoaHet();
	}

	static void heSo() {
		UUID ai = new UUID(3, 1);
		Kiem.gan("nhân mọi dòng, bỏ dòng trả NaN", ChayDong.he(cam(ai, "kiem"), null), 1.2, 1e-9);
		Kiem.gan("dòng quá mạnh bị ép về 1,5", ChayDong.he(cam(ai, "kiem_manh"), null), 1.5, 0);
		Kiem.gan("tay không là 1", ChayDong.he(cam(ai, ""), null), 1, 0);
	}

	/** Dòng ăn theo thế: đứng một mình ra đúng số khai, chồng nhau thì không vượt dòng mạnh nhất. */
	static void tranRieng(Path goc) throws Exception {
		String t = "dq2vukhi.ThuChayDong$Mot", so = "\"he\":{\"mac\":1.6,\"tu\":0.2,\"den\":0.9}";
		JsonObject khai = JsonParser.parseString("{\"so\":{" + so + "}}").getAsJsonObject();
		Kiem.gan("dòng ăn theo thế: trần theo khuôn", ChayDong.tran("dam_lung", khai), 1.9, 1e-9);
		Kiem.gan("dòng thường giữ trần chung", ChayDong.tran("dung_nhip", khai), 1.5, 0);
		Kiem.gan("khuôn không khai he thì trần chung", ChayDong.tran("dam_lung", new JsonObject()), 1.5, 0);
		// Mot trả thẳng tham số "he" làm hệ số, nên đặt khoảng của nó quanh 1
		String quanhMot = "\"he\":{\"mac\":1.6,\"tu\":0.2,\"den\":2}";
		khuon(goc, "dam_lung", t, quanhMot);
		khuon(goc, "ket_lieu", t, quanhMot);
		khuon(goc, "thuong", t, quanhMot);
		mon(goc, "vukhi", "lung_nhe", "{\"ma\":\"dam_lung\",\"so\":{\"he\":1.55}}");
		mon(goc, "vukhi", "lung_nang", "{\"ma\":\"dam_lung\",\"so\":{\"he\":1.75}}");
		mon(goc, "vukhi", "hai_the", "{\"ma\":\"dam_lung\",\"so\":{\"he\":1.75}},{\"ma\":\"ket_lieu\",\"so\":{\"he\":1.6}}");
		mon(goc, "vukhi", "the_va_thuong", "{\"ma\":\"thuong\",\"so\":{\"he\":1.9}},{\"ma\":\"dam_lung\",\"so\":{\"he\":1.1}}");
		Kho2.nap(goc);
		UUID ai = new UUID(3, 2);
		Kiem.gan("Đâm Lưng 55 % ra đúng 55 %", ChayDong.he(cam(ai, "lung_nhe"), null), 1.55, 1e-9);
		Kiem.gan("Đâm Lưng 75 % ra đúng 75 %, khác món 55 %", ChayDong.he(cam(ai, "lung_nang"), null), 1.75, 1e-9);
		Kiem.gan("hai dòng cùng ăn thì không vượt dòng mạnh nhất", ChayDong.he(cam(ai, "hai_the"), null), 1.75, 1e-9);
		Kiem.gan("dòng thường quá mạnh vẫn bị ép về 1,5", ChayDong.he(cam(ai, "the_va_thuong"), null), 1.5, 1e-9);
	}

	static void bamKhoi() {
		Kiem.dung("bật lửa luôn nhường chiêu", ChayDong.nhuongChieu(true, "flint_and_steel"), "");
		Kiem.dung("vũ khí nền rìu, cuốc đất, xẻng nhường chiêu", ChayDong.nhuongChieu(false, "netherite_axe") && ChayDong.nhuongChieu(false, "netherite_hoe") && ChayDong.nhuongChieu(false, "netherite_shovel"), "");
		Kiem.dung("công cụ rìu, cuốc đất, xẻng vẫn làm việc của mình", !ChayDong.nhuongChieu(true, "stone_shovel") && !ChayDong.nhuongChieu(true, "iron_hoe") && !ChayDong.nhuongChieu(true, "iron_axe"), "");
		Kiem.dung("cuốc chim, kiếm không đụng tới khối nên không xét", !ChayDong.nhuongChieu(true, "iron_pickaxe") && !ChayDong.nhuongChieu(false, "netherite_sword"), "");
		boolean co = ChayDong.khoiCoViec(Blocks.CHEST.getClass()) && ChayDong.khoiCoViec(Blocks.OAK_DOOR.getClass()) && ChayDong.khoiCoViec(Blocks.LEVER.getClass()) && ChayDong.khoiCoViec(Blocks.TNT.getClass()) && ChayDong.khoiCoViec(Blocks.CRAFTING_TABLE.getClass());
		Kiem.dung("rương, cửa, cần gạt, TNT, bàn chế tạo giữ việc của khối", co, co);
		boolean tro = !ChayDong.khoiCoViec(Blocks.STONE.getClass()) && !ChayDong.khoiCoViec(Blocks.GRASS_BLOCK.getClass()) && !ChayDong.khoiCoViec(Blocks.OAK_LOG.getClass()) && !ChayDong.khoiCoViec(Blocks.DEEPSLATE.getClass());
		Kiem.dung("đá, cỏ, thân gỗ không có việc riêng", tro, tro);
		Kiem.dung("Dò Quặng: khối quặng, bột đá đỏ ở tay phụ là mẫu", ChayDong.lamMau("do_quang", "iron_ore") && ChayDong.lamMau("do_quang", "redstone"), "");
		Kiem.dung("đuốc ở tay phụ vẫn đặt được, dòng khác không giữ quặng", !ChayDong.lamMau("do_quang", "torch") && !ChayDong.lamMau("do_quang", "cobblestone") && !ChayDong.lamMau("moc_minh", "iron_ore"), "");
		Kiem.dung("cùng một lần bấm: cùng tick hoặc tick kế", ChayDong.vuaXong(50, 50) && ChayDong.vuaXong(50, 51) && !ChayDong.vuaXong(50, 52) && !ChayDong.vuaXong(-10, 0) && !ChayDong.vuaXong(50, 3), "");
	}

	/** Trung bình một phát căng đủ theo công thức của game: ceil(tốc x gốc), chí mạng cộng thêm nextInt(nửa số ấy + 2). */
	static double phatCang(double danh, double toc) {
		Random r = new Random(7);
		int i = (int) Math.ceil(toc * ChayDong.gocTen(danh));
		double tong = 0;
		for (int k = 0; k < 20_000; k++) tong += i + r.nextInt(i / 2 + 2);
		return tong / 20_000;
	}

	static void tenBan() {
		Kiem.gan("tiễn thủ bậc I: danh 9,3", phatCang(9.3, 3), 9.3, 9.3 * 0.1);
		Kiem.gan("tiễn thủ bậc XII: danh 51,2", phatCang(51.2, 3), 51.2, 51.2 * 0.1);
		Kiem.gan("nỏ hoả khí sư bậc XII: danh 57,8, tên nỏ bay 3,15", phatCang(57.8, 3.15), 57.8, 57.8 * 0.1);
		Kiem.gan("không bao giờ yếu hơn tên thường", ChayDong.gocTen(1), 2, 0);
	}

	/** Đọc danh từ món thật; công tắc của vũ khí do bài thử bật. */
	static void danhThat() {
		int ban = 0;
		boolean dung = true;
		for (var e : Kho2.tatCa("vukhi").entrySet()) if (ChayDong.nenBan(Json2.chu(e.getValue(), "nen", ""))) {
			ban++;
			dung &= Json2.so(e.getValue(), "danh", 0) > 0;
		}
		Kiem.dung("mọi cung, nỏ 2.0 đều khai danh", ban > 0 && dung, ban);
		Kiem.dung("cung thường, nỏ thường, tay không giữ tên của game", ChayDong.danhBan(vat(Items.BOW, "")) == 0 && ChayDong.danhBan(vat(Items.CROSSBOW, "")) == 0 && ChayDong.danhBan(null) == 0 && ChayDong.danhBan(ItemStack.EMPTY) == 0, "");
		Kiem.dung("món nền kiếm không đổi tên", ChayDong.danhBan(vat(Items.DIAMOND_SWORD, "cay_tien_thu_01")) == 0, "");
		Kiem.dung("công tắc vũ khí tắt thì không đặt", dq2nen.Bat.co("nd.vukhi") || ChayDong.danhBan(vat(Items.BOW, "cay_tien_thu_01")) == 0, dq2nen.Bat.co("nd.vukhi"));
		StringBuilder sai = new StringBuilder();
		int the = 0;
		for (var e : Kho2.tatCa("vukhi").entrySet()) for (JsonObject x : Json2.ds(e.getValue(), "dong")) {
			String ma = Json2.chu(x, "ma", "");
			if (!ma.equals("dam_lung") && !ma.equals("cuong_mau") && !ma.equals("ket_lieu")) continue;
			the++;
			ChayDong.DongCam c = new ChayDong.DongCam(Kho2.mot("dong", ma), x.has("so") ? x.getAsJsonObject("so") : new JsonObject(), new Hai(), 0);
			if (1 + c.p.so("he") > c.tran + 1e-9) sai.append(' ').append(e.getKey());
		}
		Kiem.dung("số he khai trên món thật không bị cắt", the > 0 && sai.isEmpty(), the + " dong, cat:" + sai);
	}

	static void loiVaGoiLai() {
		UUID ai = new UUID(4, 1);
		ChayDong.Cam n = cam(ai, "kiem_hong");
		Kiem.gan("dòng ném lỗi ở he thì dòng sau vẫn tính", ChayDong.he(n, null), 1.2, 1e-9);
		Kiem.dung("dòng ném lỗi ở dung thì không lọt lỗi, không tính hồi", !ChayDong.bam(n, false, 10).xong() && ChayDong.vong(n, 10) == 0, "");
		ChayDong.phaKhoi(n, BlockPos.ZERO, null);
		Kiem.dung("dòng ném lỗi ở phaKhoi thì dòng sau vẫn chạy", lanDaoB == 1, lanDaoB);
		lanDaoB = 0;
		camDangThu = cam(ai, "cuoc");
		ChayDong.phaKhoi(camDangThu, BlockPos.ZERO, null);
		Kiem.dung("dòng phá thêm khối không gọi lại chính nó", lanDao == 1, lanDao);
		Kiem.dung("dòng khác vẫn nhận cả khối phá thêm", lanDaoB == 2, lanDaoB);
		ChayDong.phaKhoi(camDangThu, BlockPos.ZERO, null);
		Kiem.dung("nhát đào sau lại chạy như thường", lanDao == 2, lanDao);
		camDangThu = cam(ai, "kiem_no");
		ChayDong.ha(camDangThu, null);
		Kiem.dung("dòng hạ thêm quái trong ha không gọi lại chính nó", lanHa == 1, lanHa);
		ChayDong.ha(camDangThu, null);
		Kiem.dung("con hạ sau lại tính như thường", lanHa == 2, lanHa);
		ChayDong.ha(null, null);
		ChayDong.phaKhoi(cam(ai, ""), BlockPos.ZERO, null);
		Kiem.dung("không cầm món 2.0 thì không dòng nào chạy", lanHa == 2 && lanDao == 2, lanHa + " " + lanDao);
	}

	/** Mọi món trong dữ liệu thật: dòng phải có khuôn và nhận đúng tham số, kể cả khi lớp của dòng chưa viết. */
	static void duLieuThat() {
		Kiem.moKho();
		int mon = 0, dong = 0;
		StringBuilder sai = new StringBuilder();
		for (String loai : new String[] {"vukhi", "congcu"}) for (var e : Kho2.tatCa(loai).entrySet()) {
			mon++;
			for (JsonObject x : Json2.ds(e.getValue(), "dong")) {
				dong++;
				JsonObject khai = Kho2.mot("dong", Json2.chu(x, "ma", ""));
				try {
					new ChayDong.DongCam(khai, x.has("so") ? x.getAsJsonObject("so") : JsonParser.parseString("{}").getAsJsonObject(), new Hai(), 0);
				} catch (RuntimeException loi) {
					sai.append(' ').append(e.getKey()).append('/').append(Json2.chu(x, "ma", "?"));
				}
			}
			ChayDong.mon(e.getKey());
		}
		danhThat();
		Kiem.dung("dữ liệu thật: mọi dòng của mọi món dựng được tham số", mon > 0 && dong > 0 && sai.isEmpty(), mon + " mon, " + dong + " dong, sai:" + sai);
	}
}
