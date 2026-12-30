package dq2quai;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.He;
import dq2nen.Kho2;
import dq2nen.KhoiTam;
import dq2nen.loi.ThamSo;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Bốn nết để lại vũng, độn thổ, dựng tường, giáp trước: lớp dựng được, số trong tệp, và mọi phép tính không cần game. */
public class ThuNet2 {
	/** Thế giới giả: chỉ nhớ khối đã đặt, không có thực thể nào. */
	private static class TheGioi extends ServerLevel {
		private Map<BlockPos, BlockState> khoi;

		private TheGioi() {
			super(null, null, null, null, null, null, null, false);
		}

		@Override public ResourceKey<Level> dimension() { return Level.OVERWORLD; }
		@Override public boolean isLoaded(BlockPos o) { return true; }
		@Override public BlockState getBlockState(BlockPos o) { return khoi.getOrDefault(o, Blocks.AIR.defaultBlockState()); }
		@Override public boolean setBlock(BlockPos o, BlockState s, int co, int sau) {
			khoi.put(o.immutable(), s);
			return true;
		}
		@Override public <T extends Entity> List<T> getEntitiesOfClass(Class<T> lop, AABB hop, Predicate<? super T> loc) { return List.of(); }
	}

	private static class Than extends Zombie {
		private Than() {
			super((Level) null);
		}

		@Override public UUID getUUID() { return new UUID(9, 9); }
	}

	@SuppressWarnings("unchecked")
	private static <T> T rong(Class<T> lop) throws Exception {
		Field f = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
		f.setAccessible(true);
		return (T) ((sun.misc.Unsafe) f.get(null)).allocateInstance(lop);
	}

