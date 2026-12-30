package dq2congtrinh;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.Kho2;
import dq2nen.loi.TuiRut;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.Vec3;

/** Phần tính của việc mượn và dán sân: chọn ô, chia lát, toạ độ mảnh và mốc, luật dán lại, đọc một mảnh khuôn. */
public class ThuSanMuon {
	public static void main(String[] a) throws IOException {
		Kiem.moGame();
		chonO();
		boc();
		chiaLat();
		toaDo();
		danLai();
		khuon();
		sanThat();
		Kiem.xong();
	}

	private static void chonO() {
		String[] so = {"cot", "", "lo", "nuoc"};
		boolean[] trong = new boolean[4];
		Kiem.dung("o dang co dung san thi lay o ay", MuonSan2.chonO(trong, so, "lo") == 2, MuonSan2.chonO(trong, so, "lo"));
		Kiem.dung("khong co san ay thi lay o chua dan gi", MuonSan2.chonO(trong, so, "cau") == 1, MuonSan2.chonO(trong, so, "cau"));
		Kiem.dung("o dung san dang co nguoi muon thi bo qua", MuonSan2.chonO(new boolean[] {false, false, true, false}, so, "lo") == 1, "");
		Kiem.dung("chi con o co san khac thi dan de", MuonSan2.chonO(new boolean[] {true, true, true, false}, so, "cot") == 3, "");
		Kiem.dung("bon o deu ban thi het san", MuonSan2.chonO(new boolean[] {true, true, true, true}, so, "cot") == -1, "");
	}

	private static void boc() {
		List<String> sau = List.of("a", "b", "c", "d", "e", "f");
		TuiRut<String> tui = new TuiRut<>(sau);
		Random r = new Random(7);
		Set<String> ra = new HashSet<>();
		boolean lien = false;
		String vua = "";
		for (int i = 0; i < 6; i++) {
			String x = MuonSan2.boc(tui, 6, r, y -> true);
			lien |= x.equals(vua);
			ra.add(vua = x);
		}
		Kiem.dung("sau lan muon ra du sau san, khong trung lien", ra.size() == 6 && !lien, ra);
		boolean dung = true;
		for (int i = 0; i < 50; i++) dung &= "d".equals(MuonSan2.boc(tui, 6, r, y -> y.equals("d")));
		Kiem.dung("chi mot san lanh thi luon ra san ay", dung, "");
		Kiem.dung("khong san nao lanh thi null, khong lap mai", MuonSan2.boc(tui, 6, r, y -> false) == null, "");
	}

	private static void chiaLat() {
		// đồng hồ giả: mỗi ô tốn 1, hạn 640 mỗi tick
		int tong = DanSan.TONG;
		int[] dem = new int[tong];
		long[] gio = {0};
		int i = 0, tick = 0;
		long dai = 0;
		while (i < tong && tick < 10_000) {
			long dau = gio[0];
			i = DanSan.lat(i, tong, 64, () -> gio[0], dau + 640, n -> {
				dem[n]++;
				gio[0]++;
			});
			dai = Math.max(dai, gio[0] - dau);
			tick++;
		}
		boolean motLan = true;
		for (int d : dem) motLan &= d == 1;
		Kiem.dung("moi o lam dung mot lan", i == tong && motLan, tong);
		Kiem.dung("mot tick khong qua han qua mot nhom", dai <= 640 + 64, dai);
		Kiem.dung("so tick dung bang viec chia han", tick == (tong + 639) / 640, tick);
		int[] n = {0};
		Kiem.dung("qua han tu truoc van nhich mot nhom", DanSan.lat(100, tong, 64, () -> 5, 0, x -> n[0]++) == 164 && n[0] == 64, n[0]);
		Kiem.dung("het viec thi khong lam nua", DanSan.lat(tong, tong, 64, () -> 0, 9, x -> n[0]++) == tong && n[0] == 64, "");
	}

