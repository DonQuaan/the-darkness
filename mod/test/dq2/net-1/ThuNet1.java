package dq2quai;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.Kho2;
import dq2nen.Khoi2;
import dq2nen.loi.Json2;
import dq2nen.loi.ThamSo;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Random;
import java.util.UUID;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.animal.bee.Bee;
import net.minecraft.world.entity.animal.nautilus.ZombieNautilus;
import net.minecraft.world.entity.animal.parrot.Parrot;
import net.minecraft.world.entity.animal.squid.GlowSquid;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.monster.breeze.Breeze;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Bốn nết: canh giữ, cắp đồ, chữa đồng đội, đẩy lùi. Phần tính thuần và việc nối dữ liệu với lớp. */
public class ThuNet1 {
	private static final Map<String, Class<? extends Net>> LOP = Map.of("canh_giu", NetCanhGiu.class, "cap_do", NetCapDo.class,
		"chua_ban", NetChuaBan.class, "day_lui", NetDayLui.class);

	private static class Than extends Zombie {
		private Than() {
			super((Level) null);
		}

		@Override public UUID getUUID() { return new UUID(9, 9); }
	}

	/** Thân dựng không qua hàm dựng, vì ngoài game không có thế giới. */
	private static Than than() throws Exception {
		return rong(Than.class);
	}

	@SuppressWarnings("unchecked")
	private static <T> T rong(Class<T> lop) throws Exception {
		var f = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
		f.setAccessible(true);
		return (T) ((sun.misc.Unsafe) f.get(null)).allocateInstance(lop);
	}

	/** Thân tự lái mỗi tick tự cộng vận tốc: không ghim thì trôi, ghim thì đứng nguyên; bị dịch chuyển thì không bị kéo ngược về. */
	private static void ghim() throws Exception {
		for (Class<? extends Mob> x : List.of(Phantom.class, Vex.class, Ghast.class, Blaze.class, Bat.class, Bee.class, Allay.class, Parrot.class, Breeze.class, GlowSquid.class, ZombieNautilus.class))
			Kiem.dung(x.getSimpleName() + " là thân phải ghim", NetDayLui.tuLai(rong(x)), "");
		for (Class<? extends Mob> x : List.of(Zombie.class, Spider.class)) Kiem.dung(x.getSimpleName() + " làm chậm là đủ, không ghim", !NetDayLui.tuLai(rong(x)), "");

		Vec3 goc = new Vec3(10.5, 80, -3.5);
		Random r = new Random(6);
		Vec3 tuDo = goc, giu = goc, v = Vec3.ZERO;
		double xaNhat = 0;
		for (int t = 0; t < NetLaoToi.NGHI; t++) {
			Vec3 lai = new Vec3(0.02 + r.nextDouble() * 0.04, 0.01, r.nextDouble() * 0.04); // phần vận tốc thân tự cộng thêm
			v = v.add(lai);
			tuDo = tuDo.add(v);
			Vec3 troi = giu.add(lai); // vận tốc bị đặt về 0 mỗi tick nên chỉ trôi được một bước
			xaNhat = Math.max(xaNhat, troi.distanceTo(goc));
			giu = NetDayLui.choGhim(goc, troi, true);
		}
		Kiem.dung("không ghim thì trôi xa trong lúc nghỉ", tuDo.distanceTo(goc) > 2, tuDo.distanceTo(goc));
		Kiem.dung("ghim thì hết giờ vẫn ở đúng chỗ, giữa chừng lệch không quá một bước", goc.equals(giu) && xaNhat < 0.1, giu + ", xa nhất " + xaNhat);
		Vec3 roi = NetDayLui.choGhim(goc, goc.add(0.3, -1.5, 0.2), false);
		Kiem.dung("thân đang rơi chỉ bị giữ theo mặt ngang", roi != null && roi.x == goc.x && roi.z == goc.z && roi.y == goc.y - 1.5, roi);
		Kiem.dung("rơi sâu mấy cũng không bị coi là dịch chuyển", NetDayLui.choGhim(goc, goc.add(0, -30, 0), false) != null, "");
		Kiem.dung("bị dịch đi chỗ khác thì buông", NetDayLui.choGhim(goc, goc.add(2.5, 0, 0), true) == null && NetDayLui.choGhim(goc, goc.add(0, 5, 0), true) == null, "");
	}