	/** Tường thật qua KhoiTam: người chơi đào ô nào ô ấy về như cũ, ô khác còn đứng, con quái chết thì đổ hết. */
	private static void daoTuong() throws Exception {
		TheGioi w = rong(TheGioi.class);
		w.khoi = new HashMap<>();
		Than m = rong(Than.class);
		BlockPos a = new BlockPos(3, 64, 5), b = a.east();
		w.khoi.put(a, Blocks.SHORT_GRASS.defaultBlockState());
		NetDungTuong.dung(w, m, He.cua("trieu"), List.of(a, b), 100);
		boolean moc = true;
		for (BlockPos o : List.of(a, a.above(), b, b.above())) moc &= KhoiTam.la(w, o) && w.getBlockState(o).is(Blocks.PRISMARINE);
		Kiem.dung("tường mọc đủ hai cột cao hai khối", moc, w.khoi);
		Method dao = KhoiTam.class.getDeclaredMethod("dao", ServerLevel.class, BlockPos.class);
		dao.setAccessible(true);
		Kiem.dung("người chơi đào thì lần đào bị chặn (không rơi món) mà ô về như cũ", (boolean) dao.invoke(null, w, a) && !KhoiTam.la(w, a) && w.getBlockState(a).is(Blocks.SHORT_GRASS), w.getBlockState(a));
		Kiem.dung("ô khác của tường vẫn đứng", KhoiTam.la(w, a.above()) && KhoiTam.la(w, b), "");
		KhoiTam.go(m.getUUID());
		Kiem.dung("con dựng tường chết thì tường đổ hết", !KhoiTam.la(w, a.above()) && w.getBlockState(b).isAir() && w.getBlockState(b.above()).isAir() && w.getBlockState(a).is(Blocks.SHORT_GRASS), w.khoi);
	}

	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		Kiem.moKho();
		lop();
		giapTruoc();
		vung();
		donTho();
		tuong();
		daoTuong();
		Kiem.xong();
	}

	private static ThamSo so(String ma) {
		return new ThamSo(Kho2.mot("net", ma), new JsonObject(), 0);
	}

	private static void lop() {
		String[][] can = {
			{"de_vung", "NetDeVung", "ban_kinh st lau"}, {"don_tho", "NetDonTho", "nhip tam"},
			{"dung_tuong", "NetDungTuong", "dai lau nhip"}, {"giap_truoc", "NetGiapTruoc", "chiu goc"}};
		for (String[] x : can) {
			Net n = SoQuai.net(x[0]);
			Kiem.dung(x[0] + " dựng được đúng lớp", n != null && n.getClass().getSimpleName().equals(x[1]), n);
			ThamSo p = so(x[0]);
			Kiem.dung(x[0] + " có đủ tham số mã đọc", Arrays.stream(x[2].split(" ")).allMatch(p::co), x[2]);
		}
		List<String> hong = new ArrayList<>();
		int con = 0;
		for (String ma : Kho2.tatCa("quai").keySet()) {
			SoQuai.Loai l = SoQuai.loai(ma);
			if (l == null) hong.add(ma);
			else if (l.net().stream().anyMatch(n -> Set.of("de_vung", "don_tho", "dung_tuong", "giap_truoc").contains(n.ma()))) con++;
		}
		Kiem.dung("mọi loài dùng bốn nết này đọc được tham số", hong.isEmpty() && con > 100, con + " loài, hỏng " + hong);
	}

	private static void giapTruoc() {
		Kiem.dung("thân quay hướng 0 thì đòn từ +Z là trước mặt", NetGiapTruoc.phiaTruoc(0, 0, 3, 70), "");
		Kiem.dung("đòn sau lưng không bị giảm", !NetGiapTruoc.phiaTruoc(0, 0, -3, 70), "");
		Kiem.dung("mảng rộng 70 độ: lệch 34 độ còn trong giáp, 36 độ thì lọt", tu(0, 34, 70) && !tu(0, 36, 70) && tu(0, -34, 70) && !tu(0, -36, 70), "");
		Kiem.dung("quay hướng 90 là nhìn về -X", NetGiapTruoc.phiaTruoc(90, -2, 0, 70) && !NetGiapTruoc.phiaTruoc(90, 2, 0, 70), "");
		Kiem.dung("góc quay quá một vòng vẫn đúng", NetGiapTruoc.phiaTruoc(-270, -2, 0, 45) && NetGiapTruoc.phiaTruoc(720, 0, 2, 45), "");
		Kiem.dung("giáp rộng nhất (90 độ) che tới mép 45 độ, ngang hông là chỗ mềm", tu(0, 45, 90) && !tu(0, 46, 90) && !tu(0, 90, 90) && !tu(0, -90, 90), "");
		Kiem.dung("khiên của người chơi vẫn đỡ trọn nửa vòng trước mặt", tu(0, 89, 180) && tu(0, -89, 180) && !tu(0, 91, 180), "");
		List<String> cung = new ArrayList<>();
		for (String ma : Kho2.tatCa("quai").keySet()) for (SoQuai.DatNet n : SoQuai.loai(ma).net()) if (n.ma().equals("giap_truoc") && (tu(0, 90, n.p().so("goc")) || !tu(0, 0, n.p().so("goc")))) cung.add(ma);
		Kiem.dung("mọi loài mang giáp trước đều cứng mặt, mềm hông", cung.isEmpty(), cung);
		Kiem.dung("thẳng trên đỉnh đầu không tính là trước mặt", !NetGiapTruoc.phiaTruoc(0, 0, 0, 90), "");
		ThamSo p = so("giap_truoc");
		Kiem.dung("giáp mặc định giảm đòn và chừa chỗ đánh", p.so("chiu") < 1 && p.so("goc") <= 90, p.so("chiu") + " / " + p.so("goc"));
	}

	/** Người đứng lệch "do" độ so với hướng mặt có bị giáp đỡ không. */
	private static boolean tu(float yaw, double doLech, double goc) {
		double r = Math.toRadians(yaw + doLech);
		return NetGiapTruoc.phiaTruoc(yaw, -Math.sin(r) * 3, Math.cos(r) * 3, goc);
	}

	private static void vung() {
		int[] nho = new int[4];
		Kiem.dung("lần đầu rớt vũng ngay", NetDeVung.nenDe(nho, 100, 0, 0), "");
		Kiem.dung("chưa hết hồi thì dù đi xa cũng chưa rớt", !NetDeVung.nenDe(nho, 110, 9, 9), "");
		Kiem.dung("hết hồi mà đứng quanh chỗ cũ thì không chồng vũng", !NetDeVung.nenDe(nho, 130, 0, 0) && !NetDeVung.nenDe(nho, 140, 1, 1), "");
		Kiem.dung("hết hồi và đi đủ xa thì rớt tiếp", NetDeVung.nenDe(nho, 150, 2, 0) && nho[0] == 150 + NetDeVung.HOI, Arrays.toString(nho));
		Kiem.dung("trong mép là dính, ngoài mép là thoát", NetDeVung.trongVung(2, 0, 0, 2) && !NetDeVung.trongVung(1.5, 0, 1.5, 2), "");
		Kiem.dung("nhảy quá một khối hoặc đứng tầng khác thì thoát", !NetDeVung.trongVung(0, 1.1, 0, 2) && !NetDeVung.trongVung(0, -1.2, 0, 2) && NetDeVung.trongVung(0, 0.4, 0, 2), "");
		Kiem.dung("vũng báo ít nhất 12 tick rồi mới đau", NetDeVung.CHO_DAU >= 12, NetDeVung.CHO_DAU);
		ThamSo p = so("de_vung");
		boolean dau = true;
		for (int lau = 40; lau <= 120; lau++) dau &= NetDeVung.soNhip(lau) * NetDeVung.NHIP_VUNG >= NetDeVung.CHO_DAU;
		Kiem.dung("vũng nào cũng sống đủ để tới lúc đau", dau && NetDeVung.soNhip(p.nguyen("lau")) == 8, NetDeVung.soNhip(p.nguyen("lau")));
	}

	private static void donTho() {
		int[] nho = new int[4];
		Kiem.dung("mới gặp thì chưa ra chiêu", !NetDonTho.toiLuot(nho, 100, 40) && nho[0] == 140, nho[0]);
		Kiem.dung("chưa tới mốc thì chờ, tới mốc thì ra", !NetDonTho.toiLuot(nho, 130, 40) && NetDonTho.toiLuot(nho, 140, 40), "");
		int[] dau = new int[4];
		NetDonTho.toiLuot(dau, 0, 0);
		Kiem.dung("mốc đặt lúc mở server không bị nhầm là chưa đặt", dau[0] == 1 && NetDonTho.toiLuot(dau, 10, 0), dau[0]);
		double[][] q = NetDonTho.quanhNguoi(0, 2);
		Set<String> khac = new HashSet<>();
		boolean deu = true;
		for (double[] d : q) {
			khac.add(Math.round(d[0] * 100) + "," + Math.round(d[1] * 100));
			deu &= Math.abs(Math.hypot(d[0], d[1]) - 2) < 1e-9;
		}
		Kiem.dung("tám chỗ khác nhau, cách người đúng tầm", q.length == 8 && khac.size() == 8 && deu, khac.size());
		Kiem.dung("người nhìn +Z thì thử sau lưng trước, trước mặt sau cùng", Math.abs(q[0][1] + 2) < 1e-9 && Math.abs(q[7][1] - 2) < 1e-9, q[0][1] + " .. " + q[7][1]);
		// tầm cắn của thây ma là ô vuông nửa cạnh 1,43; thú phá (rộng 1,95) khoảng 2,1: chỗ trồi phải ở ngoài, kể cả khi người nhìn chéo
		boolean ngoai = true;
		for (int yaw = -360; yaw <= 360; yaw += 5) {
			for (double[] d : NetDonTho.quanhNguoi(yaw, NetDonTho.xaTroi(0.6))) ngoai &= Math.max(Math.abs(d[0]), Math.abs(d[1])) > 1.43;
			for (double[] d : NetDonTho.quanhNguoi(yaw, NetDonTho.xaTroi(1.95))) ngoai &= Math.max(Math.abs(d[0]), Math.abs(d[1])) > 2.1;
		}
		Kiem.dung("trồi lên chưa cắn được ngay, mà người vẫn với tới", ngoai && NetDonTho.xaTroi(0.6) <= 3, NetDonTho.xaTroi(0.6) + " / " + NetDonTho.xaTroi(1.95));
		Kiem.dung("bị đẩy nhẹ vẫn chui tiếp, lao đi xa thì thôi", !NetDonTho.biKeo(0, 0) && !NetDonTho.biKeo(1.5, -1.5) && NetDonTho.biKeo(-3, 0) && NetDonTho.biKeo(2, 2), "");
		int troi = NetDonTho.NHIP_BUOC * NetDonTho.SO_BUOC;
		Kiem.dung("báo ít nhất 12 tick trước khi trồi, trồi xong còn đứng ít nhất 12 tick", troi >= 12 && NetDonTho.KHUNG - troi >= 12, troi + " / " + NetDonTho.KHUNG);
		Kiem.dung("hồi ngắn nhất vẫn dài hơn cả màn chui", so("don_tho").nguyen("nhip") > NetDonTho.KHUNG && NetDonTho.KHUNG < 140, "");
	}

	private static void tuong() {
		// người ở phía đông con quái: tường dựng phía đông người, chạy theo trục bắc nam
		Map<UUID, Integer> hen = new HashMap<>();
		UUID mot = new UUID(1, 1), hai = new UUID(2, 2);
		boolean nhac = NetDungTuong.toiNhac(hen, mot, 1000), lai = NetDungTuong.toiNhac(hen, mot, 1000 + NetDungTuong.CACH_NHAC - 1);
		Kiem.dung("dung tuong nhac moi nguoi mot dong, dong sau phai cach mot luc", nhac && !lai && NetDungTuong.toiNhac(hen, hai, 1001)
			&& NetDungTuong.toiNhac(hen, mot, 1000 + NetDungTuong.CACH_NHAC), NetDungTuong.CACH_NHAC);
		int[][] o = NetDungTuong.chanTuong(10.5, 0.5, 4.5, 0.5, 3, 2.5);
		Kiem.dung("tường sau lưng người, ngang đường lùi", o.length == 3 && Arrays.stream(o).allMatch(x -> x[0] == 13) && o[0][1] == -1 && o[2][1] == 1, Arrays.deepToString(o));
		int[][] b = NetDungTuong.chanTuong(-3.5, -7.5, -3.5, -2.5, 5, 2.5);
		Kiem.dung("người ở phía bắc thì tường ngang trục đông tây, toạ độ âm vẫn đúng ô", Arrays.stream(b).allMatch(x -> x[1] == -10) && b[0][0] == -6 && b[4][0] == -2, Arrays.deepToString(b));
		boolean lien = true, xa = true;
		for (int g = 0; g < 360; g += 7) {
			double r = Math.toRadians(g), mx = -Math.cos(r) * 7, mz = -Math.sin(r) * 7;
			for (int dai = 2; dai <= 5; dai++) {
				int[][] t = NetDungTuong.chanTuong(0.5, 0.5, mx + 0.5, mz + 0.5, dai, NetDungTuong.SAU_LUNG);
				for (int i = 1; i < t.length; i++) lien &= Math.abs(t[i][0] - t[i - 1][0]) + Math.abs(t[i][1] - t[i - 1][1]) == 1;
				for (int[] x : t) xa &= x[0] != 0 || x[1] != 0;
				xa &= t.length == dai;
			}
		}
		Kiem.dung("hướng nào tường cũng liền ô, đủ dài, không đè lên người", lien && xa, "");
		Kiem.dung("vệt báo ít nhất 12 tick trước khi tường mọc", NetDungTuong.NHIP_BAO * NetDungTuong.SO_BAO >= 12, NetDungTuong.NHIP_BAO * NetDungTuong.SO_BAO);
	}
}
