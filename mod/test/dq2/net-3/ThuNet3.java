package dq2quai;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.Kho2;
import dq2nen.loi.Json2;
import dq2nen.loi.ThamSo;
import java.io.InputStream;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.constantpool.PoolEntry;
import java.lang.classfile.constantpool.StringEntry;
import java.lang.classfile.instruction.InvokeInstruction;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;

/** Bốn nết của gói net-3: chọn lùi hay tiến, đợt gọi bầy, máu hút được, lực kéo, và tham số của mọi loài đang dùng. */
public class ThuNet3 {
	private static final List<String> NET = List.of("giu_khoang_cach", "goi_bay", "hut_mau", "keo_gan");

	public static void main(String[] a) throws Exception {
		Kiem.moKho();
		khai();
		khoangCach();
		goiBay();
		theMe();
		khongRoi();
		hutMau();
		keoGan();
		moiLoai();
		Kiem.xong();
	}

	private static void khai() throws Exception {
		List<String> hong = new ArrayList<>();
		for (String ma : NET) {
			JsonObject o = Kho2.mot("net", ma);
			if (o == null || !(Class.forName(Json2.chu(o, "lop", "")).getDeclaredConstructor().newInstance() instanceof Net)) hong.add(ma);
		}
		Kiem.dung("bốn nết đều có tệp khai và lớp dựng được", hong.isEmpty(), hong);
	}

	private static void khoangCach() {
		double vc = Double.POSITIVE_INFINITY;
		Kiem.dung("bị áp sát thì lùi", NetGiuKhoangCach.quyetDinh(3, 3, 6, 12, 32) == NetGiuKhoangCach.LUI, "");
		Kiem.dung("trong khoảng thì đứng", NetGiuKhoangCach.quyetDinh(9, 9, 6, 12, 32) == NetGiuKhoangCach.DUNG, "");
		Kiem.dung("quá xa thì tiến", NetGiuKhoangCach.quyetDinh(20, 20, 6, 12, 32) == NetGiuKhoangCach.TIEN, "");
		Kiem.dung("xa hơn tầm đuổi thì bỏ", NetGiuKhoangCach.quyetDinh(40, 40, 6, 12, 32) == NetGiuKhoangCach.DUNG, "");
		Kiem.dung("không bám ai thì không tiến", NetGiuKhoangCach.quyetDinh(20, vc, 6, 12, 32) == NetGiuKhoangCach.DUNG, "");
		Kiem.dung("người lạ lại gần vẫn lùi dù đang bám người khác", NetGiuKhoangCach.quyetDinh(2, 25, 6, 12, 32) == NetGiuKhoangCach.LUI, "");
		Kiem.dung("tu lớn hơn den vẫn không vừa lùi vừa tiến", NetGiuKhoangCach.quyetDinh(10.5, 10.5, 10, 8, 32) == NetGiuKhoangCach.DUNG, "");

		double[] h = NetGiuKhoangCach.huong(3, 4, 0);
		Kiem.gan("hướng lùi dài 1", Math.hypot(h[0], h[1]), 1, 1e-9);
		Kiem.dung("hướng lùi ra xa người", h[0] > 0 && h[1] > 0, h[0] + " " + h[1]);
		double[] t = NetGiuKhoangCach.huong(0, 0, 1.3);
		Kiem.gan("đứng trùng chỗ vẫn có hướng", Math.hypot(t[0], t[1]), 1, 1e-9);

		// người đứng yên, quái xuất phát ở nhiều chỗ: đi vào khoảng [tu, den] rồi ở lại đó
		boolean on = true;
		for (double xa : new double[] {0.5, 3, 8, 15, 30}) {
			double x = xa;
			for (int i = 0; i < 60; i++) {
				int v = NetGiuKhoangCach.quyetDinh(x, x, 6, 12, 32);
				x += v == NetGiuKhoangCach.LUI ? 1.5 : v == NetGiuKhoangCach.TIEN ? -2 : 0;
			}
			on &= x >= 6 && x <= 12;
		}
		Kiem.dung("từ chỗ nào cũng về đúng khoảng và không rung qua rung lại", on, "");
	}

