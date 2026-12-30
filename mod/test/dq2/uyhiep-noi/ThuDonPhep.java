package dq2uyhiep;

import chung.Kiem;
import com.google.gson.JsonParser;
import dq2nen.Kho2;
import dq2nen.loi.LuatDon;
import java.io.InputStreamReader;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderOwner;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;

/** Cởi đồ không bao giờ có lợi, kể cả trước đòn giáp không đỡ được: chạy trọn chuỗi giáp, Bảo Vệ, bậc, Uy Hiếp, trần đòn như trong game. */
public class ThuDonPhep {
	private static final double[] MAU = {20, 26, 40, 53, 80}, ST = {1, 4, 8, 12, 17.5, 40}, THU = {1, 1.4, 2.02};
	private static final double[][] GIAP = {{0, 0}, {7, 0}, {15, 0}, {20, 8}, {20, 12}, {25, 12}, {30, 20}};
	private static final int[] BAO_VE = {0, 4, 8, 16, 20};
	private static CongThuc.So so;

	private record Do(double giap, double cung, double baoVe, double thu, double mau) {}

	/** Máu một đòn st lấy đi. chamGiap: Uy Hiếp có tính giáp vào độ bền không. */
	private static double mat(Do d, double st, boolean giapDo, boolean chamGiap, double mu, boolean baoTruoc) {
		double qua = st * (1 - CongThuc.gopGiam(giapDo ? CongThuc.giamGiap(d.giap, d.cung, st) : 0, CongThuc.giamBaoVe(d.baoVe)));
		double ben = so.doBen(d.mau, CongThuc.giamDo(chamGiap, d.giap, d.cung, d.baoVe, 1 - 1 / d.thu, so.donThu()));
		LuatDon l = new LuatDon(false, qua, d.mau);
		l.nhan(LuatDon.BAC, 1 / d.thu);
		l.nhan(LuatDon.UY_HIEP, KheKho.heDon(false, true, 100, so.mauBoQua(), 1, CongThuc.dau(so.t(ben), mu)));
		l.nhan(LuatDon.NEN, KheKho.tranNen(false, true, baoTruoc, so));
		return l.xong();
	}