	private static void toaDo() {
		boolean khop = true;
		Set<Integer> thay = new HashSet<>();
		for (int n = 0; n < DanSan.TONG; n++) {
			int x = DanSan.dx(n), y = DanSan.dy(n), z = DanSan.dz(n), m = z / 33 * 3 + x / 33;
			khop &= x >= 0 && x < 99 && y >= 0 && y < 30 && z >= 0 && z < 99 && m == n / DanSan.O_MANH && DanSan.o(m, x % 33, y, z % 33) == n;
			thay.add((y * 99 + z) * 99 + x);
		}
		Kiem.dung("chin manh phu kin hop 99 x 30 x 99, khong chong", khop && thay.size() == 99 * 30 * 99, thay.size());
		int n = DanSan.o(5, 0, 1, 0);
		Kiem.dung("manh 5 o cot 2, hang 1", DanSan.dx(n) == 66 && DanSan.dy(n) == 1 && DanSan.dz(n) == 33, DanSan.dx(n) + "," + DanSan.dz(n));
		Kiem.dung("o 0: goc (-49, 60, -49)", DanSan.goc(0).equals(new BlockPos(-49, 60, -49)), DanSan.goc(0));
		boolean xa = true;
		for (int i = 0; i < 4; i++) for (int j = 0; j < i; j++) {
			BlockPos p = DanSan.goc(i), q = DanSan.goc(j);
			int dx = Math.abs(p.getX() - q.getX()), dz = Math.abs(p.getZ() - q.getZ());
			xa &= Math.max(dx, dz) == 512 && (dx == 0 || dx == 512) && (dz == 0 || dz == 512);
		}
		Kiem.dung("bon o cach nhau 512, khong trung", xa, "");
		Vec3 t = DanSan.that(DanSan.goc(0), 49, 5, 49);
		Kiem.dung("tam nguyen thi vao giua o, chan tren san y 64", t.equals(new Vec3(0.5, 65, 0.5)), t);
		Vec3 l = DanSan.that(DanSan.goc(3), 49.5, 5.5, 10.25);
		Kiem.dung("so le thi giu nguyen", l.equals(new Vec3(512.5, 65.5, 473.25)), l);
		JsonObject m = JsonParser.parseString("{\"cua\": [[49, 5, 6], [92, 5, 49], [49, 5, 92], [6, 5, 49]], \"be\": []}").getAsJsonObject();
		List<Vec3> cua = MuonSan2.nhieu(DanSan.goc(1), m, "cua");
		Vec3 tong = cua.stream().reduce(Vec3.ZERO, Vec3::add).scale(0.25);
		Kiem.dung("bon cua doi xung quanh tam o 1", cua.size() == 4 && tong.equals(new Vec3(512.5, 65, 0.5)), tong);
		Kiem.nem("thieu be thi bao loi", () -> MuonSan2.nhieu(DanSan.goc(1), m, "be"));
	}

	private static void danLai() {
		JsonObject so = JsonParser.parseString("{\"ma\": \"cot\", \"ban\": \"ab12\", \"tong\": 5}").getAsJsonObject();
		Kiem.dung("dung san, dung phien ban thi khong dan", !DanSan.canDan(so, "cot", "ab12"), "");
		Kiem.dung("khac san thi dan", DanSan.canDan(so, "lo", "ab12"), "");
		Kiem.dung("khac phien ban thi dan", DanSan.canDan(so, "cot", "ab13"), "");
		Kiem.dung("so chua ghi o nay thi dan", DanSan.canDan(null, "cot", "ab12"), "");
		Kiem.dung("muc du thi doc duoc", DanSan.lanh(so) == so, "");
		Kiem.dung("muc thieu, sai kieu thi coi nhu o trong", DanSan.lanh(null) == null && DanSan.lanh(new JsonObject()) == null
			&& DanSan.lanh(JsonParser.parseString("5")) == null
			&& DanSan.lanh(JsonParser.parseString("{\"ma\": \"cot\", \"ban\": \"ab12\", \"tong\": \"x\"}")) == null
			&& DanSan.lanh(JsonParser.parseString("{\"ma\": {}, \"ban\": \"ab12\", \"tong\": 5}")) == null, "");
		// sổ đi một vòng qua chữ như lúc ghi đĩa: tổng 64 bit phải còn nguyên, kể cả số âm lớn nhất
		for (long l : new long[] {Long.MIN_VALUE, Long.MAX_VALUE, -1}) {
			so.addProperty("tong", l);
			long ve = DanSan.lanh(JsonParser.parseString(so.toString())).get("tong").getAsLong();
			Kiem.dung("tong kiem ghi ra doc vao con nguyen", ve == l, ve);
		}
		so.remove("tong");
		Kiem.dung("so cut thieu tong kiem thi dan", DanSan.canDan(so, "cot", "ab12"), "");
		// đụng một ô, đổi chỗ hai ô, hay bớt một ô trống ở đầu đều phải ra tổng khác
		int[] goc = {0, 0, 7, 9, 9, 12};
		long t = tong(goc);
		Kiem.dung("tong kiem lap lai duoc", t == tong(goc.clone()), t);
		Kiem.dung("doi mot o thi tong khac", t != tong(0, 0, 7, 9, 0, 12), "");
		Kiem.dung("doi cho hai o thi tong khac", t != tong(0, 7, 0, 9, 9, 12), "");
		Kiem.dung("bot o trong o dau thi tong khac", t != tong(0, 7, 9, 9, 12), "");
	}

