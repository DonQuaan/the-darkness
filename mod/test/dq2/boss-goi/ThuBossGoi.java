package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.Kho2;
import dq2nen.loi.Json2;
import dq2raid.MoRaid;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Ai đủ công, chia thưởng, lần đầu, đếm vắng; và soát mục thưởng của mọi tệp boss thật. */
public class ThuBossGoi {
	public static void main(String[] a) {
		Kiem.moKho();
		duCong();
		coMat();
		chia();
		linhTinh();
		maRaid();
		duLieu();
		Kiem.xong();
	}

	private static void duCong() {
		UUID nang = UUID.randomUUID(), dung = UUID.randomUUID(), nhe = UUID.randomUUID(), o = UUID.randomUUID(), ghe = UUID.randomUUID();
		Map<UUID, Float> gop = Map.of(nang, 400f, dung, 35f, nhe, 34f);
		Set<UUID> ra = DlGoi.duCong(gop, 700, Map.of(o, 50, ghe, 49, nhe, 10), 100);
		Kiem.dung("gây từ 5 % máu là đủ, đúng 5 % cũng đủ", ra.contains(nang) && ra.contains(dung), ra.size());
		Kiem.dung("dưới 5 % và ít có mặt thì không", !ra.contains(nhe), ra.contains(nhe));
		Kiem.dung("có mặt đúng nửa trận là đủ dù không đánh", ra.contains(o) && !ra.contains(ghe), ra.size());
		Kiem.dung("có mặt đủ bù cho đánh ít", DlGoi.duCong(Map.of(nhe, 1f), 700, Map.of(nhe, 3), 5).contains(nhe), "");
		Kiem.dung("nửa của số lẻ làm tròn lên", DlGoi.duCong(Map.of(), 700, Map.of(o, 2), 5).isEmpty(), "2/5");
		Kiem.dung("chưa đếm lượt nào thì chỉ xét sát thương", DlGoi.duCong(Map.of(), 700, Map.of(o, 1), 0).isEmpty(), "");
		Kiem.dung("máu tối đa hỏng thì không ai được tính theo sát thương", DlGoi.duCong(gop, 0, Map.of(), 10).isEmpty(), "");
		Kiem.dung("không ai góp thì rỗng", DlGoi.duCong(Map.of(), 700, Map.of(), 10).isEmpty(), "");
	}

	private static void coMat() {
		UUID a = UUID.randomUUID(), b = UUID.randomUUID();
		DlGoi.CoMat c = new DlGoi.CoMat();
		for (int i = 0; i < 4; i++) c.them(List.of(a), 0);
		c.them(List.of(), 0);
		c.them(List.of(a, b), 50);
		Kiem.dung("sân trống không tính lượt, mỗi người một số riêng", c.luot == 5 && c.lan.get(a) == 5 && c.lan.get(b) == 1, c.luot + " " + c.lan.values());
		c.them(List.of(b), 80);
		Kiem.dung("góp sức tăng thì đếm tiếp", c.luot == 6 && c.lan.get(a) == 5, c.luot);
		c.them(List.of(), 0);
		Kiem.dung("boss hồi đầy, sổ góp sức bị xoá thì quên người của lượt cũ", c.luot == 0 && c.lan.isEmpty(), c.luot);
		c.them(List.of(b), 0);
		c.them(List.of(b), 10);
		Kiem.dung("người vào trận mới được tính theo trận mới", DlGoi.duCong(Map.of(), 700, c.lan, c.luot).equals(Set.of(b)), c.lan.values());
		DlGoi.CoMat sau = new DlGoi.CoMat();
		sau.them(List.of(a), 500);
		sau.them(List.of(b), 20);
		Kiem.dung("trận mới bị đánh ngay trước lượt xem vẫn nhận ra", !sau.lan.containsKey(a) && sau.luot == 1, sau.lan.values());
	}

	private static void chia() {
		Map<String, Double> t = Map.of("than_hon", 4.0, "tro_canh", 40.0);
		Map<String, Long> thuong = DlThuong.chia(t, 1, false, () -> 0.99);
		Kiem.dung("hệ số 1 giữ nguyên, lần sau không có Vật Chứng", thuong.equals(Map.of("than_hon", 4L, "tro_canh", 40L)), thuong);
		Map<String, Long> dau = DlThuong.chia(t, 1, true, () -> 0.99);
		Kiem.dung("lần đầu thêm đúng 1 Vật Chứng", dau.get("vat_chung") == 1 && dau.size() == 3, dau);
		Map<String, Long> gap = DlThuong.chia(t, 3, true, () -> 0.99);
		Kiem.dung("hệ số nhân nguyên liệu, không nhân Vật Chứng", gap.get("tro_canh") == 120 && gap.get("vat_chung") == 1, gap);
		Kiem.dung("phần lẻ trúng khi rút nhỏ", DlThuong.chia(Map.of("than_hon", 1.0), 1.5, false, () -> 0.2).get("than_hon") == 2, "1,5");
		Kiem.dung("phần lẻ trượt khi rút lớn", DlThuong.chia(Map.of("than_hon", 1.0), 1.5, false, () -> 0.7).get("than_hon") == 1, "1,5");
		JsonObject tep = JsonParser.parseString("{\"thuong\":{\"tro_canh\":3,\"than_hon\":2}}").getAsJsonObject();
		Map<String, Long> raidDau = DlThuong.chia(DlThuong.thuongCua(tep, false), 3, true, () -> 0);
		Kiem.dung("trận không quà, lần hạ đầu: đúng 1 Vật Chứng, không thứ gì khác", raidDau.equals(Map.of("vat_chung", 1L)), raidDau);
		Kiem.dung("trận không quà, lần sau: không có gì", DlThuong.chia(DlThuong.thuongCua(tep, false), 3, false, () -> 0).isEmpty(), "");
		Kiem.dung("trận có quà giữ nguyên mục thưởng", DlThuong.thuongCua(tep, true).equals(Map.of("tro_canh", 3.0, "than_hon", 2.0)), DlThuong.thuongCua(tep, true));
		Kiem.dung("làm tròn về 0 thì bỏ mục", DlThuong.chia(Map.of("than_hon", 1.0), 0.5, false, () -> 0.9).isEmpty(), "0,5");
	}

