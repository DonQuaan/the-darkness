package dq2nen;

import chung.Kiem;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.ToIntFunction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.LightBlock;

/** Các lỗi đã xác nhận của lớp nền, phần thử được ngoài game. Nằm trong gói dq2nen để gọi được hàm package-private. */
public class ThuNen3 {
	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		don();
		so();
		qua();
		khoiTam();
		coChe();
		Kiem.xong();
	}

	/** Máu mất thật: đo trước và sau đòn, khớp theo thực thể. */
	private static void don() {
		Object nguoi = "nguoi", quai = "quai";
		List<Nhip2.Truoc> ds = new ArrayList<>(List.of(new Nhip2.Truoc(nguoi, 20), new Nhip2.Truoc(quai, 50), new Nhip2.Truoc(quai, 40)));
		Kiem.dung("lay muc tren cung cua dung thuc the", Nhip2.layTruoc(ds, quai) == 40 && ds.size() == 2, ds);
		Kiem.dung("bo ca muc bi huy nam tren", Nhip2.layTruoc(ds, nguoi) == 20 && ds.isEmpty(), ds);
		Kiem.dung("khong co muc thi NaN", Float.isNaN(Nhip2.layTruoc(ds, nguoi)), "");
		Kiem.dung("mac giap: 20 truoc giap, mat 3", Nhip2.mat(20, 17, 20) == 3, Nhip2.mat(20, 17, 20));
		Kiem.dung("do tron bang khien thi mat 0", Nhip2.mat(20, 20, 0) == 0, "");
		Kiem.dung("vat to cuu: mat het phan dang co", Nhip2.mat(4, 9, 30) == 4, Nhip2.mat(4, 9, 30));
		Kiem.dung("khong do duoc thi lay so truoc giap", Nhip2.mat(Float.NaN, 9, 7) == 7, "");
		int[] dem = {0};
		LopDon.phat(List.of((d, st) -> { throw new IllegalStateException("thu"); }, (d, st) -> dem[0]++), null, 5);
		Kiem.dung("nguoi nghe hong khong can nguoi nghe sau", dem[0] == 1, dem[0]);
	}

	private static void so() throws Exception {
		Path d = Files.createTempDirectory("sotg");
		Files.writeString(d.resolve("a_hong.json"), "{hong");
		Files.writeString(d.resolve("a_hong.json.hong"), "ban giu tu truoc");
		Files.writeString(d.resolve("m_ket.json"), "[1");
		Files.writeString(d.resolve("z_tot.json"), "{\"x\":1}");
		try (var khoa = new RandomAccessFile(d.resolve("m_ket.json").toFile(), "rw")) { // trên Windows tệp đang mở thì không đổi tên được
			SoTG.mo(d);
		}
		Kiem.dung("mot tep hong khong lam mat cac so sau", SoTG.so("z_tot").has("x"), SoTG.so("z_tot"));
		Kiem.dung("ban giu lan truoc con nguyen", Files.readString(d.resolve("a_hong.json.hong")).equals("ban giu tu truoc"), "");
		try (var ds = Files.list(d)) {
			Kiem.dung("tep hong duoc cat voi ten moi", ds.anyMatch(x -> x.getFileName().toString().startsWith("a_hong.json.hong-")), "");
		}
		boolean ket = Files.exists(d.resolve("m_ket.json"));
		for (String ma : List.of("a_hong", "m_ket", "z_tot")) {
			SoTG.so(ma).addProperty("y", 2);
			SoTG.ghi(ma);
		}
		SoTG.xaNgay("z_tot");
		Kiem.dung("xa rieng mot so", Files.readString(d.resolve("z_tot.json")).equals("{\"x\":1,\"y\":2}") && !Files.exists(d.resolve("a_hong.json")), "");
		SoTG.xa();
		Kiem.dung("so moi thay so hong", Files.readString(d.resolve("a_hong.json")).equals("{\"y\":2}"), "");
		Kiem.dung("tep khong cat di duoc thi khong bi ghi de", !ket || Files.readString(d.resolve("m_ket.json")).equals("[1"), "ket=" + ket);
		var f = dqchung.NenChung.diaXong();
		Kiem.dung("hang doi dia can thi bao xong", f.isDone(), f);
		try (var ds = Files.list(d)) {
			for (Path x : ds.toList()) Files.delete(x);
		}
		Files.delete(d);
	}

	private static final class DauThu implements Qua2.Dau {
		final Set<String> co = new HashSet<>();

		@Override
		public boolean co(String id) { return co.contains(id); }

		@Override
		public void ghi(String id) { co.add(id); }

		@Override
		public void bo(String id) { co.remove(id); }
	}

	private static void qua() {
		Kiem.dung("du cho thi trao het", Qua2.phan(2, 64, 100) == 100, Qua2.phan(2, 64, 100));
		Kiem.dung("thieu cho thi doi", Qua2.phan(1, 64, 100) == 0, Qua2.phan(1, 64, 100));
		Kiem.dung("nhieu hon ca tui thi trao tung phan", Qua2.phan(3, 1, 40) == 3 && Qua2.phan(0, 1, 40) == 0, Qua2.phan(3, 1, 40));
		String goc = "[{\"id\":\"a1\",\"ma\":\"tot\",\"so\":1},{\"id\":\"b2\",\"ma\":\"nem\",\"so\":1},5,{\"ma\":\"cu_khong_id\",\"so\":10},{\"id\":\"d4\",\"ma\":\"day\",\"so\":1}]";
		JsonArray no = JsonParser.parseString(goc).getAsJsonArray();
		DauThu dau = new DauThu();
		List<String> trao = new ArrayList<>();
		ToIntFunction<JsonObject> tay = o -> {
			String ma = o.get("ma").getAsString();
			if (ma.equals("nem")) throw new IllegalArgumentException("ma sai dang");
			if (ma.equals("day")) return 0;
			trao.add(ma);
			return ma.equals("cu_khong_id") ? Math.min(6, o.get("so").getAsInt()) : 1;
		};
		Kiem.dung("mot muc loi khong can muc khac", Qua2.traSo(no, dau, tay) && trao.equals(List.of("tot", "cu_khong_id", "cu_khong_id")), trao);
		int truoc = trao.size();
		Kiem.dung("da tra thi luot sau khong trao lai", !Qua2.traSo(no, dau, tay) && trao.size() == truoc, trao);
		// server chết: bản trên đĩa của sổ còn nợ, tệp người chơi đã có dấu
		String dia = no.toString();
		Qua2.boDaTra(no, dau);
		Kiem.dung("luu xong: con muc loi, muc la va muc het cho; het dau", no.size() == 3 && dau.co.isEmpty(), no);
		JsonArray lai = JsonParser.parseString(dia).getAsJsonArray();
		dau.co.add("a1");
		int n = trao.size();
		Qua2.traSo(lai, dau, o -> o.get("ma").getAsString().equals("tot") ? 1 / 0 : 0);
		Kiem.dung("mo lai sau khi sap: co dau thi bo no, khong trao lai", trao.size() == n && lai.toString().indexOf("\"a1\"") < 0 && !dau.co.contains("a1"), lai);
	}

	private static void khoiTam() {
		var trong = Blocks.AIR.defaultBlockState();
		var rao = Blocks.SPRUCE_FENCE.defaultBlockState();
		Kiem.dung("hang rao doi huong noi van tra", KhoiTam.traVe(rao.setValue(FenceBlock.NORTH, true), rao, trong) == trong, "");
		var den = Blocks.LIGHT.defaultBlockState();
		var ve = KhoiTam.traVe(den.setValue(LightBlock.WATERLOGGED, true), den, trong);
		Kiem.dung("den bi ngap nuoc thi tra thanh nuoc", ve != null && ve.is(Blocks.WATER), ve);
		Kiem.dung("nguoi choi dat khoi khac thi de nguyen", KhoiTam.traVe(Blocks.STONE.defaultBlockState(), rao, trong) == null, "");
		Kiem.dung("chua toi han", !KhoiTam.toiLuot(99, 100, () -> true), "");
		Kiem.dung("toi han ma chunk ngu thi doi", !KhoiTam.toiLuot(200, 100, () -> false) && KhoiTam.toiLuot(200, 100, () -> true), "");
		Kiem.dung("doi qua lau thi nap len tra", KhoiTam.toiLuot(6100, 100, () -> false), "");
		UUID t = UUID.randomUUID();
		Kiem.dung("doc duoc tran trong the quai", t.equals(SuatQuai.tranCua(Set.of("dq2.quai.x", "dq2.suat." + t))) && SuatQuai.tranCua(Set.of("dq2.suat.la", "k")) == null, t);
	}

	private static void coChe() {
		dqchung.CongTac.khai(List.of("cc", "cc.thu_nen_ba", "cc.thu_nen_bon"));
		dqchung.CongTac.dat("cc", true);
		dqchung.CongTac.dat("cc.thu_nen_ba", true);
		dqchung.CongTac.dat("cc.thu_nen_bon", true);
		KhungCoChe k = new KhungCoChe("thu_nen_ba", new JsonObject());
		Kiem.dung("co che dang bat", k.bat(), "");
		Kiem.nem("mo nem loi thi bao ra", () -> k.mo(x -> { throw new IllegalStateException("giua chung"); }));
		Kiem.dung("hong luc mo thi cac moc da gan cung im", !k.bat(), "");
		KhungCoChe b = new KhungCoChe("thu_nen_bon", new JsonObject());
		for (int i = 0; i < 4; i++) b.heDon(d -> { throw new IllegalStateException("lop hong"); }, null);
		Kiem.dung("lop don loi 4 lan con chay", b.bat() && b.heDon(d -> 1.2, null) == 1.2, "");
		double v = b.heDon(d -> { throw new IllegalStateException("lop hong"); }, null);
		Kiem.dung("lop don loi lan 5 thi ngat", v == 1 && !b.bat() && b.heDon(d -> 1.2, null) == 1, v);
	}
}
