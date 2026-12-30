package dq2vai;

import chung.Kiem;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dq2nen.Kho2;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

/** Phép tính của Ngự Linh Sư: suất hồn thú, chia phần, gánh đòn, trần hồi máu, vạch; và tệp số khớp với mã. */
public class ThuNguLinhSu {
	public static void main(String[] a) throws Exception {
		Kiem.dung("goi du ba con", VaiNguLinhSu.soGoi(3, 0, 0) == 3, VaiNguLinhSu.soGoi(3, 0, 0));
		Kiem.dung("da co mot thi them hai", VaiNguLinhSu.soGoi(3, 1, 1) == 2, VaiNguLinhSu.soGoi(3, 1, 1));
		Kiem.dung("server con mot cho", VaiNguLinhSu.soGoi(3, 0, 8) == 1, VaiNguLinhSu.soGoi(3, 0, 8));
		Kiem.dung("het cho thi 0, khong am", VaiNguLinhSu.soGoi(3, 0, 12) == 0 && VaiNguLinhSu.soGoi(3, 5, 5) == 0, "");

		Kiem.gan("can theo toc danh 1,6", VaiNguLinhSu.heCan(0.14, 1.6), 0.224, 1e-9);
		Kiem.gan("toc danh lon bi ep 2", VaiNguLinhSu.heCan(0.14, 1024), 0.28, 1e-9);
		Kiem.gan("toc danh NaN", VaiNguLinhSu.heCan(0.14, Double.NaN), 0.14, 1e-9);

		for (int n : new int[] {1, 3, 7, 11}) Kiem.gan("chia deu " + n + " con thi tong khong doi", VaiNguLinhSu.chiaDeu(25, n) * n, 25, 1e-9);
		Kiem.gan("khong con nao thi don vao mot", VaiNguLinhSu.chiaDeu(25, 0), 25, 1e-9);

		double goc = 50, f = 0.20, chuNhan = goc * VaiNguLinhSu.heChu(false, false, f);
		Kiem.gan("ket uoc: chu nhan 80 %", chuNhan, 40, 1e-9);
		Kiem.gan("chu va thu cong lai du mot don", chuNhan + VaiNguLinhSu.ganhThay(chuNhan, f), goc, 1e-9);
		Kiem.dung("khong uoc, khong don thi khong ganh", VaiNguLinhSu.ganhThay(40, 0) == 0 && VaiNguLinhSu.ganhThay(0, f) == 0 && VaiNguLinhSu.ganhThay(-3, f) == 0 && VaiNguLinhSu.ganhThay(5, 1) == 0, "");
		Kiem.dung("ganh don khong giet thu", VaiNguLinhSu.conLai(10, 500) == 1 && VaiNguLinhSu.conLai(0.5, 3) == 0.5, VaiNguLinhSu.conLai(10, 500));
		Kiem.gan("mat mau thuong", VaiNguLinhSu.conLai(40, 12), 28, 1e-9);
		Kiem.dung("so am khong hoi mau", VaiNguLinhSu.conLai(40, -5) == 40, VaiNguLinhSu.conLai(40, -5));
		Kiem.dung("kiet suc o 15 %", VaiNguLinhSu.kiet(6, 40) && !VaiNguLinhSu.kiet(6.1, 40), "");

		Kiem.dung("khong che boss con mot phan tu", VaiNguLinhSu.khongChe(60, true) == 15 && VaiNguLinhSu.khongChe(60, false) == 60, VaiNguLinhSu.khongChe(60, true));
		Kiem.gan("bu mot minh: gay", VaiNguLinhSu.heChu(true, true, 0.2), 1.10, 1e-9);
		Kiem.gan("co ban thi khong bu, uoc khong lam yeu don", VaiNguLinhSu.heChu(true, false, 0.2), 1, 1e-9);
		Kiem.gan("bu mot minh: chiu, nhan voi uoc", VaiNguLinhSu.heChu(false, true, 0.2), 0.93 * 0.8, 1e-9);

		// ba con cắn lệch nhau suốt 10 giây: vẫn chỉ 2 điểm mỗi giây, chưa chém thì dừng ở 10
		double cho = 0, tong = 0;
		int luc = -1000;
		for (int t = 0; t < 200; t++) if (t % 7 == 0) {
			double v = VaiNguLinhSu.vachSauCan(cho, luc, t);
			if (v != cho) {
				luc = t;
				tong += v - cho;
			}
			cho = v;
			if (t < 100) cho = 0;
		}
		Kiem.dung("vach tu can khong qua 2 moi giay", tong > 10 && tong <= 20, tong);
		for (int t = 200; t < 2000; t += 20) cho = VaiNguLinhSu.vachSauCan(cho, t - 20, t);
		Kiem.gan("vach cho toi da 10", cho, 10, 1e-9);

		VaiNguLinhSu.SoHoi so = new VaiNguLinhSu.SoHoi();
		Kiem.gan("hoi lan dau du", so.nhan(0, 3, 20), 3, 1e-9);
		Kiem.gan("lan hai bi cat o 25 %", so.nhan(100, 3, 20), 2, 1e-9);
		Kiem.gan("het tran thi 0", so.nhan(199, 3, 20), 0, 1e-9);
		Kiem.gan("lan dau qua 200 tick thi co lai 3", so.nhan(200, 9, 20), 3, 1e-9);
		Kiem.dung("so chua het han", !so.het(399) && so.het(400), "");
		Kiem.gan("dong ho lui ve 0 (server mo lai) thi tinh tu dau", so.nhan(5, 9, 20), 5, 1e-9);
		java.util.Random r = new java.util.Random(7);
		VaiNguLinhSu.SoHoi s2 = new VaiNguLinhSu.SoHoi();
		double[] nhan = new double[3000];
		for (int t = 0; t < nhan.length; t += 1 + r.nextInt(30)) nhan[t] = s2.nhan(t, r.nextDouble() * 6, 20);
		double nhat = 0;
		for (int t = 0; t + 200 <= nhan.length; t++) {
			double c = 0;
			for (int i = t; i < t + 200; i++) c += nhan[i];
			nhat = Math.max(nhat, c);
		}
		Kiem.dung("moi khoang 200 tick khong qua 5 mau", nhat <= 5 + 1e-6 && nhat > 4, nhat);

		Kiem.dung("mon nhanh Bay Dan khong giu uoc", !VaiNguLinhSu.giuDuocUoc(7, "a") && !VaiNguLinhSu.giuDuocUoc(11, "a"), "");
		Kiem.dung("duoi bac VII, nhanh b, bac XII thi giu uoc", VaiNguLinhSu.giuDuocUoc(6, "a") && VaiNguLinhSu.giuDuocUoc(9, "b") && VaiNguLinhSu.giuDuocUoc(12, "a") && VaiNguLinhSu.giuDuocUoc(12, "hop") && VaiNguLinhSu.giuDuocUoc(3, ""), "");
		Kiem.gan("chua theo hieu qua va phan cung vai", VaiNguLinhSu.mauXin(20, 0.7, 0.45), 20 * 0.06 * 0.7 * 0.45, 1e-9);
		Kiem.dung("hieu qua la thi ep vao 0..1", VaiNguLinhSu.mauXin(20, 5, 1) == VaiNguLinhSu.mauXin(20, 1, 1) && VaiNguLinhSu.mauXin(20, -1, 1) == 0, "");
		Kiem.dung("boss, bo phan boss, tuong raid, hung than khong bi ghi", VaiNguLinhSu.laBoss(Set.of("dqboss")) && VaiNguLinhSu.laBoss(Set.of("x", "dqboss.mamhoi")) && VaiNguLinhSu.laBoss(Set.of("dqraid", "dqraid.boss")) && VaiNguLinhSu.laBoss(Set.of("dqquai.hang.hungthan")), "");
		Kiem.dung("linh boss, linh raid, quai thuong ghi duoc", !VaiNguLinhSu.laBoss(Set.of("dqboss.linh")) && !VaiNguLinhSu.laBoss(Set.of("dqraid")) && !VaiNguLinhSu.laBoss(Set.of()), "");

		Kiem.moKho();
		JsonObject v = Kho2.mot("vai", "ngu_linh_su");
		Kiem.dung("so nen dung de xuat", v.get("gay").getAsDouble() == 0.98 && v.get("chiu").getAsDouble() == 0.92 && v.get("ban_cong").getAsDouble() == 0.03 && v.get("ban_song").getAsDouble() == 0.06, v.get("gay"));
		int d = v.getAsJsonObject("vach").get("danh").getAsInt(), b = v.getAsJsonObject("vach").get("bi_danh").getAsInt();
		Kiem.dung("vach trong khoang", d >= 1 && d <= 3 && b >= 1 && b <= 6, d + " " + b);
		Set<String> chieu = new HashSet<>();
		for (JsonElement e : v.getAsJsonArray("chieu")) chieu.add(e.getAsJsonObject().get("ma").getAsString());
		Kiem.dung("chieu khop ma", chieu.equals(Set.of("goi_bay", "ket_uoc")), chieu);
		Kiem.dung("bay tan truoc khi goi lai", v.getAsJsonArray("chieu").get(0).getAsJsonObject().get("hoi").getAsInt() > VaiNguLinhSu.SONG_BAY, "");

		Kiem.moGame();
		Kiem.dung("dung duoc lop", Class.forName(v.get("lop").getAsString()).getDeclaredConstructor().newInstance() instanceof Vai, v.get("lop"));
		// sói qua cổng mà không chặn thì game dựng lại thành sói thường, lưu vào thế giới mãi
		Class<?> soi = Class.forName("dq2vai.VaiNguLinhSu$HonSoi");
		boolean chan = java.util.Arrays.stream(soi.getDeclaredMethods()).filter(m -> !m.isSynthetic()).map(java.lang.reflect.Method::getName).toList().containsAll(Set.of("teleport", "shouldBeSaved", "canBeLeashed"));
		Kiem.dung("hon soi chan ca ba duong lot lai the gioi", chan, "");
		String ma = java.nio.file.Files.readString(java.nio.file.Path.of(System.getProperty("dq2.res")).resolveSibling("../src/dq2vai/VaiNguLinhSu.java").normalize());
		var tim = java.util.regex.Pattern.compile("\"((?:entity|item|block)\\.[a-z0-9_.]+)\"").matcher(ma);
		Set<String> tieng = new HashSet<>();
		while (tim.find()) tieng.add(tim.group(1));
		Kiem.dung("moi tieng deu co trong game", tieng.size() >= 6 && tieng.stream().allMatch(t -> BuiltInRegistries.SOUND_EVENT.containsKey(Identifier.withDefaultNamespace(t))), tieng);
		Kiem.xong();
	}
}
