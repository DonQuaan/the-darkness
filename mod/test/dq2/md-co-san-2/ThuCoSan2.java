package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.He;
import dq2nen.Kho2;
import java.io.IOException;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;

/** Bốn khuôn bọc từ Mau: đứng đúng chỗ né thì không trúng, đứng sai thì trúng, ở cả ba mức tham số. */
public class ThuCoSan2 {
	private static final String[] MUC = {"tu", "mac", "den"};

	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		Kiem.moKho();
		khai();
		ngat();
		tiaThang();
		tiaXoay();
		cheTia();
		hut();
		anToan();
		chanBoss();
		banChep();
		Kiem.xong();
	}

	private static double so(String ma, String ten, String muc) {
		return Kho2.mot("modun", ma).getAsJsonObject("so").getAsJsonObject(ten).get(muc).getAsDouble();
	}

	/** Tệp khai trỏ đúng lớp, lớp không giữ trạng thái, dựng được lượt chiêu với tham số mặc định. */
	private static void khai() throws Exception {
		for (String ma : new String[] {"tia_thang", "tia_xoay", "hut", "an_toan"}) {
			JsonObject k = Kho2.mot("modun", ma);
			Class<?> c = Class.forName(k.get("lop").getAsString());
			Kiem.dung(ma + ": lop la MoDun, khong truong trang thai", MoDun.class.isAssignableFrom(c)
				&& Arrays.stream(c.getDeclaredFields()).allMatch(f -> Modifier.isStatic(f.getModifiers())), c.getName());
			LuotChieu l = new LuotChieu(k, JsonParser.parseString("{\"ten\":\"Thử\",\"st\":7}").getAsJsonObject(), He.cua("trieu"));
			Kiem.dung(ma + ": luot chieu mac dinh", l.st == 7 && l.bao >= 24 && l.p.co(k.getAsJsonObject("so").keySet().iterator().next()), l.bao);
		}
	}

	/**
	 * Khuôn Thương Kỵ ngắt được. Thêm khuôn vào đây thì lớp của nó phải gỡ sạch vệt báo trong dut(); vùng giữ đất chạy nền nên cắt chiêu
	 * không dừng được, chiêu ký tên thì không cho ngắt.
	 */
	private static void ngat() {
		Set<String> co = new TreeSet<>();
		boolean dungKieu = true;
		for (var e : Kho2.tatCa("modun").entrySet()) {
			if (!e.getValue().has("ngat")) continue;
			dungKieu &= e.getValue().getAsJsonPrimitive("ngat").isBoolean();
			if (e.getValue().get("ngat").getAsBoolean()) co.add(e.getKey());
		}
		Kiem.dung("ngat ghi bang dung sai", dungKieu, co.size());
		Kiem.dung("dung chin khuon ngat duoc", co.equals(Set.of("hut", "tia_xoay", "tia_thang", "trong_luc", "chiu_chung", "mat_den", "an_toan", "goi_linh", "mam_hoi_mau")), co);
		Kiem.dung("an toan: cach ne noi dung viec phai lam", "chạy vào vòng sáng".equals(Kho2.mot("modun", "an_toan").get("ne").getAsString()), "ne");
	}

	/** Có vệt nào trong quạt (ngắm theo +Z) chém người đứng ở (x, z) không. */
	private static boolean anTia(double x, double z, int so, double buoc, double dai, double rong) {
		for (int i = 0; i < so; i++) {
			Vec3 h = Mau.xoayNgang(new Vec3(0, 0, 1), MdTiaThang.lech(i, so, buoc));
			if (MdTiaThang.trung(x, 0, z, h.x, h.z, dai, rong)) return true;
		}
		return false;
	}

	private static void tiaThang() {
		for (String muc : MUC) {
			int so = (int) so("tia_thang", "so", muc);
			double dai = so("tia_thang", "dai", muc), rong = so("tia_thang", "rong", muc), xoe = so("tia_thang", "xoe", muc);
			for (double xa : new double[] {5, 8, dai - 1}) {
				double buoc = MdTiaThang.buoc(so, xoe, rong, xa);
				String y = "tia thang " + muc + " cach " + xa;
				Kiem.dung(y + ": dung yen thi trung", anTia(0, xa, so, buoc, dai, rong), buoc);
				Vec3 khe = so == 1 ? new Vec3(rong + 0.6, 0, xa) : Mau.xoayNgang(new Vec3(0, 0, xa), -buoc / 2);
				Kiem.dung(y + ": buoc ngang vao khe thi yen", !anTia(khe.x, khe.z, so, buoc, dai, rong), khe);
				Kiem.dung(y + ": quat khong qua mot vong", so * buoc <= 360 + 1e-6, so * buoc);
			}
			Kiem.dung("tia thang " + muc + ": qua tam thi yen", !anTia(0, dai + 1, so, MdTiaThang.buoc(so, xoe, rong, dai + 1), dai, rong), dai);
		}
		Kiem.gan("tia thang: xoe du rong thi giu nguyen", MdTiaThang.buoc(3, 25, 0.9, 10), 25, 1e-9);
		Kiem.dung("tia thang: xoe hep thi noi ra cho co khe", MdTiaThang.buoc(7, 12, 1.5, 8) > 12, MdTiaThang.buoc(7, 12, 1.5, 8));
		Kiem.dung("tia thang: chenh cao 6 khoi thi yen", !MdTiaThang.trung(0, 6, 5, 0, 1, 20, 0.9), 6);
	}

	private static boolean anXoay(double x, double y, double z, int so, double dai) {
		for (int k = 0; k < so; k++) if (MdTiaXoay.trung(x, y, z, k * 360.0 / so, dai)) return true;
		return false;
	}

	private static void tiaXoay() {
		for (String muc : MUC) {
			int so = (int) so("tia_xoay", "so", muc);
			double dai = so("tia_xoay", "dai", muc), toc = so("tia_xoay", "do", muc);
			String y = "tia xoay " + muc;
			Kiem.dung(y + ": dung tren tia thi trung", anXoay(0, 0, 4, so, dai), so);
			Vec3 giua = Vec3.directionFromRotation(0, (float) (180.0 / so)).scale(4);
			Kiem.dung(y + ": giua hai tia thi yen", !anXoay(giua.x, 0, giua.z, so, dai), giua);
			Kiem.dung(y + ": ngoai tam thi yen", !anXoay(0, 0, dai + 1, so, dai), dai);
			Kiem.dung(y + ": gan boss thi chay kip", MdTiaXoay.vongChayKip(toc) >= 4, MdTiaXoay.vongChayKip(toc));
		}
		Kiem.dung("tia xoay: dung tren bac cao 3 khoi thi yen", !MdTiaXoay.trung(0, 3, 4, 0, 18), 3);
		Kiem.dung("tia xoay: cham chi chieu di theo chieu quay", MdTiaXoay.chamChieu(90, 1, 4) > 90 && MdTiaXoay.chamChieu(90, -1, 4) < 90, MdTiaXoay.chamChieu(90, 1, 4));
	}

	private static void hut() {
		for (String muc : MUC) {
			double r = so("hut", "tam_no", muc), hut = so("hut", "ban_kinh", muc);
			String y = "hut " + muc;
			for (boolean boi : new boolean[] {false, true}) {
				Kiem.dung(y + (boi ? " nuoc" : " dat") + ": o tam thi trung", MdHut.trongVong(0, 0, 0, r, boi), r);
				Kiem.dung(y + (boi ? " nuoc" : " dat") + ": ra khoi vung no thi yen", !MdHut.trongVong(r + 1, 0, 0, r, boi), r + 1);
			}
			int bao = MdHut.baoCan(r);
			Kiem.dung(y + ": tu tam chay kip truoc khi bi hut", 0.28 * (bao - 5) >= r + 0.6 && bao <= 40, bao);
			Kiem.dung(y + ": tam hut khong nho hon vung no", hut >= r, hut);
		}
	}

	/** Boss bay lượn cao hơn người 5,5 tới 7,5 khối: chỗ bắt đầu dò sàn phải nằm trong tầm dò của Ve.san. */
	private static void chanBoss() {
		Kiem.gan("boss bay cao: do tu ngang dau nguoi", MdHut.doTu(107.5, 100), 101, 1e-9);
		Kiem.gan("boss thap hon nguoi: do tu boss", MdHut.doTu(98, 100), 98, 1e-9);
		// người đứng ở 100, boss lượn ở 107,5 trên quả đồi mặt 105: dò từ 101 thì nằm trong lòng đồi
		Vec3 thap = new Vec3(0, 101, 0), doi = new Vec3(0, 105, 0);
		Kiem.dung("doi cao hon nguoi: lay mat doi", MdHut.chonNen(thap, x -> x.y < 105, () -> doi).equals(doi), doi);
		Kiem.dung("dat bang: giu san ngang nguoi, khong leo len mai nha", MdHut.chonNen(thap, x -> false, () -> doi).equals(thap), thap);
		Kiem.dung("hai cho deu bi chon: giu cho ngang nguoi", MdHut.chonNen(thap, x -> true, () -> doi).equals(thap), thap);
	}

	private static void anToan() {
		for (String muc : MUC) {
			double r = so("an_toan", "ban_kinh", muc);
			int so = (int) so("an_toan", "so", muc);
			String y = "an toan " + muc;
			Kiem.dung(y + ": trong vong thi yen", !MdAnToan.trung(r, r * 0.9, 0), r);
			Kiem.dung(y + ": o vong thu hai cung yen", !MdAnToan.trung(r, 9, 9, 0, r * 0.5), r);
			Kiem.dung(y + ": ngoai moi vong thi trung", MdAnToan.trung(r, r + 1, 0, 0, r + 1), r);
			Kiem.dung(y + ": mot minh du vong", MdAnToan.soVong(so, 1) == so, so);
			// khuôn đặt vòng xa nhất cách 8 khối; lúc báo ngắn nhất là 40 tick người được đặt vòng vẫn phải bị tính
			Kiem.dung(y + ": vong xa nhat van toi kip", MdAnToan.kip(8, r, 40), r);
		}
		Kiem.dung("an toan: dong nguoi them vong, tran 6", MdAnToan.soVong(1, 4) == 4 && MdAnToan.soVong(1, 20) == 6, MdAnToan.soVong(1, 20));
		Kiem.dung("an toan: vao san sat luc no thi khong tinh", MdAnToan.kip(3, 2.5, 30) && !MdAnToan.kip(3, 2.5, 29) && !MdAnToan.kip(0, 2.5, 0), 29);
		Kiem.dung("an toan: khong vong nao du gan thi khong tinh", MdAnToan.kip(15, 2.5, 50) && !MdAnToan.kip(16, 2.5, 50) && !MdAnToan.kip(30, 4, 50), 16);
	}

	/** Thế giới giả: chỉ có những khối đã đặt, dò tia bằng đúng mã của game. */
	private static final class San implements BlockGetter {
		final Map<BlockPos, BlockState> o = new HashMap<>();

		San dat(int x, int y, int z, Block b) {
			o.put(new BlockPos(x, y, z), b.defaultBlockState());
			return this;
		}

		@Override public BlockEntity getBlockEntity(BlockPos p) { return null; }
		@Override public BlockState getBlockState(BlockPos p) { return o.getOrDefault(p, Blocks.AIR.defaultBlockState()); }
		@Override public FluidState getFluidState(BlockPos p) { return getBlockState(p).getFluidState(); }
		@Override public int getHeight() { return 384; }
		@Override public int getMinY() { return -64; }
	}

	/** Gốc tia ở (0,5; 0; 0,5), người ở (x; y; z), cùng đo ngang ngực. */
	private static Vec3 cham(San w, double x, double y, double z) {
		return Mau.chamKhoi(w, new Vec3(0.5, Mau.CAO_CHE, 0.5), new Vec3(x, y + Mau.CAO_CHE, z));
	}

	/** Nấp sau tường, cột thì tia dừng ở mặt khối; ló ra bên cạnh, tường thấp một ô, cỏ, nước thì vẫn trúng. */
	private static void cheTia() {
		San tuong = new San();
		for (int x = -1; x <= 1; x++) for (int y = 0; y < LsGocKhuat.CAO; y++) tuong.dat(x, y, 6, Blocks.DEEPSLATE_BRICKS);
		Vec3 o = cham(tuong, 0.5, 0, 8);
		Kiem.dung("sau tuong Goc Khuat: tia dung o mat tuong", o != null && Math.abs(o.z - 6) < 1e-6, o);
		Kiem.dung("dung truoc tuong thi khong duoc che", cham(tuong, 0.5, 0, 5) == null, "z 5");
		Kiem.dung("lo han ra ben canh tuong thi khong duoc che", cham(tuong, 4.5, 0, 7) == null, "x 4.5");
		Kiem.dung("dung tren dinh tuong thi khong duoc che", cham(tuong, 0.5, LsGocKhuat.CAO, 6.5) == null, "y 2");
		San cot = new San();
		for (int y = 0; y < LsCotSup.CAO; y++) cot.dat(0, y, 6, Blocks.STONE_BRICKS);
		Kiem.dung("sau cot thi duoc che, cach cot mot buoc ngang thi khong", cham(cot, 0.5, 0, 7.4) != null && cham(cot, 2.2, 0, 7.4) == null, "cot");
		Kiem.dung("tuong thap mot khoi khong che", cham(new San().dat(0, 0, 6, Blocks.STONE), 0.5, 0, 8) == null, "cao 1");
		Kiem.dung("co, nuoc khong che", cham(new San().dat(0, 1, 6, Blocks.SHORT_GRASS).dat(0, 1, 5, Blocks.WATER), 0.5, 0, 8) == null, "co");
		Kiem.dung("goc tia nam san trong khoi thi khoi ay khong che", cham(new San().dat(0, 1, 0, Blocks.STONE), 0.5, 0, 8) == null, "goc trong khoi");
	}

	/** Các hàm trúng ở trên chép điều kiện của Mau và Tran; điều kiện gốc đổi thì bài này phải hỏng để sửa theo. */
	private static void banChep() throws IOException {
		Path nguon = Path.of(System.getProperty("dq2.res")).resolve("../../src/dqboss").normalize();
		String mau = Files.readString(nguon.resolve("Mau.java"), StandardCharsets.UTF_8);
		String tran = Files.readString(nguon.resolve("Tran.java"), StandardCharsets.UTF_8);
		Kiem.dung("Mau.tiaThang giu dieu kien da chep", mau.contains("doc > -0.5 && doc < dai && ngang < rong + 0.3 && Math.abs(q.y) < 5"), "Mau.java");
		Kiem.dung("Mau.tiaXoay giu dieu kien da chep", mau.contains("doc > 0.5 && doc < dai && ngang < 0.75 && q.y > -2 && q.y < 2.2"), "Mau.java");
		Kiem.dung("Mau.tiaThang hoi khoi che truoc khi ghi da trung", mau.contains("!(che && biChe(tr, x[0], p)) && da.add(p.getUUID())"), "Mau.java");
		Kiem.dung("Mau.tiaXoay hoi khoi che truoc khi ghi da trung", mau.contains(">= 15 && !(che && biChe(tr, c, p))) {"), "Mau.java");
		Kiem.dung("Tran.trong giu dieu kien da chep", tran.contains("Math.hypot(p.getX() - c.x, p.getZ() - c.z) < r + 0.25 && dy > -2.5 && dy < 3.6")
			&& tran.contains("distanceTo(c) < r + 0.6"), "Tran.java");
		// MdAnToan nhờ hai chỗ này để xem chỗ các vòng mà vòng không trôi
		Kiem.dung("Mau.anToan van cho xem cho cac vong", mau.contains("if (troi != null) kieu.ve(t - bao, c, h);")
			&& mau.contains("i < c.size() && kieu.di(t - bao)"), "Mau.java");
		String ve = Files.readString(nguon.resolve("Ve.java"), StandardCharsets.UTF_8);
		Kiem.dung("Ve.san van do du xuong 7 khoi", ve.contains("i >= goc - 7"), "Ve.java");
	}
}