	private static void linhTinh() {
		Kiem.dung("hạng thành đuôi khoá", DlThuong.hang("S").equals("s") && DlThuong.hang("A").equals("a") && DlThuong.hang("B").equals("b"), "");
		Kiem.dung("hạng lạ hoặc thiếu tính là b", DlThuong.hang("Z").equals("b") && DlThuong.hang(null).equals("b") && DlThuong.hang("").equals("b"), "");
		JsonObject sai = JsonParser.parseString("{\"thuong\":{\"tro_canh\":3,\"than_hon\":0,\"dong_an\":\"x\",\"trang_su\":-2}}").getAsJsonObject();
		Kiem.dung("mục thưởng sai bị bỏ, mục đúng giữ", DlThuong.docThuong(sai).equals(Map.of("tro_canh", 3.0)), DlThuong.docThuong(sai));
		Kiem.dung("tệp không có thưởng thì rỗng", DlThuong.docThuong(new JsonObject()).isEmpty(), "");
		Kiem.dung("sân vắng thì cộng dồn, có người thì về 0", DlGoi.vang(DlGoi.vang(0, false, 10), false, 10) == 20 && DlGoi.vang(500, true, 10) == 0, "");
		Kiem.dung("hệ số hỏng coi là 1", DlGoi.he(0) == 1 && DlGoi.he(-2) == 1 && DlGoi.he(Double.NaN) == 1 && DlGoi.he(Double.POSITIVE_INFINITY) == 1 && DlGoi.he(0.5) == 0.5, "");
	}

	private static MoRaid.Tran raid(UUID id) {
		return (MoRaid.Tran) Proxy.newProxyInstance(ThuBossGoi.class.getClassLoader(), new Class<?>[] {MoRaid.Tran.class}, (o, h, x) -> {
			if (h.getName().equals("id")) return id;
			throw new UnsupportedOperationException(h.getName());
		});
	}

	private static void maRaid() {
		UUID a = UUID.randomUUID(), thuLua = UUID.randomUUID();
		MoRaid.Nghe n = new DlGoi.NgheRaid();
		Kiem.dung("chưa có raid thì không mã nào là trùm của raid", !DlGoi.cuaRaid(a) && !DlGoi.cuaRaid(null), "");
		n.batDau(raid(a));
		Kiem.dung("có raid: chỉ đúng mã của nó, mã riêng của thử lửa hay cơ chế thì không", DlGoi.cuaRaid(a) && !DlGoi.cuaRaid(thuLua) && !DlGoi.cuaRaid(null), "");
		n.don(raid(thuLua));
		Kiem.dung("trận khác dọn thì raid đang chạy vẫn giữ mã", DlGoi.cuaRaid(a), "");
		n.don(raid(a));
		Kiem.dung("raid dọn xong thì mã cũ hết hiệu lực", !DlGoi.cuaRaid(a), "");
	}

	private static void duLieu() {
		Map<String, JsonObject> tep = Kho2.tatCa("boss");
		Set<String> nguyenLieu = Kho2.mot("bang", "nguyenlieu").getAsJsonObject("muc").keySet();
		List<String> sai = new ArrayList<>();
		tep.forEach((ma, o) -> {
			Map<String, Double> t = DlThuong.docThuong(o);
			int khai = o.get("thuong") instanceof JsonObject x ? x.size() : 0;
			if (t.isEmpty() || t.size() != khai || !nguyenLieu.containsAll(t.keySet())) sai.add(ma + " thuong");
			if (!List.of("B", "A", "S").contains(Json2.chu(o, "hang", ""))) sai.add(ma + " hang");
			// khoá hồ sơ các hệ khác đọc cắt ở 42 ký tự: mã ngắn hơn thì hai cách viết khoá trùng nhau
			if (ma.length() > 42) sai.add(ma + " dai");
		});
		Kiem.dung("mọi tệp boss có thưởng bằng nguyên liệu có thật và hạng B, A, S", !tep.isEmpty() && sai.isEmpty(), tep.size() + " " + sai);
	}
}