	private static void goiBay() {
		Kiem.dung("máu đầy thì không gọi", !NetGoiBay.duocGoi(40, 40, 0.5, false, 100, 0), "");
		Kiem.dung("tụt tới ngưỡng thì gọi", NetGoiBay.duocGoi(20, 40, 0.5, false, 100, 0), "");
		Kiem.dung("đã chết thì không gọi", !NetGoiBay.duocGoi(0, 40, 0.5, false, 100, 0), "");
		Kiem.dung("đợt này gọi rồi thì thôi dù hết hồi", !NetGoiBay.duocGoi(5, 40, 0.5, true, 9000, 500), "");
		Kiem.dung("chưa hồi máu thì không mở đợt mới", !NetGoiBay.moDotMoi(10, 40, 0.5, true, 9000, 500), "");
		Kiem.dung("hồi máu nhưng chưa hết nhịp thì chưa mở", !NetGoiBay.moDotMoi(40, 40, 0.5, true, 400, 500), "");
		Kiem.dung("hồi máu và hết nhịp thì mở đợt mới", NetGoiBay.moDotMoi(40, 40, 0.5, true, 500, 500), "");

		// một trận: máu tụt, nằm thấp lâu, hồi đầy, tụt lại
		int lan = 0, hen = 0;
		boolean da = false;
		for (int nay = 0; nay < 2000; nay += 10) {
			double mau = nay < 100 ? 40 : nay < 900 ? 8 : nay < 1200 ? 40 : 8;
			if (NetGoiBay.moDotMoi(mau, 40, 0.5, da, nay, hen)) da = false;
			if (NetGoiBay.duocGoi(mau, 40, 0.5, da, nay, hen)) {
				da = true;
				hen = nay + 400;
				lan++;
			}
		}
		Kiem.dung("hai đợt thì gọi đúng hai lần", lan == 2, lan);

		Kiem.dung("gọi đủ số khi còn suất", NetGoiBay.soGoi(2, 0, 30) == 2, NetGoiBay.soGoi(2, 0, 30));
		Kiem.dung("con còn sống của mẹ tính vào trần", NetGoiBay.soGoi(4, 3, 30) == 1, NetGoiBay.soGoi(4, 3, 30));
		Kiem.dung("hết suất chung thì không gọi", NetGoiBay.soGoi(4, 0, 0) == 0, "");
		Kiem.dung("số không bao giờ âm", NetGoiBay.soGoi(2, 9, 30) == 0, NetGoiBay.soGoi(2, 9, 30));

		Kiem.dung("con được gọi còn trẻ thì ở lại", !NetGoiBay.hetHan(600, 600), "");
		Kiem.dung("đang bị đánh thì chưa tan", !NetGoiBay.hetHan(2400, 40), "");
		Kiem.dung("già và yên thì tan", NetGoiBay.hetHan(2400, 400), "");

		List<String> the = NetGoiBay.THE_CUA_CON;
		Kiem.dung("hạ con được gọi không ra nguyên liệu hay món", !DqQuai2.duocRoi(the), the);
		Kiem.dung("con được gọi không đột biến", !DotBien.duocQuay(new HashSet<>(the)), the);
		Kiem.dung("các hệ khác thấy nó là quái không tính điểm", the.contains("quantri.spawner"), the);
		Kiem.dung("con được gọi giữ thẻ để không gọi tiếp", the.contains(NetGoiBay.THE_DUOC_GOI), the);
	}

	/** Mẹ chết thì tan đúng bầy của nó: thẻ mẹ phải khác nhau giữa hai mẹ và không lẫn với thẻ chung của con được gọi. */
	private static void theMe() {
		UUID mot = UUID.randomUUID(), hai = UUID.randomUUID();
		Kiem.dung("mỗi mẹ một thẻ riêng, dựng lại vẫn ra thẻ cũ", NetGoiBay.theMe(mot).equals(NetGoiBay.theMe(UUID.fromString(mot.toString()))) && !NetGoiBay.theMe(mot).equals(NetGoiBay.theMe(hai)), NetGoiBay.theMe(mot));
		Kiem.dung("thẻ mẹ không phải thẻ con được gọi", !NetGoiBay.THE_CUA_CON.contains(NetGoiBay.theMe(mot)), NetGoiBay.THE_CUA_CON);
		Set<String> the = new HashSet<>(NetGoiBay.THE_CUA_CON);
		the.add(NetGoiBay.theMe(mot));
		Kiem.dung("mang thêm thẻ mẹ vẫn là con phụ, không rơi đồ", DqQuai2.conPhu(the) && !DqQuai2.duocRoi(the), the);
	}

	/** Đá rune và món cầm tay do Runeforged tự quay, không nhìn bảng rơi đồ: con do nết sinh ra phải mang đúng ô mà jar thật đọc, và jar ấy phải coi ô có chữ là không rơi. */
	private static void khongRoi() throws Exception {
		UUID me = UUID.randomUUID();
		CompoundTag t = new CompoundTag();
		SoQuai.khongRoi(t, me);
		Kiem.dung("con do nết sinh ra mang bảng rơi đồ rỗng", t.getStringOr("DeathLootTable", "").equals("minecraft:empty"), t);
		Kiem.dung("và ghi mẹ vào ô người gọi của Runeforged", t.getStringOr(SoQuai.O_NGUOI_GOI, "").equals(me.toString()), t);

		List<String> chu = new ArrayList<>();
		for (PoolEntry x : lop("com/ultimatearpg/mixin/LivingEntityMonsterMixin").constantPool()) if (x instanceof StringEntry s) chu.add(s.stringValue());
		Kiem.dung("Runeforged đọc đúng tên ô ấy", chu.contains(SoQuai.O_NGUOI_GOI), chu.stream().filter(x -> x.contains("Summoner")).toList());
		List<String> he = goi("arpgDropChanceMultiplier"), hoi = goi("isVanguardSummon");
		Kiem.dung("hệ số rơi xét con được gọi ra trước tiên", !he.isEmpty() && he.getFirst().equals("isVanguardSummon"), he);
		Kiem.dung("được gọi ra hay không là nhìn ô người gọi", hoi.stream().anyMatch(x -> x.endsWith("getEliteSummonerUuid")) && hoi.contains("isBlank"), hoi);
	}