	private static long tong(int... o) {
		long t = 0;
		for (int x : o) t = DanSan.cong(t, x);
		return t;
	}

	private static void khuon() {
		CompoundTag t = new CompoundTag();
		t.put("size", so(33, 30, 33));
		ListTag bang = new ListTag();
		for (String s : new String[] {"minecraft:air", "minecraft:deepslate_tiles", "minecraft:chest", "minecraft:jigsaw"}) {
			CompoundTag c = new CompoundTag();
			c.putString("id", s);
			bang.add(c);
		}
		t.put("palette", bang);
		ListTag khoi = new ListTag();
		khoi.add(o(0, 0, 0, 0));
		khoi.add(o(32, 1, 32, 1));
		CompoundTag ruong = o(4, 2, 6, 2);
		ruong.put("nbt", new CompoundTag());
		khoi.add(ruong);
		khoi.add(o(5, 2, 6, 3));
		t.put("blocks", khoi);
		var ra = new DanSan.Khuon(new BlockState[DanSan.TONG], new HashMap<>());
		// cho mã của game đọc rồi ghi lại, để thử trên đúng dạng tệp của bản đang chạy
		DanSan.doMang(StructureTemplate.load(BuiltInRegistries.BLOCK, t).save(new CompoundTag()), 8, ra);
		int gach = DanSan.o(8, 32, 1, 32), r = DanSan.o(8, 4, 2, 6);
		Kiem.dung("goc xa cua manh 8 la goc xa cua san", DanSan.dx(gach) == 98 && DanSan.dz(gach) == 98 && ra.o()[gach] == Blocks.DEEPSLATE_TILES.defaultBlockState(), ra.o()[gach]);
		Kiem.dung("ruong giu duoc du lieu", ra.o()[r].is(Blocks.CHEST) && ra.be().containsKey(r) && ra.be().size() == 1, "");
		int co = 0;
		for (var s : ra.o()) if (s != null) co++;
		Kiem.dung("khong khi va khoi soan khuon de trong", co == 2, co);
		t.put("size", so(33, 31, 33));
		Kiem.nem("sai co thi khong dan", () -> DanSan.doMang(t, 0, ra));
		t.put("size", so(33, 30, 33));
		khoi.add(o(33, 0, 0, 1));
		Kiem.nem("khoi ngoai hop thi khong dan", () -> DanSan.doMang(t, 0, ra));
		khoi.removeLast();
		bang.getCompoundOrEmpty(1).putString("id", "minecraft:khoi_khong_co");
		Kiem.nem("khoi la thi khong dan", () -> DanSan.doMang(t, 0, ra));
		bang.getCompoundOrEmpty(1).putString("id", "minecraft:khoi_la_stair");
		bang.getCompoundOrEmpty(3).putString("id", "minecraft:cave_air");
		Kiem.nem("khoi la co ten ket thuc bang air cung khong dan", () -> DanSan.doMang(t, 0, ra));
		bang.getCompoundOrEmpty(1).putString("id", "minecraft:deepslate_tiles");
		DanSan.doMang(t, 0, ra);
		Kiem.dung("khong khi trong hang la o trong", ra.o()[DanSan.o(0, 5, 2, 6)] == null && ra.o()[DanSan.o(0, 32, 1, 32)] != null, "");
		khoi.add(o(1, 1, 1, 9));
		Kiem.nem("khoi tro ra ngoai bang loai thi khong dan", () -> DanSan.doMang(t, 0, ra));
		t.put("blocks", new ListTag());
		Kiem.nem("manh rong thi khong dan", () -> DanSan.doMang(t, 0, ra));
		Kiem.nem("tep khong phai khuon thi khong dan", () -> DanSan.doMang(new CompoundTag(), 0, ra));
	}

