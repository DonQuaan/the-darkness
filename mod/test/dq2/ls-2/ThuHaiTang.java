package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.Kho2;
import dq2nen.loi.Json2;
import dq2nen.loi.ThamSo;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;

/** Sân hai tầng không được nhốt boss cao quá gầm sàn: bốc bốn mảng sàn như LsHaiTang.Cua rồi loang như bộ tìm đường của game. */
public class ThuHaiTang {
	private static final int LAN = 2000;

	/** Hộp can x can ô đi từng ô từ tâm có ra khỏi bán kính 16 không, khi bốn mảng sàn 3 x 3 đều là tường với nó. */
	private static boolean ra(int[][] san, int can) {
		Set<BlockPos> chan = new HashSet<>();
		for (int[] s : san) for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) chan.add(new BlockPos(s[0] + x, 0, s[1] + z));
		BlockPos dau = new BlockPos(-(can / 2), 0, -(can / 2));
		Set<BlockPos> da = new HashSet<>(Set.of(dau));
		ArrayDeque<BlockPos> hang = new ArrayDeque<>(da);
		while (!hang.isEmpty()) {
			BlockPos o = hang.poll();
			if (Math.max(Math.abs(o.getX()), Math.abs(o.getZ())) >= 16) return true;
			for (BlockPos n : new BlockPos[] {o.east(), o.west(), o.north(), o.south()}) {
				boolean trong = true;
				for (int x = 0; x < can && trong; x++) for (int z = 0; z < can && trong; z++) trong = !chan.contains(n.offset(x, 0, z));
				if (trong && da.add(n)) hang.add(n);
			}
		}
		return false;
	}

	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		int[][] truc = LsHaiTang.choSan(0, LsHaiTang.XA), cheo = LsHaiTang.choSan(Math.PI / 4, LsHaiTang.XA);
		Kiem.dung("san nam tren truc chi chua 5 o: than 5,60 khong lot, than 4,90 lot", !LsHaiTang.chuaLoi(truc, 5.6) && LsHaiTang.chuaLoi(truc, 4.9), Arrays.deepToString(truc));
		Kiem.dung("san nam cheo thi than 5,60 lot", LsHaiTang.chuaLoi(cheo, 5.6), Arrays.deepToString(cheo));

		int diBo = 0, nhotCu = 0;
		for (var e : Kho2.tatCa("boss").entrySet()) for (JsonObject s : Json2.ds(e.getValue(), "luat_san")) {
			if (!"hai_tang".equals(Json2.chu(s, "ma", ""))) continue;
			LoaiBoss l = DlNap.dung(e.getValue());
			int caoSan = new ThamSo(Kho2.mot("luatsan", "hai_tang"), s.has("so") ? s.getAsJsonObject("so") : new JsonObject(), 0).nguyen("cao");
			double rong = l.kieu == LoaiBoss.Kieu.BAY ? 0 : l.than.getDimensions().width() * l.co, cao = l.than.getDimensions().height() * l.co;
			boolean vuongSan = l.kieu != LoaiBoss.Kieu.BAY && LsCotSup.loiDi(cao) > caoSan - 1; // không chui qua gầm sàn được
			RandomSource moi = RandomSource.create(7), cu = RandomSource.create(7), mot = RandomSource.create(7);
			int nhot = 0, truoc = 0, khacCu = 0;
			for (int i = 0; i < LAN; i++) {
				int[][] sau = LsHaiTang.chonSan(moi, LsHaiTang.XA, caoSan, rong, cao);
				if (vuongSan && !ra(sau, LsCotSup.loiDi(rong))) nhot++;
				if (vuongSan && !ra(LsHaiTang.choSan(cu.nextDouble() * Math.PI * 2, LsHaiTang.XA), LsCotSup.loiDi(rong))) truoc++;
				if (!vuongSan && !Arrays.deepEquals(sau, LsHaiTang.choSan(mot.nextDouble() * Math.PI * 2, LsHaiTang.XA))) khacCu++;
			}
			String thay = String.format("rong %.2f cao %.2f, gam san %d; goc boc mot lan nhot %d/%d, sau nhot %d/%d", rong, cao, caoSan - 1, truoc, LAN, nhot, LAN);
			if (l.kieu != LoaiBoss.Kieu.BAY) diBo++;
			if (truoc > 0) nhotCu++;
			if (vuongSan) Kiem.dung("hai_tang khong nhot " + e.getKey(), nhot == 0, thay);
			else Kiem.dung("hai_tang giu nguyen goc boc cho " + e.getKey() + " (bay hoac chui lot gam san)", khacCu == 0, thay);
		}
		Kiem.dung("da xet moi boss di bo co san hai tang, co con bi nhot khi chi boc mot lan", diBo >= 18 && nhotCu >= 1, diBo + " boss di bo, " + nhotCu + " con tung bi nhot");
		Kiem.xong();
	}
}