	private static ClassModel lop(String ten) throws Exception {
		try (InputStream v = ThuNet3.class.getResourceAsStream("/" + ten + ".class")) {
			return ClassFile.of().parse(v.readAllBytes());
		}
	}

	/** Các hàm được gọi trong một hàm của lớp hệ số rơi, theo thứ tự. */
	private static List<String> goi(String ham) throws Exception {
		return lop("com/ultimatearpg/monster/ArpgMonsterDropTuningService").methods().stream().filter(x -> x.methodName().equalsString(ham)).findFirst().orElseThrow()
			.code().orElseThrow().elementStream().filter(x -> x instanceof InvokeInstruction).map(x -> ((InvokeInstruction) x).name().stringValue()).toList();
	}

	private static void hutMau() {
		Kiem.gan("hồi theo phần sát thương", NetHutMau.luongHoi(8, 0.5, 10, 40), 4, 1e-6);
		Kiem.gan("không vượt máu tối đa", NetHutMau.luongHoi(8, 1, 38, 40), 2, 1e-6);
		Kiem.gan("máu đầy thì không hồi", NetHutMau.luongHoi(8, 1, 40, 40), 0, 1e-6);
		Kiem.gan("đỡ được đòn thì không hồi", NetHutMau.luongHoi(0, 1, 10, 40), 0, 1e-6);
		Kiem.gan("số hỏng thì không hồi", NetHutMau.luongHoi(Float.NaN, 0.5, 10, 40), 0, 1e-6);
		Kiem.gan("máu trên tối đa không bị trừ", NetHutMau.luongHoi(8, 0.5, 45, 40), 0, 1e-6);
	}

	private static void keoGan() {
		Kiem.dung("đứng sát thì không kéo", !NetKeoGan.trongTam(2, 9), "");
		Kiem.dung("đứng xa trong tầm thì kéo", NetKeoGan.trongTam(8, 9), "");
		Kiem.dung("ngoài tầm thì thoát", !NetKeoGan.trongTam(9.5, 9), "");
		double[] v = NetKeoGan.vanTocKeo(10, 0, 0, 0.8);
		Kiem.gan("kéo về phía quái với đúng lực", v[0], 0.8, 1e-9);
		Kiem.gan("không lệch ngang", v[2], 0, 1e-9);
		Kiem.dung("nhấc người lên khỏi mặt đất", v[1] >= 0.25 && v[1] <= 0.6, v[1]);
		double[] gan = NetKeoGan.vanTocKeo(0, 0, -2, 1.3);
		Kiem.gan("ở gần thì kéo nhẹ để không bay quá", gan[2], -0.4, 1e-9);
		Kiem.dung("quái ở cao hay thấp đến mấy lực đứng vẫn bị ép", NetKeoGan.vanTocKeo(5, 40, 0, 1)[1] == 0.6 && NetKeoGan.vanTocKeo(5, -40, 0, 1)[1] == 0.25, "");
		double[] tren = NetKeoGan.vanTocKeo(0, 6, 0, 1);
		Kiem.dung("thẳng đứng thì không chia cho 0", tren[0] == 0 && tren[2] == 0 && Double.isFinite(tren[1]), tren[1]);
	}

	private static void moiLoai() {
		List<String> sai = new ArrayList<>(), khoangHep = new ArrayList<>();
		int so = 0;
		for (Map.Entry<String, JsonObject> e : Kho2.tatCa("quai").entrySet()) {
			for (JsonObject n : Json2.ds(e.getValue(), "net")) {
				String ma = Json2.chu(n, "ma", "");
				if (!NET.contains(ma)) continue;
				so++;
				try {
					ThamSo p = new ThamSo(Kho2.mot("net", ma), n.has("so") ? n.getAsJsonObject("so") : new JsonObject(), 0);
					switch (ma) {
						case "giu_khoang_cach" -> {
							if (p.so("den") < p.so("tu") + 1) khoangHep.add(e.getKey());
						}
						case "goi_bay" -> {
							if (p.nguyen("so") < 1 || p.nguyen("so") > NetGoiBay.TOI_DA_MOI_ME || p.nguyen("nhip") < 1 || p.so("mau") >= 1) sai.add(e.getKey());
						}
						case "hut_mau" -> {
							if (p.so("phan") <= 0) sai.add(e.getKey());
						}
						default -> {
							if (p.so("tam") > 16 || p.so("tam") <= NetKeoGan.GAN || p.nguyen("nhip") < 1) sai.add(e.getKey());
						}
					}
				} catch (RuntimeException x) {
					sai.add(e.getKey() + ": " + x.getMessage());
				}
			}
		}
		Kiem.dung("có loài dùng bốn nết này", so >= 100, so + " lần dùng");
		Kiem.dung("tham số mọi loài đọc được và nằm trong khoảng chơi được", sai.isEmpty(), sai);
		Kiem.dung("loài nào cũng còn chỗ đứng giữa lùi và tiến", khoangHep.isEmpty(), khoangHep);
	}
}