	/** Sân thật trong jar (gói san-dau dựng); thiếu là hỏng, vì khi ấy không ai mượn được sân: đọc được cả chín mảnh, và cửa, bệ, tâm đổi ra ô có sàn dưới chân, không kẹt đầu. */
	private static void sanThat() throws IOException {
		Kiem.moKho();
		JsonObject bang = Kho2.mot("bang", "san");
		Path goc = Path.of(System.getProperty("dq2.res")).resolveSibling("data/thapdem/structure/san");
		if (bang == null || !Files.isDirectory(goc)) {
			Kiem.dung("co bang/san.json va khuon san that", false, goc);
			return;
		}
		for (String ma : bang.getAsJsonObject("muc").keySet()) {
			var ra = new DanSan.Khuon(new BlockState[DanSan.TONG], new HashMap<>());
			boolean dungBan = true;
			for (int m = 0; m < DanSan.SO_MANH; m++) {
				CompoundTag t = NbtIo.readCompressed(goc.resolve(ma + "/" + m + ".nbt"), NbtAccounter.unlimitedHeap());
				dungBan &= NbtUtils.getDataVersion(t, 0) == SharedConstants.getCurrentVersion().dataVersion().version();
				DanSan.doMang(t, m, ra);
			}
			Kiem.dung(ma + ": khuon dung ban du lieu cua game, khong phai nang", dungBan, "");
			JsonObject muc = bang.getAsJsonObject("muc").getAsJsonObject(ma);
			BlockPos o = DanSan.goc(3);
			List<Vec3> moc = new ArrayList<>(MuonSan2.nhieu(o, muc, "cua"));
			moc.addAll(MuonSan2.nhieu(o, muc, "be"));
			Kiem.dung(ma + ": bon cua, bon be", moc.size() == 8, moc.size());
			Vec3 tam = MuonSan2.mot(o, muc.getAsJsonArray("tam"));
			Kiem.dung(ma + ": tam o ngay tren san y 64", tam.equals(new Vec3(512.5, 65, 512.5)), tam);
			moc.add(tam);
			List<String> kem = new ArrayList<>();
			for (Vec3 v : moc) if (dac(ra, o, v, 0) || dac(ra, o, v, 1) || !dac(ra, o, v, -1)) kem.add(v.toString());
			Kiem.dung(ma + ": cua, be, tam deu dung duoc", kem.isEmpty(), kem);
		}
	}

	private static boolean dac(DanSan.Khuon k, BlockPos goc, Vec3 v, int len) {
		BlockPos q = BlockPos.containing(v).subtract(goc).above(len);
		BlockState s = k.o()[DanSan.o(q.getZ() / 33 * 3 + q.getX() / 33, q.getX() % 33, q.getY(), q.getZ() % 33)];
		return s != null && !s.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty();
	}

	private static ListTag so(int... v) {
		ListTag l = new ListTag();
		for (int x : v) l.add(IntTag.valueOf(x));
		return l;
	}

	private static CompoundTag o(int x, int y, int z, int loai) {
		CompoundTag c = new CompoundTag();
		c.put("pos", so(x, y, z));
		c.putInt("state", loai);
		return c;
	}
}