	/** Nguồn sát thương của một loại, mang thẻ bypasses_armor nếu tệp thẻ thật của game có ghi (hoặc xuyen: mod khác tự thêm vào thẻ). */
	private static DamageSource nguon(Set<String> the, String loai, boolean xuyen) throws ReflectiveOperationException {
		Holder.Reference<DamageType> h = Holder.Reference.createStandAlone(new HolderOwner<DamageType>() {}, ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.parse(loai)));
		Method gan = Holder.Reference.class.getDeclaredMethod("bindTags", Collection.class);
		gan.setAccessible(true);
		gan.invoke(h, xuyen || the.contains(loai) ? List.of(DamageTypeTags.BYPASSES_ARMOR) : List.of());
		return new DamageSource(h);
	}

	private static void loaiDon() throws Exception {
		Set<String> the = new HashSet<>();
		try (var r = new InputStreamReader(DamageType.class.getResourceAsStream("/data/minecraft/tags/damage_type/bypasses_armor.json"), StandardCharsets.UTF_8)) {
			JsonParser.parseReader(r).getAsJsonObject().getAsJsonArray("values").forEach(x -> the.add(x.getAsString()));
		}
		for (String s : List.of("minecraft:indirect_magic", "minecraft:magic", "minecraft:sonic_boom", "minecraft:dragon_breath", "mcendgame:spell"))
			Kiem.dung(s + ": giap khong do", !DqUyHiep.giapDo(nguon(the, s, false)), the.size() + " loai trong the");
		Kiem.dung("mcendgame:true_damage (MCEndgame tu them vao the): giap khong do", !DqUyHiep.giapDo(nguon(the, "mcendgame:true_damage", true)), "");
		for (String s : List.of("minecraft:mob_attack", "minecraft:mob_projectile", "minecraft:arrow", "minecraft:explosion", "minecraft:thorns", "mcendgame:generic_attack", "mcendgame:generic_attack_unblockable", "mcendgame:pierce_attack"))
			Kiem.dung(s + ": giap van do, tinh nhu cu", DqUyHiep.giapDo(nguon(the, s, false)), "");
	}

	public static void main(String[] a) throws Exception {
		Kiem.moKho();
		loaiDon();
		so = CongThuc.So.doc(Kho2.mot("bang", "uyhiep"));
		Kiem.dung("bang/uyhiep doc duoc", so != CongThuc.So.TRUNG_TINH, so.mocThu());

		int ca = 0, cuTe = 0;
		boolean phepGiap = true, thuongGiap = true, phepHet = true, thuongHet = true, nhuCu = true;
		for (CongThuc.Buoc b : so.lich()) for (double mau : MAU) for (double st : ST) for (double thu : THU) for (int bv : BAO_VE) for (double[] g : GIAP) for (boolean bao : new boolean[] {false, true}) {
			Do d = new Do(g[0], g[1], bv, thu, mau), boGiap = new Do(0, 0, bv, thu, mau), tran = new Do(0, 0, 0, 1, mau);
			double phep = mat(d, st, false, false, b.mu(), bao), thuong = mat(d, st, true, true, b.mu(), bao);
			ca++;
			phepGiap &= phep <= mat(boGiap, st, false, false, b.mu(), bao) + 1e-9;
			phepHet &= phep <= mat(tran, st, false, false, b.mu(), bao) + 1e-9;
			// độ bền đo trước đòn mốc 8; đòn nặng hơn xuyên giáp nhiều hơn mức ấy nên ở đây chỉ xét tới đòn mốc
			if (st <= so.donThu()) {
				thuongGiap &= thuong <= mat(boGiap, st, true, true, b.mu(), bao) + 1e-9;
				thuongHet &= thuong <= mat(tran, st, true, true, b.mu(), bao) + 1e-9;
			}
			nhuCu &= CongThuc.giamDo(true, g[0], g[1], bv, 1 - 1 / thu, 8) == CongThuc.gopGiam(CongThuc.giamGiap(g[0], g[1], 8), CongThuc.giamBaoVe(bv), 1 - 1 / thu);
			if (mat(d, st, false, true, b.mu(), bao) > mat(boGiap, st, false, true, b.mu(), bao) + 1e-9) cuTe++;
		}
		Kiem.dung("don phep: mac them giap khong bao gio mat nhieu mau hon", phepGiap, ca + " ca");
		Kiem.dung("don phep: coi het do khong bao gio mat it mau hon", phepHet, ca + " ca");
		Kiem.dung("don thuong toi muc moc: mac them giap khong bao gio mat nhieu mau hon", thuongGiap, ca + " ca");
		Kiem.dung("don thuong toi muc moc: coi het do khong bao gio mat it mau hon", thuongHet, ca + " ca");
		Kiem.dung("don thuong: do ben tinh y nhu truoc", nhuCu, ca + " ca");
		Kiem.dung("cach cham cu (tinh ca giap truoc don phep) thi bi bai nay bat", cuTe > 0, cuTe + " ca mac giap lai dau hon");

		double mu = so.mu(Double.MAX_VALUE);
		Do netherite = new Do(20, 12, 0, 1, 40), khong = new Do(0, 0, 0, 1, 40);
		Kiem.gan("40 mau, don phep 8: netherite khong phu phep mat bang nguoi khong giap", mat(netherite, 8, false, false, mu, true), mat(khong, 8, false, false, mu, true), 1e-9);
		double coGiap = so.t(so.doBen(53, CongThuc.giamDo(true, 20, 12, 16, 0, so.donThu()))), khongGiap = so.t(so.doBen(53, CongThuc.giamDo(false, 20, 12, 16, 0, so.donThu())));
		Kiem.gan("53 mau, Bao Ve IV: don thuong dau gap 4,04", CongThuc.dau(coGiap, mu), 4.04, 0.01);
		Kiem.gan("nguoi ay: don phep dau gap 1,59", CongThuc.dau(khongGiap, mu), 1.59, 0.01);
		Kiem.dung("Bao Ve va mau cong them van lam don phep dau them", CongThuc.giamDo(false, 20, 12, 16, 0, 8) > CongThuc.giamDo(false, 20, 12, 0, 0, 8) && khongGiap > 1, khongGiap);

		// đỉnh của đòn phép giữ và cất như đỉnh độ bền thường, hai đỉnh không lẫn vào nhau
		SoCong s = new SoCong(so);
		s.doThu(0, 53, CongThuc.giamDo(true, 20, 12, 16, 0, so.donThu()));
		s.doPhep(0, 53, CongThuc.giamDo(false, 20, 12, 16, 0, so.donThu()));
		double t0 = s.phep().lucNay(0);
		for (int t = 20; t <= 20 * 1200; t += 20) {
			s.doThu(t, 20, 0);
			s.doPhep(t, 20, 0);
		}
		Kiem.dung("coi do thi dinh cho don phep cung giu 20 phut", t0 > 0 && s.phep().lucNay(20 * 1200) == t0 && s.thu().lucNay(20 * 1200) > t0, t0);
		SoCong lai = new SoCong(so);
		lai.phep().noiLai(9_000_000, s.phep().lucNay(20 * 1200), s.phep().tuoi(20 * 1200));
		Kiem.gan("thoat ra vao lai thi dinh ay con nguyen", lai.phep().lucNay(9_000_000), t0, 1e-9);
		Kiem.gan("ho so cu chua co dinh ay thi don phep khong duoc nhan them", CongThuc.dau(so.t(new SoCong(so).phep().lucNay(5)), mu), 1, 0);
		Kiem.xong();
	}
}