	/** Chỉ con có tên trong sổ cắp đồ mới là đang ôm đồ; hiệu ứng trên người nó không được hỏi tới (thân này chưa có bảng hiệu ứng, hỏi là lỗi). */
	private static void dangOm() throws Exception {
		Than m = than(), sau = than();
		Kiem.dung("chưa cắp gì thì không phải đang ôm đồ", !DqQuai2.dangOm(m), "");
		NetCapDo.DANG.put(m.getUUID(), new NetCapDo.Giu(m, new UUID(1, 2)));
		Kiem.dung("cắp trúng rồi thì đang ôm đồ", DqQuai2.dangOm(m), "");
		Kiem.dung("thân nạp lại từ đĩa thì đồ đã về chủ, không còn là đang ôm", !DqQuai2.dangOm(sau), "");
		NetCapDo.DANG.clear();
		Kiem.dung("bỏ đồ lại thì hết ôm", !DqQuai2.dangOm(m), "");
	}

	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		Kiem.moKho();
		duLieu();
		canhGiu();
		capDo();
		traMoCoi();
		dangOm();
		chuaBan();
		chuaNguoi();
		dayLui();
		ghim();
		Kiem.xong();
	}

	private static void duLieu() {
		for (var e : LOP.entrySet()) {
			JsonObject khai = Kho2.mot("net", e.getKey());
			Object o = null;
			try {
				o = Khoi2.dung(Json2.chu(khai, "lop", ""));
			} catch (ReflectiveOperationException | RuntimeException | LinkageError x) {
				o = x;
			}
			Kiem.dung("net " + e.getKey() + " dung duoc dung lop", e.getValue().isInstance(o), o);
		}
		List<String> hong = new ArrayList<>();
		int loai = 0;
		for (var e : Kho2.tatCa("quai").entrySet()) {
			for (JsonObject n : Json2.ds(e.getValue(), "net")) {
				String ma = Json2.chu(n, "ma", "");
				if (!LOP.containsKey(ma)) continue;
				loai++;
				try {
					ThamSo p = new ThamSo(Kho2.mot("net", ma), n.has("so") ? n.getAsJsonObject("so") : new JsonObject(), 0);
					// đúng những tên mà lớp đọc
					for (String ten : switch (ma) {
						case "canh_giu" -> new String[] {"ban_kinh", "hoi"};
						case "cap_do" -> new String[] {"so", "toc"};
						case "chua_ban" -> new String[] {"ban_kinh", "hoi", "nhip", "nguoi"};
						default -> new String[] {"luc", "nhip"};
					}) p.so(ten);
				} catch (RuntimeException x) {
					hong.add(e.getKey() + "/" + ma + ": " + x.getMessage());
				}
			}
		}
		Kiem.dung("moi loai mang bon net co du tham so", hong.isEmpty() && loai > 100, loai + " cho dung, hong " + hong);
		double banKinh = Kho2.mot("net", "chua_ban").getAsJsonObject("so").getAsJsonObject("ban_kinh").get("den").getAsDouble();
		double nhip = Kho2.mot("net", "chua_ban").getAsJsonObject("so").getAsJsonObject("nhip").get("tu").getAsDouble();
		Kiem.dung("chua dong doi: quet khong qua 16 khoi, khong day hon 40 tick", banKinh <= 16 && nhip >= 40, banKinh + " / " + nhip);
		Kiem.dung("don dac biet khung it nhat 12 tick", NetDayLui.KHUNG >= 12 && NetChuaBan.KHUNG >= 12 && NetCapDo.KHUNG >= 12,
			NetDayLui.KHUNG + ", " + NetChuaBan.KHUNG + ", " + NetCapDo.KHUNG);
	}

	private static void canhGiu() {
		Kiem.dung("trong ban kinh thi canh", !NetCanhGiu.dangVe(false, 11.9, 12), 11.9);
		Kiem.dung("ra qua ban kinh thi ve", NetCanhGiu.dangVe(false, 12.1, 12), 12.1);
		Kiem.dung("dang ve thi di tiep du da vao ban kinh", NetCanhGiu.dangVe(true, 6, 12), 6);
		Kiem.dung("toi cho thi thoi ve", !NetCanhGiu.dangVe(true, 2, 12), 2);
		Kiem.dung("o cho, duoc yen, thieu mau thi hoi", NetCanhGiu.duocHoi(1, 10, 20, 60), "1, 10/20, 60");
		Kiem.dung("vua bi danh thi khong hoi", !NetCanhGiu.duocHoi(1, 10, 20, 59), 59);
		Kiem.dung("xa cho thi khong hoi", !NetCanhGiu.duocHoi(8, 10, 20, 600), 8);
		Kiem.dung("day mau thi khong hoi", !NetCanhGiu.duocHoi(1, 20, 20, 600), 20);
		Kiem.dung("ve chua lau thi di bo tiep", !NetCanhGiu.biKet(299, 100), 199);
		Kiem.dung("ve mai khong toi thi ve thang", NetCanhGiu.biKet(300, 100), 200);
		int[] o = NetCanhGiu.docThe(NetCanhGiu.maThe(-30000000, -64, 512));
		Kiem.dung("the cho canh doc lai dung", o != null && o[0] == -30000000 && o[1] == -64 && o[2] == 512, NetCanhGiu.maThe(-30000000, -64, 512));
		Kiem.dung("the khac hoac hong thi bo", NetCanhGiu.docThe("dq2.quai.x") == null && NetCanhGiu.docThe("dq2.canh.1.2") == null
			&& NetCanhGiu.docThe("dq2.canh.a.2.3") == null, "null");
	}

	private static void capDo() {
		Kiem.dung("cap thu dang co nhieu nhat", "tro_canh".equals(NetCapDo.chonNl(Map.of("tro_canh", 40L, "dong_an", 3L))), "tro_canh");
		Kiem.dung("het tro canh thi cap dong an", "dong_an".equals(NetCapDo.chonNl(Map.of("tro_canh", 0L, "dong_an", 3L))), "dong_an");
		String quy = NetCapDo.chonNl(Map.of("sap_rang_dong", 9L, "vat_chung", 9L));
		Kiem.dung("khong cap thu quy", quy == null, quy);
		Kiem.dung("thu cap duoc deu co trong bang", NetCapDo.NL.stream().allMatch(x -> Kho2.mot("bang", "nguyenlieu").getAsJsonObject("muc").has(x)), NetCapDo.NL);
		Kiem.dung("khong lay qua so dang co", NetCapDo.soLay(5, 2) == 2 && NetCapDo.soLay(2, 90) == 2 && NetCapDo.soLay(2, 0) == 0, "2, 2, 0");
		Kiem.dung("so am hay tui rat day khong lam tran", NetCapDo.soLay(-3, 5) == 0 && NetCapDo.soLay(5, Long.MAX_VALUE) == 5, "0, 5");
		Kiem.dung("tui rong thi khong cap", NetCapDo.chonNl(Map.of()) == null, NetCapDo.chonNl(Map.of()));
		Kiem.dung("chua rinh thi khong cap", !NetCapDo.dangRinh(100, 0, 0) && !NetCapDo.dangRinh(10, 14, 94), "0");
		Kiem.dung("rinh dung cua so", NetCapDo.dangRinh(14, 14, 94) && NetCapDo.dangRinh(94, 14, 94) && !NetCapDo.dangRinh(95, 14, 94), "14..94");
		Kiem.dung("nguoi ha quai thuong thi gap doi", NetCapDo.heSoTra(true, true) == 2, NetCapDo.heSoTra(true, true));
		Kiem.dung("quai long, quai tran, chet vi thu khac chi tra du", NetCapDo.heSoTra(true, false) == 1 && NetCapDo.heSoTra(false, true) == 1, 1);
		double[] d = NetCapDo.diemChay(3, 0, 0, 0, 8, 0);
		Kiem.dung("chay thang ra xa nguoi", Math.abs(d[0] - 11) < 1e-9 && Math.abs(d[1]) < 1e-9, d[0] + ", " + d[1]);
		for (int lech : new int[] {60, -60, 120, -120}) {
			double[] e = NetCapDo.diemChay(5, 5, 2, 1, 8, lech);
			Kiem.gan("lech " + lech + " van buoc du 8 khoi", Math.hypot(e[0] - 5, e[1] - 5), 8, 1e-9);
		}
		double[] trung = NetCapDo.diemChay(1, 1, 1, 1, 8, 0);
		Kiem.dung("trung cho nguoi van ra so huu han", Double.isFinite(trung[0]) && Double.isFinite(trung[1]), trung[0] + ", " + trung[1]);
	}

	private static JsonObject mon(UUID nguoi, String nl, int so) {
		JsonObject x = new JsonObject();
		x.addProperty("nguoi", nguoi.toString());
		x.addProperty("nl", nl);
		x.addProperty("so", so);
		return x;
	}

	private static void traMoCoi() {
		UUID chu = new UUID(1, 2), ke = new UUID(3, 4), dangGiu = new UUID(5, 6);
		List<String> nhan = new ArrayList<>();
		NetCapDo.Trao trao = (ai, nl, so) -> nhan.add(ai + " " + nl + " " + so);
		JsonObject so = new JsonObject();
		so.add(ke.toString(), mon(chu, "tro_canh", 3));
		boolean doi = NetCapDo.traMoCoi(so, Set.of(), trao);
		Kiem.dung("mo server: do con treo ve dung chu, dung so luong goc", doi && so.isEmpty() && nhan.equals(List.of(chu + " tro_canh 3")), nhan);
		doi = NetCapDo.traMoCoi(so, Set.of(), trao);
		Kiem.dung("goi lan nua khong trao them", !doi && nhan.size() == 1, nhan);
		nhan.clear();
		so.add(dangGiu.toString(), mon(chu, "dong_an", 2));
		Kiem.dung("con dang om do thi chua tra", !NetCapDo.traMoCoi(so, Set.of(dangGiu), trao) && nhan.isEmpty() && so.size() == 1, nhan);
		Kiem.dung("ha ke cap thi tra gap doi mot lan", NetCapDo.traMot(so, dangGiu.toString(), 2, trao) && nhan.equals(List.of(chu + " dong_an 4"))
			&& !NetCapDo.traMot(so, dangGiu.toString(), 2, trao) && nhan.size() == 1, nhan);
		nhan.clear();
		so.add("khong-phai-ma", mon(chu, "tro_canh", 9));
		so.add(new UUID(7, 8).toString(), new JsonObject());
		so.add(ke.toString(), mon(chu, "tro_canh", 1));
		Kiem.dung("dong hong bi bo, dong lanh van duoc tra", NetCapDo.traMoCoi(so, Set.of(), trao) && so.isEmpty() && nhan.equals(List.of(chu + " tro_canh 1")), nhan);
	}

	private static void chuaNguoi() {
		Kiem.dung("nguoi thieu mau, chua ai chua thi duoc chua", NetChuaBan.canChua(12, 20, null, 5), "12/20");
		Kiem.dung("day mau hoac da chet thi thoi", !NetChuaBan.canChua(20, 20, null, 5) && !NetChuaBan.canChua(0, 20, null, 5), "20/20, 0/20");
		Kiem.dung("vua duoc chua thi cho du 80 tick", !NetChuaBan.canChua(12, 20, 100, 179) && NetChuaBan.canChua(12, 20, 100, 180), "79, 80");
		// mười con quanh một người, con nào cũng xét mỗi 10 tick trong một phút
		int lan = 0;
		Integer luc = null;
		for (int t = 0; t < 1200; t++) for (int con = 0; con < 10; con++) {
			if ((t + con) % 10 != 0 || !NetChuaBan.canChua(1, 20, luc, t)) continue;
			luc = t;
			lan++;
		}
		Kiem.dung("nuoi ca bay cung chi hoi mot tim moi 80 tick", lan == 15 && NetChuaBan.HOI_NGUOI == 2, lan + " lan trong 1200 tick");
		Kiem.dung("khong khai nguoi thi van chi chua dong doi", new ThamSo(Kho2.mot("net", "chua_ban"), new JsonObject(), 0).nguyen("nguoi") == 0, 0);
		List<String> sai = new ArrayList<>();
		for (var e : Kho2.tatCa("quai").entrySet()) for (JsonObject n : Json2.ds(e.getValue(), "net"))
			if (n.has("so") && Json2.nguyen(n.getAsJsonObject("so"), "nguoi", 0) == 1 && !Json2.chu(e.getValue(), "loai", "").equals("hien")) sai.add(e.getKey());
		Kiem.dung("chi loai hien moi chua cho nguoi", sai.isEmpty(), sai);
	}

	private static void chuaBan() {
		Kiem.dung("chon con gan nhat", NetChuaBan.ganNhat(new double[] {30, 4, 9}, 64) == 1, 1);
		Kiem.dung("ngoai tam thi thoi", NetChuaBan.ganNhat(new double[] {65, 100}, 64) == -1, -1);
		Kiem.dung("khong ai bi thuong", NetChuaBan.ganNhat(new double[0], 64) == -1, -1);
		Kiem.dung("con dung bang tran thi van chua", NetChuaBan.ganNhat(new double[] {64}, 64) == 0, 0);
		Kiem.dung("yen thi chua duoc", !NetChuaBan.biNgat(20, 20, false), "20 -> 20");
		Kiem.dung("mat mau thi hong phep", NetChuaBan.biNgat(20, 18, false), "20 -> 18");
		Kiem.dung("trung don ma mau van tang cung hong phep", NetChuaBan.biNgat(18, 20, true), "18 -> 20, bi danh");
		for (String t : List.of("dqboss", "dqboss.linh", "dqboss.vat", "dqraid.boss", "dq2.boss", "dq2.giu.chuot", "dqmay.sach")) {
			Kiem.dung("khong chua con mang the " + t, NetChuaBan.cuaTran(List.of("dq2.quai.x", t)), t);
		}
		Kiem.dung("quai thuong va linh raid van chua", !NetChuaBan.cuaTran(List.of("dq2.quai.x", "dq2raid", "dqraid", "dqquai.hang.khoe"))
			&& !NetChuaBan.cuaTran(List.of()), "false");
		Kiem.gan("hoi theo phan mau toi da", NetChuaBan.luongHoi(100, 50, 0.05), 5, 1e-9);
		Kiem.gan("khong vuot cho thieu", NetChuaBan.luongHoi(100, 98, 0.05), 2, 1e-9);
		Kiem.gan("day mau thi khong hoi", NetChuaBan.luongHoi(100, 100, 0.05), 0, 1e-9);
	}

	private static void dayLui() {
		Kiem.gan("tam quat theo co than", NetDayLui.tam(1.4), 3.7, 1e-9);
		Kiem.dung("quay mat vao don thi khien do", NetDayLui.quayMat(1, 0, 2, 0), "cung huong");
		Kiem.dung("quay lung thi khien khong do", !NetDayLui.quayMat(-1, 0, 2, 0), "nguoc huong");
	}
}
